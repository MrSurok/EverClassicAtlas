package ru.everclassic.atlas;
import java.security.GeneralSecurityException;
import java.util.*;

final class ApkIdentity {
 static final class Metadata {
  final String name,version; final long code; final int minApi; final Set<String> signers;
  Metadata(String n,String v,long c,int a,Set<String> s){name=n;version=v;code=c;minApi=a;signers=new HashSet<>(s);}
 }
 static void verify(Metadata installed,Metadata candidate,ReleaseManifest.Component expected,int deviceApi)throws GeneralSecurityException {
  if(!"ru.everclassic.atlas".equals(installed.name)||!installed.name.equals(candidate.name))throw new GeneralSecurityException("APK package mismatch");
  if(!expected.version.equals(candidate.version))throw new GeneralSecurityException("APK version mismatch");
  if(candidate.code!=expected.code||candidate.code<=installed.code)throw new GeneralSecurityException("APK versionCode mismatch or downgrade");
  if(candidate.minApi!=expected.api||candidate.minApi<23||candidate.minApi>deviceApi)throw new GeneralSecurityException("APK minimum API mismatch or unsupported");
  if(installed.signers.isEmpty()||!installed.signers.equals(candidate.signers))throw new GeneralSecurityException("APK signer mismatch");
 }
 private ApkIdentity(){}
}
