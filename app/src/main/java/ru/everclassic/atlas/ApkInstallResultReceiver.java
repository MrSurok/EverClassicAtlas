package ru.everclassic.atlas;

import android.content.*;
import android.content.pm.PackageInstaller;
import android.net.Uri;


public final class ApkInstallResultReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent intent){
  if(!AndroidApkInstaller.ACTION.equals(intent.getAction()))return;
  SharedPreferences p=AndroidApkInstaller.state(c);int id=p.getInt("session",-1);
  if(id<0||!Uri.parse("atlas-install://session/"+id).equals(intent.getData())||intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1)!=id)return;
  int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
  if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
   Intent confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT);
   p.edit().putString("phase","confirmation_required").commit();
   AndroidApkRecovery.offer(id,confirm);
   return;
  }
  p.edit().putInt("status",status).putString("phase",status==PackageInstaller.STATUS_SUCCESS?"system_success":status==PackageInstaller.STATUS_FAILURE_ABORTED?"cancelled":"failed").commit();
 }
}
