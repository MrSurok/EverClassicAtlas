package ru.everclassic.atlas;

import android.content.SharedPreferences;

final class DesignManager {
    static final String KEY="design_profile";
    private final SharedPreferences prefs;
    DesignManager(SharedPreferences prefs){this.prefs=prefs;}
    DesignProfile current(){return DesignRegistry.resolve(prefs.getString(KEY,DesignProfile.MATERIAL.id)).profile;}
    void select(DesignProfile profile){prefs.edit().putString(KEY,profile.id).apply();}
}
