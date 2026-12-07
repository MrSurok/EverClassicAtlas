package ru.everclassic.atlas;

public enum DesignProfile {
    MATERIAL("material", "Material", 0xffc7dcb6, 0xffe6e9e2, 0xffadb6a9, 0xff161c17, 0xff252e26, 0xff364438, 64),
    EVERCLASSIC("everclassic", "EverClassic", 0xffe2c58a, 0xffe5dfce, 0xffa8ad9f, 0xff141914, 0xff282d24, 0xff413b28, 64);

    public final String id, label;
    public final int accent, text, muted, background, surface, selected, navHeightDp;
    DesignProfile(String id,String label,int accent,int text,int muted,int background,int surface,int selected,int navHeightDp) {
        this.id=id;this.label=label;this.accent=accent;this.text=text;this.muted=muted;this.background=background;this.surface=surface;this.selected=selected;this.navHeightDp=navHeightDp;
    }
    public static DesignProfile resolve(String id) {
        for(DesignProfile p:values())if(p.id.equals(id))return p;
        return MATERIAL;
    }
}
