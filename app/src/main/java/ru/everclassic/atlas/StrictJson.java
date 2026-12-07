package ru.everclassic.atlas;
import java.util.*;
import java.math.BigDecimal;

final class StrictJson {
 private final String s; private int i;
 private StrictJson(String s){this.s=s;}
 static Object parse(String s){StrictJson p=new StrictJson(s);Object v=p.value(0);p.ws();if(p.i!=s.length())throw bad();return v;}
 private static IllegalArgumentException bad(){return new IllegalArgumentException("Invalid JSON");}
 private void ws(){while(i<s.length()&&" \r\n\t".indexOf(s.charAt(i))>=0)i++;}
 private boolean take(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
 private void need(char c){if(!take(c))throw bad();}
 private Object value(int depth){if(depth>32)throw bad();ws();if(i>=s.length())throw bad();char c=s.charAt(i);
 if(c=='{'){i++;Map<String,Object> m=new LinkedHashMap<>();if(take('}'))return m;do{ws();String k=str();if(m.containsKey(k))throw bad();need(':');m.put(k,value(depth+1));}while(take(','));need('}');return m;}
 if(c=='['){i++;List<Object> a=new ArrayList<>();if(take(']'))return a;do{a.add(value(depth+1));}while(take(','));need(']');return a;}
 if(c=='"')return str();for(String k:new String[]{"true","false","null"})if(s.startsWith(k,i)){i+=k.length();return k.equals("null")?null:Boolean.valueOf(k);}
 int start=i;if(c=='-')i++;if(i>=s.length())throw bad();if(s.charAt(i)=='0')i++;else{if(s.charAt(i)<'1'||s.charAt(i)>'9')throw bad();digits();}if(i<s.length()&&s.charAt(i)=='.'){i++;digits();}if(i<s.length()&&(s.charAt(i)=='e'||s.charAt(i)=='E')){i++;if(i<s.length()&&(s.charAt(i)=='+'||s.charAt(i)=='-'))i++;digits();}if(i-start>128)throw bad();try{return new BigDecimal(s.substring(start,i));}catch(NumberFormatException e){throw bad();}}
 private void digits(){int n=i;while(i<s.length()&&s.charAt(i)>='0'&&s.charAt(i)<='9')i++;if(n==i)throw bad();}
 private String str(){if(i>=s.length()||s.charAt(i++)!='"')throw bad();StringBuilder b=new StringBuilder();while(i<s.length()){char c=s.charAt(i++);if(c=='"'){for(int j=0;j<b.length();j++){char x=b.charAt(j);if(Character.isHighSurrogate(x)){if(++j>=b.length()||!Character.isLowSurrogate(b.charAt(j)))throw bad();}else if(Character.isLowSurrogate(x))throw bad();}return b.toString();}if(c<32)throw bad();if(c=='\\'){if(i>=s.length())throw bad();c=s.charAt(i++);switch(c){case '"':case '\\':case '/':break;case 'b':c='\b';break;case 'f':c='\f';break;case 'n':c='\n';break;case 'r':c='\r';break;case 't':c='\t';break;case 'u':int n=0;for(int j=0;j<4;j++){if(i>=s.length())throw bad();char h=s.charAt(i++);int d="0123456789abcdef".indexOf(Character.toLowerCase(h));if(d<0||h>127)throw bad();n=n*16+d;}c=(char)n;break;default:throw bad();}}b.append(c);}throw bad();}
}
