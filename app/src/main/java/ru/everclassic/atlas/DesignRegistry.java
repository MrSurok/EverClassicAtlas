package ru.everclassic.atlas;

final class DesignRegistry {
    enum Layout { MATERIAL, EVERCLASSIC }
    static final class Entry {
        final DesignProfile profile;
        final Layout layout;
        final int shellInset, shellTop, headerHeight, contentInset, contentVertical, titleSp;
        final boolean ornament, textured;
        Entry(DesignProfile profile, Layout layout, int shellInset, int shellTop, int headerHeight,
              int contentInset, int contentVertical, int titleSp, boolean ornament, boolean textured) {
            this.profile=profile; this.layout=layout; this.shellInset=shellInset; this.shellTop=shellTop;
            this.headerHeight=headerHeight; this.contentInset=contentInset; this.contentVertical=contentVertical;
            this.titleSp=titleSp; this.ornament=ornament; this.textured=textured;
        }
    }
    private static final Entry MATERIAL = new Entry(DesignProfile.MATERIAL, Layout.MATERIAL, 8, 8, 56, 8, 12, 22, false, false);
    private static final Entry CLASSIC = new Entry(DesignProfile.EVERCLASSIC, Layout.EVERCLASSIC, 12, 15, 48, 8, 12, 23, true, true);
    static Entry entry(DesignProfile profile) { return profile == DesignProfile.EVERCLASSIC ? CLASSIC : MATERIAL; }
    static Entry resolve(String id) { return entry(DesignProfile.resolve(id)); }
    static DesignProfile[] profiles() { return new DesignProfile[]{MATERIAL.profile, CLASSIC.profile}; }
    private DesignRegistry() {}
}
