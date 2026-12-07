package ru.everclassic.atlas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Pure geometry for the v1 HD tile pyramid. Coordinates are logical map units. */
public final class HdTileSelector {
    private static final int TILE = 512;
    private final int width, height, maxDivisor;
    private final double left, top, right, bottom;

    public HdTileSelector(int width, int height, double left, double top, double right, double bottom) {
        if (width < 1 || height < 1 || width > 4096 || height > 4096 ||
            !finite(left) || !finite(top) || !finite(right) || !finite(bottom) ||
            !finite(right-left) || !finite(bottom-top) || right <= left || bottom <= top)
            throw new IllegalArgumentException("Invalid map geometry");
        this.width = width; this.height = height;
        this.left = left; this.top = top; this.right = right; this.bottom = bottom;
        int d = 1;
        while (Math.max(ceilDiv(width,d),ceilDiv(height,d)) > TILE) d *= 2;
        maxDivisor = d;
    }
    private static boolean finite(double v) { return !Double.isNaN(v) && !Double.isInfinite(v); }
    private static int ceilDiv(int n, int d) { return (n+d-1)/d; }
    public static final class Tile {
        public final int level, x, y, width, height;
        public final double left, top, right, bottom;
        private Tile(int level,int x,int y,int width,int height,double left,double top,double right,double bottom) {
            this.level=level; this.x=x; this.y=y; this.width=width; this.height=height;
            this.left=left; this.top=top; this.right=right; this.bottom=bottom;
        }
        public String path() { return level+"/"+x+"_"+y+".png"; }
    }
    /** Choose the coarsest level with at least one raster pixel per screen pixel on both axes. */
    public int divisor(double screenPixelsPerUnit) {
        if (!finite(screenPixelsPerUnit) || screenPixelsPerUnit <= 0) throw new IllegalArgumentException("Invalid zoom");
        int d=maxDivisor;
        while(d>1 && (ceilDiv(width,d)/(right-left)<screenPixelsPerUnit || ceilDiv(height,d)/(bottom-top)<screenPixelsPerUnit)) d/=2;
        return d;
    }
    /** Visible tiles, nearest viewport center first. Right and bottom bounds are exclusive. */
    public List<Tile> select(double l,double t,double r,double b,double zoom) {
        if (!finite(l)||!finite(t)||!finite(r)||!finite(b)||r<=l||b<=t) throw new IllegalArgumentException("Invalid viewport");
        int d=divisor(zoom), level=0;
        for(int v=maxDivisor;v>d;v/=2) level++;
        int lw=ceilDiv(width,d), lh=ceilDiv(height,d);
        double cx=l/2+r/2, cy=t/2+b/2;
        if(r<=left||l>=right||b<=top||t>=bottom) return Collections.emptyList();
        List<Tile> result=new ArrayList<>();
        for(int y=0;y<ceilDiv(lh,TILE);y++) for(int x=0;x<ceilDiv(lw,TILE);x++) {
            int px=x*TILE, py=y*TILE, tw=Math.min(TILE,lw-px), th=Math.min(TILE,lh-py);
            double tl=left+(right-left)*((double)px/lw), tr=left+(right-left)*((double)(px+tw)/lw);
            double tt=top+(bottom-top)*((double)py/lh), tb=top+(bottom-top)*((double)(py+th)/lh);
            if(tr>l&&tl<r&&tb>t&&tt<b) result.add(new Tile(level,x,y,tw,th,tl,tt,tr,tb));
        }
        Collections.sort(result, Comparator.comparingDouble(a -> Math.hypot(a.left/2+a.right/2-cx,a.top/2+a.bottom/2-cy)));
        return result;
    }
}
