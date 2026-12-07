package ru.everclassic.atlas;
import java.util.*;
final class TransitionLabels {
    static List<String> distinguish(List<String> labels){
        Map<String,Integer> counts=new LinkedHashMap<>(),seen=new LinkedHashMap<>();List<String> result=new ArrayList<>();
        for(String raw:labels){String name=raw==null||raw.trim().isEmpty()?"Карта локации":raw;counts.put(name,counts.getOrDefault(name,0)+1);}
        for(String raw:labels){String name=raw==null||raw.trim().isEmpty()?"Карта локации":raw;int n=seen.getOrDefault(name,0)+1;seen.put(name,n);result.add(counts.get(name)>1?name+" · карта "+n:name);}
        return result;
    }
    private TransitionLabels(){}
}
