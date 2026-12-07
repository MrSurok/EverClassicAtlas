package ru.everclassic.atlas;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.BitmapFactory;
import android.util.Log;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;


final class ActiveContent {
    private static final Set<String> COMPONENTS=new HashSet<>(Arrays.asList("maps","poi","infocenter"));
    final String id;
    final File directory, database;
    final Map<String,String> versions;
    final boolean recovered;
    private final Map<String,String> hashes;
    private ActiveContent(String id,File dir,File db,Map<String,String> versions,Map<String,String> hashes,boolean recovered){
        this.id=id;directory=dir;database=db;this.versions=Collections.unmodifiableMap(versions);this.hashes=Collections.unmodifiableMap(hashes);this.recovered=recovered;
    }
    static JSONObject json(File f) throws Exception {return new JSONObject(new String(GenerationFiles.readSmall(f,1024*1024),StandardCharsets.UTF_8));}
    private static Set<String> keys(JSONObject o){Set<String> out=new HashSet<>();Iterator<String> it=o.keys();while(it.hasNext())out.add(it.next());return out;}
    private static String string(JSONObject o,String k) throws Exception {Object v=o.get(k);if(!(v instanceof String))throw new IOException("Invalid string: "+k);return (String)v;}
    static ActiveContent read(File root,String id,boolean recovered) throws Exception {
        if(!GenerationFiles.id(id))throw new IOException("Invalid generation ID");
        File dir=GenerationFiles.child(root,"generations/"+id);
        if(!dir.isDirectory())throw new IOException("Missing generation");
        JSONObject m=json(GenerationFiles.file(dir,"generation.json"));
        if(!id.equals(string(m,"id")))throw new IOException("Generation ID mismatch");
        File dbFile=GenerationFiles.file(dir,"atlas_content.sqlite");GenerationFiles.verify(dbFile,string(m,"database_sha256"));
        JSONObject v=m.getJSONObject("versions");if(!keys(v).equals(COMPONENTS))throw new IOException("Invalid component set");
        Map<String,String> versions=new HashMap<>();for(String c:COMPONENTS){String s=string(v,c);if(!s.matches("[0-9]+\\.[0-9]+\\.[0-9]+"))throw new IOException("Invalid version");versions.put(c,s);}
        JSONObject graphics=m.getJSONObject("graphics");Map<String,String> hashes=new HashMap<>();
        for(String path:keys(graphics)){if(!GenerationFiles.graphic(path))throw new IOException("Invalid graphic path");String hash=string(graphics,path);if(!GenerationFiles.hash(hash))throw new IOException("Invalid graphic checksum");hashes.put(path,hash);}
        Set<String> seen=new HashSet<>();
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(dbFile.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
            if(db.getVersion()!=1)throw new IOException("Unsupported content schema");
            try(Cursor q=db.rawQuery("PRAGMA quick_check",null)){if(!q.moveToFirst()||!"ok".equals(q.getString(0))||q.moveToNext())throw new IOException("SQLite quick_check failed");}
            try(Cursor q=db.rawQuery("PRAGMA foreign_key_check",null)){if(q.moveToFirst())throw new IOException("SQLite foreign key check failed");}
            try(Cursor q=db.rawQuery("SELECT count(*) FROM runtime_catalog",null)){if(!q.moveToFirst()||q.getInt(0)==0)throw new IOException("Empty catalog");}
            try(Cursor q=db.rawQuery("SELECT DISTINCT png_path,width,height FROM runtime_resource",null)){
                while(q.moveToNext()){
                    String path=q.getString(0);
                    if(HdSeedResources.replaced(id,path)){if(hashes.containsKey(path)||GenerationFiles.child(dir,path).exists())throw new IOException("Replaced raster present");continue;}
                    if(!GenerationFiles.graphic(path)||!hashes.containsKey(path))throw new IOException("Resource missing from generation manifest");
                    File f=GenerationFiles.file(dir,path);if(seen.add(path))GenerationFiles.verify(f,hashes.get(path));
                    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);
                    if(o.outWidth!=q.getInt(1)||o.outHeight!=q.getInt(2)||!"image/png".equals(o.outMimeType))throw new IOException("Invalid image dimensions or type: "+path);
                }
            }
        }
        if(seen.isEmpty()||!seen.equals(hashes.keySet()))throw new IOException("Resource set mismatch");
        return new ActiveContent(id,dir,dbFile,versions,hashes,recovered);
    }
    static ActiveContent open(File root) throws Exception {
        File state=GenerationFiles.child(root,"state.json");if(!state.exists())return null;
        JSONObject s=json(GenerationFiles.file(root,"state.json"));
        if(!keys(s).equals(new HashSet<>(Arrays.asList("active","previous"))))throw new IOException("Invalid state fields");
        String active=string(s,"active");String previous=s.isNull("previous")?null:string(s,"previous");
        if(!GenerationFiles.id(active)||previous!=null&&(!GenerationFiles.id(previous)||previous.equals(active)))throw new IOException("Invalid state IDs");
        try{return read(root,active,false);}catch(Exception failed){
            if(previous==null)throw failed;
            Log.w("Atlas","Active generation invalid; opening previous read-only",failed);
            try{return read(root,previous,true);}catch(Exception backup){failed.addSuppressed(backup);throw failed;}
        }
    }
    InputStream graphic(String path) throws IOException {
        if(!GenerationFiles.graphic(path)||!hashes.containsKey(path))throw new IOException("Graphic not in pinned generation");
        return new FileInputStream(GenerationFiles.file(directory,path));
    }
}
