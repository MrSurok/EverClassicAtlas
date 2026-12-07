package ru.everclassic.atlas;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

/** Main-thread renderer for one immutable, already validated HD source.
 * Caller draws original map when draw returns false, and draws POI above either representation.
 * A failed decode disables this renderer for its lifetime.
 */
public final class HdMapRenderer implements AutoCloseable {
    private static final String OVERVIEW="0/0_0.png";
    private final HdTileSelector selector;
    private final HdTileCache<Bitmap> cache;
    private final HdTileLoader<Bitmap> loader;
    private final HdTileManifest manifest;
    private final Runnable invalidate;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF target=new RectF();
    private final long totalBudget;
    private Bitmap overview;
    private List<String> requested=Collections.emptyList();
    private boolean closed,failed;
    public HdMapRenderer(HdTileSource source, boolean lowRam, Runnable invalidate) {
        owner();
        this.invalidate=java.util.Objects.requireNonNull(invalidate);
        manifest=source.manifest; selector=manifest.selector();
        totalBudget=HdTileCache.budgetFor(Runtime.getRuntime().maxMemory(),lowRam);
        cache=new HdTileCache<>(totalBudget,Bitmap::getAllocationByteCount);
        Handler handler=new Handler(Looper.getMainLooper());
        loader=new HdTileLoader<>(85,source::decode,r->{if(!handler.post(r))throw new RejectedExecutionException();},this::complete);
    }
    private static void owner(){
        if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("HD renderer requires main thread");
    }
    private void complete(String key,Bitmap image,Throwable error){
        owner();
        if(closed||failed)return;
        if(error!=null||image==null){fail();return;}
        if(OVERVIEW.equals(key)){
            long bytes=image.getAllocationByteCount();
            if(bytes>totalBudget){fail();return;}
            overview=image;cache.resize(totalBudget-bytes);
        } else if(!cache.put(key,image)){fail();return;}
        invalidate.run();
    }
    private void fail(){
        failed=true;loader.close();cache.clear();overview=null;requested=Collections.emptyList();invalidate.run();
    }
    /** Canvas must already be transformed to canonical logical map coordinates. */
    public boolean draw(Canvas canvas,double l,double t,double r,double b,double scale){
        owner();
        if(closed||failed)return false;
        List<HdTileSelector.Tile> visible=selector.select(l,t,r,b,scale);
        List<String> desired=new ArrayList<>();
        desired.add(OVERVIEW);
        // Admit only a stable prefix that fits the budget, avoiding endless eviction/reload.
        HdTileManifest.Tile base=manifest.tiles.get(OVERVIEW);
        long available=totalBudget-(overview==null?4L*base.width*base.height:overview.getAllocationByteCount());
        List<HdTileSelector.Tile> admitted=new ArrayList<>();
        for(HdTileSelector.Tile tile:visible){
            if(OVERVIEW.equals(tile.path()))continue;
            long bytes=4L*tile.width*tile.height;
            if(bytes>available)break;
            available-=bytes;admitted.add(tile);desired.add(tile.path());
        }
        // Keep the desired set stable across deliveries; only reset on viewport demand change.
        if(!requested.equals(desired)){
            requested=new ArrayList<>(desired);
            List<String> missing=new ArrayList<>();
            for(String key:desired)if(OVERVIEW.equals(key)?overview==null:!cache.contains(key))missing.add(key);
            loader.replace(missing);
        }
        if(overview==null)return false;
        target.set((float)manifest.left,(float)manifest.top,(float)manifest.right,(float)manifest.bottom);
        // Draw the overview only where no detailed tile is ready. This preserves alpha.
        int coarseSave=canvas.save();
        for(HdTileSelector.Tile tile:admitted){
            if(cache.contains(tile.path()))canvas.clipRect((float)tile.left,(float)tile.top,(float)tile.right,(float)tile.bottom,android.graphics.Region.Op.DIFFERENCE);
        }
        canvas.drawBitmap(overview,null,target,paint);
        canvas.restoreToCount(coarseSave);
        for(HdTileSelector.Tile tile:admitted){
            Bitmap bitmap=cache.get(tile.path());
            if(bitmap==null)continue;
            target.set((float)tile.left,(float)tile.top,(float)tile.right,(float)tile.bottom);
            canvas.drawBitmap(bitmap,null,target,paint);
        }
        return true;
    }
    /** Cancel outstanding work and drop cached images when original graphics are selected. */
    public void suspend(){
        owner();if(closed||failed)return;loader.replace(Collections.emptyList());requested=Collections.emptyList();cache.clear();overview=null;cache.resize(totalBudget);
    }
    public boolean failed(){owner();return failed;}
    public String attribution(){return manifest.attribution;}
    @Override public void close(){
        owner();if(closed)return;closed=true;loader.close();cache.clear();overview=null;requested=Collections.emptyList();
    }
}
