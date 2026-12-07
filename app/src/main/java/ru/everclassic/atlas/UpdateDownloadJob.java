package ru.everclassic.atlas;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.SharedPreferences;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateDownloadJob extends JobService {
    private AtomicBoolean active;
    @Override public boolean onStartJob(JobParameters params){
        if(active!=null)return false;
        AtomicBoolean stopped=new AtomicBoolean();active=stopped;
        new Thread(()->{
            SharedPreferences prefs=getSharedPreferences("atlas_settings",MODE_PRIVATE);
            int scheduled=params.getExtras().getInt(AndroidUpdateScheduler.MODE,-1);
            String expected=params.getExtras().getString(AndroidUpdateScheduler.RELEASE,"");
            ReleaseNetwork.Cancel cancel=()->stopped.get()||UpdatePreferences.downloadMode(prefs.getInt(UpdatePreferences.DOWNLOAD_KEY,UpdatePreferences.DEFAULT_DOWNLOAD))!=scheduled;
            boolean complete=false;
            try{
                if(cancel.cancelled())complete=true;
                else if(AndroidApkInstaller.state(this).getInt("session",-1)<0){
                    AndroidUpdateScreen.Snapshot snapshot=AndroidUpdateScreen.cachedSnapshot(getApplicationContext(),cancel);
                    if(snapshot==null||(!expected.isEmpty()&&!expected.equals(ReleaseHistory.digest(snapshot.release.signed.bytes()))))complete=true;
                    else {
                        complete=AutoDownloadPolicy.selected(snapshot.model).isEmpty()||AndroidAutoDownload.prefetch(getApplicationContext(),snapshot,cancel);
                        if(!cancel.cancelled())AndroidUpdateStatus.changed(getApplicationContext());
                    }
                }
            }catch(java.security.GeneralSecurityException|IllegalArgumentException e){complete=true;android.util.Log.w("Atlas","Automatic download rejected",e);}
            catch(Exception e){android.util.Log.w("Atlas","Automatic download interrupted",e);}
            final boolean again=AutoDownloadPolicy.retry(stopped.get(),scheduled,UpdatePreferences.downloadMode(prefs.getInt(UpdatePreferences.DOWNLOAD_KEY,UpdatePreferences.DEFAULT_DOWNLOAD)),complete);
            new android.os.Handler(getMainLooper()).post(()->{if(active==stopped){active=null;if(!stopped.get())jobFinished(params,again);}});
        },"atlas-auto-download").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){if(active!=null){active.set(true);active=null;}return true;}
}
