package ru.everclassic.atlas;

import org.json.*;
import java.util.*;
import java.io.*;

/** Strict adapter for the Stage13 runtime-only schema; no renderer dependencies. */
final class MapHierarchyJson {
    interface Resources {
        boolean artwork(String path,String sha256,int width,int height) throws Exception;
        boolean game(String node,String map) throws Exception;
    }
    static final class Loaded {
        final MapHierarchyRegistry registry;
        final Set<String> available;
        final Map<String,JSONObject> descriptors;
        Loaded(MapHierarchyRegistry registry,Set<String> available,Map<String,JSONObject> descriptors){
            this.registry=registry;this.available=Collections.unmodifiableSet(new HashSet<>(available));this.descriptors=Collections.unmodifiableMap(new HashMap<>(descriptors));
        }
    }
    private static String nonempty(JSONObject j,String key)throws JSONException {
        String s=j.getString(key);if(s.trim().isEmpty())throw new JSONException("Empty "+key);return s;
    }
    private static MapHierarchyRegistry.Ring ring(JSONArray a)throws JSONException {
        double[] xy=new double[a.length()*2];
        for(int i=0;i<a.length();i++){JSONArray p=a.getJSONArray(i);if(p.length()!=2)throw new JSONException("UV pair");xy[2*i]=p.getDouble(0);xy[2*i+1]=p.getDouble(1);}
        return new MapHierarchyRegistry.Ring(xy);
    }
    static Loaded load(InputStream in,Resources resources)throws Exception{
        return load(in,resources,false);
    }
    private static boolean pilotDestination(String id){
        return id.equals("game:antonica:antonica_0")||id.equals("game:steppes:steppes")
                ||id.equals("game:commonlands:commonlands_0")||id.equals("game:nektulos:nektulos")
                ||id.equals("game:darklight_wood:darklight_wood");
    }

    static Loaded load(InputStream in,Resources resources,boolean pilot)throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){if(b.size()+n>1024*1024)throw new IOException("Hierarchy JSON too large");b.write(buf,0,n);}
        JSONObject j=new JSONObject(b.toString("UTF-8"));
        if(j.getInt("schema_version")!=1)throw new JSONException("Hierarchy schema");
        boolean enabled=pilot||(MapHierarchyRegistry.FEATURE_ENABLED&&j.getBoolean("enabled"));
        List<MapHierarchyRegistry.Node> nodes=new ArrayList<>();List<MapHierarchyRegistry.Link> links=new ArrayList<>();Set<String> available=new HashSet<>();
        Map<String,JSONObject> descriptors=new HashMap<>();
        JSONArray maps=j.getJSONArray("maps");
        for(int i=0;i<maps.length();i++){
            JSONObject m=maps.getJSONObject(i);String id=nonempty(m,"id"),type=nonempty(m,"type");int lod=m.getInt("lod");
            nodes.add(new MapHierarchyRegistry.Node(id,lod));
            if(descriptors.put(id,m)!=null)throw new JSONException("Duplicate map id");
            if("artwork".equals(type)){
                String path=m.optString("asset_path",""),hash=m.optString("asset_sha256","");
                if(path.isEmpty())continue;
                if(!path.matches("norrath/[a-zA-Z0-9_-]+\\.(png|webp)")||!hash.matches("[0-9a-f]{64}"))throw new JSONException("Artwork identity");
                JSONArray size=m.getJSONArray("image_size_px");int w=size.getInt(0),h=size.getInt(1);
                if(size.length()!=2||w<=0||h<=0)throw new JSONException("Artwork dimensions");
                if(enabled)try{if(resources.artwork(path,hash,w,h))available.add(id);}catch(Exception unavailable){/* fail closed for this resource */}
            }else if("game".equals(type)||"game_map".equals(type)){
                String node=nonempty(m,"node_id"),map=nonempty(m,"map_id");
                if(enabled&&(!pilot||id.equals("zek")||pilotDestination(id)||m.optBoolean("pilot_regional",false)||m.optBoolean("pilot_district",false)))try{if(resources.game(node,map))available.add(id);}catch(Exception unavailable){/* fail closed for this resource */}
            }else throw new JSONException("Unknown map type: "+type);
        }
        String root=nonempty(j,"root_map_id");
        JSONArray edges=j.getJSONArray("links");
        for(int i=0;i<edges.length();i++){
            JSONObject e=edges.getJSONObject(i);List<MapHierarchyRegistry.Region> regions=new ArrayList<>();
            JSONArray polys=e.getJSONArray("polygons_uv");
            for(int k=0;k<polys.length();k++){
                JSONObject p=polys.getJSONObject(k);List<MapHierarchyRegistry.Ring> holes=new ArrayList<>();JSONArray hs=p.getJSONArray("holes");
                for(int h=0;h<hs.length();h++)holes.add(ring(hs.getJSONArray(h)));
                regions.add(new MapHierarchyRegistry.Region(ring(p.getJSONArray("outer")),holes));
            }
            String parent=nonempty(e,"parent"),target=nonempty(e,"target");
            boolean active=pilot?parent.equals(root)||pilotDestination(target)||e.has("district_of")
                    ||(!regions.isEmpty()&&descriptors.containsKey(target)&&descriptors.get(target).optBoolean("pilot_regional",false))
                    :enabled&&e.getBoolean("enabled");
            JSONArray point=e.optJSONArray("label_anchor_uv");
            double[] anchor=null;
            if(point!=null){
                if(point.length()!=2||!MapHierarchyRegistry.uv(point.getDouble(0))||!MapHierarchyRegistry.uv(point.getDouble(1)))
                    throw new JSONException("Invalid district label anchor");
                anchor=new double[]{point.getDouble(0),point.getDouble(1)};
            }
            String district=e.has("district_of")?nonempty(e,"district_of"):null;
            if(district!=null&&(anchor==null||!descriptors.containsKey(district)))throw new JSONException("Invalid district group");
            links.add(new MapHierarchyRegistry.Link(parent,target,active,e.getInt("priority"),regions,anchor,district));
        }
        return new Loaded(new MapHierarchyRegistry(root,enabled&&available.contains(root),nodes,links),available,descriptors);
    }
}
