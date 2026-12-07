package ru.everclassic.atlas;
import java.util.HashMap;
import java.util.Map;

final class ContentLeases {
    private static final Map<String,Integer> counts=new HashMap<>();
    static synchronized void acquire(String id){counts.put(id,counts.getOrDefault(id,0)+1);}
    static synchronized void release(String id){int n=counts.getOrDefault(id,0);if(n==0)throw new IllegalStateException("Unbalanced lease");if(n==1)counts.remove(id);else counts.put(id,n-1);}
    static synchronized boolean pinned(String id){return counts.containsKey(id);}
}
