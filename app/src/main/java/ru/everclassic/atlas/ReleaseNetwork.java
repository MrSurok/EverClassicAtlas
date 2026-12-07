package ru.everclassic.atlas;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.security.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;


final class ReleaseNetwork {
 static final String BASE="https://github.com/MrSurok/EverClassicAtlas/releases/download/";
 static final String LATEST="https://api.github.com/repos/MrSurok/EverClassicAtlas/releases/latest";
 static final Set<String> HOSTS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com")));
 static final class NoStableRelease extends IOException {
  NoStableRelease(){super("No stable release published");}
 }
 interface Cancel {boolean cancelled();}
 interface Progress {void update(long received,long total);}
 interface Transport {InputStream open(String url,Cancel cancel)throws IOException;}
 interface Connection {URLConnection open(URL url)throws IOException;}
 interface Auth {SignedManifest verify(InputStream raw,InputStream sig)throws Exception;}
 interface History {void accept(SignedManifest signed)throws Exception;}
 interface Publish {void publish(File tmp,File dest)throws Exception;}
 static void check(Cancel c)throws InterruptedIOException {if(Thread.currentThread().isInterrupted()||c.cancelled())throw new InterruptedIOException("Cancelled");}
 static URI trusted(String value)throws IOException {try{URI u=new URI(value);if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||!HOSTS.contains(u.getHost().toLowerCase(Locale.ROOT))||u.getRawUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||u.getRawFragment()!=null)throw new IOException("Untrusted URL");return u;}catch(URISyntaxException e){throw new IOException("Invalid URL",e);}}
 static String assetUrl(String tag,String file){return BASE+ReleaseManifest.segment(tag)+"/"+ReleaseManifest.segment(file);}
 static String redirect(String current,String location)throws IOException {if(location==null||location.isEmpty())throw new IOException("Missing redirect");try{return trusted(trusted(current).resolve(new URI(location)).toString()).toString();}catch(URISyntaxException e){throw new IOException("Invalid redirect",e);}}
 static boolean redirectCode(int s){return s==301||s==302||s==303||s==307||s==308;}
 static InputStream https(String url,Cancel cancel)throws IOException {return https(url,cancel,URL::openConnection);}
 static InputStream https(String url,Cancel cancel,Connection connection)throws IOException {
  for(int hops=0;hops<=5;hops++){check(cancel);URI uri=trusted(url);URLConnection opened=connection.open(uri.toURL());if(!(opened instanceof HttpsURLConnection))throw new IOException("HTTPS required");HttpsURLConnection c=(HttpsURLConnection)opened;boolean handed=false;
   try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(30000);c.setReadTimeout(30000);c.setUseCaches(false);c.setRequestProperty("User-Agent","EverClassicAtlas-Updater/" + BuildConfig.VERSION_NAME);c.setRequestProperty("Accept-Encoding","identity");int status=c.getResponseCode();check(cancel);
    if(redirectCode(status)){url=redirect(url,c.getHeaderField("Location"));continue;}
    if(status==404&&LATEST.equals(url))throw new NoStableRelease();
    if(status!=200)throw new IOException("HTTP "+status);String encoding=c.getContentEncoding();if(encoding!=null&&!"identity".equalsIgnoreCase(encoding))throw new IOException("Unexpected content encoding");InputStream in=c.getInputStream();handed=true;return new FilterInputStream(in){public void close()throws IOException{try{super.close();}finally{c.disconnect();}}};
   }finally{if(!handed)c.disconnect();}}
  throw new IOException("Too many redirects");
 }
 static byte[] read(Transport transport,String url,int limit,Cancel cancel)throws IOException {trusted(url);check(cancel);try(InputStream in=transport.open(url,cancel)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];for(;;){check(cancel);int n=in.read(buf);check(cancel);if(n<0)break;if(n==0||n>limit-out.size())throw new IOException("Invalid response size");out.write(buf,0,n);}if(out.size()==0)throw new IOException("Empty response");return out.toByteArray();}}
 static String utf8(byte[] raw)throws CharacterCodingException{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString();}
 static final class Fetched {final SignedManifest signed;final ReleaseManifest manifest;final String tag;private final byte[] signature;private Fetched(SignedManifest s,ReleaseManifest m,String t,byte[] sig){signed=s;manifest=m;tag=t;signature=sig.clone();}byte[] signature(){return signature.clone();}}
 static Fetched restore(SignedManifest signed,byte[] signature){return new Fetched(signed,ReleaseManifest.parse(signed),null,signature);}
 static Fetched fetch(Transport transport,Auth auth,History history,Cancel cancel)throws Exception {
  Map<String,Object> meta=ReleaseManifest.obj(StrictJson.parse(utf8(read(transport,LATEST,2*SignedManifest.MAX_MANIFEST,cancel))));
  if(!Boolean.FALSE.equals(meta.get("draft"))||!Boolean.FALSE.equals(meta.get("prerelease")))throw new IOException("Not a stable release");String tag=ReleaseManifest.segment(meta.get("tag_name"));
  byte[] raw=read(transport,assetUrl(tag,"manifest.json"),SignedManifest.MAX_MANIFEST,cancel),sig=read(transport,assetUrl(tag,"manifest.sig"),SignedManifest.MAX_SIGNATURE,cancel);
  SignedManifest signed=auth.verify(new ByteArrayInputStream(raw),new ByteArrayInputStream(sig));ReleaseManifest m=ReleaseManifest.parse(signed);check(cancel);history.accept(signed);return new Fetched(signed,m,tag,sig);
 }
 static File download(Fetched release,String component,File dir,Transport transport,Publish publish,Cancel cancel,Progress progress)throws Exception {
  ReleaseManifest.Component c=release.manifest.components.get(component);if(c==null)throw new IOException("Unknown component");ReleaseManifest.Asset a=c.full;
  if(!dir.isDirectory()||!dir.getCanonicalFile().equals(dir.getAbsoluteFile()))throw new IOException("Invalid private staging directory");File dest=new File(dir,a.file);if(dest.exists())throw new IOException("Destination exists");if(dir.getUsableSpace()<Math.max(a.bytes,c.free))throw new IOException("Insufficient storage");check(cancel);
  File tmp=File.createTempFile(".download-",".part",dir);try{MessageDigest digest=MessageDigest.getInstance("SHA-256");long count=0;
   try(InputStream in=transport.open(assetUrl(a.tag,a.file),cancel);FileOutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[65536];for(;;){check(cancel);int n=in.read(buf);check(cancel);if(n<0)break;if(n==0||n>a.bytes-count)throw new IOException("Asset size mismatch");out.write(buf,0,n);digest.update(buf,0,n);count+=n;progress.update(count,a.bytes);}if(count!=a.bytes)throw new IOException("Asset truncated");StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));if(!a.sha256.equals(hex.toString()))throw new IOException("Asset SHA-256 mismatch");out.getFD().sync();}
   check(cancel);publish.publish(tmp,dest);return dest;
  }finally{if(!tmp.delete()&&tmp.exists())throw new IOException("Cannot remove temporary download");}
 }
 private ReleaseNetwork(){}
}
