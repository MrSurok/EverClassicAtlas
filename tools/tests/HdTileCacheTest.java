package ru.everclassic.atlas;
public final class HdTileCacheTest {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        long m=1024L*1024;
        check(HdTileCache.budgetFor(512*m,false)==32*m,"normal cap");
        check(HdTileCache.budgetFor(512*m,true)==8*m,"low RAM cap");
        check(HdTileCache.budgetFor(32*m,true)==4*m,"heap fraction");
        HdTileCache<byte[]> c=new HdTileCache<>(10,v->v.length);
        byte[] a=new byte[4]; c.put("a",a); c.put("b",new byte[4]);
        check(c.get("a")==a&&c.bytes()==8,"weighted accounting and access");
        c.put("c",new byte[4]);check(!c.contains("b")&&c.contains("a")&&c.bytes()==8,"LRU eviction");
        c.put("a",new byte[6]);check(c.bytes()==10&&c.size()==2,"replacement accounting");
        check(!c.put("a",new byte[11])&&c.bytes()==10&&c.get("a").length==6,"oversize preserves old entry");
        c.resize(6);check(c.size()==1&&c.contains("a")&&c.bytes()==6,"shrink budget");
        check(a.length==4,"external reference remains usable");
        c.clear();check(c.bytes()==0&&c.size()==0,"clear");
        c.resize(0);check(!c.put("x",new byte[1]),"zero budget");
        try{c.put("x",new byte[0]);throw new AssertionError();}catch(IllegalArgumentException ex){check(true,"reject zero weight");}
        HdTileCache<Long> huge=new HdTileCache<>(Long.MAX_VALUE,v->v);huge.put("a",Long.MAX_VALUE);huge.put("b",1L);
        check(huge.bytes()==1&&huge.size()==1,"overflow safe accounting");
        System.out.println("TOTAL "+checks);
    }
}
