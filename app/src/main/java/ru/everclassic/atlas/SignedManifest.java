package ru.everclassic.atlas;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.security.GeneralSecurityException;


final class SignedManifest {
    static final int MAX_MANIFEST=1048576, MAX_SIGNATURE=72, MAX_KEY=1024;
    private final byte[] raw;
    private SignedManifest(byte[] raw){this.raw=raw;}
    byte[] bytes(){return raw.clone();}
    String text(){return new String(raw,StandardCharsets.UTF_8);}
    static byte[] bounded(InputStream in,int limit)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];
        int n;while((n=in.read(b))!=-1){if(n==0)throw new IOException("No read progress");if(n>limit-out.size())throw new IOException("Input exceeds limit");out.write(b,0,n);}
        if(out.size()==0)throw new IOException("Empty input");return out.toByteArray();
    }
    static SignedManifest verify(InputStream manifest,InputStream signature,InputStream trustedKey)throws IOException,GeneralSecurityException {
        byte[] raw=bounded(manifest,MAX_MANIFEST),sig=bounded(signature,MAX_SIGNATURE),key=bounded(trustedKey,MAX_KEY);
        if(!ManifestVerifier.verify(raw,sig,key))throw new GeneralSecurityException("Invalid manifest signature");
        StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw));
        return new SignedManifest(raw);
    }
}
