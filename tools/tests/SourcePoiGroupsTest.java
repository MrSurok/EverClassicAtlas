package ru.everclassic.atlas;

import java.util.*;
public final class SourcePoiGroupsTest {
    static final class P {final String id,key;final boolean uncertain;P(String i,String k,boolean u){id=i;key=k;uncertain=u;}}
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("case "+checks);checks++;}
    public static void main(String[] args){
        P a=new P("a","enchanted_1:icons:1712",false),b=new P("b",a.key,true),c=new P("c",a.key,false);
        P d=new P("d","enchanted_1:under:1712",false),e=new P("e","enchanted_0:icons:1712",false),f=new P("f",null,false),g=new P("g",null,false);
        ArrayList<ArrayList<P>> groups=SourcePoiGroups.collect(Arrays.asList(a,d,b,e,f,c,g),p->p.key);
        check(groups.size()==5);check(groups.get(0).equals(Arrays.asList(a,b,c)));
        check(groups.get(1).equals(Arrays.asList(d)));check(groups.get(2).equals(Arrays.asList(e)));
        check(groups.get(3).equals(Arrays.asList(f)));check(groups.get(4).equals(Arrays.asList(g)));
        check(SourcePoiGroups.representative(groups.get(0),p->p.id,p->p.uncertain,null,null)==b);
        check(SourcePoiGroups.representative(groups.get(0),p->p.id,p->p.uncertain,"c","b")==c);
        check(SourcePoiGroups.representative(groups.get(0),p->p.id,p->p.uncertain,null,"a")==a);
        check(SourcePoiGroups.representative(Arrays.asList(a,c),p->p.id,p->p.uncertain,null,null)==a);
        check(SourcePoiGroups.collect(Arrays.asList(a,c),p->p.key).get(0).size()==2);
        check(SourcePoiGroups.collect(Collections.<P>emptyList(),p->p.key).isEmpty());
        // Known, distinct members of an original XML icon MUST remain independent.
        ArrayList<ArrayList<P>> independent=SourcePoiGroups.collect(Arrays.asList(a,b,c),p->p.uncertain?p.key:null,p->null);
        check(independent.size()==3);
        P unresolved=new P("u",a.key,true);
        ArrayList<ArrayList<P>> unresolvedOnly=SourcePoiGroups.collect(Arrays.asList(a,b,c,unresolved),p->p.uncertain?p.key:null,p->null);
        check(unresolvedOnly.size()==3);
        check(unresolvedOnly.get(1).equals(Arrays.asList(b,unresolved)));
        check(SourcePoiGroups.collect(Arrays.asList(a,c),p->p.uncertain?p.key:null,p->"same-reviewed-object").size()==1);
        System.out.println("PASS: SourcePoiGroups "+checks+" cases");
    }
}
