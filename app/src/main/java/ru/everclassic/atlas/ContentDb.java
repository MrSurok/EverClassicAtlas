package ru.everclassic.atlas;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.*;
import java.security.MessageDigest;
import java.util.ArrayList;


public final class ContentDb implements Closeable {
    private static final String HASH = BundledSeedPolicy.HASH;
    private final Context context;
    private final SQLiteDatabase db;
    private final ActiveContent active;
    private final long revision;
    final CatalogIndex catalog;
    private final TransitionRegistry transitions;
    private final IconRegistry mapIcons;
    final PoiDuplicateAliases duplicateAliases;
    private final QuestLinks questLinks=new QuestLinks();
    private ContentDb(Context c, SQLiteDatabase d, ActiveContent a) throws Exception {context=c;db=d;active=a;bilingualPoi=hasLanguageColumns(d);revision=ContentMutations.revision();catalog=new CatalogIndex(c,d);transitions=new TransitionRegistry(c);mapIcons=new IconRegistry(c);duplicateAliases=new PoiDuplicateAliases(PoiDuplicateAliases.SEED_HASH.equals(HASH)&&(a==null||BundledSeedPolicy.hd(a.id)||BundledSeedPolicy.STAGE17_ID.equals(a.id)));if(a==null||BundledSeedPolicy.hd(a.id)||BundledSeedPolicy.STAGE17_ID.equals(a.id)){org.json.JSONObject links=new org.json.JSONObject(CatalogIndex.read(c,"poi_quest_links.json"));java.util.Iterator<String> ids=links.keys();while(ids.hasNext()){String id=ids.next();org.json.JSONArray list=links.getJSONArray(id);for(int i=0;i<list.length();i++)questLinks.add(list.getString(i),id);}}}
    long revision(){return revision;}
    public String generationId(){return active==null?"bundled":active.id;}
    public boolean recoveredGeneration(){return active!=null&&active.recovered;}
    public String componentVersion(String component){return active==null?"—":active.versions.getOrDefault(component,"—");}
    private InputStream graphicStream(String path) throws IOException {
        if(!GenerationFiles.graphic(path))throw new IOException("Invalid graphic path");
        return active==null?context.getAssets().open("content/"+path):active.graphic(path);
    }
    public static ContentDb open(Context c) throws Exception {
        return ContentMutations.run(()->openLocked(c));
    }
    private static ContentDb openLocked(Context c) throws Exception {
        c=c.getApplicationContext();
        File dir=new File(c.getFilesDir(),"atlas_content");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create content directory");
        ActiveContent active;
        try {active=ContentBootstrap.ensure(c,dir);}
        catch(Exception seedFailure){

            if(GenerationFiles.child(dir,"state.json").exists())throw seedFailure;
            HdSeedResources.verify(c.getAssets());
            android.util.Log.w("Atlas","Managed seed unavailable; using bundled content",seedFailure);active=null;
        }
        File file=active==null?new File(dir,"atlas-"+HASH+".sqlite"):active.database;
        if(active==null&&file.isFile())GenerationFiles.verify(file,HASH);
        if(active==null&&!file.isFile()) {
            File tmp=new File(dir,"install.tmp");
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            try {
                try(InputStream in=c.getAssets().open("content/atlas_content.sqlite");FileOutputStream out=new FileOutputStream(tmp)) {
                    byte[] buf=new byte[65536];int n;
                    while((n=in.read(buf))!=-1){out.write(buf,0,n);md.update(buf,0,n);} out.getFD().sync();
                }
                StringBuilder hex=new StringBuilder();for(byte b:md.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                if(!HASH.equals(hex.toString()))throw new IOException("Content checksum mismatch");
                if(!tmp.renameTo(file))throw new IOException("Cannot install content database");
            } finally {tmp.delete();}
        }
        SQLiteDatabase d=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS);
        try {if(d.getVersion()!=1)throw new IOException("Unsupported content schema");try(Cursor q=d.rawQuery("SELECT count(*) FROM runtime_catalog",null)){if(!q.moveToFirst()||q.getInt(0)==0)throw new IOException("Empty catalog");}ContentDb result=new ContentDb(c,d,active);if(active!=null)ContentLeases.acquire(active.id);return result;}catch(Exception e){d.close();throw e;}
    }
    private static boolean isAttribution(String id){return "o9834:base".equals(id)||"o9980:base".equals(id);}
    private boolean english(){return context.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE).getBoolean("about_english",false);}
    private static String poiName(Cursor q,int offset,boolean en){String name=PoiLanguage.name(en,q.getString(offset),q.getString(offset+1),q.getString(offset+2),q.getString(offset+3));return PoiLanguage.present(name)?name:(en?"Point of interest":"Точка интереса");}
    private static String poiDescription(Cursor q,int offset,boolean en){return PoiLanguage.description(en,q.getString(offset+2),q.getString(offset+3));}
    private String languageColumns(String alias){return bilingualPoi?","+alias+".name,"+alias+".local_name,"+alias+".tooltip,"+alias+".local_tooltip":",NULL,NULL,NULL,NULL";}
    private final boolean bilingualPoi;
    private static boolean hasLanguageColumns(SQLiteDatabase db){java.util.HashSet<String> cols=new java.util.HashSet<>();try(Cursor q=db.rawQuery("PRAGMA table_info(poi)",null)){while(q.moveToNext())cols.add(q.getString(1));}return cols.containsAll(java.util.Arrays.asList("name","local_name","tooltip","local_tooltip","uid_zone"));}
    public String metadata(String key){try(Cursor q=db.rawQuery("SELECT value FROM runtime_metadata WHERE key=?",new String[]{key})){return q.moveToFirst()?q.getString(0):"—";}}
    public static final class Node { public final String id,title; Node(String i,String t){id=i;title=t;} }
    public static final class MapEntry {public final String id,title,path; public String role; public final int l,t,r,b; MapEntry(String i,String n,String p,int a,int c,int d,int e){id=i;title=n;path=p;l=a;t=c;r=d;b=e;}}
    public ArrayList<Node> children(String parent) {
        ArrayList<Node> result=new ArrayList<>();try(Cursor q=db.rawQuery("SELECT id,title FROM runtime_catalog WHERE parent_id=? ORDER BY title,id",new String[]{parent})){while(q.moveToNext())result.add(new Node(q.getString(0),q.getString(1)));}return result;
    }
    private String catalogMapTitle(String node,String map,String fallback){
        String label=null;
        for(Result r:catalog.zoneResults)if(node.equals(r.node)&&map.equals(r.map)&&r.title!=null&&!r.title.isEmpty()){
            if(label!=null&&!label.equals(r.title))return fallback;label=r.title;
        }
        return label==null?fallback:label;
    }
    // Normalize only complete, database-confirmed seam families in the HD replacement scope.
    String canonicalMap(String node,String map){
        if(!HdReviewPackage.compatible(generationId())||!HdReviewPackage.supports(node,map))return map;
        int expected="varsoon".equals(node)?3:2;
        String sql="SELECT DISTINCT p.style_id FROM runtime_composite_part p JOIN runtime_map_instance m ON m.node_id=p.node_id AND m.map_id=p.style_id AND m.role='seam_part' WHERE p.node_id=?";
        java.util.HashSet<String> parts=new java.util.HashSet<>();
        try(Cursor q=db.rawQuery(sql,new String[]{node})){while(q.moveToNext())parts.add(q.getString(0));}
        for(int i=0;i<expected;i++)if(!parts.contains(node+"_"+i))return map;
        return node+"_0";
    }
    boolean requiresHd(String node,String map){
        return HdReviewPackage.compatible(generationId())&&HdReviewPackage.supports(node,map)&& (node+"_0").equals(canonicalMap(node,map));
    }
    android.graphics.RectF compositeBounds(String node)throws IOException{
        try(Cursor q=db.rawQuery("SELECT min(origin_x),min(origin_y),max(origin_x+width),max(origin_y+height) FROM runtime_composite_part WHERE node_id=?",new String[]{node})){
            if(!q.moveToFirst()||q.isNull(0)||q.isNull(1)||q.isNull(2)||q.isNull(3))throw new IOException("Missing composite bounds");
            android.graphics.RectF b=new android.graphics.RectF(q.getFloat(0),q.getFloat(1),q.getFloat(2),q.getFloat(3));
            if(b.isEmpty()||(Float.isNaN(b.left)||Float.isInfinite(b.left))||(Float.isNaN(b.top)||Float.isInfinite(b.top))||(Float.isNaN(b.right)||Float.isInfinite(b.right))||(Float.isNaN(b.bottom)||Float.isInfinite(b.bottom)))throw new IOException("Invalid composite bounds");
            return b;
        }
    }
    static HdTileSource openRequiredHd(android.content.res.AssetManager assets,String node,String map,String revision,android.graphics.RectF b)throws IOException{
        String key;
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest((node+"\u0000"+map).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex=new StringBuilder();for(byte v:digest)hex.append(String.format(java.util.Locale.ROOT,"%02x",v&255));key=hex.toString();
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        String prefix="content/hd/"+key+"/";
        HdTileSource source=HdTileSource.open(p->assets.open(prefix+p),true);
        String expected="bundled".equals(revision)?BundledSeedPolicy.ID:revision;
        if(!expected.equals(source.manifest.sourceRevision)||!source.manifest.matches(node,map,b.left,b.top,b.right,b.bottom))
            throw new IOException("HD identity, revision or canonical bounds mismatch");
        return source;
    }
    public ArrayList<MapEntry> maps(String node) {
        ArrayList<MapEntry> result=new ArrayList<>();
        try(Cursor q=db.rawQuery("SELECT map_id,node_title,png_path,crop_l,crop_t,crop_r,crop_b,role FROM runtime_map_instance WHERE node_id=? ORDER BY map_id",new String[]{node})){
            while(q.moveToNext()){if(HdSeedResources.placeholder(q.getString(2)))continue;String map=q.getString(0);MapEntry m=new MapEntry(map,catalogMapTitle(node,map,q.getString(1)),q.getString(2),q.getInt(3),q.getInt(4),q.getInt(5),q.getInt(6));m.role=q.getString(7);result.add(m);}
        }
        if(result.isEmpty()){MapEntry preview=catalog.inspectionMaps.get(node);if(preview!=null)result.add(preview);}
        ArrayList<String> names=new ArrayList<>();for(MapEntry m:result)names.add(m.title);
        java.util.List<String> titles=TransitionLabels.distinguish(names);
        for(int i=0;i<result.size();i++){MapEntry m=result.get(i);if(!titles.get(i).equals(m.title)){MapEntry replacement=new MapEntry(m.id,titles.get(i),m.path,m.l,m.t,m.r,m.b);replacement.role=m.role;result.set(i,replacement);}}
        return result;
    }
    boolean missingMap(String node,String map){
        if(node==null||map==null)return false;
        try(Cursor q=db.rawQuery("SELECT png_path FROM runtime_map_instance WHERE node_id=? AND map_id=?",new String[]{node,map})){return q.moveToFirst()&&HdSeedResources.placeholder(q.getString(0));}
    }
    public Bitmap bitmap(MapEntry m) throws IOException {
        if(HdSeedResources.placeholder(m.path))throw new IOException("No map raster");
        if(m.path==null||!m.path.matches("graphics/[0-9a-f]{64}\\.png"))throw new IOException("Invalid graphic path");
        Bitmap full;try(InputStream in=graphicStream(m.path)){full=BitmapFactory.decodeStream(in);}
        if(full==null)throw new IOException("Cannot decode graphic");
        if(m.l<0||m.t<0||m.r>full.getWidth()||m.b>full.getHeight()||m.r<=m.l||m.b<=m.t){full.recycle();throw new IOException("Invalid map crop");}
        Bitmap crop=Bitmap.createBitmap(full,m.l,m.t,m.r-m.l,m.b-m.t);if(crop!=full)full.recycle();return crop;
    }
    public static final class Tile {
        final Bitmap image; final android.graphics.RectF bounds;
        Tile(Bitmap b,float x,float y,float w,float h){image=b;bounds=new android.graphics.RectF(x,y,x+w,y+h);}
    }
    public ArrayList<Tile> tiles(String node, MapEntry selected) throws IOException {
        ArrayList<Tile> result=new ArrayList<>();
        try {
            try(Cursor q=db.rawQuery("SELECT style_id,png_path,crop_l,crop_t,crop_r,crop_b,origin_x,origin_y,width,height FROM runtime_composite_part WHERE node_id=? ORDER BY style_id",new String[]{node})) {
                while(q.moveToNext()) {MapEntry m=new MapEntry(q.getString(0),selected.title,q.getString(1),q.getInt(2),q.getInt(3),q.getInt(4),q.getInt(5));result.add(new Tile(bitmap(m),q.getFloat(6),q.getFloat(7),q.getFloat(8),q.getFloat(9)));}
            }
            if(result.isEmpty()) {
                Bitmap b=bitmap(selected);result.add(new Tile(b,0,0,b.getWidth(),b.getHeight()));
                try(Cursor q=db.rawQuery("SELECT png_path,origin_x,origin_y,width,height FROM runtime_graphic_overlay WHERE style_id=?",new String[]{selected.id})) {
                    while(q.moveToNext()) {String path=q.getString(0); if(path==null||!path.matches("graphics/[0-9a-f]{64}\\.png"))continue;Bitmap overlay;try(InputStream in=graphicStream(path)){overlay=BitmapFactory.decodeStream(in);}if(overlay!=null){int w=Math.min(overlay.getWidth(),q.getInt(3)),h=Math.min(overlay.getHeight(),q.getInt(4));if(w<=0||h<=0){overlay.recycle();continue;}Bitmap crop=Bitmap.createBitmap(overlay,0,0,w,h);if(crop!=overlay)overlay.recycle();result.add(new Tile(crop,q.getFloat(1),q.getFloat(2),q.getFloat(3),q.getFloat(4)));}}
                }
            }
            return result;
        } catch(IOException|RuntimeException e){for(Tile t:result)t.image.recycle();throw e;}
    }
    // Source-identified vertical families; overlapping layers remain separate selectable floors.
    // Order is deterministic, not a claim of distinct physical elevations.
    private static double floorBound(String value,double fallback){
        return value==null||value.trim().isEmpty()?fallback:Double.parseDouble(value.trim());
    }
    private static final class FloorRange {
        final String map; final double low,high; final boolean surface;
        FloorRange(String map,double low,double high,boolean surface){this.map=map;this.low=low;this.high=high;this.surface=surface;}
    }
    ArrayList<MapEntry> orderedFloors(String node,String current){
        ArrayList<MapEntry> result=new ArrayList<>();
        ArrayList<FloorRange> ranges=new ArrayList<>();
        String sql="SELECT m.map_id,b.height_min,b.height_max,b.role FROM runtime_map_instance m JOIN geo_style_binding b ON b.style_id=m.geometry_style_id WHERE m.node_id=? AND m.binding_kind='source_style' AND b.role IN ('height_layer','surface')";
        try(Cursor q=db.rawQuery(sql,new String[]{node})){
            while(q.moveToNext()){
                double low=floorBound(q.getString(1),Double.NEGATIVE_INFINITY),high=floorBound(q.getString(2),Double.POSITIVE_INFINITY);
                if(!(low<high)||Double.isNaN(low)||Double.isNaN(high))return result;
                ranges.add(new FloorRange(q.getString(0),low,high,"surface".equals(q.getString(3))));
            }
        }catch(NumberFormatException invalid){return result;}
        if(ranges.size()<2)return result;
        ranges.sort(java.util.Comparator.comparingInt((FloorRange r)->r.surface?1:0).thenComparingDouble(r->r.low).thenComparingDouble(r->r.high).thenComparing(r->r.map));
        java.util.HashMap<String,MapEntry> available=new java.util.HashMap<>();for(MapEntry m:maps(node))available.put(m.id,m);
        boolean contains=false;
        for(FloorRange r:ranges){MapEntry m=available.get(r.map);if(m==null)return new ArrayList<>();result.add(m);if(current.equals(m.id))contains=true;}
        return contains?result:new ArrayList<>();
    }
    public String markScope(String node,String map){try(Cursor c=db.rawQuery("SELECT count(*) FROM runtime_composite_part WHERE node_id=?",new String[]{node})){return c.moveToFirst()&&c.getInt(0)>0?"@composite":map;}}
    private double[] floorCalibration(String node,String map){
        String sql="SELECT c.sx,c.sy,c.tx,c.ty,m.crop_r-m.crop_l,m.crop_b-m.crop_t FROM runtime_map_instance m JOIN cal_calibration c ON c.style_id=m.geometry_style_id WHERE m.node_id=? AND m.map_id=? AND m.binding_kind='source_style' AND c.status='ready'";
        try(Cursor q=db.rawQuery(sql,new String[]{node,map})){
            if(!q.moveToFirst())return null;
            double[] a=new double[6];for(int i=0;i<a.length;i++){if(q.isNull(i))return null;a[i]=q.getDouble(i);if(Double.isNaN(a[i])||Double.isInfinite(a[i]))return null;}
            if(q.moveToNext()||a[0]==0||a[1]==0||a[4]<=0||a[5]<=0)return null;
            return a;
        }
    }
    MapViewport transferFloorViewport(String node,String from,String to,MapViewport old,int width,int height){
        if(old==null||width<=0||height<=0)return null;
        double[] a=floorCalibration(node,from),b=floorCalibration(node,to);
        if(a==null||b==null)return null;
        double wx=(old.x-a[2])/a[0],wz=(old.y-a[3])/a[1];
        double x=b[0]*wx+b[2],y=b[1]*wz+b[3];
        if(x<0||y<0||x>b[4]||y>b[5])return null;
        double oldFit=Math.min(width/a[4],height/a[5]),newFit=Math.min(width/b[4],height/b[5]);
        double zoom=old.zoom*oldFit/newFit*Math.sqrt(Math.abs(a[0]*a[1]/(b[0]*b[1])));
        return MapViewport.validated((float)x,(float)y,(float)zoom);
    }
    public double[] worldPosition(String node,String map,float x,float y){
        if(markScope(node,map).equals("@composite")){try(Cursor c=db.rawQuery("SELECT min(zone_l),min(zone_t) FROM runtime_composite_part WHERE node_id=?",new String[]{node})){if(c.moveToFirst()&&!c.isNull(0)&&!c.isNull(1))return new double[]{-c.getDouble(0)-x,c.getDouble(1)+y};}return null;}
        try(Cursor c=db.rawQuery("SELECT c.sx,c.sy,c.tx,c.ty FROM runtime_map_instance m JOIN cal_calibration c ON c.style_id=m.geometry_style_id WHERE m.node_id=? AND m.map_id=? AND c.status='ready'",new String[]{node,map})){if(c.moveToFirst()&&!c.isNull(0)&&!c.isNull(1)&&c.getDouble(0)!=0&&c.getDouble(1)!=0)return new double[]{(x-c.getDouble(2))/c.getDouble(0),(y-c.getDouble(3))/c.getDouble(1)};}return null;
    }
    public static final class Poi {
        final String id,title,description,category,label,coordinates,group;
        String duplicateKey;
        final float x,y,w,h; final Bitmap image; final boolean uncertain;
        Poi(String id,String title,String description,String category,String label,String coordinates,String group,float x,float y,float w,float h,Bitmap image,boolean uncertain){this.id=id;this.title=title;this.description=description;this.category=category;this.label=label;this.coordinates=coordinates;this.group=group;this.x=x;this.y=y;this.w=w;this.h=h;this.image=image;this.uncertain=uncertain;}
    }
    public ArrayList<Poi> pois(String node, MapEntry selected) throws IOException {return pois(node,selected,null);}
    public ArrayList<Poi> pois(String node, MapEntry selected,HdReviewPackage hd) throws IOException {
        final boolean en=english(); ArrayList<Poi> out=new ArrayList<>();java.util.HashMap<String,Bitmap> sheets=new java.util.HashMap<>(),sprites=new java.util.HashMap<>();
        boolean composite=false;try(Cursor q=db.rawQuery("SELECT count(*) FROM runtime_composite_part WHERE node_id=?",new String[]{node})){composite=q.moveToFirst()&&q.getInt(0)>0;}
        String scope=composite?"p.node_id=? AND p.coordinate_space='composite_world_units'":"p.node_id=? AND p.zone_key=? AND p.coordinate_space='style_pixels'";
        String[] args=composite?new String[]{node}:new String[]{node,selected.id};
        try {
            String sql="SELECT p.id,p.title,p.description,p.category_key,c.label,p.world_x,p.world_y,p.world_z,p.display_x,p.display_y,p.sprite_png,p.sprite_rect,p.original_render_size,p.cluster_origin,p.visibility,p.anchor_x,p.anchor_y,p.style_id,p.layer,coalesce(r.ui_type_id,c.type_id,'')"+languageColumns("p")+" FROM runtime_poi_sprite p JOIN runtime_category c ON c.category_key=p.category_key LEFT JOIN runtime_poi r ON r.id=p.id WHERE "+scope+" AND p.visibility IN ('visible','anchor_only') ORDER BY p.id";
            try(Cursor q=db.rawQuery(sql,args)){while(q.moveToNext()){
                boolean uncertain="anchor_only".equals(q.getString(14));int ix=uncertain?15:8,iy=uncertain?16:9;if(q.isNull(ix)||q.isNull(iy))continue;
                HdReviewPackage.Point projection=hd==null?null:hd.byId.get(q.getString(0));
                if(hd!=null&&projection==null){if(HdReviewPackage.knownOutside(node,q.getString(0)))continue;throw new IOException("Missing HD projection: "+q.getString(0));}
                if(projection!=null&&(!projection.layer.equalsIgnoreCase(q.getString(18))||projection.uncertain!=uncertain))throw new IOException("HD projection metadata mismatch: "+q.getString(0));
                String path=q.getString(10),rect=q.getString(11),size=q.getString(12);Bitmap sprite=null;float w=12,h=12;
                if(size!=null){String[] a=size.split(",");try{w=Math.max(1,Float.parseFloat(a[0]));h=Math.max(1,Float.parseFloat(a[1]));}catch(RuntimeException ignored){}}
                String type=q.getString(19),layer=q.getString(18);
                boolean useCategory="icons".equalsIgnoreCase(layer)&&!"transport.dock".equals(type);
                if(!uncertain&&useCategory){
                    int resource=mapIcons.drawable(type,24);
                    if(resource!=0){
                        String key="category:"+resource;
                        sprite=sprites.get(key);
                        if(sprite==null){
                            android.graphics.drawable.Drawable icon=context.getDrawable(resource);
                            if(icon!=null){
                                sprite=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
                                icon.setBounds(0,0,96,96);icon.draw(new android.graphics.Canvas(sprite));
                                sprites.put(key,sprite);
                            }
                        }
                        if(sprite!=null){w=24;h=24;}
                    }
                }
                if(sprite==null&&!uncertain&&path!=null&&rect!=null&&path.matches("graphics/[0-9a-f]{64}\\.png")){
                    String key=path+":"+rect;sprite=sprites.get(key);if(sprite==null){Bitmap sheet=sheets.get(path);if(sheet==null){try(InputStream in=graphicStream(path)){sheet=BitmapFactory.decodeStream(in);}if(sheet!=null)sheets.put(path,sheet);}
                    if(sheet!=null){try{String[] a=rect.split(",");int l=Integer.parseInt(a[0]),t=Integer.parseInt(a[1]),r=Integer.parseInt(a[2]),b=Integer.parseInt(a[3]);if(l>=0&&t>=0&&r>l&&b>t&&r<=sheet.getWidth()&&b<=sheet.getHeight()){sprite=Bitmap.createBitmap(sheet,l,t,r-l,b-t);if(sprite==sheet)sprite=sheet.copy(Bitmap.Config.ARGB_8888,false);sprites.put(key,sprite);}}catch(RuntimeException ignored){}}}
                }
                String coords=q.isNull(5)||q.isNull(6)||q.isNull(7)?"Координаты не установлены":String.format(java.util.Locale.ROOT,"X: %.2f   Y: %.2f   Z: %.2f",q.getDouble(5),q.getDouble(6),q.getDouble(7));
                String group=!uncertain||q.isNull(13)?null:q.getString(17)+":"+q.getString(18)+":"+q.getString(13);
                Poi point=new Poi(q.getString(0),bilingualPoi&&!isAttribution(q.getString(0))?poiName(q,20,en):q.getString(1),bilingualPoi&&!isAttribution(q.getString(0))?poiDescription(q,20,en):q.getString(2),q.getString(3),q.getString(4),coords,group,projection==null?q.getFloat(ix):projection.x,projection==null?q.getFloat(iy):projection.y,w,h,sprite,uncertain);point.duplicateKey=duplicateAliases.key(point.id);out.add(point);
            }}return out;
        }catch(IOException|RuntimeException e){for(Bitmap b:sprites.values())b.recycle();throw e;}finally{for(Bitmap b:sheets.values())b.recycle();}
    }
    public static final class Result {
        final String kind,id,node,title,detail,map,poi;
        Result(String k,String i,String n,String t,String d,String m,String p){kind=k;id=i;node=n;title=t;detail=d;map=m;poi=p;}
    }
    public ArrayList<Result> search(String query,String mode,String node,String map,String filter) {
        final boolean en=english(); ArrayList<Result> out=new ArrayList<>();java.util.HashMap<String,Integer> poiRanks=new java.util.HashMap<>();String normalized=CatalogIndex.norm(query);
        if(normalized.isEmpty())return out;
        StringBuilder where=new StringBuilder(" WHERE 1=1");ArrayList<String> args=new ArrayList<>();
        for(String word:normalized.split("\\s+")){where.append(" AND (instr(f.normalized_title,?)>0 OR instr(f.normalized_body,?)>0 OR instr(lower(f.doc_id),?)>0 OR instr(lower(coalesce(f.node_id,'')),?)>0)");for(int i=0;i<4;i++)args.add(word);}
        where.append(" AND f.kind != 'node' AND NOT (f.kind='poi' AND f.doc_id IN ('o9834:base','o9980:base')) AND (f.kind!='article' OR (a.id IS NOT NULL AND lower(a.category) NOT IN ('infocenter/notes','infocenter/miscellany/displayprofiles')))");
        if(filter.startsWith("category:")){where.append(" AND f.kind='poi' AND p.category_key=?");args.add(filter.substring(9));}else if(!filter.isEmpty()){where.append(" AND f.kind=?");args.add(filter);}
        String rank=mode.equals("map")?"CASE WHEN f.kind='poi' AND f.node_id=? AND (p.zone_key=? OR p.coordinate_space='composite_world_units') THEN 0 WHEN f.kind='poi' THEN 1 WHEN f.kind='article' THEN 2 ELSE 3 END":mode.equals("info")?"CASE f.kind WHEN 'article' THEN 0 WHEN 'poi' THEN 1 ELSE 2 END":"0+0";
        if(mode.equals("map")){args.add(node==null?"":node);args.add(map==null?"":map);}
        String nameOrder="";
        if(bilingualPoi){
            String a="replace(lower(trim(coalesce(p.name,''))),'ё','е')", b="replace(lower(trim(coalesce(p.local_name,''))),'ё','е')";
            // Indexed normalized title also covers Cyrillic case folding; Java ranks both originals below.
            nameOrder="CASE WHEN "+a+"=? OR "+b+"=? THEN 0 WHEN instr("+a+",?)=1 OR instr("+b+",?)=1 THEN 1 ELSE 2 END, ";
            for(int i=0;i<4;i++)args.add(normalized);
        }
        args.add(normalized);args.add(normalized);args.add(normalized);
        String sql="SELECT f.kind,f.doc_id,f.node_id,coalesce(p.title,a.display_title,n.title,f.normalized_title),coalesce(n.title,a.category,''),t.zone_key,t.id"+languageColumns("p")+" FROM runtime_search_fts f LEFT JOIN runtime_poi p ON f.kind='poi' AND p.id=f.doc_id LEFT JOIN runtime_search_poi sp ON sp.id=p.id LEFT JOIN runtime_poi t ON t.id=sp.navigation_poi_id LEFT JOIN runtime_article_display a ON f.kind='article' AND a.id=CAST(f.doc_id AS INTEGER) LEFT JOIN runtime_catalog n ON n.id=f.node_id"+where+" ORDER BY "+rank+", "+nameOrder+"CASE WHEN f.normalized_title=? THEN 0 WHEN instr(f.normalized_title,?)=1 THEN 1 WHEN instr(f.normalized_title,?)>0 THEN 2 ELSE 3 END,f.normalized_title,f.doc_id LIMIT 200";
        try(Cursor q=db.rawQuery(sql,args.toArray(new String[0]))){while(q.moveToNext()){
            boolean poi="poi".equals(q.getString(0));String id=q.getString(1);
            String title=bilingualPoi&&poi?poiName(q,7,en):q.getString(3);
            if(poi&&bilingualPoi)poiRanks.put(id,Math.min(CatalogIndex.rank(title,"",normalized),Math.min(CatalogIndex.rank(q.getString(7),"",normalized),CatalogIndex.rank(q.getString(8),"",normalized))));
            out.add(new Result(q.getString(0),id,q.getString(2),title,q.getString(4),q.getString(5),q.getString(6)));
        }}
        java.util.LinkedHashMap<String,Result> unique=new java.util.LinkedHashMap<>();
        for(Result r:out){if("article".equals(r.kind)&&!catalog.canonical.containsKey(r.id))continue;String id="article".equals(r.kind)?catalog.canonical.getOrDefault(r.id,r.id):r.id;String title="article".equals(r.kind)?catalog.articleTitles.getOrDefault(id,r.title):r.title;String detail="poi".equals(r.kind)?catalog.zoneDisplayNames.resolve(r.node,r.detail):r.detail;String alias="poi".equals(r.kind)?duplicateAliases.key(id):null;unique.putIfAbsent(r.kind+":"+(alias==null?id:alias),new Result(r.kind,id,r.node,title,detail,r.map,r.poi));}
        if(filter.isEmpty()||filter.equals("article"))for(java.util.Map.Entry<String,String[]> entry:catalog.menuArticles.entrySet()){
            String[] article=entry.getValue();
            if(CatalogIndex.rank(article[0],article[1],normalized)<99)unique.put("article:"+entry.getKey(),new Result("article",entry.getKey(),null,article[0],entry.getKey().startsWith("menu:socials/")?"infocenter/socials":"infocenter/miscellany",null,null));
        }
        if(filter.isEmpty()||filter.equals("node"))for(Result r:catalog.zoneResults)if(CatalogIndex.rank(r.title,catalog.zoneAliases.get(r.id),normalized)<99)unique.put("node:"+r.id,r);
        out=new ArrayList<>(unique.values());out.sort(java.util.Comparator.comparingInt(r-> {int rankTitle=poiRanks.getOrDefault(r.id,CatalogIndex.rank(r.title,"node".equals(r.kind)?catalog.zoneAliases.get(r.id):"",normalized));return rankTitle==99?4:rankTitle;}));return out;
    }
    public ArrayList<Result> relatedQuests(String poiId){
        ArrayList<Result> out=new ArrayList<>();
        for(String id:questLinks.resolve(poiId,duplicateAliases.members(poiId),catalog.canonical)){
            try(Cursor q=db.rawQuery("SELECT display_title,category FROM runtime_article_display WHERE id=? AND category LIKE 'infocenter/quests%'",new String[]{id})){
                if(q.moveToFirst())out.add(new Result("article",id,null,catalog.articleTitles.getOrDefault(id,q.getString(0)),q.getString(1),null,null));
            }
        }
        out.sort(java.util.Comparator.comparing(r->CatalogIndex.norm(r.title)));
        return out;
    }
    public String[][] poiCategoryFilters(){ArrayList<String[]> out=new ArrayList<>();try(Cursor q=db.rawQuery("SELECT category_key,label FROM runtime_category ORDER BY label",null)){while(q.moveToNext())out.add(new String[]{q.getString(0),q.getString(1)});}return out.toArray(new String[0][]);}
    public String merchantAssortment(String id){
        try(InputStream in=context.getAssets().open("catalog/approved_merchant_assortment.json"); ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
            org.json.JSONObject item=new org.json.JSONObject(bytes.toString("UTF-8")).optJSONObject(id);if(item==null)return "";
            try(Cursor q=db.rawQuery("SELECT p.style_id,p.object_id,s.sha256 FROM runtime_poi p JOIN source_object o ON o.id=p.object_id JOIN src_source_file s ON s.id=o.source_id WHERE p.id=? AND p.category_key='merchant'",new String[]{id})){
                if(!q.moveToFirst()||!item.getString("style").equals(q.getString(0))||item.getInt("object")!=q.getInt(1)||!item.getString("source").equals(q.getString(2)))return "";
            }
            String key=item.getString("assortment");return "alchemy".equals(key)?"Алхимия":"jewelry".equals(key)?"Ювелирные товары":"mounts".equals(key)?"Ездовые животные":"";
        }catch(Exception e){android.util.Log.w("Atlas","Merchant assortment",e);return "";}
    }
    public ArrayList<String> articleCategories(){ArrayList<String> out=new ArrayList<>();try(Cursor q=db.rawQuery("SELECT DISTINCT category FROM runtime_article_display ORDER BY category",null)){while(q.moveToNext())out.add(q.getString(0));}return out;}
    public ArrayList<Result> articles(String category){ArrayList<Result> out=new ArrayList<>();try(Cursor q=db.rawQuery("SELECT id,display_title,category FROM runtime_article_display WHERE category=? ORDER BY display_title,id",new String[]{category})){while(q.moveToNext())out.add(new Result("article",q.getString(0),null,q.getString(1),q.getString(2),null,null));}return out;}
    public String[] article(String id){String[] menu=catalog.menuArticles.get(id);if(menu!=null)return menu.clone();try(Cursor q=db.rawQuery("SELECT display_title,body,source_path FROM runtime_article_display WHERE id=?",new String[]{id})){if(q.moveToFirst())return new String[]{catalog.articleTitles.getOrDefault(id,q.getString(0)),q.getString(1),q.getString(2)};}return new String[]{"Статья не найдена","",""};}
    public String[] poiPresentation(String id){try(Cursor q=db.rawQuery("SELECT coalesce(p.ui_type_id,c.type_id,''),coalesce(c.label,'') FROM runtime_poi p LEFT JOIN runtime_category c ON c.category_key=p.category_key WHERE p.id=?",new String[]{id})){if(q.moveToFirst())return new String[]{q.getString(0),q.getString(1)};}return new String[]{"","Точка интереса"};}
    ArrayList<TransitionRegistry.Target> transitionTargets(String id,String node,String map){
        ArrayList<TransitionRegistry.Target> raw=transitions.targets(db,id,node,map);
        java.util.LinkedHashMap<String,TransitionRegistry.Target> unified=new java.util.LinkedHashMap<>();
        for(TransitionRegistry.Target t:raw){
            String canonical=canonicalMap(t.node,t.map);
            String key=t.node+"\n"+canonical;
            TransitionRegistry.Target previous=unified.get(key);
            if(previous==null||(previous.arrival==null&&t.arrival!=null))
                unified.put(key,new TransitionRegistry.Target(t.node,canonical,t.title,t.arrival));
        }
        ArrayList<TransitionRegistry.Target> targets=new ArrayList<>(unified.values());
        ArrayList<String> titles=new ArrayList<>();
        for(int i=0;i<targets.size();i++){
            TransitionRegistry.Target t=targets.get(i);String label=t.title;
            for(MapEntry m:maps(t.node))if(t.map.equals(m.id)){label=m.title;break;}
            titles.add(label);
        }
        java.util.List<String> distinct=TransitionLabels.distinguish(titles);
        for(int i=0;i<targets.size();i++){TransitionRegistry.Target t=targets.get(i);targets.set(i,new TransitionRegistry.Target(t.node,t.map,distinct.get(i),t.arrival));}
        return targets;
    }
    private boolean imageBounds(String path,int l,int t,int r,int b)throws IOException{
        BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
        try(InputStream in=graphicStream(path)){BitmapFactory.decodeStream(in,null,options);}
        return l>=0&&t>=0&&r>l&&b>t&&r<=options.outWidth&&b<=options.outHeight;
    }
    boolean mapAvailable(String node,String map){
        try{
            MapEntry selected=null;for(MapEntry e:maps(node))if(map.equals(e.id)){selected=e;break;}
            if(selected==null)return false;
            if(requiresHd(node,map)){
                try{HdReviewPackage.open(context.getAssets(),node,canonicalMap(node,map),generationId());}
                catch(org.json.JSONException invalid){throw new IOException("Invalid HD projections",invalid);}
                return true;
            }
            boolean composite=false;
            try(Cursor q=db.rawQuery("SELECT png_path,crop_l,crop_t,crop_r,crop_b FROM runtime_composite_part WHERE node_id=?",new String[]{node})){
                while(q.moveToNext()){composite=true;if(!imageBounds(q.getString(0),q.getInt(1),q.getInt(2),q.getInt(3),q.getInt(4)))return false;}
            }
            if(composite)return true;
            if(!imageBounds(selected.path,selected.l,selected.t,selected.r,selected.b))return false;
            try(Cursor q=db.rawQuery("SELECT png_path FROM runtime_graphic_overlay WHERE style_id=?",new String[]{map})){
                while(q.moveToNext()){String path=q.getString(0);if(GenerationFiles.graphic(path)&&!imageBounds(path,0,0,1,1))return false;}
            }
            return true;
        }catch(IOException|RuntimeException unavailable){return false;}
    }
    public String poiTechnical(String id){try(Cursor q=db.rawQuery("SELECT uid,style_id"+(bilingualPoi?",uid_zone":",NULL")+" FROM runtime_poi WHERE id=?",new String[]{id})){if(q.moveToFirst()){String uid=q.getString(0),style=q.getString(1);return (uid==null||uid.isEmpty()?"":"UID: "+uid+"\n")+(style==null?"":"Карта: "+style)+(PoiLanguage.present(q.getString(2))?"\nЛокация UID: "+q.getString(2):"");}}return "";}
    public String[] poiDetails(String id){try(Cursor q=db.rawQuery("SELECT title,description,node_id,zone_key"+languageColumns("p")+" FROM runtime_poi p WHERE id=?",new String[]{id})){if(q.moveToFirst())return new String[]{bilingualPoi?poiName(q,4,english()):q.getString(0),bilingualPoi?poiDescription(q,4,english()):q.getString(1),q.getString(2),q.getString(3)};}return null;}
    public static final class Station {final String id,title; Station(String i,String t){id=i;title=t;}}
    public ArrayList<Station> stations(String node,String map){ArrayList<Station> out=new ArrayList<>();try(Cursor q=db.rawQuery("SELECT s.poi_id,s.title"+languageColumns("p")+" FROM runtime_cloud_station s JOIN runtime_poi p ON p.id=s.poi_id WHERE p.node_id=? AND p.zone_key=? ORDER BY s.title,s.poi_id",new String[]{node,map})){while(q.moveToNext())out.add(new Station(q.getString(0),bilingualPoi?poiName(q,2,english()):q.getString(1)));}return out;}
    public ArrayList<String> cloudRoute(String start,String end){java.util.Map<String,ArrayList<String>> graph=new java.util.HashMap<>();try(Cursor q=db.rawQuery("SELECT a.poi_id,b.poi_id FROM runtime_cloud_direction d JOIN runtime_cloud_station a ON a.id=d.a JOIN runtime_cloud_station b ON b.id=d.b WHERE d.source_supported=1 ORDER BY a.poi_id,b.poi_id",null)){while(q.moveToNext())graph.computeIfAbsent(q.getString(0),k->new ArrayList<>()).add(q.getString(1));}java.util.Map<String,String> prev=new java.util.HashMap<>();java.util.ArrayDeque<String> queue=new java.util.ArrayDeque<>();prev.put(start,null);queue.add(start);while(!queue.isEmpty()){String a=queue.remove();if(a.equals(end))break;for(String v:graph.getOrDefault(a,new ArrayList<>()))if(!prev.containsKey(v)){prev.put(v,a);queue.add(v);}}ArrayList<String> path=new ArrayList<>();if(prev.containsKey(end)){for(String a=end;a!=null;a=prev.get(a))path.add(a);java.util.Collections.reverse(path);}return path;}
    public String stationTitle(String id){try(Cursor q=db.rawQuery("SELECT s.title"+languageColumns("p")+" FROM runtime_cloud_station s JOIN runtime_poi p ON p.id=s.poi_id WHERE s.poi_id=?",new String[]{id})){if(q.moveToFirst())return bilingualPoi?poiName(q,1,english()):q.getString(0);}return id;}
    private boolean closed;
    @Override public void close(){
        boolean retired;
        synchronized(ContentLeases.class){if(closed)return;db.close();closed=true;if(active!=null)ContentLeases.release(active.id);retired=active!=null&&revision!=ContentMutations.revision();}

        if(retired)ContentUpdateCoordinator.scheduleCleanup(context);
    }
}
