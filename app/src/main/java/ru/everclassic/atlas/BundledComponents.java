package ru.everclassic.atlas;
import java.util.*;

final class BundledComponents {
 static final String APP_NAME=BuildConfig.VERSION_NAME;
 static final int APP_CODE=BuildConfig.VERSION_CODE;

 static Map<String,ReleaseManifest.Component> resolve(Map<String,String> versions,String appName,long appCode,Map<String,SignedManifest> receipts){
  if(!versions.keySet().equals(new HashSet<>(GenerationReceipts.DATA))||!ReleaseManifest.NAMES.containsAll(receipts.keySet()))throw ReleaseManifest.bad("baseline components");
  Map<String,ReleaseManifest.Component> out=new LinkedHashMap<>();
  for(String n:ReleaseManifest.NAMES){boolean app=n.equals("app");String actual=app?appName:versions.get(n);SignedManifest signed=receipts.get(n);
   if(receipts.containsKey(n)) {if(signed==null)throw ReleaseManifest.bad("null receipt");ReleaseManifest.Component c=ReleaseManifest.parse(signed).components.get(n);if(!c.version.equals(actual)||app&&c.code!=appCode)throw ReleaseManifest.bad("receipt mismatch: "+n);out.put(n,c);}
   else if(app){if(!APP_NAME.equals(actual)||appCode!=APP_CODE)throw ReleaseManifest.bad("unrecognized bundled APK");out.put(n,ReleaseManifest.Component.bundled(n,APP_NAME,APP_CODE,23,null));}
   else {if(!ActivationTrust.knownBundledVersion(n,actual))throw ReleaseManifest.bad("missing data receipt: "+n);out.put(n,ReleaseManifest.Component.bundled(n,actual,0,0,"0.1.0".equals(actual)?"0.9.2":"0.9.3"));}
  }return Collections.unmodifiableMap(out);
 }
 private BundledComponents(){}
}
