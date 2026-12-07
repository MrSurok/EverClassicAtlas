package ru.everclassic.atlas;
import java.util.*;
/** Evidence-backed links; resolve aliases to canonical article IDs, never create POIs. */
final class QuestLinks {
    private final Map<String,Set<String>> links=new HashMap<>();
    void add(String poi,String article){links.computeIfAbsent(poi,k->new LinkedHashSet<>()).add(article);}
    List<String> resolve(String poi,List<String> aliases,Map<String,String> canonical){
        Set<String> sources=new LinkedHashSet<>();sources.add(poi);sources.addAll(aliases);
        Set<String> result=new LinkedHashSet<>();
        for(String source:sources)for(String id:links.getOrDefault(source,Collections.emptySet())){
            String target=canonical.get(id);if(target!=null&&!target.isEmpty())result.add(target);
        }
        return new ArrayList<>(result);
    }
}
