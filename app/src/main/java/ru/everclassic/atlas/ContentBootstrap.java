package ru.everclassic.atlas;

import android.content.Context;
import android.content.SharedPreferences;
import android.system.Os;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class ContentBootstrap {
    private static final String DB_HASH=BundledSeedPolicy.HASH;
    private static final long DB_SIZE=BundledSeedPolicy.SIZE;
    private static final String MANIFEST_HASH=HdSeedResources.MANIFEST_HASH;
    private static final long MANIFEST_SIZE=HdSeedResources.MANIFEST_SIZE;
    private static final long RESERVE=16L*1024*1024;
    private static SharedPreferences migration(Context context){return context.getSharedPreferences("atlas_seed",Context.MODE_PRIVATE);}
    static void mark(Context context){if(!migration(context).getBoolean("seed_hd_019_pruned",false))migration(context).edit().putBoolean("seed_hd_019_pruned",true).putBoolean("seed_013",true).putBoolean("seed_011",true).commit();}
    private static void reconcile(Context context,ActiveContent active){
        try{DataJournal.reconcileEmergency(context,active);if(DataJournal.emergencyBefore(context)!=null)return;}catch(Exception e){android.util.Log.w("Atlas","Recovery journal",e);return;}
        try{DataJournal.reconcile(context,active);}catch(Exception e){android.util.Log.w("Atlas","Data journal recovery",e);}
        try{DataJournal.reconcileAutomatic(context,active);}catch(Exception e){android.util.Log.w("Atlas","Recovery journal",e);}
    }
    static ActiveContent ensure(Context context,File root)throws Exception {
        ContentMutations.requireWriter();
        ActiveContent repaired=ContentActivator.resumeStateRepair(context,root);if(repaired!=null)return repaired;
        ActiveContent resumed=ContentActivator.resumeBundled(context,root);if(resumed!=null)return resumed;
        if(GenerationFiles.child(root,"state.json").exists()){
            ActiveContent active=ContentActivator.openRecovering(context,root);reconcile(context,active);
            if(ActivationTrust.SEED_ID.equals(active.id)){mark(context);return active;}
            if(!BundledSeedPolicy.mayUpgrade(active.id,active.recovered,migration(context).getBoolean("seed_hd_019_pruned",false),migration(context).getBoolean("seed_011",false),ContentActivator.state(root)[1]!=null,AndroidApkInstaller.state(context).getInt("session",-1)>=0))return active;
            try{
                DataJournal.requireResolved(context);
                ActiveContent candidate=prepare(context,root);
                DataJournal.begin(context,active,candidate.id,"install",null);
                ContentActivator.activate(context,root,candidate.id,active.id,BundledSeedPolicy.hash(active.id));
                ActiveContent current=ContentActivator.verified(context,root,candidate.id,false);mark(context);reconcile(context,current);return current;
            }catch(Exception failed){
                String current=ContentActivator.state(root)[0];
                if(!Objects.equals(current,active.id)){ActiveContent verified=ContentActivator.verified(context,root,current,false);if(ActivationTrust.SEED_ID.equals(current))mark(context);reconcile(context,verified);return verified;}
                android.util.Log.w("Atlas","Content migration",failed);reconcile(context,active);return active;
            }
        }
        ActiveContent candidate=prepare(context,root);ContentActivator.activate(context,root,candidate.id,null,null);mark(context);reconcile(context,candidate);return candidate;
    }
    static ActiveContent prepareRecoverySeed(Context context,File root)throws Exception {
        ContentMutations.requireWriter();
        File gens=GenerationFiles.child(root,"generations");
        if(gens.exists()){
            File seed=GenerationFiles.child(gens,ActivationTrust.SEED_ID);
            if(seed.exists()){
                try{return ContentActivator.verified(context,root,ActivationTrust.SEED_ID,false);}
                catch(Exception invalid){
                    if(ContentLeases.pinned(ActivationTrust.SEED_ID))throw new IOException("Bundled generation is still in use",invalid);
                    File damaged=GenerationFiles.child(gens,".damaged-"+UUID.randomUUID().toString());
                    Os.rename(seed.getPath(),damaged.getPath());ContentActivator.syncDir(gens);
                }
            }
        }
        return prepare(context,root);
    }
    private static ActiveContent prepare(Context context,File root)throws Exception {
        String id=ActivationTrust.SEED_ID;
        File gens=GenerationFiles.child(root,"generations");
        if(!gens.isDirectory()&&!gens.mkdir())throw new IOException("Cannot create generations");
        File published=GenerationFiles.child(gens,id);
        if(published.exists())return ContentActivator.verified(context,root,id,false);
        File[] old=gens.listFiles();if(old==null)throw new IOException("Cannot list generations");
        for(File f:old)if(f.getName().matches("\\.seed-[0-9a-f]{32}"))ContentActivator.removeTree(gens,f.getName());
        String stageName=".seed-"+id;
        File stage=GenerationFiles.child(gens,stageName);
        if(!stage.mkdir())throw new IOException("Cannot create seed stage");
        try{
            File manifest=GenerationFiles.child(stage,"asset_manifest.json");
            try(InputStream in=context.getAssets().open("content/asset_manifest.json")){SeedCopy.copy(in,manifest,MANIFEST_SIZE,MANIFEST_HASH);}
            JSONArray rows=new JSONArray(new String(GenerationFiles.readSmall(manifest,1024*1024),StandardCharsets.UTF_8));
            JSONObject hashes=new JSONObject();long required=DB_SIZE+RESERVE;
            if(rows.length()!=HdSeedResources.COUNT)throw new IOException("Unexpected seed resource count");
            HdSeedResources.verify(context.getAssets());
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);String path=row.getString("path"),hash=row.getString("sha256");long bytes=row.getLong("bytes");
                if(!GenerationFiles.graphic(path)||HdSeedResources.replaced(path)||!GenerationFiles.hash(hash)||hashes.has(path)||bytes<=0||bytes>Long.MAX_VALUE-required)throw new IOException("Invalid seed resource");
                hashes.put(path,hash);required+=bytes;
            }
            if(root.getUsableSpace()<required)throw new IOException("Insufficient space for managed atlas content");
            File graphics=GenerationFiles.child(stage,"graphics");if(!graphics.mkdir())throw new IOException("Cannot create seed graphics");
            copy(context,stage,"atlas_content.sqlite",DB_SIZE,DB_HASH);
            for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);copy(context,stage,row.getString("path"),row.getLong("bytes"),row.getString("sha256"));}
            if(!manifest.delete())throw new IOException("Cannot remove staging manifest");
            JSONObject versions=new JSONObject();for(String c:GenerationReceipts.DATA)versions.put(c,ActivationTrust.seedVersion(id,c));
            JSONObject meta=new JSONObject();meta.put("id",id);meta.put("versions",versions);meta.put("database_sha256",DB_HASH);meta.put("graphics",hashes);
            try(FileOutputStream out=new FileOutputStream(GenerationFiles.child(stage,"generation.json"))){out.write(meta.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
            ContentActivator.syncDir(graphics);ContentActivator.syncDir(stage);
            Os.rename(stage.getPath(),published.getPath());ContentActivator.syncDir(gens);
            return ContentActivator.verified(context,root,id,false);
        }finally{if(stage.exists())ContentActivator.removeTree(gens,stageName);}
    }
    static void verifySeed(Context context,ActiveContent candidate)throws Exception {
        if(!ActivationTrust.isSeed(candidate.id)||GenerationFiles.child(candidate.directory,GenerationReceipts.FILE).exists())throw new IOException("Unexpected seed provenance");
        for(String c:GenerationReceipts.DATA)if(!ActivationTrust.seedVersion(candidate.id,c).equals(candidate.versions.get(c)))throw new IOException("Seed version mismatch");
        GenerationFiles.verify(candidate.database,BundledSeedPolicy.hash(candidate.id));
        boolean hd=BundledSeedPolicy.hd(candidate.id), current=BundledSeedPolicy.ID.equals(candidate.id)||BundledSeedPolicy.PRE_LANGUAGE_ID.equals(candidate.id);
        long expectedSize=current?MANIFEST_SIZE:hd?HdSeedResources.PRIOR_HD_MANIFEST_SIZE:81132L;
        String expectedHash=current?MANIFEST_HASH:hd?HdSeedResources.PRIOR_HD_MANIFEST_HASH:HdSeedResources.OLD_MANIFEST_HASH;
        byte[] raw;
        try(InputStream in=context.getAssets().open(current?"content/asset_manifest.json":hd?"content/stage19_asset_manifest.json":"content/legacy_asset_manifest.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>expectedSize)throw new IOException("Seed manifest size");out.write(buf,0,n);}raw=out.toByteArray();
        }
        if(raw.length!=expectedSize||!expectedHash.equals(ReleaseHistory.digest(raw)))throw new IOException("Seed manifest checksum");
        JSONArray rows=new JSONArray(new String(raw,StandardCharsets.UTF_8));
        JSONObject graphics=ActiveContent.json(GenerationFiles.file(candidate.directory,"generation.json")).getJSONObject("graphics");
        if(rows.length()!=(current?HdSeedResources.COUNT:hd?HdSeedResources.PRIOR_HD_COUNT:HdSeedResources.OLD_COUNT)||graphics.length()!=rows.length())throw new IOException("Seed graphic count");
        for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);if(!row.getString("sha256").equals(graphics.getString(row.getString("path"))))throw new IOException("Seed graphic checksum");}
        if(hd)HdSeedResources.verify(context.getAssets());
    }
    private static void copy(Context c,File stage,String path,long size,String hash)throws IOException {
        try(InputStream in=c.getAssets().open("content/"+path)){SeedCopy.copy(in,GenerationFiles.child(stage,path),size,hash);}
    }
    private ContentBootstrap(){}
}
