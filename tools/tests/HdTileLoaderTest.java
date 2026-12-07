package ru.everclassic.atlas;
import java.util.*;
import java.util.concurrent.*;
public final class HdTileLoaderTest {
    static int checks;
    static void check(boolean b,String n){if(!b)throw new AssertionError(n);checks++;System.out.println("PASS "+n);}
    static Runnable take(BlockingQueue<Runnable> q)throws Exception {Runnable r=q.poll(3,TimeUnit.SECONDS);if(r==null)throw new AssertionError("delivery timeout");return r;}
    public static void main(String[] args)throws Exception {
        BlockingQueue<Runnable> q=new LinkedBlockingQueue<>(); List<String> got=new ArrayList<>();
        try(HdTileLoader<String> l=new HdTileLoader<>(2,k->k,q::add,(k,v,e)->got.add(k))){
            l.replace(Arrays.asList("a","a","b","c"));take(q).run();take(q).run();
            check(got.equals(Arrays.asList("a","b")),"priority, deduplication and queue cap");
            check(q.poll(100,TimeUnit.MILLISECONDS)==null,"no excess delivery");
            l.replace(Arrays.asList("old"));Runnable stale=take(q);l.replace(Arrays.asList("new"));stale.run();take(q).run();
            check(got.equals(Arrays.asList("a","b","new")),"discard posted obsolete result");
            l.replace(Arrays.asList("close"));Runnable after=take(q);l.close();after.run();check(got.size()==3,"no callback after close");
        }
        CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1);got.clear();
        try(HdTileLoader<String> l=new HdTileLoader<>(4,k->{if(k.equals("slow")){started.countDown();release.await();}return k;},q::add,(k,v,e)->got.add(k))){
            l.replace(Arrays.asList("slow","discard"));check(started.await(3,TimeUnit.SECONDS),"background worker started");
            l.replace(Arrays.asList("fresh"));release.countDown();take(q).run();check(got.equals(Arrays.asList("fresh")),"discard obsolete in-flight decode and pending requests");
        }
        List<Throwable> errors=new ArrayList<>();
        try(HdTileLoader<String> l=new HdTileLoader<>(3,k->{if(k.equals("bad"))throw new java.io.IOException();if(k.equals("oom"))throw new OutOfMemoryError();return k;},q::add,(k,v,e)->errors.add(e))){
            l.replace(Arrays.asList("bad","oom","ok"));Runnable first=take(q);check(q.poll(100,TimeUnit.MILLISECONDS)==null,"at most one posted delivery");first.run();take(q).run();take(q).run();
            check(errors.size()==3&&errors.get(0) instanceof java.io.IOException&&errors.get(1) instanceof OutOfMemoryError&&errors.get(2)==null,"decode failures and OOM do not stop worker");
        }
        System.out.println("TOTAL "+checks);
    }
}
