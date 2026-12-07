package ru.everclassic.atlas;

public final class MapViewport {
    public final float x,y,zoom;
    private MapViewport(float x,float y,float zoom){this.x=x;this.y=y;this.zoom=zoom;}
    public static MapViewport validated(float x,float y,float zoom){
        if(Float.isNaN(x)||Float.isInfinite(x)||Float.isNaN(y)||Float.isInfinite(y)||Float.isNaN(zoom)||Float.isInfinite(zoom)||zoom<=0)return null;
        return new MapViewport(x,y,Math.max(1f,Math.min(16f,zoom)));
    }
    static double clampCenter(double uv,double extent,double viewport){
        if(extent<=viewport)return .5;
        double half=viewport/(2*extent);
        return Math.max(half,Math.min(1-half,uv));
    }
    /** Independent hierarchy validation; ordinary map behavior remains unchanged. */
    public static MapViewport hierarchy(float x,float y,float zoom,boolean root){
        if(Float.isNaN(x)||Float.isInfinite(x)||Float.isNaN(y)||Float.isInfinite(y)||Float.isNaN(zoom)||Float.isInfinite(zoom)||zoom<=0)return null;
        return new MapViewport(x,y,Math.max(root?1f:.70f,Math.min(1.30f,zoom)));
    }
}
