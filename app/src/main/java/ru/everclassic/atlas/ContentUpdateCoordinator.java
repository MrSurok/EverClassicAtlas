package ru.everclassic.atlas;

import android.content.Context;
import android.system.Os;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


final class ContentUpdateCoordinator {
    private static final ExecutorService cleanup=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"atlas-content-prune");t.setDaemon(true);return t;});

    static void scheduleCleanup(Context context){
        Context c=context.getApplicationContext();
        cleanup.execute(()->{try{prune(c,false);}catch(Exception e){android.util.Log.w("Atlas","Content cleanup deferred",e);}});
    }
    private interface Builder {

        void prepare(File stage,String id,ActiveContent base) throws Exception;
    }
    private static File root(Context c)throws IOException {
        File root=new File(c.getApplicationContext().getFilesDir(),"atlas_content");
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cannot create content root");
        return root;
    }
    private static String prepareAndActivate(Context context,ReleaseNetwork.Fetched release,Set<String> repair,Builder builder)throws Exception {
        String activated=ContentMutations.run(()->{
            File root=root(context);ActiveContent base=ContentBootstrap.ensure(context,root);
            if(base==null)throw new IOException("No managed baseline");
            DataJournal.requireResolved(context);
            String hash=ActiveContent.json(GenerationFiles.file(base.directory,"generation.json")).getString("database_sha256");
            File gens=GenerationFiles.child(root,"generations");
            String id=UUID.randomUUID().toString().replace("-","");
            String stageName=".update-"+id;
            File stage=GenerationFiles.child(gens,stageName), target=GenerationFiles.child(gens,id);
            if(target.exists()||!stage.mkdir())throw new IOException("Cannot create candidate stage");
            try {
                builder.prepare(stage,id,base);

                Os.rename(stage.getPath(),target.getPath());ContentActivator.syncDir(gens);
                DataJournal.begin(context,base,id,repair.isEmpty()?"install":"repair",ReleaseManifest.parse(release.signed));
                ContentActivator.activate(context,root,id,base.id,hash);
                try{DataJournal.reconcile(context,ContentActivator.verified(context,root,id,false));}catch(Exception e){android.util.Log.w("Atlas","Data journal recovery deferred",e);}
                return id;
            } finally {


                if(stage.exists())ContentActivator.removeTree(gens,stageName);
            }
        });
        scheduleCleanup(context);return activated;
    }


    static String installData(Context c,String expectedId,Map<String,File> archives,File privateDir,
            ReleaseNetwork.Fetched release,ReleaseNetwork.Cancel cancel,Set<String> repair)throws Exception {
        final Map<String,File> selected=Collections.unmodifiableMap(new LinkedHashMap<>(archives));
        final Set<String> confirmed=Collections.unmodifiableSet(new LinkedHashSet<>(repair));
        return prepareAndActivate(c,release,confirmed,(stage,id,base)->{
            ReleaseNetwork.check(cancel);
            if(!base.id.equals(expectedId))throw new IOException("Stale update plan");
            ReleaseNetwork.Auth auth=(raw,sig)->ReleaseManifestTrust.authenticate(c,raw,sig);
            SignedManifest authenticated=GenerationReceipts.Receipt.verify(release.signed.bytes(),release.signature(),auth).authenticate(auth);
            ReleaseHistoryStore.accept(root(c),authenticated);
            Map<String,GenerationReceipts.Receipt> local=ActivationTrust.isSeed(base.id)?Collections.emptyMap():ActivationTrust.read(base.directory,base.id,auth);
            Map<String,SignedManifest> receipts=new LinkedHashMap<>(GenerationReceipts.validate(base.versions,local,auth));
            GenerationReceipts.Receipt installedApp=AndroidApkRecovery.installedReceipt(c);
            if(installedApp!=null)receipts.put("app",installedApp.authenticate(auth));
            android.content.pm.PackageInfo pi=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
            Map<String,ReleaseManifest.Component> installed=BundledComponents.resolve(base.versions,pi.versionName,android.os.Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode,receipts);
            CompatibilityPlanner.Plan plan=new UpdateScreenModel(ReleaseManifest.parse(authenticated),installed,android.os.Build.VERSION.SDK_INT).plan(selected.keySet(),confirmed);
            ActivationTrust.exactPlan(plan,selected.keySet());
            GenerationCandidate.prepareWithReceipts(stage,id,base,selected,privateDir,release,auth,confirmed);
            ReleaseNetwork.check(cancel);
        });
    }
    static ContentActivator.RepairOptions repairOptions(Context c)throws Exception {
        return ContentMutations.run(()->ContentActivator.repairOptions(c,root(c)));
    }
    static void restoreBundled(Context c,ContentActivator.RepairOptions options,String choice)throws Exception {
        ContentMutations.run(()->{ContentActivator.restoreBundled(c,root(c),options,choice);return null;});
    }
    static void rollback(Context c,BackupSnapshot expected)throws Exception {ContentMutations.run(()->{
        File r=root(c);String[] before=ContentActivator.state(r);
        requireBackup(c,before,expected);
        ActiveContent from=ContentActivator.verified(c,r,before[0],false),to=ContentActivator.verified(c,r,before[1],false);
        BackupCompatibility.verify(c,to);
        DataJournal.reconcile(c,from);DataJournal.reconcileAutomatic(c,from);DataJournal.begin(c,from,to.id,"rollback",null);
        ContentActivator.rollback(c,r);
        try{DataJournal.reconcile(c,to);}catch(Exception e){android.util.Log.w("Atlas","Rollback journal recovery deferred",e);}
        return null;});scheduleCleanup(c);}
    static int prune(Context c,boolean dropBackup)throws Exception {
        return ContentMutations.run(()->{
            File root=root(c);DataJournal.requireResolved(c);if(AndroidApkInstaller.state(c).getInt("session",-1)>=0)throw new IOException("APK installation pending");int removed=ContentActivator.prune(c,root,dropBackup);
            File gens=GenerationFiles.child(root,"generations");File[] files=gens.listFiles();
            if(files==null)throw new IOException("Cannot list generations");
            for(File f:files)if(f.getName().matches("\\.update-[0-9a-f]{32}")){if(!ContentActivator.safeTree(gens,f.getName()))continue;ContentActivator.removeTree(gens,f.getName());removed++;}
            ContentActivator.syncDir(gens);return removed;
        });
    }
    static void resolveJournal(Context c,long revision)throws Exception {
        ContentMutations.run(()->{
            File r=root(c);String[] s=ContentActivator.state(r);
            RecoveryMaintenancePolicy.require(revision,ContentMutations.revision(),AndroidApkInstaller.state(c).getInt("session",-1)>=0,s[0]!=null);
            ActiveContent active=ContentActivator.verified(c,r,s[0],false);BackupCompatibility.verify(c,active);
            if(AndroidApkInstaller.state(c).getInt("session",-1)>=0)throw new IOException("APK installation pending");
            DataJournal.resolveExplicitly(c,active);ContentMutations.changed();return null;
        });
    }
    static int cleanDamaged(Context c,long revision)throws Exception {
        return ContentMutations.run(()->{
            File r=root(c);String[] s=ContentActivator.state(r);
            RecoveryMaintenancePolicy.require(revision,ContentMutations.revision(),AndroidApkInstaller.state(c).getInt("session",-1)>=0,s[0]!=null);
            DataJournal.requireResolved(c);ContentActivator.verified(c,r,s[0],false);
            File gens=GenerationFiles.child(r,"generations");File[] files=gens.listFiles();if(files==null)throw new IOException("Cannot list generations");int removed=0;
            for(File f:files){String id=f.getName();boolean damaged=false;
                if(!ContentActivator.safeTree(gens,id))continue;
                if(GenerationFiles.id(id)&&!id.equals(s[0])&&!id.equals(s[1])&&!ContentLeases.pinned(id)){
                    try{ActiveContent.read(r,id,false);}catch(IOException invalid){damaged=RecoveryMaintenancePolicy.confirmedDamage(invalid.getMessage());}catch(Exception uncertain){damaged=false;}
                }
                if(!RecoveryMaintenancePolicy.removable(id,s[0],s[1],ContentLeases.pinned(id),damaged))continue;
                ContentActivator.removeTree(gens,id);removed++;
            }
            ContentActivator.syncDir(gens);if(removed>0)ContentMutations.changed();return removed;
        });
    }
    static final class BackupSnapshot {
        final String active, previous;
        final Map<String,String> versions;
        final long bytes;
        final boolean pinned, compatible;
        BackupSnapshot(String active,String previous,Map<String,String> versions,long bytes,boolean pinned,boolean compatible){
            this.active=active;this.previous=previous;this.versions=Collections.unmodifiableMap(new LinkedHashMap<>(versions));this.bytes=bytes;this.pinned=pinned;this.compatible=compatible;
        }
    }
    static BackupSnapshot backup(Context c)throws Exception {
        return ContentMutations.run(()->{
            File r=root(c);String[] state=ContentActivator.state(r);
            if(state[1]==null)return new BackupSnapshot(state[0],null,Collections.emptyMap(),0,false,false);
            ActiveContent previous=ContentActivator.verified(c,r,state[1],false);
            boolean compatible;
            try{BackupCompatibility.verify(c,previous);compatible=true;}catch(Exception e){compatible=false;android.util.Log.w("Atlas","Backup compatibility",e);}
            return new BackupSnapshot(state[0],state[1],previous.versions,BackupFiles.bytes(previous.directory),ContentLeases.pinned(state[1]),compatible);
        });
    }
    private static void requireBackup(Context c,String[] state,BackupSnapshot expected)throws Exception {
        BackupFiles.requireSame(state[0],state[1],expected.active,expected.previous);
        if(AndroidApkInstaller.state(c).getInt("session",-1)>=0)throw new IOException("Resolve pending APK installation first");
    }
    static void dropBackup(Context c,BackupSnapshot expected)throws Exception {
        ContentMutations.run(()->{
            File r=root(c);String[] state=ContentActivator.state(r);requireBackup(c,state,expected);
            ActiveContent active=ContentActivator.verified(c,r,state[0],false);
            DataJournal.reconcile(c,active);DataJournal.reconcileAutomatic(c,active);
            DataJournal.requireResolved(c);
            if(ContentLeases.pinned(state[1]))throw new IOException("Backup is still in use");
            ContentActivator.prune(c,r,true);return null;
        });
    }
    private ContentUpdateCoordinator(){}
}
