package ru.everclassic.atlas;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

final class CombinedImporter {
 static final int READ=SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS;
 static void req(boolean b,String m)throws IOException{ComponentSqlite.require(b,m);}
 static Map<String,String> hashes(SQLiteDatabase db)throws Exception{Map<String,String> h=new TreeMap<>();for(String t:ComponentOwnership.OWNERS.keySet())if(!"derived".equals(ComponentOwnership.OWNERS.get(t)))h.put(t,ComponentSqlite.digest(db,t,null));return h;}
 static void fts(SQLiteDatabase db)throws Exception{
  String fields="kind,doc_id,node_id,normalized_title,normalized_body";
  db.execSQL("DELETE FROM runtime_search_fts");db.execSQL("INSERT INTO runtime_search_fts("+fields+") SELECT "+fields+" FROM runtime_search_document");

  for(String[] p:new String[][]{{"runtime_search_document","runtime_search_fts"},{"runtime_search_fts","runtime_search_document"}}){
   String sql="SELECT "+fields+",count(*) FROM "+p[0]+" GROUP BY "+fields+" EXCEPT SELECT "+fields+",count(*) FROM "+p[1]+" GROUP BY "+fields;
   try(Cursor c=db.rawQuery(sql,null)){req(!c.moveToFirst(),"FTS content mismatch");}
  }
 }
 static File prepare(File base,List<ComponentPackage> packages,File stage,String sha)throws Exception{
  req(stage.isDirectory()&&stage.getCanonicalFile().equals(stage.getAbsoluteFile()),"Invalid stage");
  File out=new File(stage,"atlas_content.sqlite");req(!out.exists()&&!base.getCanonicalFile().equals(out.getCanonicalFile()),"Output exists");
  ComponentImporter.noSidecars(base);ComponentImporter.noSidecars(out);
  Map<String,SQLiteDatabase> sources=new LinkedHashMap<>();boolean ok=false,created=false;
  try(SQLiteDatabase b=SQLiteDatabase.openDatabase(base.getPath(),null,READ)){
   ComponentImporter.valid(b);Map<String,String> schema=ComponentImporter.schema(b);
   Map<String,Map<String,String>> incoming=new TreeMap<>(),deps=new TreeMap<>();Set<String> independent=new TreeSet<>();Map<String,String> search=new TreeMap<>();
   for(String k:Arrays.asList("node","poi","article"))search.put(k,ComponentSqlite.digest(b,"runtime_search_document",k));
   long need=Math.addExact(Math.multiplyExact(base.length(),3),16L*1024*1024);
   for(ComponentPackage p:packages){req(!sources.containsKey(p.component),"Duplicate component");ComponentImporter.noSidecars(p.payload);ComponentSqlite.validate(b,p);SQLiteDatabase s=SQLiteDatabase.openDatabase(p.payload.getPath(),null,READ);sources.put(p.component,s);Map<String,String> h=new TreeMap<>();for(String t:ComponentOwnership.tables(p.component))h.put(t,ComponentSqlite.digest(s,t,null));incoming.put(p.component,h);deps.put(p.component,p.dependencies);if(p.independent)independent.add(p.component);String k=ComponentOwnership.kind(p.component);search.put(k,ComponentSqlite.digest(s,"runtime_search_document",k));need=Math.addExact(need,p.payload.length());}
   req(stage.getUsableSpace()>=need,"Insufficient staging space");
   try(InputStream in=new FileInputStream(base)){SeedCopy.copy(in,out,base.length(),sha);}created=true;
   try(SQLiteDatabase d=SQLiteDatabase.openDatabase(out.getPath(),null,SQLiteDatabase.OPEN_READWRITE|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
    d.disableWriteAheadLogging();d.setForeignKeyConstraintsEnabled(false);d.beginTransaction();try{
     RuntimeContentPolicy.clean(d);Map<String,String> original=hashes(d);

     for(ComponentPackage p:packages)if(!p.snapshot.isEmpty())GraphicRegistrySqlite.installSnapshot(d,p);
     for(ComponentPackage p:packages)for(ComponentPackage.ReplacementOp op:p.replacements)GraphicRegistrySqlite.replace(d,op.id,op.oldPath,op.newPath,p.root);
     for(ComponentPackage p:packages)if(!p.additions.isEmpty())GraphicRegistrySqlite.append(d,p.additions,p.root);
     Map<String,String> adjusted=new TreeMap<>(original),afterRegistry=hashes(d);
     for(String t:Arrays.asList(GraphicRegistryPlan.TABLES))adjusted.put(t,afterRegistry.get(t));
     Map<String,String> expected=BatchDependencies.resolve(adjusted,incoming,deps,independent);
     for(String c:sources.keySet()){for(String t:ComponentOwnership.tables(c)){d.execSQL("DELETE FROM "+ComponentSqlite.q(t));ComponentImporter.copyRows(sources.get(c),d,t);}d.execSQL("DELETE FROM runtime_search_document WHERE kind=?",new Object[]{ComponentOwnership.kind(c)});ComponentImporter.copyRows(sources.get(c),d,"runtime_search_document");}
     fts(d);RuntimeContentPolicy.requireClean(d);ComponentImporter.valid(d);ContentRelations.verify(d);GenerationCandidate.resources(d);req(schema.equals(ComponentImporter.schema(d)),"Schema changed");req(expected.equals(hashes(d)),"Final table mismatch");for(String k:search.keySet())req(search.get(k).equals(ComponentSqlite.digest(d,"runtime_search_document",k)),"Search mismatch");d.setTransactionSuccessful();
    }finally{d.endTransaction();}
   }
   ComponentImporter.noSidecars(out);GenerationFiles.verify(base,sha);try(RandomAccessFile f=new RandomAccessFile(out,"rw")){f.getFD().sync();}ok=true;return out;
  }finally{for(SQLiteDatabase s:sources.values())s.close();if(created&&!ok)for(String suffix:new String[]{"-wal","-shm","-journal",""})new File(out.getPath()+suffix).delete();}
 }
 private CombinedImporter(){}
}
