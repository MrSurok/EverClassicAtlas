package ru.everclassic.atlas;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Owner-thread LRU. Eviction drops references, never recycles frame resources. */
public final class HdTileCache<V> {
    public interface Weigher<V> { long bytes(V value); }
    private static final long MIB = 1024L * 1024L;
    private final Weigher<V> weigher;
    private final LinkedHashMap<String, Entry<V>> entries = new LinkedHashMap<>(16, .75f, true);
    private long budget, used;
    private static final class Entry<V> {
        final V value; final long bytes;
        Entry(V value, long bytes) { this.value=value; this.bytes=bytes; }
    }
    public static long budgetFor(long maxHeap, boolean lowRam) {
        if (maxHeap < 0) throw new IllegalArgumentException("heap");
        return Math.min((lowRam ? 8 : 32)*MIB, maxHeap/8);
    }
    public HdTileCache(long budget, Weigher<V> weigher) {
        if (budget < 0) throw new IllegalArgumentException("budget");
        this.budget=budget; this.weigher=Objects.requireNonNull(weigher);
    }
    public V get(String key) { Entry<V> e=entries.get(key); return e==null?null:e.value; }
    public boolean contains(String key) { return entries.containsKey(key); }
    public boolean put(String key, V value) {
        Objects.requireNonNull(key); Objects.requireNonNull(value);
        long bytes=weigher.bytes(value);
        if(bytes<=0) throw new IllegalArgumentException("weight");
        if(bytes>budget) return false;
        Entry<V> old=entries.remove(key); if(old!=null) used-=old.bytes;
        trim(budget-bytes);
        entries.put(key,new Entry<>(value,bytes)); used+=bytes; return true;
    }
    private void trim(long target) {
        java.util.Iterator<Map.Entry<String,Entry<V>>> it=entries.entrySet().iterator();
        while(used>target && it.hasNext()) { used-=it.next().getValue().bytes; it.remove(); }
    }
    public void resize(long newBudget) {
        if(newBudget<0) throw new IllegalArgumentException("budget");
        budget=newBudget; trim(budget);
    }
    public void clear() { entries.clear(); used=0; }
    public long bytes() { return used; }
    public long budget() { return budget; }
    public int size() { return entries.size(); }
}
