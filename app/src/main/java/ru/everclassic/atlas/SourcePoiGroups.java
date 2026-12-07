package ru.everclassic.atlas;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/** Source identity grouping, independent of screen zoom and geometry. */
final class SourcePoiGroups {
    static <T> ArrayList<ArrayList<T>> collect(List<T> items,Function<T,String> key){
        ArrayList<ArrayList<T>> groups=new ArrayList<>();
        LinkedHashMap<String,ArrayList<T>> named=new LinkedHashMap<>();
        for(T item:items){
            String k=key.apply(item);
            ArrayList<T> group=k==null||k.isEmpty()?null:named.get(k);
            if(group==null){
                group=new ArrayList<>();groups.add(group);
                if(k!=null&&!k.isEmpty())named.put(k,group);
            }
            group.add(item);
        }
        return groups;
    }
    // Union the two independent identities; no coordinates or source records are changed.
    static <T> ArrayList<ArrayList<T>> collect(List<T> items,Function<T,String> source,Function<T,String> duplicate){
        int[] parents=new int[items.size()];for(int i=0;i<parents.length;i++)parents[i]=i;
        java.util.HashMap<String,Integer> s=new java.util.HashMap<>(),d=new java.util.HashMap<>();
        for(int i=0;i<items.size();i++){
            join(parents,s,source.apply(items.get(i)),i);
            join(parents,d,duplicate.apply(items.get(i)),i);
        }
        LinkedHashMap<Integer,ArrayList<T>> result=new LinkedHashMap<>();
        for(int i=0;i<items.size();i++)result.computeIfAbsent(root(parents,i),k->new ArrayList<>()).add(items.get(i));
        return new ArrayList<>(result.values());
    }
    private static int root(int[] p,int i){while(p[i]!=i){p[i]=p[p[i]];i=p[i];}return i;}
    private static void join(int[] p,java.util.Map<String,Integer> map,String key,int i){
        if(key==null||key.isEmpty())return;
        Integer old=map.putIfAbsent(key,i);if(old!=null)p[root(p,i)]=root(p,old);
    }
    static <T> T representative(List<T> group,Function<T,String> id,Predicate<T> anchor,String revealed,String selected){
        T first=group.get(0),bestAnchor=null;
        for(T item:group)if(revealed!=null&&revealed.equals(id.apply(item)))return item;
        for(T item:group)if(selected!=null&&selected.equals(id.apply(item)))return item;
        for(T item:group)if(anchor.test(item)){bestAnchor=item;break;}
        return bestAnchor==null?first:bestAnchor;
    }
    private SourcePoiGroups(){}
}
