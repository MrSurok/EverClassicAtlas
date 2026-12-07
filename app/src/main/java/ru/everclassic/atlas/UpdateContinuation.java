package ru.everclassic.atlas;
import java.util.*;
import java.security.MessageDigest;

final class UpdateContinuation {
 static String encode(Collection<String> selected){
  if(!ReleaseManifest.NAMES.containsAll(selected))throw new IllegalArgumentException("Unknown component");
  List<String> data=new ArrayList<>();for(String n:ReleaseManifest.NAMES)if(!n.equals("app")&&selected.contains(n))data.add(n);
  StringBuilder joined=new StringBuilder();for(String value:data){if(joined.length()>0)joined.append(",");joined.append(value);}return joined.toString();
 }
 static Set<String> restore(String saved,String digest,byte[] fresh,UpdateScreenModel model)throws Exception{
  Set<String> result=new LinkedHashSet<>();
  if(saved==null||saved.isEmpty()||!fingerprint(fresh).equals(digest))return result;
  if(!model.installed.get("app").version.equals(model.release.components.get("app").version)||model.installed.get("app").code!=model.release.components.get("app").code)return result;
  Set<String> names=new LinkedHashSet<>(Arrays.asList(saved.split(",",-1)));
  if(!encode(names).equals(saved))throw new IllegalArgumentException("Invalid saved selection");
  names.retainAll(model.available());
  if(!names.isEmpty()&&!model.plan(names).apkFirst)result.addAll(names);
  return result;
 }
 static String fingerprint(byte[] raw)throws Exception{
  StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(raw))s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
 }
 private UpdateContinuation(){}
}
