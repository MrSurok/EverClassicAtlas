package ru.everclassic.atlas;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;

import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An opt-in preview that uses the existing renderer for playable maps. */
final class NorrathPilot {
    final MapHierarchyJson.Loaded data;
    final MapHierarchyController controller;
    private final AssetManager assets;
    private final Map<String,Bitmap> images=new HashMap<>();
    private long gesture;

    static NorrathPilot load(AssetManager assets, ContentDb db, Bundle snapshot) throws Exception {
        MapHierarchyJson.Loaded data;
        try(InputStream registry=assets.open("norrath/map_hierarchy.json")){
            data=MapHierarchyJson.load(registry,new MapHierarchyResources(assets,db),true);
        }
        if(!data.registry.enabled)throw new IOException("Missing Norrath pilot root");
        NorrathPilot pilot=new NorrathPilot(data,assets);
        String root=data.registry.root;
        Bitmap world=pilot.decodeArtwork(root);
        if(world==null)throw new IOException("Could not decode Norrath artwork");
        pilot.images.put(root,world);
        if(snapshot!=null){
            pilot.restore(snapshot);
            for(MapHierarchyController.State entry:pilot.controller.path()){
                if(!entry.map.equals(root)&&pilot.hasArtwork(entry.map)){
                    Bitmap artwork=pilot.decodeArtwork(entry.map);
                    if(artwork==null){pilot.controller.open(root,true);break;}
                    pilot.images.put(entry.map,artwork);
                }
            }
        }
        return pilot;
    }

    private NorrathPilot(MapHierarchyJson.Loaded data,AssetManager assets){
        this.data=data;
        this.assets=assets;
        controller=new MapHierarchyController(data.registry);
    }

    private boolean hasArtwork(String id){
        JSONObject descriptor=data.descriptors.get(id);
        return descriptor!=null&&descriptor.has("asset_path");
    }

    private Bitmap decodeArtwork(String id){
        String path=data.descriptors.get(id).optString("asset_path");
        try(InputStream in=assets.open(path)){
            return BitmapFactory.decodeStream(in);
        }catch(IOException e){
            android.util.Log.w("Atlas","Could not decode Norrath artwork "+id,e);
            return null;
        }
    }

    private void retainRegion(String id,Bitmap artwork){
        Bitmap world=images.get(data.registry.root);
        images.clear();
        images.put(data.registry.root,world);
        images.put(id,artwork);
    }

    JSONObject current(){return data.descriptors.get(controller.state().map);}
    Bitmap currentArtwork(){return images.get(controller.state().map);}
    boolean back(){
        MapHierarchyController.Request request=controller.back(++gesture,data.available);
        return request!=null&&controller.finish(request.token,true,data.available);
    }

    Bundle snapshot(){
        List<MapHierarchyController.State> path=controller.path();
        ArrayList<String> maps=new ArrayList<>(path.size());
        double[] positions=new double[path.size()*3];
        for(int i=0;i<path.size();i++){
            MapHierarchyController.State state=path.get(i);
            maps.add(state.map);
            positions[i*3]=state.z;positions[i*3+1]=state.u;positions[i*3+2]=state.v;
        }
        Bundle result=new Bundle();
        result.putStringArrayList("maps",maps);result.putDoubleArray("positions",positions);
        return result;
    }

    void restore(Bundle bundle){
        ArrayList<String> maps=bundle.getStringArrayList("maps");
        double[] positions=bundle.getDoubleArray("positions");
        if(maps==null||positions==null||maps.size()>3||positions.length!=maps.size()*3)return;
        List<MapHierarchyController.State> path=new ArrayList<>();
        for(int i=0;i<maps.size();i++)
            path.add(new MapHierarchyController.State(maps.get(i),positions[i*3],positions[i*3+1],positions[i*3+2],true));
        controller.restore(path,data.available);
    }

