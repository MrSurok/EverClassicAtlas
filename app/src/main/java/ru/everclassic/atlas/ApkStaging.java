package ru.everclassic.atlas;
import java.io.*;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

final class ApkStaging {
 static File root(File cache)throws IOException {
  File r=new File(cache.getCanonicalFile(),"atlas-apk-stage");
  if(!r.getCanonicalFile().equals(r)||(!r.isDirectory()&&!r.mkdir()))throw new IOException("Invalid APK cache root");return r;
 }
 private static final Set<File> initialized=new HashSet<>();

 static synchronized int initialize(File cache)throws IOException {
  File r=root(cache);if(initialized.contains(r))return 0;int removed=0;
  File[] dirs=r.listFiles();if(dirs==null)throw new IOException("Cannot list APK stages");
  for(File d:dirs){
   if(!d.getName().matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||!d.equals(d.getCanonicalFile())||!d.isDirectory())continue;
   File[] files=d.listFiles();if(files==null)continue;boolean safe=true;
   for(File f:files)if(!f.equals(f.getCanonicalFile())||!f.isFile()||!(f.getName().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,199}\\.apk")||f.getName().matches("\\.download-[0-9]+\\.part")))safe=false;
   if(!safe)continue;
   for(File f:files)if(!f.delete())throw new IOException("Cannot remove orphan APK file");
   if(!d.delete())throw new IOException("Cannot remove orphan APK stage");removed++;
  }
  initialized.add(r);return removed;
 }
 static synchronized File create(File cache)throws IOException {
  initialize(cache);
  File d=new File(root(cache),UUID.randomUUID().toString());if(!d.mkdir())throw new IOException("Cannot create APK stage");return d;
 }
 static void requireOwned(File cache,File apk)throws IOException {
  File a=apk.getAbsoluteFile(),d=a.getParentFile();
  if(d==null||!a.equals(a.getCanonicalFile())||!root(cache).equals(d.getParentFile())||!d.getName().matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||!a.getName().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,199}\\.apk")||!a.isFile())throw new IOException("APK outside owned staging");
 }
 static void remove(File cache,File apk)throws IOException {
  requireOwned(cache,apk);if(!apk.delete())throw new IOException("Cannot delete staged APK");if(!apk.getAbsoluteFile().getParentFile().delete())throw new IOException("Cannot remove stage directory");
 }
 private ApkStaging(){}
}
