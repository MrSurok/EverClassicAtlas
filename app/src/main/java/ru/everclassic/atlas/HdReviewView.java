package ru.everclassic.atlas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Isolated diagnostic view: HD pixel coordinates, no world inverse, no persisted marks. */
final class HdReviewView extends View {
    interface Selection {void show(String value);}
    private final HdReviewPackage review;
    private final HdMapRenderer renderer;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GestureDetector gesture;
    private final ScaleGestureDetector pinch;
    private final Selection selection;
    private float scale=1,fit=1,ox,oy;
    private boolean multi,showPoints=true,closed;
    private final float width,height;
    HdReviewView(Context context,HdReviewPackage review,boolean lowRam,Selection selection){
        super(context);this.review=review;this.selection=selection;width=review.source.manifest.rasterWidth;height=review.source.manifest.rasterHeight;
        renderer=new HdMapRenderer(review.source,lowRam,this::invalidate);
        setBackgroundColor(Color.rgb(25,25,22));setContentDescription("HD-карта: предварительная проверка");
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){zoom(d.getScaleFactor(),d.getFocusX(),d.getFocusY());return true;}});
        gesture=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){if(!multi&&!pinch.isInProgress()){ox-=dx;oy-=dy;constrain();invalidate();}return true;}
            @Override public boolean onDoubleTap(MotionEvent e){zoom(2,e.getX(),e.getY());return true;}
            @Override public boolean onSingleTapConfirmed(MotionEvent e){if(showPoints&&!renderer.failed())select(e.getX(),e.getY());return true;}
        });
    }
    private float dp(float n){return n*getResources().getDisplayMetrics().density;}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);reset();}
    void reset(){if(getWidth()<=0||getHeight()<=0)return;fit=Math.min(getWidth()/width,getHeight()/height);scale=fit;constrain();invalidate();}
    void setPointsVisible(boolean on){showPoints=on;invalidate();}
    private void zoom(float factor,float x,float y){if((Float.isNaN(factor)||Float.isInfinite(factor))||factor<=0||scale<=0)return;float next=Math.max(fit,Math.min(fit*16,scale*factor));float r=next/scale;ox=x-(x-ox)*r;oy=y-(y-oy)*r;scale=next;constrain();invalidate();}
    private static float clamp(float offset,float extent,float viewport){return extent<=viewport?(viewport-extent)/2:Math.max(viewport-extent,Math.min(0,offset));}
    private void constrain(){ox=clamp(ox,width*scale,getWidth());oy=clamp(oy,height*scale,getHeight());}
    private void select(float x,float y){
        HdReviewPackage.Point best=null;float limit=dp(18),distance=limit*limit;
        for(HdReviewPackage.Point p:review.points){float dx=p.x*scale+ox-x,dy=p.y*scale+oy-y,d=dx*dx+dy*dy;if(d<distance){distance=d;best=p;}}
        if(best!=null)selection.show(best.title+" · UID "+(best.uid.isEmpty()?"—":best.uid)+" · "+best.id+(best.uncertain?" · общий ориентир":""));
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(closed||getWidth()<=0||getHeight()<=0||scale<=0)return;
        int saved=c.save();c.translate(ox,oy);c.scale(scale,scale);
        boolean ready=renderer.draw(c,-ox/scale,-oy/scale,(getWidth()-ox)/scale,(getHeight()-oy)/scale,scale);c.restoreToCount(saved);
        if(!ready){paint.setStyle(Paint.Style.FILL);paint.setColor(Color.LTGRAY);paint.setTextSize(dp(14));paint.setTextAlign(Paint.Align.CENTER);c.drawText(renderer.failed()?"HD недоступна — закройте просмотр":"Загрузка HD…",getWidth()/2f,getHeight()/2f,paint);return;}
        if(!showPoints)return;
        for(HdReviewPackage.Point p:review.points){float x=p.x*scale+ox,y=p.y*scale+oy,r=dp(p.uncertain?5:3);if(x+r<0||y+r<0||x-r>getWidth()||y-r>getHeight())continue;
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2.5f));paint.setColor(Color.BLACK);c.drawCircle(x,y,r,paint);
            paint.setStrokeWidth(dp(1.2f));paint.setColor(p.uncertain?0xffffcb38:"under".equalsIgnoreCase(p.layer)?0xff00d7ff:0xffff5555);c.drawCircle(x,y,r,paint);
        }paint.setStyle(Paint.Style.FILL);
    }
    @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN)multi=false;if(a==MotionEvent.ACTION_POINTER_DOWN){multi=true;MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);gesture.onTouchEvent(cancel);cancel.recycle();}pinch.onTouchEvent(e);if(!multi)gesture.onTouchEvent(e);return true;}
    @Override protected void onDetachedFromWindow(){super.onDetachedFromWindow();if(!closed){closed=true;renderer.close();}}
}
