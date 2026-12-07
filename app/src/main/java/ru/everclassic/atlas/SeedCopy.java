package ru.everclassic.atlas;

import java.io.*;
import java.security.*;


final class SeedCopy {
    private SeedCopy() {}
    static void copy(InputStream in, File destination, long size, String expected) throws IOException {
        if(size<0 || !GenerationFiles.hash(expected))throw new IOException("Invalid seed metadata");
        if(!destination.createNewFile())throw new IOException("Seed destination already exists");
        boolean ok=false;
        try {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(FileOutputStream out=new FileOutputStream(destination)) {
                byte[] buffer=new byte[65536]; long count=0; int n;
                while((n=in.read(buffer))!=-1){if(n>size-count)throw new IOException("Seed asset exceeds size");out.write(buffer,0,n);digest.update(buffer,0,n);count+=n;}
                StringBuilder hex=new StringBuilder();for(byte b:digest.digest()){int v=b&255;hex.append(Character.forDigit(v>>>4,16)).append(Character.forDigit(v&15,16));}
                if(count!=size||!expected.equals(hex.toString()))throw new IOException("Seed asset checksum or size mismatch");
                out.getFD().sync();
            }
            ok=true;
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}finally{if(!ok)destination.delete();}
    }
}
