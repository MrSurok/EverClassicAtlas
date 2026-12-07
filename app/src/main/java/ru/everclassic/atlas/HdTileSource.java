package ru.everclassic.atlas;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads one immutable HD package. All methods involving I/O belong on a worker thread. */
public final class HdTileSource {
    public interface Opener { InputStream open(String relativePath) throws IOException; }
    private static final int MAX_MANIFEST = 256 * 1024;
    private static final int MAX_PNG = 2 * 1024 * 1024;
    private final Opener opener;
    public final HdTileManifest manifest;
    private HdTileSource(Opener opener,HdTileManifest manifest) {
        this.opener=opener; this.manifest=manifest;
    }
    public static HdTileSource open(Opener opener, boolean approvedOnly) throws IOException {
        byte[] bytes=read(opener,"manifest.json",MAX_MANIFEST);
        try(JsonReader reader=new JsonReader(new InputStreamReader(new java.io.ByteArrayInputStream(bytes),
                StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)))) {
            reader.setLenient(false);
            Object root=value(reader,0);
            if(!(root instanceof Map)||reader.peek()!=JsonToken.END_DOCUMENT) throw new IOException("Invalid HD JSON root");
            return new HdTileSource(opener,new HdTileManifest((Map<?,?>)root,approvedOnly));
        } catch(IllegalArgumentException|IllegalStateException ex) {
            throw new IOException("Invalid HD manifest",ex);
        }
    }
    private static Object value(JsonReader r,int depth) throws IOException {
        if(depth>12) throw new IOException("HD JSON nesting");
        switch(r.peek()) {
            case BEGIN_OBJECT:
                Map<String,Object> m=new LinkedHashMap<>();
                r.beginObject();
                while(r.hasNext()){
                    String key=r.nextName();
                    if(m.containsKey(key)||m.size()>=128) throw new IOException("Duplicate or excess JSON key");
                    m.put(key,value(r,depth+1));
                }
                r.endObject();return m;
            case BEGIN_ARRAY:
                List<Object> a=new ArrayList<>();
                r.beginArray();
                while(r.hasNext()){
                    if(a.size()>=128) throw new IOException("HD JSON array limit");
                    a.add(value(r,depth+1));
                }
                r.endArray();return a;
            case STRING:return r.nextString();
            case NUMBER:
                String s=r.nextString();
                if(s.matches("-?(0|[1-9][0-9]*)")) return Long.valueOf(s);
                if(!s.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")) throw new IOException("Invalid JSON number");
                double n=Double.parseDouble(s);
                if(Double.isNaN(n)||Double.isInfinite(n)) throw new IOException("Nonfinite JSON number");
                return n;
            case BOOLEAN:return r.nextBoolean();
            case NULL:r.nextNull();return null;
            default:throw new IOException("Unexpected HD JSON token");
        }
    }
    private static byte[] read(Opener opener,String path,int cap) throws IOException {
        try(InputStream in=opener.open(path); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in==null) throw new IOException("Missing "+path);
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))!=-1){
                if(n==0){int one=in.read();if(one==-1)break;if(out.size()==cap)throw new IOException("HD file size limit");out.write(one);continue;}
                if(n>cap-out.size())throw new IOException("HD file size limit");
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    private static String hash(byte[] bytes) {
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(bytes);
            char[] hex="0123456789abcdef".toCharArray(), result=new char[digest.length*2];
            for(int i=0;i<digest.length;i++){int v=digest[i]&255;result[i*2]=hex[v>>>4];result[i*2+1]=hex[v&15];}
            return new String(result);
        }catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static int int32(byte[] b,int offset){
        return ((b[offset]&255)<<24)|((b[offset+1]&255)<<16)|((b[offset+2]&255)<<8)|(b[offset+3]&255);
    }
    public Bitmap decode(String path) throws IOException {
        HdTileManifest.Tile t=manifest.tiles.get(path);
        if(t==null)throw new IOException("Unknown HD tile");
        byte[] bytes=read(opener,t.path,MAX_PNG);
        if(!hash(bytes).equals(t.sha256))throw new IOException("HD tile hash mismatch");
        if(bytes.length<33||int32(bytes,0)!=0x89504e47||int32(bytes,4)!=0x0d0a1a0a||
           int32(bytes,8)!=13||int32(bytes,12)!=0x49484452||int32(bytes,16)!=t.width||
           int32(bytes,20)!=t.height||bytes[24]!=8||bytes[25]!=6)
            throw new IOException("Invalid HD RGBA PNG header");
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inScaled=false;opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(bitmap==null||bitmap.getWidth()!=t.width||bitmap.getHeight()!=t.height)
            throw new IOException("HD tile decode failed");
        return bitmap;
    }
}
