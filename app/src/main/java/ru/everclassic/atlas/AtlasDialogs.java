package ru.everclassic.atlas;

import android.app.AlertDialog;
import android.content.Context;

public final class AtlasDialogs {
    private AtlasDialogs() {}

    public static AlertDialog.Builder builder(Context context, DesignProfile profile) {
        android.content.res.Configuration config = new android.content.res.Configuration(context.getResources().getConfiguration());
        int raw=context.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE).getInt("text_percent",100);
        int percent=Math.max(50,Math.min(150,Math.round(raw/10f)*10));
        config.fontScale *= percent/100f;
        Context scaled=context.createConfigurationContext(config);
        return new AlertDialog.Builder(new android.view.ContextThemeWrapper(context, theme(profile)) {
            @Override public android.content.res.Resources getResources() { return scaled.getResources(); }
        }, theme(profile));
    }

    public static int theme(DesignProfile profile) {
        return profile == DesignProfile.EVERCLASSIC
                ? R.style.AtlasDialogEverClassic : R.style.AtlasDialogMaterial;
    }
}
