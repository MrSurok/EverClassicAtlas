package ru.everclassic.atlas;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Presentation aliases for confirmed catalog bindings; ambiguity fails closed. */
final class ZoneDisplayNames {
    private final Map<String,String> names=new HashMap<>();
    private final Set<String> ambiguous=new HashSet<>();
    void add(String node,String name){
        if(node==null||node.isEmpty()||name==null||name.trim().isEmpty())return;
        name=name.trim();
        boolean russian=false;
        for(int i=0;i<name.length();i++)if(Character.UnicodeBlock.of(name.charAt(i))==Character.UnicodeBlock.CYRILLIC&&Character.isLetter(name.charAt(i))){russian=true;break;}
        if(!russian||ambiguous.contains(node))return;
        String old=names.get(node);
        if(old!=null&&!old.equals(name)){names.remove(node);ambiguous.add(node);}
        else names.put(node,name);
    }
    String resolve(String node,String fallback){
        if(node==null)return fallback;
        return names.getOrDefault(node,fallback);
    }
}
