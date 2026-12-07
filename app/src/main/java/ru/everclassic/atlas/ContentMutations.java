package ru.everclassic.atlas;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;


final class ContentMutations {
    interface Work<T> { T run() throws Exception; }
    private static final ReentrantLock writer=new ReentrantLock(true);
    private static final AtomicLong revision=new AtomicLong();
    private static final CopyOnWriteArrayList<Runnable> listeners=new CopyOnWriteArrayList<>();
    static <T> T run(Work<T> work) throws Exception {
        if(writer.isHeldByCurrentThread())throw new IllegalStateException("Nested writer operation");
        writer.lockInterruptibly();
        try{return work.run();}finally{writer.unlock();}
    }
    static void requireWriter(){if(!writer.isHeldByCurrentThread())throw new IllegalStateException("Writer gate required");}
    static long revision(){return revision.get();}
    static void listen(Runnable listener){listeners.addIfAbsent(listener);}
    static void unlisten(Runnable listener){listeners.remove(listener);}


    static void changed(){requireWriter();revision.incrementAndGet();for(Runnable listener:listeners){try{listener.run();}catch(RuntimeException ignored){}}}
    private ContentMutations(){}
}
