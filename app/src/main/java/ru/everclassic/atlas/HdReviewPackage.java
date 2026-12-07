package ru.everclassic.atlas;

import android.content.res.AssetManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Prepared HD raster and stable-ID projections, strictly tied to the Stage17 seed. */
final class HdReviewPackage {
    static final String SEED_ID="821687341a5e6753d41f9723d0aef418";
    final HdTileSource source;
    final String title,note;
    final List<Point> points;
    final java.util.Map<String,Point> byId;
    android.graphics.RectF bounds(){return new android.graphics.RectF(0,0,source.manifest.rasterWidth,source.manifest.rasterHeight);}
    static boolean knownOutside(String node,String id){
        switch(node){
            case "antonica":return "o393:0".equals(id);
            case "commonlands":return "o1258:1".equals(id)||"o1258:2".equals(id)||"o1296:0".equals(id);
            case "enchanted":return "o1683:0".equals(id)||"o1806:0".equals(id);
            default:return false;
        }
    }
    static final class Point {
        final String id,uid,title,layer;
        final float x,y;
        final boolean uncertain;
        Point(JSONObject p,HdTileManifest m) throws JSONException,IOException {
            id=p.getString("id");uid=p.getString("uid");title=p.getString("title");layer=p.getString("layer");uncertain=p.getBoolean("uncertain");
            double dx=p.getDouble("x"),dy=p.getDouble("y");
            if(id.isEmpty()||!finite(dx)||!finite(dy)||dx<0||dy<0||dx>=m.rasterWidth||dy>=m.rasterHeight)throw new IOException("Invalid HD review point");
            x=(float)dx;y=(float)dy;
        }
        private static boolean finite(double x){return !Double.isNaN(x)&&!Double.isInfinite(x);}
    }
    private HdReviewPackage(HdTileSource source,String title,String note,List<Point> points){this.source=source;this.title=title;this.note=note;this.points=Collections.unmodifiableList(points);java.util.Map<String,Point> index=new java.util.HashMap<>();for(Point p:points)index.put(p.id,p);this.byId=Collections.unmodifiableMap(index);}
    static boolean supports(String node,String map){
        if(node==null||map==null)return false;
        switch(node){
            case "antonica":case "commonlands":case "enchanted":case "feerrott":case "rivervale":return map.equals(node+"_0")||map.equals(node+"_1");
            case "varsoon":return map.equals("varsoon_0")||map.equals("varsoon_1")||map.equals("varsoon_2");
            default:return false;
        }
    }
    static boolean compatible(String generation){return BundledSeedPolicy.hd(generation)||"bundled".equals(generation);}
    /** I/O only on the existing HD probe worker. Never load a managed generation's old projections. */
    static HdReviewPackage open(AssetManager assets,String node,String map,String generation) throws IOException,JSONException {
        if(!compatible(generation)||!supports(node,map))throw new IOException("HD review not applicable");
        String prefix="content/hd_review/"+node+"/";
        HdTileSource source=HdTileSource.open(path->assets.open(prefix+"tiles/"+path),false);
        HdTileManifest m=source.manifest;
        if(!"experimental".equals(m.status)||!SEED_ID.equals(m.sourceRevision)||!m.matches(node,"@review",0,0,m.rasterWidth,m.rasterHeight))throw new IOException("HD review manifest mismatch");
        JSONObject j;
        try(InputStream in=assets.open(prefix+"review.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){if(n==0)continue;if(n>1024*1024-out.size())throw new IOException("Review JSON too large");out.write(buf,0,n);}
            j=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
        }
        if(j.getInt("schemaVersion")!=1||!node.equals(j.getString("nodeId"))||!SEED_ID.equals(j.getString("sourceRevision"))||!m.sourceSha256.equals(j.getString("sourceSha256")))throw new IOException("Review metadata mismatch");
        JSONArray data=j.getJSONArray("points");
        if(data.length()!=j.getInt("pointCount")||data.length()>2000)throw new IOException("Review point count");
        ArrayList<Point> points=new ArrayList<>();HashSet<String> ids=new HashSet<>();
        for(int i=0;i<data.length();i++){Point p=new Point(data.getJSONObject(i),m);if(!ids.add(p.id))throw new IOException("Duplicate review ID");points.add(p);}
        return new HdReviewPackage(source,j.getString("title"),j.getString("note"),points);
    }
}
