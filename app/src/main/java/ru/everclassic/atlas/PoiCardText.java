package ru.everclassic.atlas;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Presentation only: never rewrite source or search text. */
final class PoiCardText {
    private static final Pattern TECH_UID=Pattern.compile("^UID:[ \\t]*([0-9]+)[ \\t]*(?:\\r?\\n|$)");
    private static final Pattern DESC_UID=Pattern.compile("^UID:[ \\t]*([0-9]+)(?=\\s|$)\\s*");
    static String description(String title,String source,String technical){
        String body=source==null?"":source.trim();
        Matcher tech=TECH_UID.matcher(technical==null?"":technical);
        Matcher prefix=DESC_UID.matcher(body);
        if(tech.find()&&prefix.find()&&tech.group(1).equals(prefix.group(1)))body=body.substring(prefix.end()).trim();
        String name=title==null?"":title.trim();
        if(name.isEmpty())return body;
        if(body.equals(name))return "";
        // Exact title followed by an explicit separator only. Never remove a word prefix.
        if(body.startsWith(name)){
            String rest=body.substring(name.length());
            if(rest.startsWith(":")||rest.startsWith("\n")||rest.startsWith("\r\n"))
                return (rest.startsWith(":")?rest.substring(1):rest).trim();
        }
        return body;
    }
    private PoiCardText(){}
}
