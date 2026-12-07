package ru.everclassic.atlas;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.ArrayList;
import java.util.*;
import android.app.AlertDialog;


public final class AtlasMapView extends View {
    private final ArrayList<ContentDb.Tile> tiles;
    private HdMapRenderer hdRenderer;
    private boolean hdEnabled, disposed, hdOnly, hdFrameReady;

    /** Source must have been opened off the UI thread from an immutable verified package. */
    public boolean attachHd(HdTileSource source,String nodeId,String mapId,boolean lowRam){
        if(disposed||source==null||!source.manifest.matches(nodeId,mapId,bounds.left,bounds.top,bounds.right,bounds.bottom))return false;
        if(!"approved".equals(source.manifest.status)&&!(hdOnly&&"@review".equals(mapId)&&"experimental".equals(source.manifest.status)&&HdReviewPackage.SEED_ID.equals(source.manifest.sourceRevision)&&HdReviewPackage.supports(nodeId,nodeId+"_0")))return false;
        HdMapRenderer next=new HdMapRenderer(source,lowRam,this::invalidate);
        if(hdRenderer!=null)hdRenderer.close();
        hdRenderer=next;hdEnabled=hdOnly;invalidate();return true;
    }
    public boolean hasHd(){return !disposed&&hdRenderer!=null&&!hdRenderer.failed();}
    public boolean setHdEnabled(boolean enabled){
        if(disposed||(hdOnly&&!enabled)||(enabled&&!hasHd()))return false;
        hdEnabled=enabled;
        if(!enabled&&hdRenderer!=null)hdRenderer.suspend();
        invalidate();return true;
    }
    public boolean isHdEnabled(){return hdEnabled&&hasHd();}

    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds=new RectF();
    private final ScaleGestureDetector pinch;
    private final GestureDetector gesture;
    private float scale=1,fit=1,offsetX,offsetY;
    private boolean multi, hierarchyExitPending;
    private Runnable hierarchyExit;
    void setHierarchyExit(Runnable exit){hierarchyExit=exit;}
    private MapViewport pendingViewport;
    private String pendingFocus;
    private final DesignProfile profile;
    public MapViewport captureViewport(){
        if(getWidth()<=0||getHeight()<=0||bounds.isEmpty()||fit<=0||scale<=0)return null;
        return MapViewport.validated((getWidth()/2f-offsetX)/scale,(getHeight()/2f-offsetY)/scale,scale/fit);
    }
    public void restoreViewport(MapViewport snapshot){
        pendingViewport=snapshot;
        if(getWidth()>0&&getHeight()>0)applyPendingViewport();
    }
    private void applyPendingViewport(){
        if(pendingViewport==null||getWidth()<=0||getHeight()<=0||bounds.isEmpty())return;
        MapViewport snapshot=pendingViewport;pendingViewport=null;
        fit=Math.min(getWidth()/bounds.width(),getHeight()/bounds.height());scale=fit*snapshot.zoom;
        offsetX=getWidth()/2f-snapshot.x*scale;offsetY=getHeight()/2f-snapshot.y*scale;constrain();invalidate();
    }
    private final ArrayList<ContentDb.Poi> points;
    private final Set<String> hidden=new HashSet<>();
    private final android.content.SharedPreferences prefs;
    private final float iconFactor,initialZoom;
    private final boolean showPoi,showMarks,showPlans,showTransport;
    private String revealedId;
    ArrayList<String> hiddenCategories(){return new ArrayList<>(hidden);}
    void restoreHiddenCategories(Collection<String> categories){if(categories!=null){hidden.clear();hidden.addAll(categories);invalidate();}}
    String revealedPoi(){return revealedId;}
    void restoreRevealedPoi(String id){revealedId=findPoi(id)==null?null:id;invalidate();}
    private static boolean attribution(ContentDb.Poi p){return ("o9834:base".equals(p.id)&&"Автор этой карты.".equals(p.title))||("o9980:base".equals(p.id)&&p.title!=null&&p.title.startsWith("Добро пожаловать на сервер everclassic.ru"));}
    ContentDb.Poi findPoi(String id){if(id!=null)for(ContentDb.Poi p:points)if(id.equals(p.id)&&!attribution(p))return p;return null;}
    private boolean visible(ContentDb.Poi p){return p.id.equals(revealedId)||(!hidden.contains(p.category)&&(p.id.startsWith("user:")?showMarks:showPoi));}
    private final ArrayList<Marker> markers=new ArrayList<>();
    private final Paint markerPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private static final class Marker {float x,y,w,h; final ArrayList<ContentDb.Poi> members=new ArrayList<>();}
    private float dp(float v){return v*getResources().getDisplayMetrics().density;}
    public void filter(){TreeMap<String,String> labels=new TreeMap<>();for(ContentDb.Poi p:points)if(!attribution(p))labels.put(p.category,p.label);String[] keys=labels.keySet().toArray(new String[0]),names=new String[keys.length];boolean[] checked=new boolean[keys.length];for(int i=0;i<keys.length;i++){names[i]=labels.get(keys[i]);checked[i]=!hidden.contains(keys[i]);}AtlasDialogs.builder(getContext(),profile).setTitle("Категории POI").setMultiChoiceItems(names,checked,(d,i,on)->{if(on)hidden.remove(keys[i]);else hidden.add(keys[i]);revealedId=null;prefs.edit().putStringSet("hidden_categories",new HashSet<>(hidden)).apply();invalidate();}).setPositiveButton("Готово",null).show();}
    private String selectedCardId;
    public void selectPoi(String id){selectedCardId=id;invalidate();}
    private void card(ContentDb.Poi p){if(p.id.startsWith("user:")){((MainActivity)getContext()).markCard(p.id.substring(5),this);return;}((MainActivity)getContext()).showPoiCard(p,this);}
    private void choose(Marker m){if(m.members.size()==1){card(m.members.get(0));return;}((MainActivity)getContext()).showClusterPoints(new ArrayList<>(m.members),this::card);}
    private Marker hit(float x,float y){Marker best=null;float distance=Float.MAX_VALUE;for(Marker m:markers){float dx=x-m.x,dy=y-m.y;if(Math.abs(dx)<=Math.max(dp(18),m.w/2)&&Math.abs(dy)<=Math.max(dp(18),m.h/2)&&dx*dx+dy*dy<distance){best=m;distance=dx*dx+dy*dy;}}return best;}
    private void buildMarkers(){
        markers.clear();
        float radius=dp(24*iconFactor);
        // Only unresolved source anchors and reviewed duplicate identities are grouped before viewport clipping.
        // Prefer an existing source-anchor projection (uncertain member); otherwise
        // use a deterministic member position. Search focus uses the requested member.
        ArrayList<ContentDb.Poi> eligible=new ArrayList<>();
        for(ContentDb.Poi p:points)if(!attribution(p)&&visible(p))eligible.add(p);
        for(ArrayList<ContentDb.Poi> group:SourcePoiGroups.collect(eligible,p->p.uncertain?p.group:null,p->p.duplicateKey)){
            ContentDb.Poi p=SourcePoiGroups.representative(group,q->q.id,q->q.uncertain,revealedId,selectedCardId);
            float w=dp(Math.max(12,Math.min(42,p.w))*iconFactor),h=dp(Math.max(12,Math.min(42,p.h))*iconFactor);
            if(group.size()>1)w=h=dp(24*iconFactor);
            float x=Math.max(bounds.left*scale+offsetX+w/2,Math.min(bounds.right*scale+offsetX-w/2,p.x*scale+offsetX)),y=Math.max(bounds.top*scale+offsetY+h/2,Math.min(bounds.bottom*scale+offsetY-h/2,p.y*scale+offsetY));
            float margin=Math.max(radius,Math.max(w,h)/2);
            if(x<-margin||y<-margin||x>getWidth()+margin||y>getHeight()+margin)continue;
            Marker m=new Marker();m.x=x;m.y=y;m.w=w;m.h=h;
            m.members.add(p);
            for(ContentDb.Poi member:group)if(member!=p)m.members.add(member);
            markers.add(m);
        }
        // A newly formed badge can overlap an earlier badge. Merge until stable.
        // Screen-only: keep the first anchor and every member (including uncertain ones).
        for(int i=0;i<markers.size();i++){
            Marker first=markers.get(i);
            for(int j=i+1;j<markers.size();){
                Marker second=markers.get(j);
                if(MarkerOverlap.overlaps(first.x,first.y,markerWidth(first),markerHeight(first),second.x,second.y,markerWidth(second),markerHeight(second),radius)){
                    first.members.addAll(second.members);markers.remove(j);i=-1;break;
                }else j++;
            }
        }
        for(Marker m:markers){float w=markerWidth(m),h=markerHeight(m);m.w=w;m.h=h;}
    }
    private float markerWidth(Marker m){
        ContentDb.Poi p=m.members.get(0);
        if(m.members.size()>1||p.uncertain)return dp(24*iconFactor);
        if(p.id.startsWith("user:"))return dp(16*iconFactor);
        return p.image==null?dp(24*iconFactor):m.w;
    }
    private float markerHeight(Marker m){
        ContentDb.Poi p=m.members.get(0);
        if(m.members.size()>1||p.uncertain)return dp(24*iconFactor);
        if(p.id.startsWith("user:"))return dp(16*iconFactor);
        return p.image==null?dp(24*iconFactor):m.h;
    }
    private void drawMarkers(Canvas c){buildMarkers();for(Marker m:markers){ContentDb.Poi p=m.members.get(0);for(ContentDb.Poi member:m.members)if(member.id.equals(selectedCardId)||member.id.equals(revealedId)){markerPaint.setColor(0xfff4d28a);markerPaint.setStyle(Paint.Style.STROKE);markerPaint.setStrokeWidth(dp(2));c.drawCircle(m.x,m.y,Math.max(dp(15),Math.max(m.w,m.h)/2+dp(3)),markerPaint);markerPaint.setStyle(Paint.Style.FILL);break;}if(m.members.size()==1&&p.id.startsWith("user:")){markerPaint.setColor(0xff62c7cc);c.drawCircle(m.x,m.y,dp(8*iconFactor),markerPaint);markerPaint.setColor(0xff123638);c.drawCircle(m.x,m.y,dp(3*iconFactor),markerPaint);}else if(m.members.size()==1&&!p.uncertain&&p.image!=null){c.drawBitmap(p.image,null,new RectF(m.x-m.w/2,m.y-m.h/2,m.x+m.w/2,m.y+m.h/2),markerPaint);}else{float r=dp(12*iconFactor);markerPaint.setColor(0xff544329);c.drawCircle(m.x,m.y,r,markerPaint);markerPaint.setColor(0xffe6c77e);markerPaint.setStyle(Paint.Style.STROKE);markerPaint.setStrokeWidth(dp(1.5f));c.drawCircle(m.x,m.y,r,markerPaint);markerPaint.setStyle(Paint.Style.FILL);markerPaint.setTextSize(dp(11*iconFactor));markerPaint.setTextAlign(Paint.Align.CENTER);c.drawText(m.members.size()>1?String.valueOf(m.members.size()):"?",m.x,m.y+dp(4),markerPaint);}}}

