package ru.everclassic.atlas;
import android.system.Os;
import java.io.*;

final class ReleaseHistoryStore {
 static ReleaseHistory accept(File root,SignedManifest manifest)throws Exception {
  ContentMutations.requireWriter();File f=GenerationFiles.child(root,"release_history.bin");ReleaseHistory old=null;
  if(f.exists()){if(!f.isFile()||f.length()>4096)throw new IOException("Invalid release history");try(InputStream in=new FileInputStream(f)){old=ReleaseHistory.read(in);}}
  ReleaseHistory next=ReleaseHistory.accept(old,manifest);if(next==old)return old;
  File tmp=File.createTempFile(".release-history-",".tmp",root);try{try(FileOutputStream out=new FileOutputStream(tmp)){next.write(out);out.getFD().sync();}Os.rename(tmp.getPath(),f.getPath());ContentActivator.syncDir(root);}finally{tmp.delete();}return next;
 }
 static void requireCurrent(File root,SignedManifest signed)throws Exception {
  ContentMutations.requireWriter();File f=GenerationFiles.child(root,"release_history.bin");
  if(!f.isFile()||f.length()>4096)throw new IOException("Missing trusted release history");
  ReleaseHistory old;try(InputStream in=new FileInputStream(f)){old=ReleaseHistory.read(in);}
  if(ReleaseHistory.accept(old,signed)!=old)throw new IOException("Stale release");
 }
 private ReleaseHistoryStore(){}
}
