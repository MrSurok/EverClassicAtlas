package ru.everclassic.atlas;
import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.*;

final class AndroidApkVerifier {
 static void verify(Context context,ReleaseNetwork.Fetched release,File apk,ReleaseNetwork.Cancel cancel)throws Exception {
  ReleaseManifest.Component expected=release.manifest.components.get("app");
  if(!apk.isFile()||!apk.getName().equals(expected.full.file)||!apk.getCanonicalFile().equals(apk.getAbsoluteFile()))throw new GeneralSecurityException("Invalid APK path");
  MessageDigest digest=MessageDigest.getInstance("SHA-256");long count=0;
  try(InputStream in=new FileInputStream(apk)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){ReleaseNetwork.check(cancel);if(n>expected.full.bytes-count)throw new GeneralSecurityException("APK size mismatch");count+=n;digest.update(buf,0,n);}}
  if(count!=expected.full.bytes||!expected.full.sha256.equals(hex(digest.digest())))throw new GeneralSecurityException("APK digest mismatch");
  PackageManager pm=context.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
  PackageInfo installed=pm.getPackageInfo(context.getPackageName(),flags),candidate=pm.getPackageArchiveInfo(apk.getAbsolutePath(),flags);
  int candidateMin=Build.VERSION.SDK_INT>=24?minimumApi(candidate):LegacyApkMinSdk.read(apk);
  ApkIdentity.verify(metadata(installed,Build.VERSION.SDK_INT>=24?minimumApi(installed):23),metadata(candidate,candidateMin),expected,Build.VERSION.SDK_INT);ReleaseNetwork.check(cancel);
 }
 private static int minimumApi(PackageInfo info)throws GeneralSecurityException {
  if(Build.VERSION.SDK_INT<24||info==null||info.applicationInfo==null)throw new GeneralSecurityException("APK minimum SDK unavailable");
  return info.applicationInfo.minSdkVersion;
 }
 private static ApkIdentity.Metadata metadata(PackageInfo info,int minApi)throws GeneralSecurityException {
  if(info==null||info.applicationInfo==null)throw new GeneralSecurityException("APK metadata unavailable");
  Signature[] signatures=Build.VERSION.SDK_INT>=28?(info.signingInfo==null?null:info.signingInfo.getApkContentsSigners()):info.signatures;
  Set<String> signers=new HashSet<>();if(signatures!=null)for(Signature s:signatures)signers.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));
  return new ApkIdentity.Metadata(info.packageName,info.versionName,Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode,minApi,signers);
 }
 private static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
 private AndroidApkVerifier(){}
}
