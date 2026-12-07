package ru.everclassic.atlas;

/** Screen-space only; no source coordinates or group identity are changed. */
final class MarkerOverlap {
    static boolean overlaps(float ax,float ay,float aw,float ah,float bx,float by,float bw,float bh,float radius){
        float dx=Math.abs(ax-bx),dy=Math.abs(ay-by);
        return dx*dx+dy*dy<radius*radius ||
            (dx<(aw+bw)/2f && dy<(ah+bh)/2f);
    }
    private MarkerOverlap(){}
}
