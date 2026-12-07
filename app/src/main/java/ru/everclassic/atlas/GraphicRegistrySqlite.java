package ru.everclassic.atlas;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.*;
import java.util.*;

final class GraphicRegistrySqlite {
 static Map<String,List<Map<String,Object>>> snapshot(SQLiteDatabase db)throws Exception{Map<String,List<Map<String,Object>>> out=new LinkedHashMap<>();for(String t:GraphicRegistryPlan.TABLES){List<Map<String,Object>> rows=new ArrayList<>();try(Cursor c=db.rawQuery("SELECT * FROM "+ComponentSqlite.q(t),null)){while(c.moveToNext()){Map<String,Object> r=new LinkedHashMap<>();for(int i=0;i<c.getColumnCount();i++){Object v;switch(c.getType(i)){case Cursor.FIELD_TYPE_NULL:v=null;break;case Cursor.FIELD_TYPE_INTEGER:v=c.getLong(i);break;case Cursor.FIELD_TYPE_FLOAT:v=c.getDouble(i);break;case Cursor.FIELD_TYPE_STRING:v=c.getString(i);break;default:throw new IOException("Unsupported registry field");}r.put(c.getColumnName(i),v);}rows.add(r);}}out.put(t,rows);}return out;}
 static void image(File root,String path,GraphicRegistryPlan.Size sz)throws Exception{File f=GraphicRegistryPlan.verifyNewPng(root,path,sz);decode(f,sz);}
 static void decode(File f,GraphicRegistryPlan.Size sz)throws Exception{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);GraphicRegistryPlan.require(o.outWidth==sz.w&&o.outHeight==sz.h&&"image/png".equals(o.outMimeType),"Invalid PNG");GraphicRegistryPlan.require((long)sz.w*sz.h<=16777216,"Decode pixel budget");Bitmap b=BitmapFactory.decodeFile(f.getPath());if(b==null)throw new IOException("PNG decode failure");try{GraphicRegistryPlan.require(b.getWidth()==sz.w&&b.getHeight()==sz.h,"Decoded dimensions");}finally{b.recycle();}}
 static void valid(SQLiteDatabase db)throws Exception{try(Cursor c=db.rawQuery("PRAGMA integrity_check",null)){GraphicRegistryPlan.require(c.moveToFirst()&&"ok".equals(c.getString(0))&&!c.moveToNext(),"Integrity failure");}try(Cursor c=db.rawQuery("PRAGMA foreign_key_check",null)){GraphicRegistryPlan.require(!c.moveToFirst(),"Foreign key failure");}}
 static Map<String,String> untouched(SQLiteDatabase db,Set<String> changed)throws Exception{Map<String,String> m=new TreeMap<>();for(String t:ComponentOwnership.OWNERS.keySet())if(!changed.contains(t))m.put(t,ComponentSqlite.digest(db,t,null));return m;}
 static void insert(SQLiteDatabase db,String table,Map<String,Object> row)throws Exception{String[] cols=ComponentSqlite.columns(db,table);StringJoiner names=new StringJoiner(","),args=new StringJoiner(",");for(String c:cols){names.add(ComponentSqlite.q(c));args.add("?");}try(SQLiteStatement s=db.compileStatement("INSERT INTO "+ComponentSqlite.q(table)+" ("+names+") VALUES ("+args+")")){for(int i=0;i<cols.length;i++){Object x=row.get(cols[i]);if(x==null)s.bindNull(i+1);else if(x instanceof Long)s.bindLong(i+1,(Long)x);else if(x instanceof String)s.bindString(i+1,(String)x);else if(x instanceof Double)s.bindDouble(i+1,(Double)x);else throw new IOException("Unsupported registry value");}s.executeInsert();}}
 static void append(SQLiteDatabase candidate,Map<String,List<Map<String,Object>>> delta,File stagedGraphics)throws Exception{candidate.beginTransaction();try{Map<String,List<Map<String,Object>>> base=snapshot(candidate);Map<String,Set<String>> cols=new HashMap<>();for(String t:GraphicRegistryPlan.TABLES)cols.put(t,new HashSet<>(Arrays.asList(ComponentSqlite.columns(candidate,t))));Map<String,GraphicRegistryPlan.Size> files=GraphicRegistryPlan.validateAppend(base,delta,cols);long total=0;for(Map.Entry<String,GraphicRegistryPlan.Size> e:files.entrySet()){total+=GenerationFiles.file(stagedGraphics,e.getKey()).length();GraphicRegistryPlan.require(total<=512L*1024*1024,"Graphics budget");image(stagedGraphics,e.getKey(),e.getValue());}Map<String,String> before=untouched(candidate,cols.keySet());for(String t:GraphicRegistryPlan.TABLES)for(Map<String,Object> row:delta.get(t))insert(candidate,t,row);valid(candidate);GraphicRegistryPlan.require(before.equals(untouched(candidate,cols.keySet())),"Unrelated table changed");Map<String,List<Map<String,Object>>> after=snapshot(candidate);for(int i=0;i<GraphicRegistryPlan.TABLES.length;i++){String t=GraphicRegistryPlan.TABLES[i];Map<Long,Map<String,Object>> expected=GraphicRegistryPlan.keyed(base.get(t),GraphicRegistryPlan.KEYS[i]);expected.putAll(GraphicRegistryPlan.keyed(delta.get(t),GraphicRegistryPlan.KEYS[i]));GraphicRegistryPlan.require(expected.equals(GraphicRegistryPlan.keyed(after.get(t),GraphicRegistryPlan.KEYS[i])),"Registry mismatch");}candidate.setTransactionSuccessful();}finally{candidate.endTransaction();}}

 static void replace(SQLiteDatabase candidate,long graphicId,String oldPath,String newPath,File stagedGraphics)throws Exception{candidate.beginTransaction();try{
  GraphicRegistryPlan.Replacement plan=GraphicRegistryPlan.replacement(snapshot(candidate),graphicId,oldPath,newPath);image(stagedGraphics,newPath,plan.size);
  Map<String,String> keys=new LinkedHashMap<>();keys.put(plan.source,"src_graphic".equals(plan.source)?"id":"graphic_id");keys.put("runtime_resource","graphic_id");keys.put("geo_overview","graphic_id");keys.put("cal_calibration","graphic_id");
  Map<String,String> before=untouched(candidate,keys.keySet());String id=Long.toString(graphicId);
  Map<String,String> expected=new HashMap<>();
  for(Map.Entry<String,String> e:keys.entrySet()){String t=e.getKey(),k=e.getValue();String[] cols=ComponentSqlite.columns(candidate,t);TableDigest.Accumulator a=new TableDigest.Accumulator(cols);try(Cursor c=candidate.rawQuery("SELECT * FROM "+ComponentSqlite.q(t),null)){int ki=c.getColumnIndexOrThrow(k),pi=c.getColumnIndexOrThrow("png_path");while(c.moveToNext()){Object[] row=new Object[cols.length];for(int j=0;j<row.length;j++){switch(c.getType(j)){case Cursor.FIELD_TYPE_NULL:break;case Cursor.FIELD_TYPE_INTEGER:row[j]=c.getLong(j);break;case Cursor.FIELD_TYPE_FLOAT:row[j]=c.getDouble(j);break;case Cursor.FIELD_TYPE_STRING:row[j]=c.getString(j);break;case Cursor.FIELD_TYPE_BLOB:row[j]=c.getBlob(j);break;default:throw new IOException("Unknown SQLite type");}}if(!c.isNull(ki)&&c.getLong(ki)==graphicId){GraphicRegistryPlan.require(oldPath.equals(row[pi]),"Inconsistent existing path: "+t);row[pi]=newPath;}a.add(row);}}expected.put(t,a.finish());
   candidate.execSQL("UPDATE "+ComponentSqlite.q(t)+" SET png_path=? WHERE "+ComponentSqlite.q(k)+"=?",new Object[]{newPath,graphicId});}
  valid(candidate);GraphicRegistryPlan.require(before.equals(untouched(candidate,keys.keySet())),"Unrelated table changed");for(String t:keys.keySet())GraphicRegistryPlan.require(expected.get(t).equals(ComponentSqlite.digest(candidate,t,null)),"Unexpected replacement changes: "+t);candidate.setTransactionSuccessful();
 }finally{candidate.endTransaction();}}

 static void installSnapshot(SQLiteDatabase db,ComponentPackage p)throws Exception{
  GraphicRegistryPlan.require(db.inTransaction() && !p.snapshot.isEmpty() && "maps".equals(p.component),"Snapshot requires batch transaction");
  Map<String,GraphicRegistryPlan.Size> files=ComponentPackage.validateSnapshot(p.snapshot,p.graphics.keySet());
  for(Map.Entry<String,GraphicRegistryPlan.Size> e:files.entrySet()){File f=GenerationFiles.file(p.root,e.getKey());GenerationFiles.verify(f,p.graphics.get(e.getKey()));decode(f,e.getValue());}
  Set<String> changed=new HashSet<>(Arrays.asList(GraphicRegistryPlan.TABLES));
  Map<String,String> before=untouched(db,changed);
  for(String t:GraphicRegistryPlan.TABLES){Set<String> cols=new HashSet<>(Arrays.asList(ComponentSqlite.columns(db,t)));for(Map<String,Object> r:p.snapshot.get(t))GraphicRegistryPlan.require(cols.equals(r.keySet()),"Snapshot columns: "+t);}
  for(int i=GraphicRegistryPlan.TABLES.length-1;i>=0;i--)db.execSQL("DELETE FROM "+ComponentSqlite.q(GraphicRegistryPlan.TABLES[i]));
  for(String t:GraphicRegistryPlan.TABLES)for(Map<String,Object> r:p.snapshot.get(t))insert(db,t,r);
  Map<String,List<Map<String,Object>>> actual=snapshot(db);
  for(int i=0;i<GraphicRegistryPlan.TABLES.length;i++){String t=GraphicRegistryPlan.TABLES[i],k=GraphicRegistryPlan.KEYS[i];GraphicRegistryPlan.require(GraphicRegistryPlan.keyed(actual.get(t),k).equals(GraphicRegistryPlan.keyed(p.snapshot.get(t),k)),"Snapshot readback: "+t);}
  GraphicRegistryPlan.require(before.equals(untouched(db,changed)),"Unrelated table changed");

 }
 private GraphicRegistrySqlite(){}
}
