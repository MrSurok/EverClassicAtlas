package ru.everclassic.atlas;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.SharedPreferences;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateCheckJob extends JobService {
    private AtomicBoolean active;
    @Override public boolean onStartJob(JobParameters params){
        if(active!=null)return false;
        AtomicBoolean stopped=new AtomicBoolean();active=stopped;
        new Thread(()->{
            boolean retry=false;
            SharedPreferences prefs=getSharedPreferences("atlas_settings",MODE_PRIVATE);
            int scheduled=params.getExtras().getInt(AndroidUpdateScheduler.MODE,-1);
            if(!UpdateCheckGate.acquire())retry=true;
            else try{
                ReleaseNetwork.Cancel cancel=()->stopped.get()||prefs.getInt(UpdatePreferences.CHECK_KEY,UpdatePreferences.DEFAULT_CHECK)!=scheduled;
                if(!cancel.cancelled()&&UpdateSchedule.eligible(scheduled,prefs.getInt(UpdatePreferences.CHECK_KEY,UpdatePreferences.DEFAULT_CHECK),prefs.getLong("updates_last_attempt",0),System.currentTimeMillis())){
                    if(AndroidApkInstaller.state(this).getInt("session",-1)>=0)retry=true;
                    else {
                        if(!prefs.edit().putLong("updates_last_attempt",System.currentTimeMillis()).commit())throw new java.io.IOException("Cannot save check time");
                        AndroidUpdateScreen.Snapshot snapshot=AndroidUpdateScreen.check(getApplicationContext(),cancel);
                        if(!cancel.cancelled()&&!prefs.edit().putLong("updates_last_success",System.currentTimeMillis()).commit())throw new java.io.IOException("Cannot save check result");
                        if(!cancel.cancelled()){
                            AndroidUpdateScheduler.reconcileDownload(getApplicationContext(),ReleaseHistory.digest(snapshot.release.signed.bytes()));
                            try{AndroidUpdateStatus.publish(getApplicationContext(),snapshot);}finally{AndroidUpdateStatus.changed(getApplicationContext());}
                        }
                    }
                }
            }catch(Exception e){android.util.Log.w("Atlas","Update check failed",e);}
            finally{UpdateCheckGate.release();}
            final boolean again=retry;
            new android.os.Handler(getMainLooper()).post(()->{if(active==stopped){active=null;if(!stopped.get())jobFinished(params,again);}});
        },"atlas-periodic-check").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){if(active!=null){active.set(true);active=null;}return true;}
}