    private ArrayList<String> transportIds=new ArrayList<>();
    public void setTransportRoute(ArrayList<String> ids){transportIds=new ArrayList<>(ids);invalidate();}
    private void drawTransport(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xff65d5ff);p.setStrokeWidth(dp(3));ContentDb.Poi prev=null;for(String id:transportIds){ContentDb.Poi current=null;for(ContentDb.Poi candidate:points)if(candidate.id.equals(id)&&!candidate.uncertain){current=candidate;break;}if(current!=null&&prev!=null){float ax=prev.x*scale+offsetX,ay=prev.y*scale+offsetY,bx=current.x*scale+offsetX,by=current.y*scale+offsetY;c.drawLine(ax,ay,bx,by,p);float dx=bx-ax,dy=by-ay,len=(float)Math.hypot(dx,dy);if(len>dp(12)){dx/=len;dy/=len;float mx=(ax+bx)/2,my=(ay+by)/2;c.drawLine(mx,my,mx-dp(8)*dx+dp(5)*dy,my-dp(8)*dy-dp(5)*dx,p);c.drawLine(mx,my,mx-dp(8)*dx-dp(5)*dy,my-dp(8)*dy+dp(5)*dx,p);}}prev=current;}}
    private ArrayList<String> planIds=new ArrayList<>();private ArrayList<Boolean> planDone=new ArrayList<>();
    private final Paint planPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    public void setPlan(ArrayList<String> ids,ArrayList<Boolean> done){planIds=ids;planDone=done;invalidate();}
    private void drawPlan(Canvas c,boolean labels){ContentDb.Poi prev=null;for(int i=0;i<planIds.size();i++){ContentDb.Poi p=null;for(ContentDb.Poi candidate:points)if(candidate.id.equals(planIds.get(i))&&!candidate.uncertain){p=candidate;break;}if(p==null){prev=null;continue;}float x=p.x*scale+offsetX,y=p.y*scale+offsetY;if(labels){planPaint.setColor(planDone.get(i)?0xff376e49:0xff784d16);c.drawCircle(x,y-dp(16),dp(10),planPaint);planPaint.setColor(0xffffffff);planPaint.setTextSize(dp(11));planPaint.setTextAlign(Paint.Align.CENTER);c.drawText(""+(i+1),x,y-dp(12),planPaint);}else if(prev!=null){planPaint.setColor(0xfff1cb72);planPaint.setStrokeWidth(dp(2));planPaint.setPathEffect(new DashPathEffect(new float[]{dp(7),dp(5)},0));c.drawLine(prev.x*scale+offsetX,prev.y*scale+offsetY,x,y,planPaint);planPaint.setPathEffect(null);}prev=p;}}
    private java.util.function.BiConsumer<Float,Float> onCreateMark;
    public void setMarkListener(java.util.function.BiConsumer<Float,Float> listener){onCreateMark=listener;}
    public void setUserPoints(ArrayList<ContentDb.Poi> user){points.removeIf(p->p.id.startsWith("user:"));points.addAll(user);invalidate();}
    public AtlasMapView(Context c,ArrayList<ContentDb.Tile> t,ArrayList<ContentDb.Poi> p,DesignProfile profile){
        this(c,t,p,profile,null);
    }
    /** HD-only views derive geometry from the verified canonical bounds, not decoded legacy images. */
    public AtlasMapView(Context c,ArrayList<ContentDb.Tile> t,ArrayList<ContentDb.Poi> p,DesignProfile profile,RectF canonicalBounds){
        super(c);tiles=t;points=p;this.profile=profile;
        if(canonicalBounds!=null){
            if(!t.isEmpty()||canonicalBounds.isEmpty())throw new IllegalArgumentException("Invalid HD-only geometry");
            bounds.set(canonicalBounds);hdOnly=true;
        }
        prefs=c.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE);
        hidden.addAll(prefs.getStringSet("hidden_categories",Collections.emptySet()));
        iconFactor=prefs.getInt("icon_percent",100)/100f;initialZoom=prefs.getInt("initial_zoom",1);
        showPoi=prefs.getBoolean("show_poi",true);showMarks=prefs.getBoolean("show_marks",true);showPlans=ReleaseUiPolicy.PLANNING_ENABLED&&prefs.getBoolean("show_plans",true);showTransport=ReleaseUiPolicy.ROUTE_CALCULATION_ENABLED&&prefs.getBoolean("show_transport",true);
        for(ContentDb.Tile tile:t)bounds.union(tile.bounds);
        setBackgroundColor(Color.rgb(25,25,22));setContentDescription("Интерактивная карта");
        pinch=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){zoom(d.getScaleFactor(),d.getFocusX(),d.getFocusY(),true);return true;}
        });
        gesture=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){if(!multi&&!pinch.isInProgress()){offsetX-=dx;offsetY-=dy;constrain();invalidate();}return true;}
            @Override public boolean onSingleTapConfirmed(MotionEvent e){Marker m=hit(e.getX(),e.getY());if(m!=null)choose(m);return true;}
            @Override public void onLongPress(MotionEvent e){if(multi||pinch.isInProgress()||onCreateMark==null||(hdOnly&&!hdFrameReady))return;buildMarkers();if(hit(e.getX(),e.getY())!=null)return;float x=(e.getX()-offsetX)/scale,y=(e.getY()-offsetY)/scale;if(hdOnly){if(hdFrameReady&&bounds.contains(x,y))onCreateMark.accept(x,y);return;}for(ContentDb.Tile t:tiles)if(t.bounds.contains(x,y)){onCreateMark.accept(x,y);return;}}
            @Override public boolean onDoubleTap(MotionEvent e){zoom(2,e.getX(),e.getY());return true;}
        });
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);if(ow<=0||oh<=0||w<=0||h<=0){reset();applyPendingViewport();if(pendingFocus!=null){String id=pendingFocus;pendingFocus=null;focusPoi(id);}return;}float cx=(ow/2f-offsetX)/scale,cy=(oh/2f-offsetY)/scale,relative=scale/fit;fit=Math.min(w/bounds.width(),h/bounds.height());scale=fit*relative;offsetX=w/2f-cx*scale;offsetY=h/2f-cy*scale;constrain();invalidate();}
    public void focusPoi(String id){if(getWidth()<=0||getHeight()<=0){pendingFocus=id;return;}for(ContentDb.Poi p:points)if(p.id.equals(id)){revealedId=p.id;scale=fit*4;offsetX=getWidth()/2f-p.x*scale;offsetY=getHeight()/2f-p.y*scale;constrain();invalidate();return;}}
    public void reset(){if(bounds.width()<=0||bounds.height()<=0||getWidth()==0||getHeight()==0)return;fit=Math.min(getWidth()/bounds.width(),getHeight()/bounds.height());scale=fit*(hierarchyExit==null?initialZoom:1);offsetX=(getWidth()-bounds.width()*scale)/2-bounds.left*scale;offsetY=(getHeight()-bounds.height()*scale)/2-bounds.top*scale;invalidate();}
    public void zoom(float factor){zoom(factor,getWidth()/2f,getHeight()/2f);}
    private void zoom(float factor,float x,float y){zoom(factor,x,y,false);}
    private void zoom(float factor,float x,float y,boolean pinchZoom){
        if(hierarchyExitPending)return;
        float requested=scale*factor;
        float minimum=fit;
        if(hierarchyExit!=null&&factor<1&&requested<minimum){
            if(!pinchZoom){hierarchyExit.run();return;}
            hierarchyExitPending=true;
        }
        float next=Math.max(minimum,Math.min(fit*16,requested));
        float ratio=next/scale;
        offsetX=x-(x-offsetX)*ratio;offsetY=y-(y-offsetY)*ratio;scale=next;
        constrain();invalidate();
    }
    private void constrain(){offsetX=clampAxis(offsetX,bounds.left,bounds.right,getWidth());offsetY=clampAxis(offsetY,bounds.top,bounds.bottom,getHeight());}
    private float clampAxis(float offset,float lo,float hi,float viewport){float extent=(hi-lo)*scale;if(extent<=viewport)return (viewport-extent)/2-lo*scale;return Math.max(viewport-hi*scale,Math.min(-lo*scale,offset));}
    private void drawAttribution(Canvas c){for(ContentDb.Poi p:points){if(!attribution(p))continue;if(p.image!=null)c.drawBitmap(p.image,null,new RectF(p.x-p.w/2,p.y-p.h/2,p.x+p.w/2,p.y+p.h/2),paint);else {Paint t=new Paint(Paint.ANTI_ALIAS_FLAG);t.setColor(0xff3d2c19);t.setTextSize(10);t.setTextAlign(Paint.Align.CENTER);c.drawText(p.title,p.x,p.y,t);}}}
    @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.translate(offsetX,offsetY);c.scale(scale,scale);boolean hd=hdEnabled&&hdRenderer!=null&&getWidth()>0&&getHeight()>0&&scale>0&&hdRenderer.draw(c,-offsetX/scale,-offsetY/scale,(getWidth()-offsetX)/scale,(getHeight()-offsetY)/scale,scale);hdFrameReady=hd;if(hdOnly&&!hd){c.restore();markers.clear();Paint message=new Paint(Paint.ANTI_ALIAS_FLAG);message.setColor(0xffeeeeee);message.setTextSize(dp(14));message.setTextAlign(Paint.Align.CENTER);c.drawText(hdRenderer==null||hdRenderer.failed()?"HD-карта недоступна":"Загрузка HD-карты…",getWidth()/2f,getHeight()/2f,message);return;}if(!hd)for(ContentDb.Tile t:tiles)c.drawBitmap(t.image,null,t.bounds,paint);drawAttribution(c);c.restore();if(showTransport)drawTransport(c);if(showPlans)drawPlan(c,false);drawMarkers(c);if(showPlans)drawPlan(c,true);}
    @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN)multi=false;if(a==MotionEvent.ACTION_POINTER_DOWN){multi=true;MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);gesture.onTouchEvent(cancel);cancel.recycle();}pinch.onTouchEvent(e);if(!multi)gesture.onTouchEvent(e);
        if(hierarchyExitPending&&(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)){
            hierarchyExitPending=false;
            if(a==MotionEvent.ACTION_UP&&hierarchyExit!=null)hierarchyExit.run();
            else reset();
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){super.onDetachedFromWindow();disposed=true;hdEnabled=false;if(hdRenderer!=null){hdRenderer.close();hdRenderer=null;}for(ContentDb.Tile t:tiles)t.image.recycle();tiles.clear();Set<Bitmap> images=new HashSet<>();for(ContentDb.Poi p:points)if(p.image!=null)images.add(p.image);for(Bitmap b:images)b.recycle();points.clear();}
}
