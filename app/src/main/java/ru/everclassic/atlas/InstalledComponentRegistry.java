package ru.everclassic.atlas;
import java.util.*;

final class InstalledComponentRegistry {
 static Map<String,ReleaseManifest.Component> resolve(Map<String,String> actualVersions,long actualAppCode,Map<String,SignedManifest> receipts){
  Set<String> names=new HashSet<>(ReleaseManifest.NAMES);if(!actualVersions.keySet().equals(names)||!receipts.keySet().equals(names))throw ReleaseManifest.bad("Missing installed metadata");Map<String,ReleaseManifest.Component> result=new LinkedHashMap<>();
  for(String n:ReleaseManifest.NAMES){SignedManifest s=receipts.get(n);if(s==null)throw ReleaseManifest.bad("Missing receipt: "+n);ReleaseManifest.Component c=ReleaseManifest.parse(s).components.get(n);if(!c.version.equals(actualVersions.get(n))||n.equals("app")&&c.code!=actualAppCode)throw ReleaseManifest.bad("Receipt does not match installed component: "+n);result.put(n,c);}return Collections.unmodifiableMap(result);
 }
 private InstalledComponentRegistry(){}
}
