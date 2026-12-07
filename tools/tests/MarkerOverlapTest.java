package ru.everclassic.atlas;

public final class MarkerOverlapTest {
    private static int cases;
    private static void check(boolean expected,float x,float y,float aw,float ah,float bw,float bh,float radius){
        if(MarkerOverlap.overlaps(0,0,aw,ah,x,y,bw,bh,radius)!=expected)throw new AssertionError("Unexpected overlap at "+x+","+y);
        cases++;
    }
    public static void main(String[] args){
        check(true,30,0,42,42,42,42,24);
        check(true,30,30,42,42,42,42,24);
        check(false,43,0,42,42,42,42,24);
        check(false,30,0,12,12,12,12,24);
        check(true,20,0,12,12,12,12,24);
        check(true,25,0,42,12,12,42,24);
        check(false,28,0,42,12,12,42,24);
        check(true,0,0,24,24,24,24,24);
        check(true,45,0,63,63,63,63,36);
        check(false,64,0,63,63,63,63,36);
        check(false,42,0,42,42,42,42,24);
        System.out.println("PASS: MarkerOverlap "+cases+" cases");
    }
}
