package ru.everclassic.atlas;

import android.content.res.AssetManager;
import android.graphics.BitmapFactory;
import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;

/** Blocking resource probes; invoke only on an existing background map worker. */
final class MapHierarchyResources implements MapHierarchyJson.Resources {
    private final AssetManager assets;
    private final ContentDb db;
    MapHierarchyResources(AssetManager assets,ContentDb db){this.assets=assets;this.db=db;}
    @Override public boolean artwork(String path,String expected,int width,int height)throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=assets.open(path)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}
        StringBuilder hex=new StringBuilder();for(byte v:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));
        if(!expected.equals(hex.toString()))return false;
        BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
        try(InputStream in=assets.open(path)){BitmapFactory.decodeStream(in,null,options);}
        return options.outWidth==width&&options.outHeight==height;
    }
    @Override public boolean game(String node,String map){
        return db!=null&&db.mapAvailable(node,db.canonicalMap(node,map));
    }
}
