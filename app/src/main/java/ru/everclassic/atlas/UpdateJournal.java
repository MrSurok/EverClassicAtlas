package ru.everclassic.atlas;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;


final class UpdateJournal {
    private static final int LIMIT=50;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("atlas_update_journal",Context.MODE_PRIVATE);}
    static synchronized void record(Context c,String kind,String result,JSONObject details){
        try {recordOnce(c,null,kind,result,details);}catch(Exception e){android.util.Log.w("Atlas","Update journal unavailable",e);}
    }
    static synchronized void recordOnce(Context c,String event,String kind,String result,JSONObject details)throws Exception {
            JSONArray old=read(c), next=new JSONArray();
            if(event!=null)for(int i=0;i<old.length();i++)if(event.equals(old.getJSONObject(i).optString("event")))return;
            JSONObject row=new JSONObject();row.put("time",System.currentTimeMillis());row.put("kind",kind);row.put("result",result);row.put("details",details);
            if(event!=null)row.put("event",event);
            next.put(row);for(int i=0;i<Math.min(old.length(),LIMIT-1);i++)next.put(old.getJSONObject(i));
            if(!prefs(c).edit().putString("entries",next.toString()).commit())throw new java.io.IOException("Cannot persist update journal");
    }
    static synchronized JSONArray read(Context c)throws JSONException {
        return new JSONArray(prefs(c).getString("entries","[]"));
    }
    static void attempt(Context c,AndroidUpdateScreen.Snapshot snapshot,Set<String> selected,boolean apk,String result){
        try{
            JSONObject details=new JSONObject();details.put("release",snapshot.model.release.release);
            JSONArray components=new JSONArray();
            for(String name:snapshot.model.selectedPlan(selected).selected){
                if(apk!=name.equals("app"))continue;
                JSONObject item=new JSONObject();item.put("name",name);item.put("from",snapshot.model.installed.get(name).version);item.put("to",snapshot.model.release.components.get(name).version);item.put("changes",snapshot.model.release.components.get(name).changes);components.put(item);
            }
            details.put("components",components);record(c,apk?"APK":"Данные",result,details);
        }catch(Exception e){android.util.Log.w("Atlas","Cannot prepare update journal entry",e);}
    }
    private UpdateJournal(){}
}
