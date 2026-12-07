package ru.everclassic.atlas;
import java.util.*;
import java.math.*;
import java.util.regex.*;

final class ReleaseManifest {
 static final List<String> NAMES=Collections.unmodifiableList(Arrays.asList("app","maps","poi","infocenter"));
 final String release; final Map<String,Component> components;
 private ReleaseManifest(String r,Map<String,Component> c){release=r;components=Collections.unmodifiableMap(c);}
 static final class Asset {final String tag,file,sha256;final long bytes; Asset(Map<String,Object> m){tag=segment(m.get("release_tag"));file=segment(m.get("file"));sha256=match(m.get("sha256"),"[0-9a-f]{64}");bytes=num(m.get("bytes"),1,Long.MAX_VALUE);}}
 static final class Component {final String version,minApp;final long free,code;final int api,schema;final Map<String,String> requires;final Asset full;final String changes,published;
 private Component(String name,String version,long code,int api,String minApp){this.version=ver(version);this.code=code;this.api=api;this.schema=name.equals("app")?0:1;this.minApp=minApp;this.requires=Collections.emptyMap();this.full=null;this.free=0;this.changes="Bundled baseline";this.published=null;}
 static Component bundled(String name,String version,long code,int api,String minApp){if(!NAMES.contains(name))throw bad("baseline name");return new Component(name,version,code,api,minApp);}
 private Component(String name,Map<String,Object> m){boolean app=name.equals("app");keys(m,"version full published_at changes_ru required_free_bytes "+(app?"version_code min_android_api":"schema_version min_app_version"),app?"":"requires incremental");version=ver(m.get("version"));full=asset(m.get("full"));changes=str(m.get("changes_ru"));published=date(m.get("published_at"));free=num(m.get("required_free_bytes"),0,Long.MAX_VALUE);Map<String,String> r=new LinkedHashMap<>();if(app){code=num(m.get("version_code"),1,Integer.MAX_VALUE);api=(int)num(m.get("min_android_api"),23,Integer.MAX_VALUE);schema=0;minApp=null;}else{code=0;api=0;schema=(int)num(m.get("schema_version"),1,1);minApp=ver(m.get("min_app_version"));if(m.containsKey("requires")){Map<String,Object> deps=obj(m.get("requires"));for(String d:deps.keySet()){if(!NAMES.contains(d))throw bad("dependency name");String e=str(deps.get(d));range(version,e);r.put(d,e);}}if(m.containsKey("incremental")){Object a=m.get("incremental");if(!(a instanceof List))throw bad("incremental array");for(Object o:(List<?>)a){Map<String,Object> delta=obj(o);keys(delta,"release_tag file bytes sha256 from to","");new Asset(delta);String from=ver(delta.get("from")),to=ver(delta.get("to"));if(!to.equals(version)||compare(from,to)>=0)throw bad("delta versions");}}}requires=Collections.unmodifiableMap(r);}
 }
 static ReleaseManifest parse(SignedManifest s){return parseText(s.text());}

 static ReleaseManifest parseText(String s){Map<String,Object> m=obj(StrictJson.parse(s));keys(m,"manifest_version release channel components","");num(m.get("manifest_version"),1,1);if(!"stable".equals(m.get("channel")))throw bad("channel");Map<String,Object> cs=obj(m.get("components"));keys(cs,"app maps poi infocenter","");Map<String,Component> out=new LinkedHashMap<>();for(String n:NAMES)out.put(n,new Component(n,obj(cs.get(n))));return new ReleaseManifest(ver(m.get("release")),out);}
 static IllegalArgumentException bad(String s){return new IllegalArgumentException(s);}
 @SuppressWarnings("unchecked") static Map<String,Object> obj(Object o){if(!(o instanceof Map))throw bad("object required");return (Map<String,Object>)o;}
 static void keys(Map<String,Object> m,String required,String optional){Set<String> r=new HashSet<>(Arrays.asList(required.split(" ")));Set<String> a=new HashSet<>(r);if(!optional.isEmpty())a.addAll(Arrays.asList(optional.split(" ")));if(!m.keySet().containsAll(r)||!a.containsAll(m.keySet()))throw bad("unexpected or missing fields");}
 static String str(Object o){if(!(o instanceof String))throw bad("string required");return (String)o;}
 static String match(Object o,String p){String s=str(o);if(!s.matches(p))throw bad("invalid string");return s;}
 static String segment(Object o){return match(o,"[A-Za-z0-9][A-Za-z0-9._-]{0,199}");}
 static long num(Object o,long lo,long hi){if(!(o instanceof BigDecimal))throw bad("number required");BigDecimal b=(BigDecimal)o;if(b.compareTo(BigDecimal.valueOf(lo))<0||b.compareTo(BigDecimal.valueOf(hi))>0)throw bad("number bound");try{return b.longValueExact();}catch(ArithmeticException e){throw bad("integer required");}}
 static String ver(Object o){return match(o,"(0|[1-9][0-9]{0,63})\\.(0|[1-9][0-9]{0,63})\\.(0|[1-9][0-9]{0,63})");}
 static int compare(String a,String b){String[] x=ver(a).split("\\."),y=ver(b).split("\\.");for(int i=0;i<3;i++){int c=new BigInteger(x[i]).compareTo(new BigInteger(y[i]));if(c!=0)return c;}return 0;}
 static boolean range(String version,String expression){boolean ok=true;for(String t:expression.split(" ",-1)){Matcher m=Pattern.compile("(>=|<=|>|<|=)?(.+)").matcher(t);if(!m.matches())throw bad("range");int c=compare(version,m.group(2));String op=m.group(1);if(op==null)op="=";switch(op){case ">=":ok &= c>=0;break;case "<=":ok &= c<=0;break;case ">":ok &= c>0;break;case "<":ok &= c<0;break;default:ok &= c==0;}}return ok;}
 static Asset asset(Object o){Map<String,Object> m=obj(o);keys(m,"release_tag file bytes sha256","");return new Asset(m);}

 static String date(Object o){String s=str(o);Matcher m=Pattern.compile("([0-9]{4})-([0-9]{2})-([0-9]{2})[Tt]([0-9]{2}):([0-9]{2}):([0-9]{2})(?:\\.[0-9]+)?(?:[Zz]|[+-]([0-9]{2}):([0-9]{2}))").matcher(s);if(!m.matches())throw bad("date");GregorianCalendar c=new GregorianCalendar(TimeZone.getTimeZone("UTC"));c.setGregorianChange(new Date(Long.MIN_VALUE));c.clear();c.setLenient(false);c.set(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2))-1,Integer.parseInt(m.group(3)),Integer.parseInt(m.group(4)),Integer.parseInt(m.group(5)),Integer.parseInt(m.group(6)));c.getTimeInMillis();if(m.group(7)!=null&&(Integer.parseInt(m.group(7))>23||Integer.parseInt(m.group(8))>59))throw bad("offset");return s;}
}
