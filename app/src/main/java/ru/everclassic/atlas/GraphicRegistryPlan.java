package ru.everclassic.atlas;
import java.io.*;
import java.util.*;

final class GraphicRegistryPlan {
 static final String[] TABLES={"src_source_file","src_graphic","runtime_supplemental_graphic","runtime_resource"};
 static final String[] KEYS={"id","id","graphic_id","graphic_id"};
 static void require(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
 static long id(Object o)throws IOException{require(o instanceof Long && (Long)o>0,"Invalid integer ID");return (Long)o;}
 static String str(Object o)throws IOException{require(o instanceof String&&!((String)o).isEmpty(),"Invalid text");return (String)o;}
 static Map<Long,Map<String,Object>> keyed(List<Map<String,Object>> rows,String key)throws IOException{Map<Long,Map<String,Object>> m=new LinkedHashMap<>();for(Map<String,Object> r:rows)require(m.put(id(r.get(key)),r)==null,"Duplicate ID");return m;}
 static final class Size {final int w,h;Size(Map<String,Object> r)throws IOException{long a=id(r.get("width")),b=id(r.get("height"));require(a<=8192&&b<=8192,"Invalid dimensions");w=(int)a;h=(int)b;}public boolean equals(Object o){return o instanceof Size&&w==((Size)o).w&&h==((Size)o).h;}public int hashCode(){return w*8193+h;}}
 static void metadata(Map<String,Object> a,Map<String,Object> b)throws IOException{for(String k:Arrays.asList("png_path","width","height"))require(Objects.equals(a.get(k),b.get(k)),"Graphic metadata mismatch");}
 static Map<String,Size> validateAppend(Map<String,List<Map<String,Object>>> base,Map<String,List<Map<String,Object>>> delta,Map<String,Set<String>> columns)throws IOException{
  Set<String> tables=new HashSet<>(Arrays.asList(TABLES));require(base.keySet().equals(tables)&&delta.keySet().equals(tables)&&columns.keySet().equals(tables),"Registry coverage");
  List<Map<Long,Map<String,Object>>> all=new ArrayList<>();Map<String,Size> needed=new TreeMap<>();
  for(int i=0;i<TABLES.length;i++){String t=TABLES[i];Map<Long,Map<String,Object>> old=keyed(base.get(t),KEYS[i]),add=keyed(delta.get(t),KEYS[i]);long max=0;for(long k:old.keySet())max=Math.max(max,k);for(Map.Entry<Long,Map<String,Object>> e:add.entrySet()){require(e.getKey()>max&&e.getValue().keySet().equals(columns.get(t)),"ID reuse or columns: "+t);if(i>0){String p=str(e.getValue().get("png_path"));require(GenerationFiles.graphic(p),"Unsafe PNG path");Size sz=new Size(e.getValue());Size prior=needed.put(p,sz);require(prior==null||prior.equals(sz),"Conflicting dimensions");}}old.putAll(add);all.add(old);}
  Map<Long,Map<String,Object>> f=all.get(0),g=all.get(1),s=all.get(2),r=all.get(3);
  for(long k:g.keySet())require(!s.containsKey(k),"Graphic ID collision");
  for(Map<String,Object> x:delta.get(TABLES[1]))require(f.containsKey(id(x.get("source_id")))&&r.containsKey(id(x.get("id"))),"Missing source/resource");
  for(Map<String,Object> x:delta.get(TABLES[2]))require(r.containsKey(id(x.get("graphic_id"))),"Missing supplemental resource");
  Set<String> keys=new HashSet<>();for(Map<String,Object> x:base.get(TABLES[3]))keys.add(str(x.get("resource_key")));
  for(Map<String,Object> x:delta.get(TABLES[3])){long k=id(x.get("graphic_id"));Map<String,Object> a=g.containsKey(k)?g.get(k):s.get(k);require(a!=null&&keys.add(str(x.get("resource_key"))),"Missing graphic or resource key collision");metadata(a,x);}
  return needed;
 }
 static final class Replacement {final String source,oldPath,newPath;final Size size;Replacement(String s,String o,String n,Size z){source=s;oldPath=o;newPath=n;size=z;}}
 static Replacement replacement(Map<String,List<Map<String,Object>>> base,long graphicId,String old,String next)throws IOException{
  require(graphicId>0&&GenerationFiles.graphic(old)&&GenerationFiles.graphic(next)&&!old.equals(next),"Invalid replacement path");
  Map<String,Object> g=keyed(base.get(TABLES[1]),KEYS[1]).get(graphicId),s=keyed(base.get(TABLES[2]),KEYS[2]).get(graphicId),r=keyed(base.get(TABLES[3]),KEYS[3]).get(graphicId);
  require((g==null)!=(s==null)&&r!=null,"Unknown or ambiguous graphic");metadata(g!=null?g:s,r);require(old.equals(r.get("png_path")),"Stale path");return new Replacement(g!=null?TABLES[1]:TABLES[2],old,next,new Size(r));
 }
 static File verifyNewPng(File root,String path,Size size)throws IOException{require(GenerationFiles.graphic(path),"Unsafe PNG path");File f=GenerationFiles.file(root,path);require(f.length()>0&&f.length()<=512L*1024*1024,"PNG size");GenerationFiles.verify(f,path.substring(9,73));try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){require(in.readLong()==0x89504e470d0a1a0aL&&in.readInt()==13&&in.readInt()==0x49484452,"PNG header");require(in.readInt()==size.w&&in.readInt()==size.h,"PNG dimensions");}return f;}
 private GraphicRegistryPlan(){}
}
