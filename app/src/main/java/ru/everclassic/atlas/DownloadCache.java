package ru.everclassic.atlas;

import java.io.*;
import java.security.*;

final class DownloadCache {
    static File directory(File cache,String component,String hash)throws IOException {
        if(!component.matches("app|maps|poi|infocenter")||!GenerationFiles.hash(hash))throw new IOException("Invalid cache key");
        File root=GenerationFiles.child(cache,"atlas-release-assets");
        if(!root.isDirectory()&&!root.mkdir()&&!root.isDirectory())throw new IOException("Cannot create asset cache");
        File dir=GenerationFiles.child(root,component+"-"+hash);
        if(!dir.isDirectory()&&!dir.mkdir()&&!dir.isDirectory())throw new IOException("Cannot create asset directory");
        return dir;
    }
    static File location(File cache,String component,String hash,String name)throws IOException {
        if(!component.matches("app|maps|poi|infocenter")||!GenerationFiles.hash(hash))throw new IOException("Invalid cache key");
        return GenerationFiles.child(cache,"atlas-release-assets/"+component+"-"+hash+"/"+ReleaseManifest.segment(name));
    }
    static boolean valid(File file,long size,String hash,ReleaseNetwork.Cancel cancel)throws Exception {
        if(!file.equals(file.getCanonicalFile())||!file.isFile()||file.length()!=size)return false;
        MessageDigest md=MessageDigest.getInstance("SHA-256");long count=0;
        try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){ReleaseNetwork.check(cancel);if(n>size-count)return false;count+=n;md.update(b,0,n);}}
        StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        return count==size&&hash.equals(s.toString());
    }
    static File copy(File source,File dir,String name,long size,String hash,ReleaseNetwork.Cancel cancel)throws Exception {
        File dest=GenerationFiles.child(dir,name);if(dest.exists())throw new IOException("Destination exists");
        File temp=File.createTempFile(".download-",".part",dir);
        try{
            try(InputStream in=new FileInputStream(source);FileOutputStream out=new FileOutputStream(temp)){byte[] b=new byte[65536];int n;long count=0;while((n=in.read(b))!=-1){ReleaseNetwork.check(cancel);if(n>size-count)throw new IOException("Invalid cached size");out.write(b,0,n);count+=n;}out.getFD().sync();}
            if(!valid(temp,size,hash,cancel))throw new IOException("Invalid cached asset");
            ReleaseNetwork.check(cancel);if(!temp.renameTo(dest))throw new IOException("Cannot publish cached asset");return dest;
        }finally{temp.delete();}
    }
    static final long LIMIT=512L*1024*1024;
    static long maintain(File cache,java.util.Set<String> retained)throws IOException {
        File root=GenerationFiles.child(cache,"atlas-release-assets");
        if(!root.exists())return 0;
        File[] dirs=root.listFiles();if(dirs==null)throw new IOException("Cannot list asset cache");
        long total=0;
        for(File dir:dirs){
            if(!dir.getName().matches("(app|maps|poi|infocenter)-[0-9a-f]{64}")||!dir.equals(dir.getCanonicalFile())||!dir.isDirectory())continue;
            File[] files=dir.listFiles();if(files==null)throw new IOException("Cannot list asset directory");
            for(File f:files){
                if(!f.equals(f.getCanonicalFile())||!f.isFile())continue;
                boolean partial=f.getName().matches("\\.download-.*\\.part");
                boolean asset=f.getName().matches("[A-Za-z0-9_.-]+\\.(zip|apk)");
                if((partial||(!retained.contains(dir.getName())&&asset))&&f.delete())continue;
                if(Long.MAX_VALUE-total<f.length())throw new IOException("Asset cache size overflow");
                total+=f.length();
            }
            dir.delete();
        }
        return total;
    }
    static boolean fits(long occupied,long incoming,long available,long reserve){
        return occupied>=0&&incoming>=0&&available>=0&&reserve>=0&&occupied<=LIMIT&&incoming<=LIMIT-occupied&&reserve<=available&&incoming<=available-reserve;
    }
    private DownloadCache(){}
}
