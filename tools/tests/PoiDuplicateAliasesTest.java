package ru.everclassic.atlas;
import java.util.*;
public final class PoiDuplicateAliasesTest {
    static int checks;
    static void check(boolean b){if(!b)throw new AssertionError("case "+checks);checks++;}
    public static void main(String[] args){
        PoiDuplicateAliases a=new PoiDuplicateAliases(true),off=new PoiDuplicateAliases(false);
        Set<String> keys=new HashSet<>(),ids=new HashSet<>();
        check(PoiDuplicateAliases.PAIRS.length==213);
        for(String pair:PoiDuplicateAliases.PAIRS){String[] p=pair.split(",");check(a.key(p[0]).equals(a.key(p[1])));keys.add(a.key(p[0]));ids.addAll(Arrays.asList(p));}
        check(keys.size()==191);check(ids.size()==395);check(a.members("o4527:0").size()==5);
        check(a.members("o1289:0").size()==6);
        check(a.members("o5015:0").size()==2);check(a.members("o5016:0").size()==2);check(a.members("o5020:0").size()==2);
        check(a.key("o5018:0")==null);check(a.key("o5019:0")==null);
        check(off.key("o4527:0")==null);check(off.members("o4527:0").isEmpty());check(a.key("user:1")==null);
        List<String> sample=Arrays.asList("a","b","c","d");
        ArrayList<ArrayList<String>> g=SourcePoiGroups.collect(sample,x->x.equals("a")||x.equals("b")?"source":null,x->x.equals("b")||x.equals("c")?"duplicate":null);
        check(g.size()==2);check(g.get(0).equals(Arrays.asList("a","b","c")));check(g.get(1).equals(Arrays.asList("d")));
        System.out.println("PASS: PoiDuplicateAliases "+checks+" cases");
    }
}
