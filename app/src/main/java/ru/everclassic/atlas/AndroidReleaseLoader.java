package ru.everclassic.atlas;
import android.content.Context;
import android.system.Os;
import java.io.File;
import java.io.IOException;

final class AndroidReleaseLoader {
 private static final java.util.concurrent.atomic.AtomicInteger manualDownloads=new java.util.concurrent.atomic.AtomicInteger();
 static ReleaseNetwork.Fetched fetch(Context context,File root,ReleaseNetwork.Cancel cancel)throws Exception {
  ReleaseNetwork.Fetched fetched=ReleaseNetwork.fetch(ReleaseNetwork::https,(raw,sig)->ReleaseManifestTrust.authenticate(context,raw,sig),signed->ContentMutations.run(()->{ReleaseNetwork.check(cancel);ReleaseHistoryStore.accept(root,signed);return null;}),cancel);
  ContentMutations.run(()->{ReleaseNetwork.check(cancel);ReleaseHistoryStore.accept(root,fetched.signed);AndroidReleaseCache.save(root,fetched);return null;});
  return fetched;
 }
 static File download(Context context,ReleaseNetwork.Fetched release,String component,File staging,ReleaseNetwork.Cancel cancel,ReleaseNetwork.Progress progress)throws Exception {
  if("app".equals(component))throw new IllegalArgumentException("Use downloadApk for application updates");
  manualDownloads.incrementAndGet();try{return cachedOrDownload(context,release,component,staging,cancel,progress);}finally{manualDownloads.decrementAndGet();}
 }
 static File downloadApk(Context context,ReleaseNetwork.Fetched release,ReleaseNetwork.Cancel cancel,ReleaseNetwork.Progress progress)throws Exception {
  File staging=ApkStaging.create(context.getCacheDir());
  File apk;manualDownloads.incrementAndGet();try{apk=cachedOrDownload(context,release,"app",staging,cancel,progress);}catch(Exception e){staging.delete();throw e;}finally{manualDownloads.decrementAndGet();}
  try{AndroidApkVerifier.verify(context,release,apk,cancel);return apk;}catch(Exception e){if(!apk.delete()&&apk.exists())e.addSuppressed(new java.io.IOException("Cannot remove rejected APK"));staging.delete();throw e;}
 }
 static synchronized boolean prefetch(Context context,ReleaseNetwork.Fetched release,String name,ReleaseNetwork.Cancel parent,ReleaseNetwork.Transport transport)throws Exception {
  ReleaseNetwork.Cancel cancel=()->parent.cancelled()||manualDownloads.get()>0;
  ReleaseManifest.Component c=release.manifest.components.get(name);
  java.util.Set<String> retained=new java.util.HashSet<>();
  for(java.util.Map.Entry<String,ReleaseManifest.Component> entry:release.manifest.components.entrySet())retained.add(entry.getKey()+"-"+entry.getValue().full.sha256);
  ReleaseNetwork.check(cancel);
  long occupied=maintainCurrent(context,release,retained,cancel);
  File dir=DownloadCache.directory(context.getCacheDir(),name,c.full.sha256);
  File file=GenerationFiles.child(dir,c.full.file);
  if(!DownloadCache.valid(file,c.full.bytes,c.full.sha256,cancel)){
   if(file.exists()&&!file.delete())throw new IOException("Cannot remove invalid cached asset");
   occupied=maintainCurrent(context,release,retained,cancel);
   if(!DownloadCache.fits(occupied,c.full.bytes,context.getCacheDir().getUsableSpace(),c.free))return false;
   dir=DownloadCache.directory(context.getCacheDir(),name,c.full.sha256);
   file=downloadAsset(release,name,dir,cancel,(received,total)->{},transport);
  }
  if("app".equals(name))try{AndroidApkVerifier.verify(context,release,file,cancel);}catch(java.io.InterruptedIOException e){throw e;}catch(Exception e){file.delete();throw e;}
  return true;
 }
 static synchronized java.util.Set<String> cachedComponents(Context context,ReleaseManifest manifest,ReleaseNetwork.Cancel cancel)throws Exception {
  java.util.Set<String> result=new java.util.LinkedHashSet<>();
  for(String name:ReleaseManifest.NAMES){
   ReleaseNetwork.check(cancel);
   ReleaseManifest.Asset a=manifest.components.get(name).full;
   try{if(DownloadCache.valid(DownloadCache.location(context.getCacheDir(),name,a.sha256,a.file),a.bytes,a.sha256,cancel))result.add(name);}
   catch(java.io.InterruptedIOException e){throw e;}catch(Exception ignored){}
  }
  return java.util.Collections.unmodifiableSet(result);
 }
 private static long maintainCurrent(Context context,ReleaseNetwork.Fetched release,java.util.Set<String> retained,ReleaseNetwork.Cancel cancel)throws Exception {
  return ContentMutations.run(()->{
   ReleaseNetwork.check(cancel);
   ReleaseHistoryStore.requireCurrent(new File(context.getFilesDir(),"atlas_content"),release.signed);
   return DownloadCache.maintain(context.getCacheDir(),retained);
  });
 }
 private static synchronized File cachedOrDownload(Context context,ReleaseNetwork.Fetched release,String name,File staging,ReleaseNetwork.Cancel cancel,ReleaseNetwork.Progress progress)throws Exception {
  ReleaseManifest.Component c=release.manifest.components.get(name);
  File dir=DownloadCache.directory(context.getCacheDir(),name,c.full.sha256);
  File file=GenerationFiles.child(dir,c.full.file);
  if(DownloadCache.valid(file,c.full.bytes,c.full.sha256,cancel)){
   File result=DownloadCache.copy(file,staging,c.full.file,c.full.bytes,c.full.sha256,cancel);progress.update(c.full.bytes,c.full.bytes);return result;
  }
  return downloadAsset(release,name,staging,cancel,progress,ReleaseNetwork::https);
 }
 private static File downloadAsset(ReleaseNetwork.Fetched release,String component,File staging,ReleaseNetwork.Cancel cancel,ReleaseNetwork.Progress progress,ReleaseNetwork.Transport transport)throws Exception {
  return ReleaseNetwork.download(release,component,staging,transport,(tmp,dest)->Os.link(tmp.getPath(),dest.getPath()),cancel,progress);
 }
 private AndroidReleaseLoader(){}
}
