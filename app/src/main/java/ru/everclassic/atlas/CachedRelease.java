package ru.everclassic.atlas;

import java.io.*;
import java.security.GeneralSecurityException;

final class CachedRelease {
    static void write(OutputStream output,byte[] raw,byte[] signature)throws IOException {
        if(raw.length<1||raw.length>SignedManifest.MAX_MANIFEST||signature.length<1||signature.length>SignedManifest.MAX_SIGNATURE)throw new IOException("Cache bounds");
        DataOutputStream out=new DataOutputStream(output);
        out.writeInt(0x41544331);out.writeInt(raw.length);out.write(raw);out.writeInt(signature.length);out.write(signature);out.flush();
    }
    private static byte[] readBytes(DataInputStream in,int max)throws IOException {
        int size=in.readInt();if(size<1||size>max)throw new IOException("Cache bounds");byte[] data=new byte[size];in.readFully(data);return data;
    }
    static ReleaseManifest read(InputStream input,ReleaseNetwork.Auth auth,ReleaseHistory history)throws Exception {return readFetched(input,auth,history).manifest;}
    static ReleaseNetwork.Fetched readFetched(InputStream input,ReleaseNetwork.Auth auth,ReleaseHistory history)throws Exception {
        if(history==null)throw new GeneralSecurityException("Missing trusted history");
        DataInputStream in=new DataInputStream(input);
        if(in.readInt()!=0x41544331)throw new IOException("Cache format");
        byte[] raw=readBytes(in,SignedManifest.MAX_MANIFEST),signature=readBytes(in,SignedManifest.MAX_SIGNATURE);
        if(in.read()!=-1)throw new IOException("Trailing cache data");
        SignedManifest signed=auth.verify(new ByteArrayInputStream(raw),new ByteArrayInputStream(signature));
        if(ReleaseHistory.accept(history,signed)!=history)throw new GeneralSecurityException("Cache not accepted by history");
        return ReleaseNetwork.restore(signed,signature);
    }
    private CachedRelease(){}
}
