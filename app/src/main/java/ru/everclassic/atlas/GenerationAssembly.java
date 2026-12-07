package ru.everclassic.atlas;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class GenerationAssembly {
 static void require(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
 static final class Resource {final String path;final int width,height;Resource(String p,int w,int h)throws IOException{require(GenerationFiles.graphic(p)&&w>0&&h>0&&w<=8192&&h<=8192&&(long)w*h<=16777216,"Invalid resource");path=p;width=w;height=h;}}
 static void header(File f,Resource r)throws IOException{try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){require(in.readLong()==0x89504e470d0a1a0aL&&in.readInt()==13&&in.readInt()==0x49484452&&in.readInt()==r.width&&in.readInt()==r.height,"PNG header/dimensions: "+r.path);}}
 static Map<String,String> assemble(File stage,File base,Map<String,String> trustedBase,File incoming,Map<String,String> trustedNew,List<Resource> rows,String id,Map<String,String> versions)throws Exception{
  return assemble(stage,base,trustedBase,incoming,trustedNew,rows,id,versions,false);
 }
 static Map<String,String> assemble(File stage,File base,Map<String,String> trustedBase,File incoming,Map<String,String> trustedNew,List<Resource> rows,String id,Map<String,String> versions,boolean full)throws Exception{
  require(GenerationFiles.id(id)&&stage.isDirectory()&&stage.getCanonicalFile().equals(stage.getAbsoluteFile()),"Invalid stage");
  require(versions.keySet().equals(new HashSet<>(Arrays.asList("maps","poi","infocenter"))),"Invalid versions");for(String v:versions.values())require(v!=null&&v.matches("[0-9]+\\.[0-9]+\\.[0-9]+"),"Invalid version");
  File db=GenerationFiles.file(stage,"atlas_content.sqlite"), dest=GenerationFiles.child(stage,"graphics"), meta=GenerationFiles.child(stage,"generation.json");require(!dest.exists()&&!meta.exists(),"Candidate files exist");
  Map<String,Resource> needed=new TreeMap<>();for(Resource r:rows){Resource prior=needed.put(r.path,r);require(prior==null||prior.width==r.width&&prior.height==r.height,"Conflicting dimensions");}require(!needed.isEmpty(),"Empty graphics");require(!full||needed.keySet().equals(trustedNew.keySet()),"Incomplete FULL graphics");
  Map<String,File> sources=new TreeMap<>();Map<String,String> hashes=new TreeMap<>();long bytes=16L*1024*1024;
  for(Resource r:needed.values()){String p=r.path;boolean isNew=trustedNew.containsKey(p);require(full||!isNew||!trustedBase.containsKey(p),"New resource overrides existing path");String h=isNew?trustedNew.get(p):trustedBase.get(p);require(GenerationFiles.hash(h)&&(full||!isNew||h.equals(p.substring(9,73))),"Untrusted resource: "+p);File f=GenerationFiles.file(isNew?incoming:base,p);header(f,r);bytes=Math.addExact(bytes,f.length());sources.put(p,f);hashes.put(p,h);}
  require(needed.keySet().containsAll(trustedNew.keySet()),"Unused incoming resource");require(stage.getUsableSpace()>=bytes,"Insufficient graphics space");require(dest.mkdir(),"Cannot create graphics directory");
  boolean ok=false;try{for(String p:sources.keySet()){File f=sources.get(p);try(InputStream in=new FileInputStream(f)){SeedCopy.copy(in,GenerationFiles.child(stage,p),f.length(),hashes.get(p));}}
   StringBuilder j=new StringBuilder("{\"id\":\"").append(id).append("\",\"versions\":{");boolean first=true;for(String c:new TreeSet<>(versions.keySet())){if(!first)j.append(',');first=false;j.append('"').append(c).append("\":\"").append(versions.get(c)).append('"');}j.append("},\"database_sha256\":\"").append(GenerationFiles.sha(db)).append("\",\"graphics\":{");first=true;for(String p:hashes.keySet()){if(!first)j.append(',');first=false;j.append('"').append(p).append("\":\"").append(hashes.get(p)).append('"');}j.append("}}");byte[] raw=j.toString().getBytes(StandardCharsets.UTF_8);require(raw.length<=1024*1024,"Generation metadata too large");require(meta.createNewFile(),"Metadata exists");try(FileOutputStream out=new FileOutputStream(meta)){out.write(raw);out.getFD().sync();}ok=true;return Collections.unmodifiableMap(hashes);
  }finally{if(!ok){meta.delete();File[] files=dest.listFiles();if(files!=null)for(File f:files)f.delete();dest.delete();}}
 }
 private GenerationAssembly(){}
}
