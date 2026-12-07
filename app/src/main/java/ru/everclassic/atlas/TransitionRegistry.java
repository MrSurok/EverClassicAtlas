package ru.everclassic.atlas;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;

/** Reviewed, bundled links, independent of temporary research tables. Fail closed on changed source identity. */
final class TransitionRegistry {
    private static final String[] IDENTITY={"id","node_id","zone_key","style_id","uid","source_name","description","layer"};
    private final JSONObject links;
    static final class Target {
        final String node,map,title,arrival;
        Target(String node,String map,String title,String arrival){this.node=node;this.map=map;this.title=title;this.arrival=arrival;}
    }
    TransitionRegistry(Context c){
        JSONObject loaded=new JSONObject();
        try{JSONObject root=new JSONObject(CatalogIndex.read(c,"transition_registry.json"));if(root.optInt("schema")==1)loaded=root.getJSONObject("links");}
        catch(Exception e){android.util.Log.w("Atlas","Transition registry unavailable",e);}
        links=loaded;
    }
    private boolean composite(SQLiteDatabase db,String node){
        try(Cursor q=db.rawQuery("SELECT 1 FROM runtime_composite_part WHERE node_id=? LIMIT 1",new String[]{node})){return q.moveToFirst();}
    }
    private boolean matches(SQLiteDatabase db,JSONObject s,String node,String map,boolean source){
        if(s==null||!node.equals(s.optString("node_id")))return false;
        boolean merged=composite(db,node);
        if(!merged&&!map.equals(s.optString("zone_key")))return false;
        String sql="SELECT id,node_id,zone_key,style_id,uid,source_name,description,layer FROM runtime_poi WHERE id=? AND visibility='visible' AND display_x IS NOT NULL AND display_y IS NOT NULL AND coordinate_space=?";
        if(source)sql+=" AND category_key='transition' AND NOT EXISTS(SELECT 1 FROM geo_transition_policy g WHERE g.node_id=runtime_poi.node_id OR g.node_id=runtime_poi.style_id)";
        try(Cursor q=db.rawQuery(sql,new String[]{s.optString("id"),merged?"composite_world_units":"style_pixels"})){
            if(!q.moveToFirst())return false;
            for(int i=0;i<IDENTITY.length;i++)if(!s.optString(IDENTITY[i]).equals(q.isNull(i)?"":q.getString(i)))return false;
            return !q.moveToNext();
        }
    }
    ArrayList<Target> targets(SQLiteDatabase db,String id,String sourceNode,String sourceMap){
        ArrayList<Target> result=new ArrayList<>();
        if(id==null||sourceNode==null||sourceMap==null)return result;
        JSONObject entry=links.optJSONObject(id);if(entry==null)return result;
        try{
            if(!matches(db,entry.optJSONObject("source"),sourceNode,sourceMap,true))return result;
            JSONArray ts=entry.getJSONArray("targets");HashSet<String> seen=new HashSet<>();
            for(int i=0;i<ts.length();i++){
                JSONObject t=ts.getJSONObject(i);String node=t.getString("node"),map=t.getString("map");
                if(node.equals(sourceNode)||!seen.add(node+"\n"+map))continue;
                String title;
                try(Cursor q=db.rawQuery("SELECT node_title,png_path FROM runtime_map_instance WHERE node_id=? AND map_id=?",new String[]{node,map})){
                    if(!q.moveToFirst()||q.isNull(1)||!GenerationFiles.graphic(q.getString(1)))continue;
                    title=q.getString(0);if(q.moveToNext())continue;
                }
                JSONObject arrival=t.optJSONObject("arrival");String focus=matches(db,arrival,node,map,false)?arrival.optString("id"):null;
                result.add(new Target(node,map,title==null||title.isEmpty()?map:title,focus));
            }
        }catch(Exception e){android.util.Log.w("Atlas","Transition validation failed",e);result.clear();}
        return result;
    }
}
