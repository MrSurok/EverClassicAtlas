package ru.everclassic.atlas;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

final class ComponentSqlite {
 static String q(String s){return "\""+s.replace("\"","\"\"")+"\"";}
 static void require(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
 static String[] columns(SQLiteDatabase db,String t){List<String> a=new ArrayList<>();try(Cursor c=db.rawQuery("PRAGMA table_info("+q(t)+")",null)){while(c.moveToNext())a.add(c.getString(1));}return a.toArray(new String[0]);}
 static String plain(String t,String[] columns){StringJoiner j=new StringJoiner(",");for(String c:columns)j.add(q(c));return "CREATE TABLE "+q(t)+" ("+j+")";}
 static void validate(SQLiteDatabase base,ComponentPackage pkg)throws Exception{
  Set<String> expected=new TreeSet<>(ComponentOwnership.tables(pkg.component));expected.add("runtime_search_document");
  try(SQLiteDatabase src=SQLiteDatabase.openDatabase(pkg.payload.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
   Set<String> actual=new TreeSet<>();try(Cursor c=src.rawQuery("SELECT type,name,sql FROM sqlite_master",null)){while(c.moveToNext()){String t=c.getString(1);require("table".equals(c.getString(0))&&expected.contains(t)&&actual.add(t),"Unexpected schema object: "+t);String[] cols=columns(base,t);require(cols.length>0&&plain(t,cols).equals(c.getString(2)),"Unexpected table DDL: "+t);}}require(actual.equals(expected),"Missing payload tables");
   try(Cursor c=src.rawQuery("PRAGMA integrity_check",null)){require(c.moveToFirst()&&"ok".equals(c.getString(0))&&!c.moveToNext(),"SQLite integrity failure");}
   try(Cursor c=src.rawQuery("SELECT 1 FROM runtime_search_document WHERE kind IS NULL OR kind<>? LIMIT 1",new String[]{ComponentOwnership.kind(pkg.component)})){require(!c.moveToFirst(),"Foreign search kind");}
  }
 }
 static String digest(SQLiteDatabase db,String table,String kind)throws Exception{require(ComponentOwnership.OWNERS.containsKey(table),"Unknown table");require(kind==null||"runtime_search_document".equals(table),"Unexpected filter");String[] cols=columns(db,table);require(cols.length>0,"Missing table");TableDigest.Accumulator a=new TableDigest.Accumulator(cols);try(Cursor c=db.rawQuery("SELECT * FROM "+q(table)+(kind==null?"":" WHERE kind=?"),kind==null?null:new String[]{kind})){require(Arrays.equals(cols,c.getColumnNames()),"Column mismatch");while(c.moveToNext()){Object[] r=new Object[cols.length];for(int i=0;i<r.length;i++){switch(c.getType(i)){case Cursor.FIELD_TYPE_NULL:break;case Cursor.FIELD_TYPE_INTEGER:r[i]=c.getLong(i);break;case Cursor.FIELD_TYPE_FLOAT:r[i]=c.getDouble(i);break;case Cursor.FIELD_TYPE_STRING:r[i]=c.getString(i);break;case Cursor.FIELD_TYPE_BLOB:r[i]=c.getBlob(i);break;default:throw new IOException("Unknown field type");}}a.add(r);}}return a.finish();}
}
