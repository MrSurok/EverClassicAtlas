package ru.everclassic.atlas;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.*;
import java.security.*;
import java.util.Locale;


final class AndroidApkInstaller {
 static final String PREFS="apk_install_pending", ACTION="ru.everclassic.atlas.APK_INSTALL_RESULT";
 static boolean permissionGranted(Context c){
  if(Build.VERSION.SDK_INT>=26)return c.getPackageManager().canRequestPackageInstalls();
  return Settings.Secure.getInt(c.getContentResolver(),Settings.Secure.INSTALL_NON_MARKET_APPS,0)==1;
 }
 static Intent permissionSettings(Context c){
  if(Build.VERSION.SDK_INT>=26)return new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+c.getPackageName()));
  return new Intent(Settings.ACTION_SECURITY_SETTINGS);
 }
 static SharedPreferences state(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
 static int submit(Context c,ReleaseNetwork.Fetched release,File apk,ReleaseNetwork.Cancel cancel)throws Exception {
  return submit(c,release,apk,cancel,-1,"");
 }
 static int submit(Context c,ReleaseNetwork.Fetched release,File apk,ReleaseNetwork.Cancel cancel,long revision)throws Exception {
  return submit(c,release,apk,cancel,revision,"");
 }
 static int submit(Context c,ReleaseNetwork.Fetched release,File apk,ReleaseNetwork.Cancel cancel,long revision,String continuation)throws Exception {
  return ContentMutations.run(()->{if(revision>=0&&revision!=ContentMutations.revision())throw new IOException("Stale update plan");return submitLocked(c,release,apk,cancel,continuation);});
 }
 private static int submitLocked(Context c,ReleaseNetwork.Fetched release,File apk,ReleaseNetwork.Cancel cancel,String continuation)throws Exception {
  ContentMutations.requireWriter();
  if(!permissionGranted(c))throw new SecurityException("Install permission required");
  SharedPreferences p=state(c);if(p.getInt("session",-1)>=0)throw new IllegalStateException("Previous install must be reconciled");
  ReleaseNetwork.Auth auth=(raw,sig)->ReleaseManifestTrust.authenticate(c,raw,sig);
  SignedManifest authenticated=auth.verify(new ByteArrayInputStream(release.signed.bytes()),new ByteArrayInputStream(release.signature()));
  ReleaseHistoryStore.requireCurrent(new File(c.getFilesDir(),"atlas_content"),authenticated);
  ApkStaging.requireOwned(c.getCacheDir(),apk);
  AndroidApkVerifier.verify(c,release,apk,cancel);
  ReleaseManifest.Component expected=release.manifest.components.get("app");
  PackageInstaller installer=c.getPackageManager().getPackageInstaller();
  PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
  params.setAppPackageName(c.getPackageName());params.setSize(expected.full.bytes);
  if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
  int id=installer.createSession(params);boolean committed=false,recorded=false;
  try(PackageInstaller.Session session=installer.openSession(id)){
   MessageDigest digest=MessageDigest.getInstance("SHA-256");long count=0;
   try(InputStream in=new FileInputStream(apk);OutputStream out=session.openWrite("base.apk",0,expected.full.bytes)){
    byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){ReleaseNetwork.check(cancel);if(n>expected.full.bytes-count)throw new IOException("APK changed during copy");out.write(buf,0,n);digest.update(buf,0,n);count+=n;}
    session.fsync(out);
   }
   StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
   if(count!=expected.full.bytes||!expected.full.sha256.equals(hex.toString()))throw new GeneralSecurityException("APK changed during copy");
   ReleaseNetwork.check(cancel);
   if(!p.edit().putInt("session",id).putString("journal_id",java.util.UUID.randomUUID().toString()).putLong("code",expected.code).putString("version",expected.version).putString("sha256",expected.full.sha256).putString("manifest",android.util.Base64.encodeToString(release.signed.bytes(),android.util.Base64.NO_WRAP)).putString("signature",android.util.Base64.encodeToString(release.signature(),android.util.Base64.NO_WRAP)).putString("continuation",continuation).putString("phase","submitted").commit())throw new IOException("Cannot persist install state");
   recorded=true;
   Intent callback=new Intent(c,ApkInstallResultReceiver.class).setAction(ACTION).setData(Uri.parse("atlas-install://session/"+id));
   int flags=PendingIntent.FLAG_UPDATE_CURRENT;if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
   session.commit(PendingIntent.getBroadcast(c,id,callback,flags).getIntentSender());committed=true;
   try{ApkStaging.remove(c.getCacheDir(),apk);}catch(IOException e){android.util.Log.w("Atlas","APK staging cleanup deferred",e);}
   return id;
  }finally{if(!committed){try{installer.abandonSession(id);}finally{if(recorded)p.edit().clear().commit();}}}
 }
 private AndroidApkInstaller(){}
}
