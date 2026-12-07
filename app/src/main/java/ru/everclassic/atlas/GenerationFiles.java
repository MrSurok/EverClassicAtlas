package ru.everclassic.atlas;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;


final class GenerationFiles {
    private GenerationFiles() {}
    static boolean id(String s) { return s != null && s.matches("[0-9a-f]{32}"); }
    static boolean graphic(String s) { return s != null && s.matches("graphics/[0-9a-f]{64}\\.png"); }
    static boolean hash(String s) { return s != null && s.matches("[0-9a-f]{64}"); }
    static File child(File root, String path) throws IOException {
        if (path == null || path.isEmpty() || path.startsWith("/") || path.contains("\\")) throw new IOException("Invalid relative path");
        for (String part : path.split("/",-1)) if (part.isEmpty() || part.equals(".") || part.equals("..")) throw new IOException("Invalid path segment");
        File base=root.getCanonicalFile(), expected=new File(base,path);
        if (!expected.equals(expected.getCanonicalFile())) throw new IOException("Unexpected canonical path: "+path);
        return expected;
    }
    static File file(File root, String path) throws IOException {
        File f=child(root,path); if(!f.isFile())throw new IOException("Missing file: "+path); return f;
    }
    static String sha(File file) throws IOException {
        final MessageDigest md;
        try { md=MessageDigest.getInstance("SHA-256"); } catch(NoSuchAlgorithmException e){throw new IOException(e);}
        try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
        StringBuilder out=new StringBuilder(64); for(byte b:md.digest()) {int v=b&255;out.append(Character.forDigit(v>>>4,16)).append(Character.forDigit(v&15,16));} return out.toString();
    }
    static void verify(File file,String expected) throws IOException {
        if(!hash(expected)||!expected.equals(sha(file)))throw new IOException("Checksum mismatch: "+file.getName());
    }
    static byte[] readSmall(File f,int limit) throws IOException {
        if(f.length()>limit)throw new IOException("Metadata too large");
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()>limit-n)throw new IOException("Metadata too large");out.write(b,0,n);}return out.toByteArray();
        }
    }
}
