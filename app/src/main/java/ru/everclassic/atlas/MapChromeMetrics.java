package ru.everclassic.atlas;

final class MapChromeMetrics {
    final int headerDp,touchDp,edgeDp,gapDp;
    private MapChromeMetrics(int headerDp,int touchDp,int edgeDp,int gapDp){
        this.headerDp=headerDp;this.touchDp=touchDp;this.edgeDp=edgeDp;this.gapDp=gapDp;
    }
    static MapChromeMetrics forProfile(DesignProfile profile){
        return profile==DesignProfile.EVERCLASSIC?new MapChromeMetrics(48,48,8,0):new MapChromeMetrics(56,48,12,4);
    }
}
