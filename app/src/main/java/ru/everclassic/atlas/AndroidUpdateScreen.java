package ru.everclassic.atlas;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import java.io.*;
import java.util.*;


final class AndroidUpdateScreen {
    static final class Snapshot {
        final UpdateScreenModel model;
        final ReleaseNetwork.Fetched release;
        final String generation;
        final long revision;
        Snapshot(UpdateScreenModel model,ReleaseNetwork.Fetched release,String generation,long revision){
            this.model=model;this.release=release;this.generation=generation;this.revision=revision;
        }
    }
    interface Status {void update(String message);}
    static Snapshot check(Context context,ReleaseNetwork.Cancel cancel)throws Exception {
        Context c=context.getApplicationContext();
        File root=new File(c.getFilesDir(),"atlas_content");
        if(!root.isDirectory()&&!root.mkdirs()&&!root.isDirectory())throw new IOException("Cannot create content directory");
        ReleaseNetwork.Fetched release=AndroidReleaseLoader.fetch(c,root,cancel);
        return snapshot(c,release,cancel);
    }
    static Snapshot cachedSnapshot(Context context,ReleaseNetwork.Cancel cancel)throws Exception {
        ReleaseNetwork.Fetched release=AndroidReleaseCache.loadFetched(context);
        return release==null?null:snapshot(context.getApplicationContext(),release,cancel);
    }
    private static Snapshot snapshot(Context c,ReleaseNetwork.Fetched release,ReleaseNetwork.Cancel cancel)throws Exception {
        File root=new File(c.getFilesDir(),"atlas_content");
        return ContentMutations.run(()->{
            ReleaseNetwork.check(cancel);
            ReleaseHistoryStore.requireCurrent(root,release.signed);
            ActiveContent base=ContentBootstrap.ensure(c,root);
            if(base==null||base.recovered)throw new IOException("No verified active baseline");
            ReleaseNetwork.Auth auth=(raw,sig)->ReleaseManifestTrust.authenticate(c,raw,sig);
            Map<String,GenerationReceipts.Receipt> local=ActivationTrust.isSeed(base.id)?Collections.emptyMap():ActivationTrust.read(base.directory,base.id,auth);
            Map<String,SignedManifest> receipts=new LinkedHashMap<>(GenerationReceipts.validate(base.versions,local,auth));
            GenerationReceipts.Receipt app=AndroidApkRecovery.installedReceipt(c);
            if(app!=null)receipts.put("app",app.authenticate(auth));
            PackageInfo pi=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
            Map<String,ReleaseManifest.Component> installed=BundledComponents.resolve(base.versions,pi.versionName,Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode,receipts);
            ReleaseNetwork.check(cancel);
            return new Snapshot(new UpdateScreenModel(release.manifest,installed,Build.VERSION.SDK_INT),release,base.id,ContentMutations.revision());
        });
    }
    static String installData(Context context,Snapshot snapshot,Set<String> requested,ReleaseNetwork.Cancel cancel,Status status)throws Exception {
        Context c=context.getApplicationContext();
        CompatibilityPlanner.Plan plan=snapshot.model.selectedPlan(requested);
        if(plan.selected.isEmpty()||plan.apkFirst)throw new IOException("Data-only plan required");
        ReleaseNetwork.check(cancel);
        if(snapshot.revision!=ContentMutations.revision())throw new IOException("Stale update plan");
        File cache=c.getCacheDir().getCanonicalFile();
        File staging=GenerationFiles.child(cache,"atlas-data-update-"+UUID.randomUUID().toString());
        if(!staging.mkdir())throw new IOException("Cannot create private data stage");
        try{
            long required=CompatibilityPlanner.requiredSpace(snapshot.release.manifest,new LinkedHashSet<>(plan.selected));
            if(staging.getUsableSpace()<required)throw new IOException("Insufficient storage");
            Map<String,File> archives=new LinkedHashMap<>();
            for(String name:plan.selected){
                ReleaseNetwork.check(cancel);
                final long[] last={0};
                status.update("Загрузка: "+UpdateScreenModel.label(name));
                File archive=AndroidReleaseLoader.download(c,snapshot.release,name,staging,cancel,(received,total)->{
                    long now=android.os.SystemClock.elapsedRealtime();
                    if(now-last[0]>=250||received==total){last[0]=now;status.update("Загрузка: "+UpdateScreenModel.label(name)+" — "+(int)(100.0*received/total)+"%");}
                });
                archives.put(name,archive);
            }
            ReleaseNetwork.check(cancel);
            if(snapshot.revision!=ContentMutations.revision())throw new IOException("Stale update plan");
            status.update("Проверка и подготовка данных…");
            return ContentUpdateCoordinator.installData(c,snapshot.generation,archives,staging,snapshot.release,cancel,snapshot.model.repairs(requested));
        }finally{
            try{ContentActivator.removeTree(cache,staging.getName());}
            catch(IOException e){android.util.Log.w("Atlas","Data staging cleanup deferred",e);}
        }
    }
    static int installApk(Context context,Snapshot snapshot,Set<String> requested,ReleaseNetwork.Cancel cancel,Status status)throws Exception {
        Context c=context.getApplicationContext();
        CompatibilityPlanner.Plan plan=snapshot.model.selectedPlan(requested);
        if(!plan.apkFirst||!plan.selected.contains("app"))throw new IOException("APK-first plan required");
        if(!AndroidApkInstaller.permissionGranted(c))throw new SecurityException("Install permission required");
        if(snapshot.revision!=ContentMutations.revision())throw new IOException("Stale update plan");
        if(AndroidApkInstaller.state(c).getInt("session",-1)>=0)throw new IOException("Resolve previous install");
        long required=CompatibilityPlanner.requiredSpace(snapshot.release.manifest,Collections.singleton("app"),snapshot.release.manifest.components.get("app").full.bytes);
        if(c.getCacheDir().getUsableSpace()<required)throw new IOException("Insufficient storage");
        File apk=null;
        try{
            final long[] last={0};
            status.update("Загрузка APK…");
            apk=AndroidReleaseLoader.downloadApk(c,snapshot.release,cancel,(received,total)->{
                long now=android.os.SystemClock.elapsedRealtime();
                if(now-last[0]>=250||received==total){last[0]=now;status.update("Загрузка APK — "+(int)(100.0*received/total)+"%");}
            });
            ReleaseNetwork.check(cancel);
            status.update("Подготовка системной установки…");
            return AndroidApkInstaller.submit(c,snapshot.release,apk,cancel,snapshot.revision,UpdateContinuation.encode(plan.selected));
        }finally{
            if(apk!=null&&apk.exists())try{ApkStaging.remove(c.getCacheDir(),apk);}catch(IOException e){android.util.Log.w("Atlas","APK cleanup deferred",e);}
        }
    }
    private AndroidUpdateScreen(){}
}
