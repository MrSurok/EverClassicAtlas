package ru.everclassic.atlas;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONObject;
import java.io.*;
import java.util.*;


final class GenerationCandidate {
 static List<GenerationAssembly.Resource> resources(SQLiteDatabase db)throws Exception{
  Map<Long,String> ids=new HashMap<>();List<GenerationAssembly.Resource> rows=new ArrayList<>();
  try(Cursor c=db.rawQuery("SELECT graphic_id,png_path,width,height FROM runtime_resource",null)){while(c.moveToNext()){long id=c.getLong(0);String p=c.getString(1);GenerationAssembly.require(id>0&&ids.put(id,p)==null,"Duplicate graphic ID");rows.add(new GenerationAssembly.Resource(p,c.getInt(2),c.getInt(3)));}}
  for(String t:Arrays.asList("src_graphic","runtime_supplemental_graphic","geo_overview","cal_calibration")){String key=t.equals("src_graphic")?"id":"graphic_id";try(Cursor c=db.rawQuery("SELECT "+key+",png_path FROM "+t+" WHERE png_path IS NOT NULL",null)){while(c.moveToNext())GenerationAssembly.require(Objects.equals(ids.get(c.getLong(0)),c.getString(1)),"Dangling graphic reference: "+t);}}
  return rows;
 }
 static void finish(File stage,String id,ActiveContent base,Map<String,String> versions,File incoming,Map<String,String> authenticatedGraphics,boolean full)throws Exception{
  ContentMutations.requireWriter();File dbFile=GenerationFiles.file(stage,"atlas_content.sqlite");ComponentImporter.noSidecars(dbFile);List<GenerationAssembly.Resource> rows;
  try(SQLiteDatabase db=SQLiteDatabase.openDatabase(dbFile.getPath(),null,CombinedImporter.READ)){ComponentImporter.valid(db);rows=resources(db);}
  JSONObject previous=ActiveContent.json(GenerationFiles.file(base.directory,"generation.json")).getJSONObject("graphics");Map<String,String> hashes=new HashMap<>();Iterator<String> keys=previous.keys();while(keys.hasNext()){String p=keys.next();hashes.put(p,previous.getString(p));}

  for(GenerationAssembly.Resource r:rows)if(authenticatedGraphics.containsKey(r.path)){Map<String,Object> size=new HashMap<>();size.put("width",(long)r.width);size.put("height",(long)r.height);if(full){File f=GenerationFiles.file(incoming,r.path);GenerationFiles.verify(f,authenticatedGraphics.get(r.path));GraphicRegistrySqlite.decode(f,new GraphicRegistryPlan.Size(size));}else GraphicRegistrySqlite.image(incoming,r.path,new GraphicRegistryPlan.Size(size));}
  GenerationAssembly.assemble(stage,base.directory,hashes,incoming,authenticatedGraphics,rows,id,versions,full);ContentActivator.syncDir(GenerationFiles.child(stage,"graphics"));ContentActivator.syncDir(stage);
 }
 static void dataOnly(File stage,String id,ActiveContent base,List<ComponentPackage> packages)throws Exception{
  for(ComponentPackage p:packages)if(!p.graphics.isEmpty()||!p.replacements.isEmpty()||!p.additions.isEmpty())throw new IOException("Use coordinated graphics import");
  prepare(stage,id,base,packages);
 }
 static void prepare(File stage,String id,ActiveContent base,List<ComponentPackage> packages)throws Exception{
  ContentMutations.requireWriter();
  File incoming=GenerationFiles.child(stage,".incoming-graphics");Map<String,String> hashes=new TreeMap<>();
  if(!incoming.mkdir())throw new IOException("Cannot create incoming graphics root");File gd=GenerationFiles.child(incoming,"graphics");
  try {
   if(!gd.mkdir())throw new IOException("Cannot create incoming graphics directory");
   for(ComponentPackage p:packages)for(Map.Entry<String,String> e:p.graphics.entrySet()){
    File from=GenerationFiles.file(p.root,e.getKey());String prior=hashes.put(e.getKey(),e.getValue());
    if(prior!=null){GenerationAssembly.require(prior.equals(e.getValue()),"Conflicting graphics");GenerationFiles.verify(from,prior);continue;}
    try(InputStream in=new FileInputStream(from)){SeedCopy.copy(in,GenerationFiles.child(incoming,e.getKey()),from.length(),e.getValue());}
   }
   String hash=ActiveContent.json(GenerationFiles.file(base.directory,"generation.json")).getString("database_sha256");
   CombinedImporter.prepare(base.database,packages,stage,hash);Map<String,String> versions=new HashMap<>(base.versions);for(ComponentPackage p:packages)versions.put(p.component,p.version);
   boolean full=false;for(ComponentPackage p:packages)if(!p.snapshot.isEmpty())full=true;
   finish(stage,id,base,versions,incoming,hashes,full);
  }finally{File[] files=gd.listFiles();if(files!=null)for(File f:files)if(!f.delete())throw new IOException("Incoming cleanup failed");if(gd.exists()&&!gd.delete())throw new IOException("Incoming cleanup failed");if(!incoming.delete())throw new IOException("Incoming cleanup failed");}
 }

 static void prepareWithReceipts(File stage,String id,ActiveContent base,Map<String,File> archives,File privateDir,ReleaseNetwork.Fetched release,ReleaseNetwork.Auth auth,Set<String> repair)throws Exception{
  ContentMutations.requireWriter();GenerationAssembly.require(!archives.isEmpty()&&GenerationReceipts.DATA.containsAll(archives.keySet()),"Invalid archive set");
  GenerationReceipts.Receipt receipt=GenerationReceipts.Receipt.verify(release.signed.bytes(),release.signature(),auth);
  Map<String,GenerationReceipts.Receipt> old;
  if(GenerationFiles.child(base.directory,GenerationReceipts.FILE).exists())old=ActivationTrust.read(base.directory,base.id,auth);
  else {GenerationAssembly.require(ActivationTrust.isSeed(base.id),"Missing generation receipts");old=Collections.emptyMap();}
  List<ComponentPackage> packages=new ArrayList<>();
  try {
   for(String name:GenerationReceipts.DATA)if(archives.containsKey(name)){
    ReleaseManifest.Component expected=release.manifest.components.get(name);
    int order=ReleaseManifest.compare(expected.version,base.versions.get(name));
    GenerationAssembly.require(order>0&&!repair.contains(name)||order==0&&repair.contains(name),"Non-increasing component version");
    ComponentPackage pack=ComponentPackage.stage(archives.get(name),expected,name,privateDir);
    packages.add(pack);
    if(repair.contains(name)&&name.equals("maps"))GenerationAssembly.require(!pack.snapshot.isEmpty(),"Repair requires complete graphic snapshot");
   }
   prepare(stage,id,base,packages);
   Map<String,String> versions=GenerationReceipts.versions(stage,id);
   Map<String,GenerationReceipts.Receipt> next=GenerationReceipts.next(base.versions,versions,old,archives.keySet(),receipt,auth);
   GenerationReceipts.write(stage,id,next,auth);ActivationTrust.read(stage,id,auth);ContentActivator.syncDir(stage);
  }finally{for(ComponentPackage p:packages)ContentActivator.removeTree(privateDir,p.root.getName());}
 }
 private GenerationCandidate(){}
}
