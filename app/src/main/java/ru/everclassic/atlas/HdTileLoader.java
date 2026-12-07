package ru.everclassic.atlas;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

/** One decoding worker, bounded pending queue and at most one posted delivery.
 * Call replace() and close() on the same serial owner thread as delivery.
 * Decoded values not delivered are dropped for GC; never recycle active bitmaps.
 */
public final class HdTileLoader<V> implements AutoCloseable {
    public interface Decoder<V> { V decode(String key) throws Exception; }
    public interface Listener<V> { void complete(String key, V value, Throwable error); }
    private final Object lock = new Object();
    private final ArrayDeque<String> pending = new ArrayDeque<>();
    private final int limit;
    private final Decoder<V> decoder;
    private final Listener<V> listener;
    private final Executor delivery;
    private final Thread worker;
    private boolean closed, posted;
    private long generation;
    private String active;

    public HdTileLoader(int limit, Decoder<V> decoder, Executor delivery, Listener<V> listener) {
        if (limit < 1 || limit > 85) throw new IllegalArgumentException("queue limit");
        this.limit=limit; this.decoder=Objects.requireNonNull(decoder);
        this.delivery=Objects.requireNonNull(delivery); this.listener=Objects.requireNonNull(listener);
        worker=new Thread(this::run,"atlas-hd-decode"); worker.setDaemon(true); worker.start();
    }

    /** Replace pending requests in priority order, excluding already cached tiles at caller. */
    public void replace(List<String> keys) {
        Objects.requireNonNull(keys);
        LinkedHashSet<String> unique=new LinkedHashSet<>();
        for(String key:keys) { unique.add(Objects.requireNonNull(key)); if(unique.size()==limit) break; }
        synchronized(lock) {
            if(closed) return;
            generation++;
            pending.clear(); pending.addAll(unique); lock.notifyAll();
        }
    }

    private void run() {
        try {
            while(true) {
                final String key; final long epoch;
                synchronized(lock) {
                    while(!closed && (pending.isEmpty() || posted)) lock.wait();
                    if(closed) return;
                    key=pending.removeFirst(); active=key; epoch=generation;
                }
                V value=null; Throwable error=null;
                try { value=decoder.decode(key); if(value==null) throw new IllegalStateException("empty tile"); }
                catch(Exception | OutOfMemoryError ex) { error=ex; }
                final V result=value; final Throwable failure=error;
                synchronized(lock) {
                    active=null;
                    if(closed) return;
                    if(epoch!=generation) continue;
                    posted=true;
                }
                try {
                    delivery.execute(() -> {
                        try {
                            synchronized(lock) { if(closed || epoch!=generation) return; }
                            listener.complete(key,result,failure);
                        } finally {
                            synchronized(lock) { posted=false; lock.notifyAll(); }
                        }
                    });
                } catch(RuntimeException rejected) {
                    // A shut-down delivery executor cannot safely accept any further result.
                    close(); return;
                }
            }
        } catch(InterruptedException stopped) { close(); Thread.currentThread().interrupt(); }
    }

    @Override public void close() {
        synchronized(lock) { closed=true; generation++; pending.clear(); lock.notifyAll(); }
        if(Thread.currentThread()!=worker) worker.interrupt();
    }
}
