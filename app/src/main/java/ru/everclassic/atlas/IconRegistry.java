package ru.everclassic.atlas;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;


public final class IconRegistry {
    private final Context context;
    private final Map<String, JSONObject> types = new HashMap<>();
    public IconRegistry(Context context) throws Exception {
        this.context = context.getApplicationContext();
        try (InputStream in = context.getAssets().open("icon_registry.json");
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) != -1) bytes.write(buf, 0, n);
            JSONArray list = new JSONObject(bytes.toString("UTF-8")).getJSONArray("types");
            for (int i=0; i<list.length(); i++) {
                JSONObject row = list.getJSONObject(i);
                types.put(row.getString("type_id"), row);
            }
        }
    }
    public int drawable(String typeId, int sizeDp) {
        int size = sizeDp==16 || sizeDp==24 || sizeDp==32 || sizeDp==42 ? sizeDp : 24;
        JSONObject row = types.get(typeId);
        if (row != null) {
            JSONObject names = row.optJSONObject("android_drawable");
            if (names != null) {
                int result = resolve(names.optString(Integer.toString(size), ""));
                if (result != 0) return result;
            }
            String fallback = row.optString("fallback_icon_id", "question");
            int result = resolve("poi_"+size+"dp_"+fallback);
            if (result != 0) return result;
        }
        return resolve("poi_"+size+"dp_question");
    }
    private int resolve(String name) {
        return context.getResources().getIdentifier(name, "drawable", context.getPackageName());
    }
    public int typeCount() { return types.size(); }
}