    final class ArtworkView extends View {
        private final Bitmap image;
        private final Runnable transition;
        private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF rect=new RectF();
        private final Paint labelPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelOutline=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<MapHierarchyRegistry.Link> labels;
        private final Map<String,double[]> labelAnchors=new HashMap<>();
        private final List<LabelHit> labelHits=new ArrayList<>();
        private final int touchSlop;
        private final ScaleGestureDetector scale;
        private float lastX,lastY;
        private double z,u,v;
        private long touchGesture;
        private MapHierarchyController.Request decoding;
        private boolean pinch,dragged;
        private float downX,downY;
        private final boolean useEnglish;
        private float focusX,focusY;

        ArtworkView(Context context,Bitmap artwork,float labelSize,boolean english,Runnable transition){
            super(context);
            this.transition=transition;
            touchSlop=ViewConfiguration.get(context).getScaledTouchSlop();
            labels=data.registry.children(controller.state().map);
            for(MapHierarchyRegistry.Link link:labels)
                labelAnchors.put(link.target,link.anchor==null?largestRegion(link).labelAnchor():link.anchor);
            useEnglish=english;
            labelPaint.setTextSize(labelSize);
            labelPaint.setColor(0xfff8ead2);
            labelPaint.setTypeface(Typeface.create(Typeface.SERIF,Typeface.BOLD));
            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelOutline.set(labelPaint);
            labelOutline.setStyle(Paint.Style.STROKE);
            labelOutline.setStrokeJoin(Paint.Join.ROUND);
            labelOutline.setStrokeWidth(labelSize*.075f);
            labelOutline.setColor(0xe01d1916);
            labelOutline.setShadowLayer(labelSize*.18f,0,labelSize*.035f,0xaa151311);
            image=artwork;
            MapHierarchyController.State state=controller.state();
            z=state.z;u=state.u;v=state.v;
            scale=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                @Override public boolean onScaleBegin(ScaleGestureDetector detector){
                    focusX=detector.getFocusX();focusY=detector.getFocusY();
                    return true;
                }
                @Override public boolean onScale(ScaleGestureDetector detector){
                    float x=detector.getFocusX(),y=detector.getFocusY();
                    zoom(detector.getScaleFactor(),focusX,focusY,x,y,touchGesture);
                    focusX=x;focusY=y;
                    return true;
                }
            });
            scale.setQuickScaleEnabled(false);
        }

        private double fit(){return Math.max((double)getWidth()/image.getWidth(),(double)getHeight()/image.getHeight());}

        private void zoom(double factor,float oldX,float oldY,float x,float y,long id){
            double fit=fit();
            if(fit<=0||controller.pending()!=null)return;
            double width=fit*image.getWidth(),height=fit*image.getHeight();
            double focusU=u+(oldX-getWidth()/2.0)/(width*z);
            double focusV=v+(oldY-getHeight()/2.0)/(height*z);
            double requested=z*factor;
            double next=Math.max(1,Math.min(MapHierarchyController.MAX_ARTWORK_ZOOM,requested));
            double nextU=MapViewport.clampCenter(focusU-(x-getWidth()/2.0)/(width*next),width*next,getWidth());
            double nextV=MapViewport.clampCenter(focusV-(y-getHeight()/2.0)/(height*next),height*next,getHeight());
            if(factor==1)controller.move(nextU,nextV);
            else controller.resizeArtwork(requested,nextU+(x-getWidth()/2.0)/(width*next),
                    nextV+(y-getHeight()/2.0)/(height*next),nextU,nextV,
                    getWidth()/(width*next),getHeight()/(height*next),factor>1,id,data.available);
            sync();
        }

        private void sync(){
            MapHierarchyController.State state=controller.state();
            z=state.z;u=state.u;v=state.v;
            invalidate();
        }

        private void finish(Runnable transition){
            MapHierarchyController.Request request=controller.pending();
            if(request==null||request==decoding)return;
            if(!hasArtwork(request.target)||images.containsKey(request.target)){
                if(controller.finish(request.token,true,data.available))transition.run();
                return;
            }
            decoding=request;
            android.os.Handler ui=new android.os.Handler(android.os.Looper.getMainLooper());
            new Thread(()->{
                Bitmap decoded=decodeArtwork(request.target);
                ui.post(()->{
                    if(decoding==request)decoding=null;
                    if(controller.pending()!=request)return;
                    if(!isAttachedToWindow()){
                        controller.finish(request.token,false,data.available);
                        return;
                    }
                    if(!controller.finish(request.token,decoded!=null,data.available))return;
                    retainRegion(request.target,decoded);
                    transition.run();
                });
            },"atlas-region-artwork").start();
        }

        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
            super.onSizeChanged(w,h,oldW,oldH);
            double fit=fit();
            if(fit<=0)return;
            controller.move(MapViewport.clampCenter(u,fit*z*image.getWidth(),w),
                    MapViewport.clampCenter(v,fit*z*image.getHeight(),h));
            sync();
        }

        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float width=(float)(fit()*z*image.getWidth()),height=(float)(fit()*z*image.getHeight());
            float left=(float)(getWidth()/2.0-u*width),top=(float)(getHeight()/2.0-v*height);
            rect.set(left,top,left+width,top+height);
            canvas.drawBitmap(image,null,rect,paint);
            drawLabels(canvas);
        }

        private boolean cityGroup(MapHierarchyRegistry.Link link){
            return link.target.equals("game:qeynos:qeynos")||link.target.equals("game:freeport:freeport");
        }

        private boolean detailsVisible(String id){
            return MapHierarchyRegistry.groupFills(labels,id,getWidth()/rect.width(),getHeight()/rect.height());
        }

        private MapHierarchyRegistry.Region largestRegion(MapHierarchyRegistry.Link link){
            MapHierarchyRegistry.Region largest=link.regions.get(0);
            for(MapHierarchyRegistry.Region region:link.regions)if(region.area>largest.area)largest=region;
            return largest;
        }

        private void drawLabels(Canvas canvas){
            labelHits.clear();
            List<RectF> occupied=new ArrayList<>();
            for(MapHierarchyRegistry.Link link:labels){
                if(link.districtOf!=null&&!detailsVisible(link.districtOf)
                        ||cityGroup(link)&&detailsVisible(link.target))continue;
                JSONObject descriptor=data.descriptors.get(link.target);
                String title=descriptor.optString(useEnglish?"title_en":"title_ru");
                if(title.isEmpty())title=label(link.target,useEnglish);
                if(title==null||title.isEmpty())continue;
                double[] anchor=labelAnchors.get(link.target);
                double u=anchor[0],v=anchor[1];
                float x=(float)(rect.left+u*rect.width()),y=(float)(rect.top+v*rect.height());
                float half=labelPaint.measureText(title)*.5f;
                RectF box=new RectF(x-half-4,y-labelPaint.getTextSize(),x+half+4,y+4);
                if(box.left<0||box.right>getWidth()||box.top<0||box.bottom>getHeight())continue;
                boolean overlap=false;
                for(RectF prior:occupied)if(RectF.intersects(prior,box)){overlap=true;break;}
                if(overlap)continue;
                occupied.add(box);
                boolean clickable=cityGroup(link)||link.enabled&&data.available.contains(link.target);
                if(clickable){box=new RectF(box);box.inset(-touchSlop,-touchSlop);labelHits.add(new LabelHit(link,box));}
                labelPaint.setColor(clickable?0xfff8ead2:0xffe1dbcf);
                canvas.drawText(title,x,y,labelOutline);
                canvas.drawText(title,x,y,labelPaint);
            }
        }

        private void openLabel(float x,float y){
            LabelHit hit=null;
            float distance=Float.POSITIVE_INFINITY;
            for(LabelHit candidate:labelHits){
                if(!candidate.box.contains(x,y))continue;
                float dx=x-candidate.box.centerX(),dy=y-candidate.box.centerY();
                float d=dx*dx+dy*dy;
                if(d<distance){hit=candidate;distance=d;}
            }
            if(hit==null)return;
            performClick();
            if(cityGroup(hit.link)){
                zoomToCity(hit.link);
                return;
            }
            controller.selectLabel(hit.link.target,++gesture,data.available);
            finish(transition);
        }

        private void zoomToCity(MapHierarchyRegistry.Link link){
            double[] bounds=largestRegion(link).outer.bounds();
            double width=fit()*image.getWidth(),height=fit()*image.getHeight();
            double target=Math.max(getWidth()/(width*(bounds[2]-bounds[0])),
                    getHeight()/(height*(bounds[3]-bounds[1])));
            double zoom=Math.min(MapHierarchyController.MAX_ARTWORK_ZOOM,Math.max(z,target));
            controller.positionArtwork(zoom,
                    MapViewport.clampCenter((bounds[0]+bounds[2])*.5,width*zoom,getWidth()),
                    MapViewport.clampCenter((bounds[1]+bounds[3])*.5,height*zoom,getHeight()));
            sync();
        }

        @Override public boolean performClick(){
            super.performClick();
            return true;
        }

        @Override public boolean onTouchEvent(MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                touchGesture=++gesture;
                pinch=false;dragged=false;
                downX=event.getX();downY=event.getY();
            }else if(action==MotionEvent.ACTION_POINTER_DOWN){
                pinch=true;
            }
            scale.onTouchEvent(event);
            float x=event.getX(),y=event.getY();
            if(action==MotionEvent.ACTION_MOVE&&!pinch
                    &&(dragged||Math.hypot(x-downX,y-downY)>touchSlop)&&fit()>0){
                dragged=true;
                double width=fit()*z*image.getWidth(),height=fit()*z*image.getHeight();
                controller.move(MapViewport.clampCenter(u-(x-lastX)/width,width,getWidth()),
                        MapViewport.clampCenter(v-(y-lastY)/height,height,getHeight()));
                sync();
            }else if(action==MotionEvent.ACTION_UP){
                if(pinch)finish(transition);
                else if(!dragged)openLabel(x,y);
            }else if(action==MotionEvent.ACTION_CANCEL){
                controller.cancel();
            }
            lastX=x;lastY=y;
            return true;
        }
    }
    private static final class LabelHit {
        final MapHierarchyRegistry.Link link;
        final RectF box;
        LabelHit(MapHierarchyRegistry.Link link,RectF box){this.link=link;this.box=box;}
    }

    static String label(String id,boolean english){
        switch(id){
            case "norrath_world": return english?"Norrath":"Норрат";
            case "qeynos_region": case "game:qeynos:qeynos": return english?"Qeynos":"Кейнос";
            case "freeport_region": case "game:freeport:freeport": return english?"Freeport":"Фрипорт";
            case "faydwer": return english?"Faydwer":"Фейдвер";
            case "kunark": return english?"Kunark":"Кунарк";
            case "desert_of_ro": return english?"Desert of Ro":"Пустыня Ро";
            case "enchanted": return english?"Enchanted Lands":"Зачарованные земли";
            case "everfrost": return english?"Everfrost":"Эверфрост";
            case "lavastorm": return english?"Lavastorm":"Лавасторм";
            case "zek": return english?"Zek":"Зек";
            case "feerrott": return english?"Feerrott":"Фиррот";
            case "majdul": return english?"Maj'Dul":"Мадж’Дул";
            case "overrealm_twilight": return english?"Tenebrous Tangle":"Тенистый Лабиринт";
            case "overrealm_dawn": return english?"Barren Sky":"Пустынные Небеса";
            case "overrealm_night": return english?"Bonemire":"Костяная Трясина";
            case "game:antonica:antonica_0": return english?"Antonica":"Антоника";
            case "game:steppes:steppes": return english?"Thundering Steppes":"Громовые степи";
            case "game:commonlands:commonlands_0": return english?"Commonlands":"Свободные земли";
            case "game:nektulos:nektulos": return english?"Nektulos Forest":"Нектулос";
            case "game:darklight_wood:darklight_wood": return english?"Darklight Wood":"Темнолесье";
            default: return null;
        }
    }

}
