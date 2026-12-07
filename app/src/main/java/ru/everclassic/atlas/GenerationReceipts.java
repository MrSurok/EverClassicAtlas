package ru.everclassic.atlas;
import java.io.*;
import java.util.*;

final class GenerationReceipts {
 static final String FILE="component_receipts.bin";
 static final List<String> DATA=Collections.unmodifiableList(Arrays.asList("maps","poi","infocenter"));
 static final int MAGIC=0x41545231;
 static final class Receipt {
  private final byte[] raw,sig;
  private Receipt(byte[] r,byte[] s){raw=r.clone();sig=s.clone();}
  static Receipt verify(byte[] r,byte[] s,ReleaseNetwork.Auth auth)throws Exception {
   SignedManifest m=auth.verify(new ByteArrayInputStream(r),new ByteArrayInputStream(s));
   ReleaseManifest.parse(m);return new Receipt(m.bytes(),s);
  }
  SignedManifest authenticate(ReleaseNetwork.Auth auth)throws Exception{return auth.verify(new ByteArrayInputStream(raw),new ByteArrayInputStream(sig));}
 }
 static void check(boolean ok,String message)throws IOException{if(!ok)throw new IOException(message);}
 static Map<String,String> versions(File dir,String id)throws Exception{
  check(GenerationFiles.id(id),"Invalid generation ID");
  Map<String,Object> g=ReleaseManifest.obj(StrictJson.parse(ReleaseNetwork.utf8(GenerationFiles.readSmall(GenerationFiles.file(dir,"generation.json"),1048576))));
  check(id.equals(g.get("id")),"Generation ID mismatch");Map<String,Object> v=ReleaseManifest.obj(g.get("versions"));
  check(v.keySet().equals(new HashSet<>(DATA)),"Invalid data components");Map<String,String> out=new LinkedHashMap<>();for(String n:DATA)out.put(n,ReleaseManifest.ver(v.get(n)));return out;
 }
 static Map<String,SignedManifest> validate(Map<String,String> versions,Map<String,Receipt> receipts,ReleaseNetwork.Auth auth)throws Exception{
  check(DATA.containsAll(receipts.keySet()),"Unexpected component receipt");Map<String,SignedManifest> out=new LinkedHashMap<>();
  for(String n:DATA)if(receipts.containsKey(n)){Receipt r=receipts.get(n);check(r!=null,"Null receipt");SignedManifest s=r.authenticate(auth);check(ReleaseManifest.parse(s).components.get(n).version.equals(versions.get(n)),"Receipt version mismatch: "+n);out.put(n,s);}return Collections.unmodifiableMap(out);
 }

 static Map<String,Receipt> next(Map<String,String> before,Map<String,String> after,Map<String,Receipt> old,Set<String> imported,Receipt release,ReleaseNetwork.Auth auth)throws Exception{
  check(before.keySet().equals(new HashSet<>(DATA))&&after.keySet().equals(before.keySet())&&DATA.containsAll(imported),"Invalid component set");validate(before,old,auth);
  Map<String,Receipt> out=new LinkedHashMap<>(old);for(String n:DATA){if(imported.contains(n)){check(release!=null,"Missing imported receipt");out.put(n,release);}else check(before.get(n).equals(after.get(n)),"Unrecorded version change");}validate(after,out,auth);return Collections.unmodifiableMap(out);
 }
 static void write(File dir,String id,Map<String,Receipt> receipts,ReleaseNetwork.Auth auth)throws Exception{
  validate(versions(dir,id),receipts,auth);String digest=GenerationFiles.sha(GenerationFiles.file(dir,"generation.json"));File f=GenerationFiles.child(dir,FILE);check(f.createNewFile(),"Receipt file exists");boolean ok=false;
  try{try(FileOutputStream file=new FileOutputStream(f);DataOutputStream out=new DataOutputStream(file)){out.writeInt(MAGIC);out.writeUTF(id);out.writeUTF(digest);out.writeInt(receipts.size());for(String n:DATA)if(receipts.containsKey(n)){Receipt r=receipts.get(n);out.writeUTF(n);out.writeInt(r.raw.length);out.write(r.raw);out.writeInt(r.sig.length);out.write(r.sig);}out.flush();file.getFD().sync();}ok=true;}finally{if(!ok)f.delete();}
 }
 static byte[] readBytes(DataInputStream in,int max)throws IOException{int n=in.readInt();check(n>0&&n<=max,"Receipt field length");byte[] b=new byte[n];in.readFully(b);return b;}
 static Map<String,Receipt> read(File dir,String id,ReleaseNetwork.Auth auth)throws Exception{
  Map<String,String> v=versions(dir,id);File f=GenerationFiles.file(dir,FILE);check(f.length()<=4L*1024*1024,"Receipt file too large");Map<String,Receipt> out=new LinkedHashMap<>();
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){check(in.readInt()==MAGIC&&id.equals(in.readUTF()),"Receipt generation mismatch");check(GenerationFiles.sha(GenerationFiles.file(dir,"generation.json")).equals(in.readUTF()),"Receipt metadata mismatch");int count=in.readInt();check(count>=0&&count<=3,"Receipt count");for(int i=0;i<count;i++){String n=in.readUTF();check(DATA.contains(n)&&!out.containsKey(n),"Invalid receipt component");out.put(n,Receipt.verify(readBytes(in,SignedManifest.MAX_MANIFEST),readBytes(in,SignedManifest.MAX_SIGNATURE),auth));}check(in.read()==-1,"Trailing receipt data");}validate(v,out,auth);return Collections.unmodifiableMap(out);
 }
 private GenerationReceipts(){}
}
