package ru.everclassic.atlas;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.IOException;
import java.io.File;
import java.util.UUID;


final class DataJournal {
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("atlas_data_journal_pending",Context.MODE_PRIVATE);}
    static void begin(Context c,ActiveContent before,String target,String kind,ReleaseManifest release)throws Exception{
        ContentMutations.requireWriter();
        requireResolved(c);
        JSONObject p=new JSONObject();p.put("event","data:"+UUID.randomUUID());p.put("before",before.id);p.put("target",target);p.put("kind",kind);p.put("versions",new JSONObject(before.versions));
        if(release!=null){JSONObject changes=new JSONObject();for(String name:GenerationReceipts.DATA)changes.put(name,release.components.get(name).changes);p.put("changes",changes);p.put("release",release.release);}
        if(!prefs(c).edit().putString("pending",p.toString()).commit())throw new IOException("Cannot persist data journal intent");
    }
    static void reconcile(Context c,ActiveContent active)throws Exception{
        ContentMutations.requireWriter();
        String raw=prefs(c).getString("pending",null);if(raw==null)return;
        JSONObject p=new JSONObject(raw);String before=p.getString("before"),target=p.getString("target");
        DataJournalPolicy.Outcome outcome=DataJournalPolicy.decide(before,target,active==null?null:active.id);
        if(outcome==DataJournalPolicy.Outcome.UNRESOLVED)return;
        JSONObject details=new JSONObject();details.put("before",before);details.put("target",target);
        JSONArray components=new JSONArray();JSONObject versions=p.getJSONObject("versions");
        for(String name:GenerationReceipts.DATA){JSONObject item=new JSONObject();item.put("name",name);item.put("from",versions.getString(name));item.put("to",active.versions.get(name));JSONObject changes=p.optJSONObject("changes");if(changes!=null&&!versions.getString(name).equals(active.versions.get(name)))item.put("changes",changes.optString(name));components.put(item);}
        if(p.has("release"))details.put("release",p.getString("release"));
        details.put("components",components);details.put("verified",true);
        String kind=p.getString("kind");String result=outcome==DataJournalPolicy.Outcome.INTERRUPTED?"Переключение данных не завершено":"rollback".equals(kind)?"Восстановлена предыдущая версия":"repair".equals(kind)?"Полные пакеты данных установлены повторно":"Обновление данных установлено";
        UpdateJournal.recordOnce(c,p.getString("event"),"Данные",result,details);
        if(!prefs(c).edit().remove("pending").commit())throw new IOException("Cannot clear data journal intent");
    }
    static void beginAutomatic(Context c,String before,String target)throws Exception {
        ContentMutations.requireWriter();
        if(DataJournalPolicy.decide(before,target,target)!=DataJournalPolicy.Outcome.ACTIVATED)throw new IOException("Invalid recovery transition");
        String raw=prefs(c).getString("automatic",null);
        if(raw!=null){JSONObject existing=new JSONObject(raw);if(before.equals(existing.getString("before"))&&target.equals(existing.getString("target")))return;throw new IOException("Unresolved recovery transition");}
        JSONObject intent=new JSONObject();intent.put("event","recovery:"+UUID.randomUUID());intent.put("before",before);intent.put("target",target);
        if(!prefs(c).edit().putString("automatic",intent.toString()).commit())throw new IOException("Cannot persist recovery intent");
    }
    static void reconcileAutomatic(Context c,ActiveContent active)throws Exception {
        ContentMutations.requireWriter();
        String raw=prefs(c).getString("automatic",null);if(raw==null)return;
        JSONObject intent=new JSONObject(raw);String before=intent.getString("before"),target=intent.getString("target");
        DataJournalPolicy.Outcome outcome=DataJournalPolicy.decide(before,target,active==null?null:active.id);
        if(outcome==DataJournalPolicy.Outcome.UNRESOLVED)return;
        JSONObject details=new JSONObject();details.put("before",before);details.put("target",target);details.put("verified",true);
        JSONArray components=new JSONArray();
        for(String name:GenerationReceipts.DATA){JSONObject item=new JSONObject();item.put("name",name);item.put("from","—");item.put("to",active.versions.get(name));components.put(item);}
        details.put("components",components);
        UpdateJournal.recordOnce(c,intent.getString("event"),"Данные",outcome==DataJournalPolicy.Outcome.ACTIVATED?"Автоматически восстановлен резервный комплект":"Аварийное восстановление не выполнено",details);
        if(!prefs(c).edit().remove("automatic").commit())throw new IOException("Cannot clear recovery intent");
    }
    static void beginEmergency(Context c,String target,String[] before)throws Exception {
        ContentMutations.requireWriter();
        if(!ActivationTrust.SEED_ID.equals(target))throw new IOException("Invalid bundled recovery target");
        String[] existing=emergencyBefore(c);
        if(existing!=null){
            if(!java.util.Arrays.equals(existing,before))throw new IOException("Stale bundled recovery");
            if(target.equals(emergencyTarget(c)))return;
            JSONObject interrupted=new JSONObject(prefs(c).getString("emergency",null));
            recordSuperseded(c,interrupted);
        }
        JSONObject intent=new JSONObject();intent.put("event","bundled:"+UUID.randomUUID());intent.put("target",target);
        intent.put("before",before[0]==null?JSONObject.NULL:before[0]);intent.put("previous",before[1]==null?JSONObject.NULL:before[1]);
        if(!prefs(c).edit().putString("emergency",intent.toString()).commit())throw new IOException("Cannot persist bundled recovery");
    }
    static String emergencyTarget(Context c)throws Exception {
        ContentMutations.requireWriter();String raw=prefs(c).getString("emergency",null);if(raw==null)return null;
        String target=new JSONObject(raw).getString("target");
        if(!BundledSeedPolicy.known(target))throw new IOException("Invalid bundled recovery target");return target;
    }
    private static void recordSuperseded(Context c,JSONObject interrupted)throws Exception {
        JSONObject details=new JSONObject();details.put("target",interrupted.getString("target"));details.put("verified",false);
        UpdateJournal.recordOnce(c,interrupted.getString("event")+":superseded","Данные","Незавершённое восстановление заменено по явному запросу",details);
    }
    static String[] emergencyBefore(Context c)throws Exception {
        ContentMutations.requireWriter();
        String raw=prefs(c).getString("emergency",null);if(raw==null)return null;
        JSONObject intent=new JSONObject(raw);emergencyTarget(c);
        String before=intent.isNull("before")?null:intent.getString("before"),previous=intent.isNull("previous")?null:intent.getString("previous");
        if(before!=null&&!GenerationFiles.id(before)||previous!=null&&(!GenerationFiles.id(previous)||previous.equals(before)))throw new IOException("Invalid bundled recovery state");
        return new String[]{before,previous};
    }
    static void reconcileEmergency(Context c,ActiveContent active)throws Exception {
        ContentMutations.requireWriter();
        String raw=prefs(c).getString("emergency",null);if(raw==null||active==null)return;
        JSONObject intent=new JSONObject(raw);
        if(!BundledSeedPolicy.known(active.id)||!active.id.equals(intent.getString("target")))return;
        File root=new File(c.getFilesDir(),"atlas_content");
        String[] state=ContentActivator.state(root);if(!active.id.equals(state[0])||state[1]!=null)return;
        for(String key:new String[]{"pending","automatic"}){
            String previous=prefs(c).getString(key,null);if(previous==null)continue;
            JSONObject details=new JSONObject();details.put("verified",false);
            UpdateJournal.recordOnce(c,intent.getString("event")+":"+key,"Данные","Результат предыдущей операции не подтверждён",details);
        }
        JSONObject details=new JSONObject();details.put("target",active.id);details.put("verified",true);
        JSONArray components=new JSONArray();for(String name:GenerationReceipts.DATA){JSONObject item=new JSONObject();item.put("name",name);item.put("from","—");item.put("to",active.versions.get(name));components.put(item);}details.put("components",components);
        UpdateJournal.recordOnce(c,intent.getString("event"),"Данные","Восстановлен встроенный комплект",details);
        if(!prefs(c).edit().remove("pending").remove("automatic").remove("emergency").commit())throw new IOException("Cannot clear recovery intent");
    }
    static JSONObject stateRepair(Context c)throws Exception {
        ContentMutations.requireWriter();String raw=prefs(c).getString("state_repair",null);return raw==null?null:new JSONObject(raw);
    }
    static JSONObject beginStateRepair(Context c,String fingerprint,String target)throws Exception {
        ContentMutations.requireWriter();if(stateRepair(c)!=null)throw new IOException("State repair pending");
        JSONObject intent=new JSONObject();intent.put("event","state:"+UUID.randomUUID());intent.put("fingerprint",fingerprint);intent.put("target",target);
        if(!prefs(c).edit().putString("state_repair",intent.toString()).commit())throw new IOException("Cannot persist state repair");return intent;
    }
    static JSONObject supersedeHistoricalStateRepair(Context c,String fingerprint,String target)throws Exception {
        ContentMutations.requireWriter();JSONObject prior=stateRepair(c);
        if(prior==null||!fingerprint.equals(prior.getString("fingerprint"))||!BundledSeedPolicy.known(prior.getString("target"))||target.equals(prior.getString("target"))||!ActivationTrust.SEED_ID.equals(target))throw new IOException("Invalid recovery supersession");
        recordSuperseded(c,prior);
        JSONObject intent=new JSONObject();intent.put("event","state:"+UUID.randomUUID());intent.put("fingerprint",fingerprint);intent.put("target",target);
        if(!prefs(c).edit().putString("state_repair",intent.toString()).commit())throw new IOException("Cannot persist state repair");return intent;
    }
    static void finishStateRepair(Context c,JSONObject intent,ActiveContent active)throws Exception {
        ContentMutations.requireWriter();if(!active.id.equals(intent.getString("target")))throw new IOException("State repair mismatch");
        String event=intent.getString("event");
        for(String key:new String[]{"pending","automatic","emergency"})if(prefs(c).contains(key)){
            JSONObject details=new JSONObject();details.put("verified",false);
            UpdateJournal.recordOnce(c,event+":"+key,"Данные","Результат предыдущей операции не подтверждён",details);
        }
        JSONObject details=new JSONObject();details.put("target",active.id);details.put("verified",true);
        UpdateJournal.recordOnce(c,event,"Данные","Восстановлен указатель данных",details);
        if(!prefs(c).edit().remove("state_repair").remove("pending").remove("automatic").remove("emergency").commit())throw new IOException("Cannot clear state repair");
    }
    static boolean unresolved(Context c){
        return prefs(c).contains("pending")||prefs(c).contains("automatic")||prefs(c).contains("emergency")||prefs(c).contains("state_repair");
    }
    static void resolveExplicitly(Context c,ActiveContent active)throws Exception {
        ContentMutations.requireWriter();
        for(String key:new String[]{"pending","automatic","emergency","state_repair"}){
            String raw=prefs(c).getString(key,null);if(raw==null)continue;
            JSONObject details=new JSONObject();details.put("target",active.id);details.put("verified",false);
            UpdateJournal.recordOnce(c,"resolve:"+ReleaseHistory.digest((key+":"+raw).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"Данные","Результат предыдущей операции не подтверждён; сохранён действующий комплект",details);
        }
        if(!prefs(c).edit().remove("pending").remove("automatic").remove("emergency").remove("state_repair").commit())throw new IOException("Cannot clear recovery state");
    }
    static void requireResolved(Context c)throws IOException {
        ContentMutations.requireWriter();
        if(prefs(c).contains("pending")||prefs(c).contains("automatic")||prefs(c).contains("emergency")||prefs(c).contains("state_repair"))throw new IOException("Unresolved data journal transition");
    }
    private DataJournal(){}
}
