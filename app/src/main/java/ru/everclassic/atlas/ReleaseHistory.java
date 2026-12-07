package ru.everclassic.atlas;
import java.io.*;
import java.security.*;
import java.util.*;

final class ReleaseHistory {
 final String release,hash; final Map<String,String> versions; final long appCode;
 private ReleaseHistory(String r,String h,Map<String,String> v,long c){release=r;hash=h;versions=Collections.unmodifiableMap(new LinkedHashMap<>(v));appCode=c;}
 static String digest(byte[] b) throws GeneralSecurityException {StringBuilder s=new StringBuilder();for(byte x:MessageDigest.getInstance("SHA-256").digest(b))s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
 static ReleaseHistory accept(ReleaseHistory old,SignedManifest signed) throws GeneralSecurityException {
  ReleaseManifest m=ReleaseManifest.parse(signed);String h=digest(signed.bytes());Map<String,String> v=new LinkedHashMap<>();for(String n:ReleaseManifest.NAMES)v.put(n,m.components.get(n).version);long code=m.components.get("app").code;
  if(old!=null){int cmp=ReleaseManifest.compare(m.release,old.release);if(cmp<0||cmp==0&&!h.equals(old.hash))throw new GeneralSecurityException("Stale or conflicting release");if(cmp==0)return old;for(String n:v.keySet())if(ReleaseManifest.compare(v.get(n),old.versions.get(n))<0)throw new GeneralSecurityException("Component regression: "+n);if(code<old.appCode||ReleaseManifest.compare(v.get("app"),old.versions.get("app"))>0&&code<=old.appCode)throw new GeneralSecurityException("APK code regression");}
  return new ReleaseHistory(m.release,h,v,code);
 }
 void write(OutputStream output)throws IOException {DataOutputStream o=new DataOutputStream(output);o.writeInt(0x41544831);o.writeUTF(release);o.writeUTF(hash);for(String n:ReleaseManifest.NAMES)o.writeUTF(versions.get(n));o.writeLong(appCode);o.flush();}
 static ReleaseHistory read(InputStream input)throws IOException {DataInputStream i=new DataInputStream(input);try{if(i.readInt()!=0x41544831)throw new IOException("History format");String r=ReleaseManifest.ver(i.readUTF()),h=ReleaseManifest.match(i.readUTF(),"[0-9a-f]{64}");Map<String,String> v=new LinkedHashMap<>();for(String n:ReleaseManifest.NAMES)v.put(n,ReleaseManifest.ver(i.readUTF()));long c=i.readLong();if(c<1||c>Integer.MAX_VALUE||i.read()!=-1)throw new IOException("History bounds");return new ReleaseHistory(r,h,v,c);}catch(IllegalArgumentException e){throw new IOException("Invalid history",e);}}
}
