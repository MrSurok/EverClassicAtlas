package ru.everclassic.atlas;

final class UpdateCheckGate {
    private static final java.util.concurrent.atomic.AtomicBoolean busy=new java.util.concurrent.atomic.AtomicBoolean();
    static boolean acquire(){return busy.compareAndSet(false,true);}
    static void release(){busy.set(false);}
    private UpdateCheckGate(){}
}
