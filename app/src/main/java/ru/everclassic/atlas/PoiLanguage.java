package ru.everclassic.atlas;
public final class PoiLanguage {
 private PoiLanguage(){}
 public static boolean present(String s){if(s==null)return false;for(int i=0;i<s.length();i++)if(!Character.isWhitespace(s.charAt(i))&&!Character.isSpaceChar(s.charAt(i)))return true;return false;}
 private static String first(String a,String b){return present(a)?a:present(b)?b:"";}
 public static String description(boolean english,String tooltip,String localTooltip){return english?first(tooltip,localTooltip):first(localTooltip,tooltip);}
 static String fromDescription(String value){if(!present(value))return "";String s=value.replaceFirst("(?i)^\\s*UID\\s*:\\s*[0-9]+\\s*","").trim();int colon=s.indexOf(':');if(colon>0&&present(s.substring(0,colon))&&!s.substring(0,colon).matches("(?iu)quest|квест|note|примечание|level|уровень|uid"))return s.substring(0,colon).trim();return s;}
 public static String name(boolean english,String name,String localName,String tooltip,String localTooltip){if(!english&&present(localName))return localName;if(present(name))return name;return english?first(fromDescription(tooltip),fromDescription(localTooltip)):first(fromDescription(localTooltip),fromDescription(tooltip));}
}
