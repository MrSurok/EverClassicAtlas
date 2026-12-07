package ru.everclassic.atlas;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.security.*;

final class ComponentPackage {
 static final long LIMIT=512L*1024*1024; static final int META=1024*1024;
 static final class ReplacementOp {final long id; final String oldPath,newPath; ReplacementOp(long i,String o,String n){id=i;oldPath=o;newPath=n;}}
 final List<ReplacementOp> replacements;
 final Map<String,List<Map<String,Object>>> snapshot;
 static final String FULL="release-full-graphics-snapshot-v1", INDEPENDENT="release-full-independent-v2";
 final boolean independent;
 final Map<String,List<Map<String,Object>>> additions;
 static Map<String,List<Map<String,Object>>> additions(Map<String,Object> m,String component,Map<String,String> graphics)throws IOException {
  return registryRows(m,component,graphics,false);
 }
 static Map<String,List<Map<String,Object>>> registryRows(Map<String,Object> m,String component,Map<String,String> graphics,boolean full)throws IOException {
  String field=full?"graphic_snapshot":"graphic_additions";
  if(!m.containsKey(field))return Collections.emptyMap();
  check("maps".equals(component)&&(full?(FULL.equals(m.get("profile"))||INDEPENDENT.equals(m.get("profile"))):"release-full-graphics-v1".equals(m.get("profile"))),"Registry scope");
  Map<String,Object> raw=ReleaseManifest.obj(m.get(field));
  check(raw.keySet().equals(new HashSet<>(Arrays.asList(GraphicRegistryPlan.TABLES))),"Registry append coverage");
  String[] fields={"id corpus path sha256 byte_count","id source_id resource width height png_path","graphic_id archive_name source_path source_sha256 png_path width height","graphic_id resource png_path width height resource_key priority"};
  Map<String,List<Map<String,Object>>> result=new LinkedHashMap<>();int count=0;
  for(int i=0;i<GraphicRegistryPlan.TABLES.length;i++){
   String t=GraphicRegistryPlan.TABLES[i];Object v=raw.get(t);check(v instanceof List,"Registry rows");List<Map<String,Object>> rows=new ArrayList<>();Set<Long> ids=new HashSet<>();
   for(Object item:(List<?>)v){check(++count<=(full?16384:4096),"Registry row limit");Map<String,Object> r=ReleaseManifest.obj(item);ReleaseManifest.keys(r,fields[i],"");Map<String,Object> row=new LinkedHashMap<>();
    for(String k:r.keySet()){Object x=r.get(k);if(Arrays.asList("id","source_id","graphic_id","width","height","byte_count","priority").contains(k)){long lo=k.equals("priority")?Integer.MIN_VALUE:k.equals("byte_count")?0:1;long hi=k.equals("priority")?Integer.MAX_VALUE:(k.equals("width")||k.equals("height"))?8192:Long.MAX_VALUE;row.put(k,ReleaseManifest.num(x,lo,hi));}else{String text=ReleaseManifest.str(x);check(!text.isEmpty()&&text.length()<=4096&&text.indexOf(0)<0,"Registry text");if(k.equals("sha256")||k.equals("source_sha256"))check(text.matches("[0-9a-f]{64}"),"Source hash");if(k.equals("png_path"))check(GenerationFiles.graphic(text)&&graphics.containsKey(text),"Missing append PNG");row.put(k,text);}}
    check(ids.add((Long)row.get(GraphicRegistryPlan.KEYS[i])),"Duplicate append ID");rows.add(Collections.unmodifiableMap(row));
   }result.put(t,Collections.unmodifiableList(rows));
  }check(count>0&&!result.get("runtime_resource").isEmpty(),"Empty graphic additions");return Collections.unmodifiableMap(result);
 }
 static List<ReplacementOp> replacements(Map<String,Object> m,String component,Map<String,String> graphics)throws IOException {
  List<ReplacementOp> result=new ArrayList<>(); if(!m.containsKey("graphic_replacements"))return result;
  check("maps".equals(component)&&"release-full-graphics-v1".equals(m.get("profile")),"Registry replacement scope");
  Object raw=m.get("graphic_replacements");check(raw instanceof List,"Replacement array");List<?> list=(List<?>)raw;check(!list.isEmpty()&&list.size()<=4096,"Replacement count");Set<Long> ids=new HashSet<>();
  for(Object x:list){Map<String,Object> row=ReleaseManifest.obj(x);ReleaseManifest.keys(row,"graphic_id old_path new_path","");long id=ReleaseManifest.num(row.get("graphic_id"),1,Long.MAX_VALUE);String old=ReleaseManifest.str(row.get("old_path")),next=ReleaseManifest.str(row.get("new_path"));check(ids.add(id)&&GenerationFiles.graphic(old)&&GenerationFiles.graphic(next)&&!old.equals(next)&&graphics.containsKey(next),"Invalid replacement");result.add(new ReplacementOp(id,old,next));}
  return result;
 }
 final File payload; final Map<String,String> graphics; final File root; final Map<String,String> dependencies; final String component,version;
 private ComponentPackage(File p,Map<String,String> d,String c,String v,Map<String,String> g,List<ReplacementOp> ops,Map<String,List<Map<String,Object>>> add,Map<String,List<Map<String,Object>>> snap,boolean independent){this.independent=independent;snapshot=snap;additions=add;replacements=Collections.unmodifiableList(new ArrayList<>(ops));payload=p;root=p.getParentFile();graphics=Collections.unmodifiableMap(new TreeMap<>(g));dependencies=Collections.unmodifiableMap(d);component=c;version=v;}
 static String hash(InputStream in,long size)throws Exception {MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];long n=0;int k;while((k=in.read(b))!=-1){if(k==0||k>size-n)throw new IOException("Size mismatch");d.update(b,0,k);n+=k;}if(n!=size)throw new IOException("Truncated");StringBuilder h=new StringBuilder();for(byte x:d.digest())h.append(String.format(Locale.ROOT,"%02x",x&255));return h.toString();}
 static Map<String,Object> json(byte[] b)throws Exception{return ReleaseManifest.obj(StrictJson.parse(ReleaseNetwork.utf8(b)));}
 static byte[] read(ZipFile z,ZipEntry e)throws IOException {if(e.getSize()<0||e.getSize()>META)throw new IOException("Metadata limit");try(InputStream in=z.getInputStream(e)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(n==0||n>META-out.size())throw new IOException("Metadata limit");out.write(b,0,n);}if(out.size()!=e.getSize())throw new IOException("Metadata size");return out.toByteArray();}}
 static void check(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
 static ComponentPackage stage(File archive,ReleaseManifest.Component expected,String component,File privateDir)throws Exception {
  String kind=ComponentOwnership.kind(component),entry="data/"+component+".sqlite";
  check(privateDir.isDirectory()&&privateDir.getCanonicalFile().equals(privateDir.getAbsoluteFile()),"Invalid staging directory");
  check(archive.isFile()&&archive.length()==expected.full.bytes&&archive.length()<=LIMIT,"Archive size");
  try(InputStream in=new FileInputStream(archive)){check(hash(in,expected.full.bytes).equals(expected.full.sha256),"Archive hash");}
  try(ZipFile z=new ZipFile(archive)){
   Map<String,ZipEntry> entries=new HashMap<>();long total=0;Enumeration<? extends ZipEntry> en=z.entries();while(en.hasMoreElements()){ZipEntry e=en.nextElement();String n=e.getName();check(n.equals(entry)||n.equals("package.json")||n.equals("checksums.json")||GenerationFiles.graphic(n),"Unexpected path");check(!e.isDirectory()&&entries.put(n,e)==null&&e.getSize()>=0&&e.getSize()<=LIMIT-total,"Invalid ZIP entry");total+=e.getSize();check(entries.size()<=4099,"Entry limit");}check(entries.containsKey(entry)&&entries.containsKey("package.json")&&entries.containsKey("checksums.json")&&entries.size()<=4099,"Missing entry or entry limit");
   byte[] raw=read(z,entries.get("package.json"));Map<String,Object> m=json(raw),cs=json(read(z,entries.get("checksums.json")));
   ReleaseManifest.keys(m,"format profile component type to schema_version dependency_table_sha256 tables search_kind","graphic_replacements graphic_additions graphic_snapshot");
   boolean independent=INDEPENDENT.equals(m.get("profile"));
   check(!independent||ReleaseManifest.compare(expected.minApp,"0.9.3")>=0,"Independent FULL requires application 0.9.3");
   check(ReleaseManifest.num(m.get("format"),1,1)==1&&ReleaseManifest.num(m.get("schema_version"),1,1)==expected.schema&&("host-test-data-only".equals(m.get("profile"))||"release-full-graphics-v1".equals(m.get("profile"))||FULL.equals(m.get("profile"))||independent)&&"full".equals(m.get("type"))&&component.equals(m.get("component"))&&expected.version.equals(m.get("to"))&&kind.equals(m.get("search_kind"))&&ComponentOwnership.tables(component).equals(m.get("tables")),"Package metadata mismatch");
   Map<String,Object> deps=ReleaseManifest.obj(m.get("dependency_table_sha256"));check(deps.keySet().equals(ComponentOwnership.dependencies(component,independent)),"Dependency coverage");Map<String,String> hashes=new TreeMap<>();for(String t:deps.keySet())hashes.put(t,ReleaseManifest.match(deps.get(t),"[0-9a-f]{64}"));
   Set<String> wanted=new HashSet<>(entries.keySet());wanted.remove("checksums.json");check(cs.keySet().equals(wanted),"Checksum coverage");
   Map<String,String> graphics=new TreeMap<>();Map<String,Long> sizes=new TreeMap<>();
   for(String n:wanted){Map<String,Object> c=ReleaseManifest.obj(cs.get(n));ReleaseManifest.keys(c,"bytes sha256","");long size=ReleaseManifest.num(c.get("bytes"),1,LIMIT);String sha=ReleaseManifest.match(c.get("sha256"),"[0-9a-f]{64}");check(size==entries.get(n).getSize(),"Entry size");sizes.put(n,size);if(n.equals("package.json")){check(hash(new ByteArrayInputStream(raw),raw.length).equals(sha),"Metadata hash");}else if(GenerationFiles.graphic(n)){check(FULL.equals(m.get("profile"))||independent&&"maps".equals(component)||("release-full-graphics-v1".equals(m.get("profile"))&&sha.equals(n.substring(9,73))),"Graphic profile or hash path");graphics.put(n,sha);}}
   boolean full=FULL.equals(m.get("profile"))||independent&&"maps".equals(component);
   check(!independent||(!m.containsKey("graphic_additions")&&!m.containsKey("graphic_replacements")&&(full||graphics.isEmpty())),"Invalid independent FULL graphics");
   check(full==m.containsKey("graphic_snapshot"),"Snapshot profile mismatch");
   check(!full||(!m.containsKey("graphic_additions")&&!m.containsKey("graphic_replacements")),"Mixed snapshot and delta");
   Map<String,List<Map<String,Object>>> snap=registryRows(m,component,graphics,true);
   Map<String,GraphicRegistryPlan.Size> snapshotSizes=full?validateSnapshot(snap,graphics.keySet()):Collections.emptyMap();
   List<ReplacementOp> ops=replacements(m,component,graphics);
   Map<String,List<Map<String,Object>>> add=additions(m,component,graphics);
   check(privateDir.getUsableSpace()>=total,"Insufficient staging space");
   File folder=new File(privateDir,"component-"+UUID.randomUUID());check(folder.mkdir(),"Cannot create stage");File payload=new File(folder,"payload.sqlite");File gd=new File(folder,"graphics");boolean ok=false;try{
    if(!graphics.isEmpty())check(gd.mkdir(),"Cannot create graphics stage");
    for(String n:wanted){if(n.equals("package.json"))continue;File dest=n.equals(entry)?payload:GenerationFiles.child(folder,n);String sha=ReleaseManifest.match(ReleaseManifest.obj(cs.get(n)).get("sha256"),"[0-9a-f]{64}");try(InputStream in=z.getInputStream(entries.get(n))){SeedCopy.copy(in,dest,sizes.get(n),sha);}if(!n.equals(entry)){validatePng(dest);if(full){GraphicRegistryPlan.Size sz=snapshotSizes.get(n);try(DataInputStream in=new DataInputStream(new FileInputStream(dest))){in.skipBytes(16);check(in.readInt()==sz.w&&in.readInt()==sz.h,"Snapshot PNG dimensions");}}}}
    ok=true;return new ComponentPackage(payload,hashes,component,expected.version,graphics,ops,add,snap,independent);
   }finally{if(!ok){payload.delete();File[] fs=gd.listFiles();if(fs!=null)for(File f:fs)f.delete();gd.delete();folder.delete();}}
  }
 }
 static Map<String,GraphicRegistryPlan.Size> validateSnapshot(Map<String,List<Map<String,Object>>> snap,Set<String> paths)throws IOException {
  Map<Long,Map<String,Object>> sources=GraphicRegistryPlan.keyed(snap.get("src_source_file"),"id"),main=GraphicRegistryPlan.keyed(snap.get("src_graphic"),"id"),extra=GraphicRegistryPlan.keyed(snap.get("runtime_supplemental_graphic"),"graphic_id"),runtime=GraphicRegistryPlan.keyed(snap.get("runtime_resource"),"graphic_id");
  Map<Long,Map<String,Object>> all=new HashMap<>(main);
  for(Map.Entry<Long,Map<String,Object>> e:extra.entrySet())check(all.put(e.getKey(),e.getValue())==null,"Snapshot ID collision");
  check(all.keySet().equals(runtime.keySet()),"Snapshot resource coverage");
  for(Map<String,Object> row:main.values())check(sources.containsKey(row.get("source_id")),"Snapshot source missing");
  Map<String,GraphicRegistryPlan.Size> sizes=new TreeMap<>();
  for(Map.Entry<Long,Map<String,Object>> e:runtime.entrySet()){
   Map<String,Object> r=e.getValue();GraphicRegistryPlan.metadata(all.get(e.getKey()),r);
   String path=GraphicRegistryPlan.str(r.get("png_path"));GraphicRegistryPlan.Size size=new GraphicRegistryPlan.Size(r);GraphicRegistryPlan.Size old=sizes.put(path,size);check(old==null||old.equals(size),"Snapshot dimensions conflict");
  }
  check(sizes.keySet().equals(paths),"Snapshot PNG coverage");return sizes;
 }
 static void validatePng(File f)throws IOException{try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){check(in.readLong()==0x89504e470d0a1a0aL&&in.readInt()==13&&in.readInt()==0x49484452,"PNG header");int w=in.readInt(),h=in.readInt();check(w>0&&h>0&&w<=8192&&h<=8192&&(long)w*h<=16777216,"PNG dimensions");}}
}
