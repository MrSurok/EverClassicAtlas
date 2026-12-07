package ru.everclassic.atlas;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.io.IOException;

final class TableDigest {
 static String hex(byte[] b){char[] h="0123456789abcdef".toCharArray(),r=new char[b.length*2];for(int i=0;i<b.length;i++){r[2*i]=h[(b[i]&255)>>>4];r[2*i+1]=h[b[i]&15];}return new String(r);}
 static String real(double d)throws IOException{
  if(Double.isNaN(d)||Double.isInfinite(d))throw new IOException("Nonfinite SQLite real");
  if(d==0)return Double.doubleToRawLongBits(d)<0?"-0.0":"0.0";
  BigDecimal exact=new BigDecimal(Math.abs(d)), b=null;
  for(int p=1;p<=17;p++){BigDecimal c=exact.round(new MathContext(p,RoundingMode.HALF_EVEN));if(c.doubleValue()==Math.abs(d)){b=c.stripTrailingZeros();break;}}
  if(b==null)throw new IOException("Cannot encode real");
  String digits=b.unscaledValue().abs().toString();int e=digits.length()-b.scale()-1;String s;
  if(e>=-4&&e<16){s=b.toPlainString();if(s.indexOf('.')<0)s+=".0";}
  else{s=digits.substring(0,1)+(digits.length()>1?"."+digits.substring(1):"")+"e"+(e<0?"-":"+")+(Math.abs(e)<10?"0":"")+Math.abs(e);}
  return d<0?"-"+s:s;
 }
 static void string(StringBuilder b,String s)throws IOException{b.append('"');for(int i=0;i<s.length();i++){char c=s.charAt(i);switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;case '\b':b.append("\\b");break;case '\f':b.append("\\f");break;case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;default:if(c<32)b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));else if(Character.isHighSurrogate(c)){if(i+1>=s.length()||!Character.isLowSurrogate(s.charAt(i+1)))throw new IOException("Invalid Unicode");b.append(c).append(s.charAt(++i));}else if(Character.isLowSurrogate(c))throw new IOException("Invalid Unicode");else b.append(c);}}b.append('"');}
 static byte[] row(Object[] a)throws IOException{StringBuilder b=new StringBuilder("[");for(int i=0;i<a.length;i++){if(i>0)b.append(',');Object v=a[i];if(v==null)b.append("null");else if(v instanceof String)string(b,(String)v);else if(v instanceof Long||v instanceof Integer)b.append(v);else if(v instanceof Double)b.append(real((Double)v));else if(v instanceof byte[])b.append("{\"blob\":\"").append(hex((byte[])v)).append("\"}");else throw new IOException("Unknown SQLite value");}return b.append(']').toString().getBytes(StandardCharsets.UTF_8);}
 static final class Accumulator {final MessageDigest digest;final List<byte[]> rows=new ArrayList<>();final int width;Accumulator(String[] cols)throws Exception{width=cols.length;digest=MessageDigest.getInstance("SHA-256");digest.update(row(cols));}void add(Object[] values)throws Exception{if(values.length!=width||rows.size()>=1000000)throw new IOException("Row limit or width");rows.add(digestFor(values));}byte[] digestFor(Object[] a)throws Exception{return MessageDigest.getInstance("SHA-256").digest(row(a));}String finish(){rows.sort((a,b)->{for(int i=0;i<a.length;i++){int d=(a[i]&255)-(b[i]&255);if(d!=0)return d;}return 0;});for(byte[] r:rows)digest.update(r);return hex(digest.digest());}}
}
