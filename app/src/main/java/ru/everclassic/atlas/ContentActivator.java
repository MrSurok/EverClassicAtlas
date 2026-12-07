package ru.everclassic.atlas;

import android.system.Os;
import android.content.Context;
import android.system.OsConstants;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;



final class ContentActivator {
    private ContentActivator() {}
    static String[] state(File root) throws Exception {
        File f=GenerationFiles.child(root,"state.json");if(!f.exists())return new String[]{null,null};
        JSONObject s=ActiveContent.json(GenerationFiles.file(root,"state.json"));
        if(s.length()!=2||!s.has("active")||!s.has("previous"))throw new IOException("Invalid state fields");
        Object a=s.get("active"),p=s.get("previous");
        if(!(a instanceof String)||!GenerationFiles.id((String)a)||p!=JSONObject.NULL&&(!(p instanceof String)||!GenerationFiles.id((String)p)||a.equals(p)))throw new IOException("Invalid state IDs");
        return new String[]{(String)a,p==JSONObject.NULL?null:(String)p};
    }
    static void syncDir(File dir) throws Exception {
        FileDescriptor fd=Os.open(dir.getPath(),OsConstants.O_RDONLY|OsConstants.O_NOFOLLOW,0);
        try{if(!OsConstants.S_ISDIR(Os.fstat(fd).st_mode))throw new IOException("Not a directory: "+dir);Os.fsync(fd);}finally{Os.close(fd);}
    }
    private static void syncFile(File f) throws Exception {try(RandomAccessFile r=new RandomAccessFile(f,"rw")){r.getFD().sync();}}
    private static void commit(File root,String active,String previous) throws Exception {
        JSONObject s=new JSONObject();s.put("active",active);s.put("previous",previous==null?JSONObject.NULL:previous);
        File tmp=File.createTempFile(".state-",".tmp",root);
        try{try(FileOutputStream out=new FileOutputStream(tmp)){out.write(s.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
            Os.rename(tmp.getPath(),GenerationFiles.child(root,"state.json").getPath());ContentMutations.changed();syncDir(root);
        }finally{tmp.delete();}
    }
    static ActiveContent openRecovering(Context context,File root) throws Exception {
        ContentMutations.requireWriter();
        String[] s=state(root);if(s[0]==null)return null;
        try{return verified(context,root,s[0],false);}catch(Exception failed){
            if(s[1]==null)throw failed;
            ActiveContent backup;
            try{backup=verified(context,root,s[1],true);BackupCompatibility.verify(context,backup);DataJournal.beginAutomatic(context,s[0],backup.id);}catch(Exception e){failed.addSuppressed(e);throw failed;}
            commit(root,backup.id,null);return backup;
        }
    }


    static void activate(Context context,File root,String id,String expectedActive,String expectedBaseHash) throws Exception {
        ContentMutations.requireWriter();
        {
            String[] s=state(root);if(!Objects.equals(s[0],expectedActive))throw new IOException("Stale active generation");
            if(!GenerationFiles.id(id)||id.equals(s[0])||id.equals(s[1])||ContentLeases.pinned(id))throw new IOException("Invalid candidate ID");
            if(s[0]!=null){ActiveContent base=verified(context,root,s[0],false);GenerationFiles.verify(base.database,expectedBaseHash);}
            else if(expectedBaseHash!=null)throw new IOException("Unexpected base hash");
            ActiveContent candidate=verified(context,root,id,false);
            JSONObject m=ActiveContent.json(GenerationFiles.file(candidate.directory,"generation.json"));JSONObject g=m.getJSONObject("graphics");
            Iterator<String> keys=g.keys();while(keys.hasNext())syncFile(GenerationFiles.file(candidate.directory,keys.next()));
            if(!ActivationTrust.isSeed(id))syncFile(GenerationFiles.file(candidate.directory,GenerationReceipts.FILE));
            syncFile(candidate.database);syncFile(GenerationFiles.file(candidate.directory,"generation.json"));
            syncDir(GenerationFiles.child(candidate.directory,"graphics"));syncDir(candidate.directory);syncDir(GenerationFiles.child(root,"generations"));
            commit(root,id,s[0]);
        }
    }
    private static boolean usable(Context context,File root,String id,boolean backup){
        if(id==null)return false;
        try{ActiveContent candidate=verified(context,root,id,false);if(backup)BackupCompatibility.verify(context,candidate);return true;}
        catch(Exception invalid){return false;}
    }
    private static String damagedState(File root)throws Exception {
        File f=GenerationFiles.child(root,"state.json");
        if(!f.exists())return null;
        byte[] raw=GenerationFiles.readSmall(GenerationFiles.file(root,"state.json"),1024*1024);
        try{state(root);return null;}catch(Exception invalid){return ReleaseHistory.digest(raw);}
    }
    private static Set<String> repairCandidates(Context context,File root)throws Exception {
        File gens=GenerationFiles.child(root,"generations");
        Set<String> valid=new LinkedHashSet<>();
        if(gens.exists()){
            File[] files=gens.listFiles();if(files==null)throw new IOException("Cannot list generations");
            for(File f:files){String id=f.getName();if(!GenerationFiles.id(id)||ActivationTrust.isSeed(id))continue;
                if(usable(context,root,id,true))valid.add(id);
            }
        }
        return valid;
    }
    private static ActiveContent completeStateRepair(Context context,File root,JSONObject intent)throws Exception {
        String target=intent.getString("target"),fingerprint=intent.getString("fingerprint");
        if(!GenerationFiles.id(target)||!GenerationFiles.hash(fingerprint))throw new IOException("Invalid state repair intent");
        String damaged=damagedState(root);
        if(damaged==null){String[] current=state(root);if(!StateRepairPolicy.committed(target,current[0],current[1]))throw new IOException("State repair no longer applies");}
        else{
            StateRepairPolicy.require(fingerprint,damaged,AndroidApkInstaller.state(context).getInt("session",-1)>=0);
            StateRepairPolicy.selected(repairCandidates(context,root),BundledSeedPolicy.known(target)?target:ActivationTrust.SEED_ID,target);
            ActiveContent candidate=ActivationTrust.SEED_ID.equals(target)?ContentBootstrap.prepareRecoverySeed(context,root):verified(context,root,target,false);
            BackupCompatibility.verify(context,candidate);
            StateRepairPolicy.require(fingerprint,damagedState(root),AndroidApkInstaller.state(context).getInt("session",-1)>=0);
            commit(root,target,null);
        }
        ActiveContent active=verified(context,root,target,false);BackupCompatibility.verify(context,active);
        if(ActivationTrust.SEED_ID.equals(target))ContentBootstrap.mark(context);
        DataJournal.finishStateRepair(context,intent,active);return active;
    }
    static ActiveContent resumeStateRepair(Context context,File root)throws Exception {
        ContentMutations.requireWriter();JSONObject intent=DataJournal.stateRepair(context);
        return intent==null?null:completeStateRepair(context,root,intent);
    }
    static final class RepairOptions {
        final long revision;
        final String fingerprint;
        final Map<String,String> labels;
        RepairOptions(long revision,String fingerprint,Map<String,String> labels){this.revision=revision;this.fingerprint=fingerprint;this.labels=Collections.unmodifiableMap(new LinkedHashMap<>(labels));}
    }
    static RepairOptions repairOptions(Context context,File root)throws Exception {
        ContentMutations.requireWriter();
        String fingerprint=damagedState(root);
        Map<String,String> labels=new LinkedHashMap<>();
        if(fingerprint!=null){
            for(String id:new TreeSet<>(repairCandidates(context,root))){
                ActiveContent a=verified(context,root,id,false);
                labels.put(id,"Карты: "+a.versions.get("maps")+" · POI: "+a.versions.get("poi")+" · Инфоцентр: "+a.versions.get("infocenter")+"\n"+id);
            }
        }
        return new RepairOptions(ContentMutations.revision(),fingerprint,labels);
    }
    static void restoreBundled(Context context,File root,RepairOptions options,String choice)throws Exception {
        long expectedRevision=options.revision;
        ContentMutations.requireWriter();
        if(expectedRevision!=ContentMutations.revision())throw new IOException("Stale recovery request");
        JSONObject pending=DataJournal.stateRepair(context);
        if(pending!=null){
            String requested=choice==null?ActivationTrust.SEED_ID:choice;
            if(!requested.equals(pending.getString("target"))){
                String damaged=damagedState(root);
                if(!ActivationTrust.SEED_ID.equals(requested)||!BundledSeedPolicy.known(pending.getString("target"))||!Objects.equals(options.fingerprint,damaged)||!repairCandidates(context,root).isEmpty())throw new IOException("Another recovery is pending");
                StateRepairPolicy.require(pending.getString("fingerprint"),damaged,AndroidApkInstaller.state(context).getInt("session",-1)>=0);
                pending=DataJournal.supersedeHistoricalStateRepair(context,damaged,requested);
            }
            completeStateRepair(context,root,pending);return;
        }
        String damaged=damagedState(root);
        if(!Objects.equals(options.fingerprint,damaged))throw new IOException("Recovery state changed");
        if(damaged!=null){
            StateRepairPolicy.require(damaged,damaged,AndroidApkInstaller.state(context).getInt("session",-1)>=0);
            Set<String> candidates=repairCandidates(context,root);
            if(!candidates.equals(options.labels.keySet()))throw new IOException("Recovery options changed");
            String target=StateRepairPolicy.selected(candidates,ActivationTrust.SEED_ID,choice);
            completeStateRepair(context,root,DataJournal.beginStateRepair(context,damaged,target));return;
        }
        String[] before=state(root);
        EmergencyRecoveryPolicy.require(expectedRevision,ContentMutations.revision(),AndroidApkInstaller.state(context).getInt("session",-1)>=0,
            usable(context,root,before[0],false),usable(context,root,before[1],true),ContentLeases.pinned(ActivationTrust.SEED_ID));
        DataJournal.beginEmergency(context,ActivationTrust.SEED_ID,before);
        ActiveContent seed=ContentBootstrap.prepareRecoverySeed(context,root);
        BackupCompatibility.verify(context,seed);
        commit(root,seed.id,null);
        ContentBootstrap.mark(context);
        DataJournal.reconcileEmergency(context,verified(context,root,seed.id,false));
    }
    static ActiveContent resumeBundled(Context context,File root)throws Exception {
        ContentMutations.requireWriter();
        String[] before=DataJournal.emergencyBefore(context);if(before==null)return null;
        String target=DataJournal.emergencyTarget(context);
        String[] current=state(root);
        if(target.equals(current[0])&&current[1]==null)return null;
        if(!Arrays.equals(before,current)||AndroidApkInstaller.state(context).getInt("session",-1)>=0)return null;
        ActiveContent seed;
        try{seed=verified(context,root,target,false);BackupCompatibility.verify(context,seed);}
        catch(Exception unavailable){return null;}
        if(!target.equals(current[0])&&usable(context,root,current[0],false))return null;
        if(!target.equals(current[1])&&usable(context,root,current[1],true))return null;
        commit(root,seed.id,null);if(ActivationTrust.SEED_ID.equals(seed.id))ContentBootstrap.mark(context);
        DataJournal.reconcileEmergency(context,seed);return seed;
    }
    static void rollback(Context context,File root) throws Exception {
        ContentMutations.requireWriter();
        {String[] s=state(root);if(s[1]==null)throw new IOException("No backup");verified(context,root,s[1],false);commit(root,s[1],s[0]);}
    }

    static int prune(Context context,File root,boolean dropBackup) throws Exception {
        ContentMutations.requireWriter();
        {String[] s=state(root);if(s[0]==null)throw new IOException("Not initialized");verified(context,root,s[0],false);
            if(dropBackup&&s[1]!=null){commit(root,s[0],null);s[1]=null;}
            File gens=GenerationFiles.child(root,"generations");File[] files=gens.listFiles();if(files==null)throw new IOException("Cannot list generations");int n=0;
            for(File f:files){String id=f.getName();if(!GenerationFiles.id(id)||id.equals(s[0])||id.equals(s[1])||ContentLeases.pinned(id))continue;if(!safeTree(gens,id))continue;removeTree(gens,id);n++;}syncDir(gens);return n;
        }
    }
    static ActiveContent verified(Context context,File root,String id,boolean recovered)throws Exception {
        ActiveContent a=ActiveContent.read(root,id,recovered);
        if(ActivationTrust.isSeed(id))ContentBootstrap.verifySeed(context,a);
        else ActivationTrust.read(a.directory,id,(raw,sig)->ReleaseManifestTrust.authenticate(context,raw,sig));
        return a;
    }
    static boolean safeTree(File root,String path) {
        try{
            File f=GenerationFiles.child(root,path);
            if(OsConstants.S_ISLNK(Os.lstat(f.getPath()).st_mode))return false;
            if(f.isDirectory()){String[] children=f.list();if(children==null)return false;for(String name:children)if(!safeTree(root,path+"/"+name))return false;return true;}
            return f.isFile();
        }catch(Exception invalid){return false;}
    }
    static void removeTree(File root,String path) throws IOException {
        File f=GenerationFiles.child(root,path);if(f.isDirectory()){String[] children=f.list();if(children==null)throw new IOException("Cannot list directory");for(String name:children)removeTree(root,path+"/"+name);}if(!f.delete())throw new IOException("Cannot delete "+path);
    }
}
