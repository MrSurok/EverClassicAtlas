package ru.everclassic.atlas;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.os.PersistableBundle;

final class AndroidUpdateScheduler {
    static final int JOB_ID=1603, DOWNLOAD_JOB_ID=1604;
    static final String RELEASE="release";
    static final String MODE="mode";
    static void reconcile(Context context){
        Context c=context.getApplicationContext();
        JobScheduler scheduler=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(scheduler==null)return;
        int mode=UpdatePreferences.checkMode(c.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE).getInt(UpdatePreferences.CHECK_KEY,UpdatePreferences.DEFAULT_CHECK));
        long period=UpdateSchedule.period(mode);
        if(period==0){scheduler.cancel(JOB_ID);return;}
        JobInfo existing=pendingJob(scheduler,JOB_ID);
        if(existing!=null&&existing.getIntervalMillis()==period&&existing.getExtras().getInt(MODE,-1)==mode)return;
        PersistableBundle extras=new PersistableBundle();extras.putInt(MODE,mode);
        JobInfo job=new JobInfo.Builder(JOB_ID,new ComponentName(c,UpdateCheckJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(period).setPersisted(true).setExtras(extras).build();
        if(scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("Atlas","Cannot schedule update check");
    }
    static synchronized void reconcileDownload(Context context,String digest){
        Context c=context.getApplicationContext();
        JobScheduler scheduler=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(scheduler==null)return;
        int mode=UpdatePreferences.downloadMode(c.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE).getInt(UpdatePreferences.DOWNLOAD_KEY,UpdatePreferences.DEFAULT_DOWNLOAD));
        if(mode==UpdatePreferences.DOWNLOAD_MANUAL){scheduler.cancel(DOWNLOAD_JOB_ID);return;}
        JobInfo existing=pendingJob(scheduler,DOWNLOAD_JOB_ID);
        if(existing!=null&&existing.getExtras().getInt(MODE,-1)==mode&&(digest==null||digest.equals(existing.getExtras().getString(RELEASE,""))))return;
        PersistableBundle extras=new PersistableBundle();extras.putInt(MODE,mode);extras.putString(RELEASE,digest==null?"":digest);
        JobInfo job=new JobInfo.Builder(DOWNLOAD_JOB_ID,new ComponentName(c,UpdateDownloadJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setBackoffCriteria(30*60*1000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).setExtras(extras).build();
        if(scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("Atlas","Cannot schedule automatic download");
    }
    private static JobInfo pendingJob(JobScheduler scheduler,int id){
        if(android.os.Build.VERSION.SDK_INT>=24)return scheduler.getPendingJob(id);
        for(JobInfo job:scheduler.getAllPendingJobs())if(job.getId()==id)return job;
        return null;
    }
    private AndroidUpdateScheduler(){}
}
