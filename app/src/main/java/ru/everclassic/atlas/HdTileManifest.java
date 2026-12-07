package ru.everclassic.atlas;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Validated immutable metadata for one HD representation. No I/O or POI mutations. */
public final class HdTileManifest {
    public final String nodeId, mapId, attribution, sourceRevision, calibrationRef, status, sourceSha256;
    public final int rasterWidth, rasterHeight;
    public final double left, top, right, bottom;
    public final Map<String, Tile> tiles;
    public static final class Tile {
        public final String path, sha256;
        public final int width, height;
        private Tile(String path, String sha256, int width, int height) {
            this.path=path; this.sha256=sha256; this.width=width; this.height=height;
        }
    }
    private static void require(boolean ok, String field) {
        if (!ok) throw new IllegalArgumentException("Invalid HD manifest: " + field);
    }
    private static Map<?,?> object(Object v, String field) {
        require(v instanceof Map, field); return (Map<?,?>)v;
    }
    private static List<?> array(Object v, String field) {
        require(v instanceof List, field); return (List<?>)v;
    }
    private static String string(Object v, String field) {
        require(v instanceof String && !((String)v).trim().isEmpty(),field); return (String)v;
    }
    private static String hash(Object v, String field) {
        String s=string(v,field); require(s.matches("[0-9a-f]{64}"),field); return s;
    }
    private static int integer(Object v, int lo, int hi, String field) {
        require(v instanceof Integer || v instanceof Long,field);
        long n=((Number)v).longValue(); require(n>=lo && n<=hi,field); return (int)n;
    }
    private static double number(Object v) {
        require(v instanceof Number,"logicalBounds"); double n=((Number)v).doubleValue();
        require(!Double.isNaN(n) && !Double.isInfinite(n),"logicalBounds"); return n;
    }
    private static int ceil(int n,int d) { return (n+d-1)/d; }
    public HdTileManifest(Map<?,?> m, boolean approvedOnly) {
        require(m!=null,"root"); integer(m.get("schemaVersion"),1,1,"schemaVersion");
        nodeId=string(m.get("nodeId"),"nodeId"); mapId=string(m.get("mapId"),"mapId");
        attribution=string(m.get("attribution"),"attribution"); sourceRevision=string(m.get("sourceRevision"),"sourceRevision");
        calibrationRef=string(m.get("calibrationRef"),"calibrationRef"); status=string(m.get("status"),"status");
        require("approved".equals(status)||(!approvedOnly&&"experimental".equals(status)),"status");
        sourceSha256=hash(m.get("sourceSha256"),"sourceSha256");
        rasterWidth=integer(m.get("rasterWidth"),1,4096,"rasterWidth"); rasterHeight=integer(m.get("rasterHeight"),1,4096,"rasterHeight");
        integer(m.get("tileSize"),512,512,"tileSize");
        List<?> b=array(m.get("logicalBounds"),"logicalBounds"); require(b.size()==4,"logicalBounds");
        left=number(b.get(0)); top=number(b.get(1)); right=number(b.get(2)); bottom=number(b.get(3));
        selector(); // validates extent as well as coordinates
        int d=1,count=1;
        while(Math.max(ceil(rasterWidth,d),ceil(rasterHeight,d))>512){d*=2;count++;}
        List<?> levels=array(m.get("levels"),"levels"); require(levels.size()==count,"level count");
        Map<String,Tile> out=new LinkedHashMap<>();
        for(int i=0;i<count;i++,d/=2){
            Map<?,?> level=object(levels.get(i),"level"); int w=ceil(rasterWidth,d),h=ceil(rasterHeight,d);
            integer(level.get("width"),w,w,"level width"); integer(level.get("height"),h,h,"level height");
            integer(level.get("scaleDivisor"),d,d,"scaleDivisor");
            int nx=ceil(w,512),ny=ceil(h,512); List<?> list=array(level.get("tiles"),"tiles");
            require(list.size()==nx*ny,"tile count");
            for(Object entry:list){
                Map<?,?> t=object(entry,"tile"); int x=integer(t.get("x"),0,nx-1,"x"),y=integer(t.get("y"),0,ny-1,"y");
                String p=i+"/"+x+"_"+y+".png"; require(p.equals(t.get("path"))&&!out.containsKey(p),"tile path or duplicate");
                int tw=Math.min(512,w-x*512),th=Math.min(512,h-y*512);
                integer(t.get("width"),tw,tw,"tile width"); integer(t.get("height"),th,th,"tile height");
                out.put(p,new Tile(p,hash(t.get("sha256"),"tile sha256"),tw,th));
            }
        }
        tiles=Collections.unmodifiableMap(out);
    }
    public HdTileSelector selector(){return new HdTileSelector(rasterWidth,rasterHeight,left,top,right,bottom);}
    public boolean matches(String node,String map,double l,double t,double r,double b){
        return nodeId.equals(node)&&mapId.equals(map)&&left==l&&top==t&&right==r&&bottom==b;
    }
}
