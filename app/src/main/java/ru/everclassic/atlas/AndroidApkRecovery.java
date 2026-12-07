package ru.everclassic.atlas;
import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import android.util.Base64;

final class AndroidApkRecovery {
 private static int confirmationId=-1;
 private static Intent confirmation;
 static synchronized void offer(int id,Intent intent){confirmationId=id;confirmation=intent==null?null:new Intent(intent);}
 static synchronized boolean available(int id){return confirmationId==id&&confirmation!=null;}
 static synchronized boolean confirm(Activity activity,int id){
  if(!available(id)||AndroidApkInstaller.state(activity).getInt("session",-1)!=id)return false;
  activity.startActivity(new Intent(confirmation));confirmation=null;confirmationId=-1;
  AndroidApkInstaller.state(activity).edit().putString("phase","confirmation_launched").commit();return true;
 }
 static synchronized ApkRecoveryPolicy.Decision inspect(Context c)throws Exception{
  SharedPreferences p=AndroidApkInstaller.state(c);int id=p.getInt("session",-1);
  if(id<0)return ApkRecoveryPolicy.Decision.NONE;
  PackageInfo installed=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
  long code=Build.VERSION.SDK_INT>=28?installed.getLongVersionCode():installed.versionCode;
  PackageInstaller installer=c.getPackageManager().getPackageInstaller();
  ApkRecoveryPolicy.Decision d=ApkRecoveryPolicy.decide(id,p.getLong("code",-1),p.getString("version",null),code,installed.versionName,p.getString("phase",""),installer.getSessionInfo(id)!=null,available(id));
  if(d==ApkRecoveryPolicy.Decision.INSTALLED){
   String raw=p.getString("manifest",null),sig=p.getString("signature",null);
   if(raw==null||sig==null)return ApkRecoveryPolicy.Decision.MISMATCH;
   SignedManifest signed=ReleaseManifestTrust.authenticate(c,new ByteArrayInputStream(Base64.decode(raw,Base64.NO_WRAP)),new ByteArrayInputStream(Base64.decode(sig,Base64.NO_WRAP)));
   ReleaseManifest.Component app=ReleaseManifest.parse(signed).components.get("app");
   if(app.code!=code||!app.version.equals(installed.versionName)||!app.full.sha256.equals(p.getString("sha256",null)))return ApkRecoveryPolicy.Decision.MISMATCH;
   if(!c.getSharedPreferences("apk_installed_receipt",Context.MODE_PRIVATE).edit().putString("manifest",raw).putString("signature",sig).putString("continuation",p.getString("continuation", "")).putString("continuation_digest",UpdateContinuation.fingerprint(signed.bytes())).commit())throw new IOException("Cannot persist app receipt");
   org.json.JSONObject details=new org.json.JSONObject();details.put("release",ReleaseManifest.parse(signed).release);details.put("version",app.version);details.put("versionCode",app.code);
   UpdateJournal.recordOnce(c,event(p),"APK","Установленная версия подтверждена: "+app.version,details);
   if(!p.edit().clear().commit())throw new IOException("Cannot clear pending install");
   offer(-1,null);
  }
  return d;
 }

 static synchronized GenerationReceipts.Receipt installedReceipt(Context c)throws Exception{
  ApkRecoveryPolicy.Decision decision=inspect(c);
  if(decision!=ApkRecoveryPolicy.Decision.NONE&&decision!=ApkRecoveryPolicy.Decision.INSTALLED)throw new IOException("Resolve pending APK installation before importing content: "+decision);
  return currentReceipt(c);
 }
 static synchronized GenerationReceipts.Receipt currentReceipt(Context c)throws Exception{
  SharedPreferences r=c.getSharedPreferences("apk_installed_receipt",Context.MODE_PRIVATE);
  String raw=r.getString("manifest",null),sig=r.getString("signature",null);
  if(raw==null&&sig==null)return null;
  if(raw==null||sig==null)throw new IOException("Incomplete APK receipt");
  ReleaseNetwork.Auth auth=(a,b)->ReleaseManifestTrust.authenticate(c,a,b);
  GenerationReceipts.Receipt receipt=GenerationReceipts.Receipt.verify(Base64.decode(raw,Base64.NO_WRAP),Base64.decode(sig,Base64.NO_WRAP),auth);
  ReleaseManifest.Component app=ReleaseManifest.parse(receipt.authenticate(auth)).components.get("app");
  PackageInfo pi=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
  long code=Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode;
  if(app.code!=code||!app.version.equals(pi.versionName)){
   if(BundledComponents.APP_NAME.equals(pi.versionName)&&BundledComponents.APP_CODE==code)return null;
   throw new IOException("Installed APK receipt mismatch");
  }
  return receipt;
 }

 static synchronized void discard(Context c)throws Exception{
  ApkRecoveryPolicy.Decision d=inspect(c);
  if(d!=ApkRecoveryPolicy.Decision.TERMINAL&&d!=ApkRecoveryPolicy.Decision.LOST&&d!=ApkRecoveryPolicy.Decision.RETRY_CONFIRMATION)throw new IllegalStateException("Install cannot be discarded in state "+d);
  SharedPreferences p=AndroidApkInstaller.state(c);int id=p.getInt("session",-1);
  PackageInstaller installer=c.getPackageManager().getPackageInstaller();if(installer.getSessionInfo(id)!=null)installer.abandonSession(id);
  org.json.JSONObject details=new org.json.JSONObject();details.put("version",p.getString("version",""));details.put("versionCode",p.getLong("code",-1));
  String phase=p.getString("phase","");
  UpdateJournal.recordOnce(c,event(p),"APK", "cancelled".equals(phase)?"Установка отменена Android":"failed".equals(phase)?"Ошибка установки Android":"Сессия сброшена пользователем: "+d,details);
  if(!p.edit().clear().commit())throw new IOException("Cannot clear pending install");offer(-1,null);
 }
 private static String event(SharedPreferences p){return "apk:"+p.getString("journal_id",p.getInt("session",-1)+":"+p.getLong("code",-1)+":"+p.getString("sha256",""));}
 private AndroidApkRecovery(){}
}
