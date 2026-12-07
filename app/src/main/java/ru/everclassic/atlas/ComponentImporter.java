package ru.everclassic.atlas;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import java.io.*;
import java.util.*;


final class ComponentImporter {
 private static final int READ=SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS;
 private static String q(String s){return ComponentSqlite.q(s);}
 private static void require(boolean b,String m)throws IOException{ComponentSqlite.require(b,m);}
 static Map<String,String> schema(SQLiteDatabase db){Map<String,String> m=new TreeMap<>();try(Cursor c=db.rawQuery("SELECT name,sql FROM sqlite_master WHERE sql IS NOT NULL",null)){while(c.moveToNext())m.put(c.getString(0),c.getString(1));}return m;}
 static void valid(SQLiteDatabase db)throws Exception{
  try(Cursor c=db.rawQuery("PRAGMA integrity_check",null)){require(c.moveToFirst()&&"ok".equals(c.getString(0))&&!c.moveToNext(),"Integrity failure");}
  try(Cursor c=db.rawQuery("PRAGMA foreign_key_check",null)){require(!c.moveToFirst(),"Foreign key failure");}
 }
 static void dependencies(SQLiteDatabase db,ComponentPackage pkg)throws Exception{
  require(pkg.dependencies.keySet().equals(ComponentOwnership.dependencies(pkg.component,pkg.independent)),"Dependency coverage");
  for(Map.Entry<String,String> e:pkg.dependencies.entrySet())require(e.getValue().equals(ComponentSqlite.digest(db,e.getKey(),null)),"Dependency mismatch: "+e.getKey());
 }
 static void copyRows(SQLiteDatabase src,SQLiteDatabase dst,String t)throws Exception{
  String[] cols=ComponentSqlite.columns(dst,t);require(cols.length>0&&Arrays.equals(cols,ComponentSqlite.columns(src,t)),"Column mismatch: "+t);
  StringJoiner names=new StringJoiner(","),args=new StringJoiner(",");for(String c:cols){names.add(q(c));args.add("?");}
  try(Cursor c=src.rawQuery("SELECT "+names+" FROM "+q(t),null);SQLiteStatement s=dst.compileStatement("INSERT INTO "+q(t)+" ("+names+") VALUES ("+args+")")){
   while(c.moveToNext()){s.clearBindings();for(int i=0;i<cols.length;i++){int p=i+1;switch(c.getType(i)){case Cursor.FIELD_TYPE_NULL:s.bindNull(p);break;case Cursor.FIELD_TYPE_INTEGER:s.bindLong(p,c.getLong(i));break;case Cursor.FIELD_TYPE_FLOAT:s.bindDouble(p,c.getDouble(i));break;case Cursor.FIELD_TYPE_STRING:s.bindString(p,c.getString(i));break;case Cursor.FIELD_TYPE_BLOB:s.bindBlob(p,c.getBlob(i));break;default:throw new IOException("Unknown SQLite type");}}s.executeInsert();}
  }
 }
 static void noSidecars(File f)throws IOException{for(String suffix:new String[]{"-wal","-shm","-journal"})require(!new File(f.getPath()+suffix).exists(),"SQLite sidecar: "+suffix);}

 static File prepare(File base,ComponentPackage pkg,File stage,String trustedBaseSha)throws Exception{
  require(pkg.graphics.isEmpty()&&pkg.replacements.isEmpty()&&pkg.additions.isEmpty(),"Use coordinated graphics import");
  require(stage.isDirectory()&&stage.getCanonicalFile().equals(stage.getAbsoluteFile()),"Invalid stage");
  File candidate=new File(stage,"atlas_content.sqlite");require(!candidate.exists()&&!base.getCanonicalFile().equals(candidate.getCanonicalFile()),"Candidate already exists");
  noSidecars(base);noSidecars(candidate);noSidecars(pkg.payload);
  boolean ok=false,created=false;
  try(SQLiteDatabase b=SQLiteDatabase.openDatabase(base.getPath(),null,READ)){
   valid(b);ComponentSqlite.validate(b,pkg);
   require(stage.getUsableSpace()>=base.length()+pkg.payload.length()+16L*1024*1024,"Insufficient staging space");
   Map<String,String> originalSchema=schema(b);String kind=ComponentOwnership.kind(pkg.component);
   Map<String,String> search=new TreeMap<>();for(String k:Arrays.asList("node","poi","article"))if(!k.equals(kind))search.put(k,ComponentSqlite.digest(b,"runtime_search_document",k));
   try(InputStream in=new FileInputStream(base)){SeedCopy.copy(in,candidate,base.length(),trustedBaseSha);}created=true;
   try(SQLiteDatabase src=SQLiteDatabase.openDatabase(pkg.payload.getPath(),null,READ);SQLiteDatabase dst=SQLiteDatabase.openDatabase(candidate.getPath(),null,SQLiteDatabase.OPEN_READWRITE|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
    dst.disableWriteAheadLogging();dst.setForeignKeyConstraintsEnabled(false);
    dst.beginTransaction();try{
     RuntimeContentPolicy.clean(dst);dependencies(dst,pkg);
     for(String t:ComponentOwnership.tables(pkg.component)){dst.execSQL("DELETE FROM "+q(t));copyRows(src,dst,t);}
     dst.execSQL("DELETE FROM runtime_search_document WHERE kind=?",new Object[]{kind});copyRows(src,dst,"runtime_search_document");

     dst.execSQL("DELETE FROM runtime_search_fts");dst.execSQL("INSERT INTO runtime_search_fts(kind,doc_id,node_id,normalized_title,normalized_body) SELECT kind,doc_id,node_id,normalized_title,normalized_body FROM runtime_search_document");
     RuntimeContentPolicy.requireClean(dst);valid(dst);ContentRelations.verify(dst);dependencies(dst,pkg);require(originalSchema.equals(schema(dst)),"Schema changed");
     for(String t:ComponentOwnership.tables(pkg.component))require(ComponentSqlite.digest(src,t,null).equals(ComponentSqlite.digest(dst,t,null)),"Imported table mismatch: "+t);
     require(ComponentSqlite.digest(src,"runtime_search_document",kind).equals(ComponentSqlite.digest(dst,"runtime_search_document",kind)),"Imported search mismatch");
     for(Map.Entry<String,String> e:search.entrySet())require(e.getValue().equals(ComponentSqlite.digest(dst,"runtime_search_document",e.getKey())),"Unrelated search changed");
     dst.setTransactionSuccessful();
    }finally{dst.endTransaction();}
   }
   noSidecars(candidate);try(RandomAccessFile f=new RandomAccessFile(candidate,"rw")){f.getFD().sync();}
   ok=true;return candidate;
  }finally{if(created&&!ok){for(String suffix:new String[]{"-wal","-shm","-journal",""})new File(candidate.getPath()+suffix).delete();}}
 }
 private ComponentImporter(){}
}
