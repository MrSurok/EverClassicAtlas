package ru.everclassic.atlas;

final class PoiCardMetrics {
    final int edge, frame, horizontal, vertical, icon, gap, title, subtitle, compact, expanded, wide, touch;
    private PoiCardMetrics(int edge,int frame,int horizontal,int vertical,int icon,int gap,int title,int subtitle,int compact,int expanded,int wide,int touch){
        this.edge=edge;this.frame=frame;this.horizontal=horizontal;this.vertical=vertical;this.icon=icon;this.gap=gap;this.title=title;this.subtitle=subtitle;this.compact=compact;this.expanded=expanded;this.wide=wide;this.touch=touch;
    }
    static PoiCardMetrics forProfile(DesignProfile profile){
        return profile==DesignProfile.EVERCLASSIC?new PoiCardMetrics(4,10,10,8,42,8,18,13,100,200,360,48):new PoiCardMetrics(8,0,16,12,32,12,20,14,112,220,400,48);
    }
}
