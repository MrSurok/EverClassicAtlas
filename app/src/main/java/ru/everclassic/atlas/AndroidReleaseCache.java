package ru.everclassic.atlas;

import android.content.Context;
import android.system.Os;
import java.io.*;

final class AndroidReleaseCache {
    static void save(File root,ReleaseNetwork.Fetched release)throws Exception {
        ContentMutations.requireWriter();
        File destination=GenerationFiles.child(root,"release_cache.bin");
        File temp=File.createTempFile(".release-cache-",".tmp",root);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){CachedRelease.write(out,release.signed.bytes(),release.signature());out.getFD().sync();}
            Os.rename(temp.getPath(),destination.getPath());ContentActivator.syncDir(root);
        }finally{temp.delete();}
    }
    static ReleaseManifest load(Context context)throws Exception {ReleaseNetwork.Fetched fetched=loadFetched(context);return fetched==null?null:fetched.manifest;}
    static ReleaseNetwork.Fetched loadFetched(Context context)throws Exception {
        Context c=context.getApplicationContext();
        return ContentMutations.run(()->{
            File root=new File(c.getFilesDir(),"atlas_content");
            File cache=GenerationFiles.child(root,"release_cache.bin"),file=GenerationFiles.child(root,"release_history.bin");
            if(!cache.isFile()||!file.isFile())return null;
            if(file.length()>4096||cache.length()>12L+SignedManifest.MAX_MANIFEST+SignedManifest.MAX_SIGNATURE)throw new IOException("Cache bounds");
            ReleaseHistory history;try(InputStream in=new FileInputStream(file)){history=ReleaseHistory.read(in);}
            try(InputStream in=new FileInputStream(cache)){return CachedRelease.readFetched(in,(raw,sig)->ReleaseManifestTrust.authenticate(c,raw,sig),history);}
        });
    }
    private AndroidReleaseCache(){}
}
