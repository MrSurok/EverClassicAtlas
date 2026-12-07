package ru.everclassic.atlas;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.IOException;

final class ContentRelations {
    private static final String[][] CHECKS={
        {"geo parent","SELECT 1 FROM geo_geo_node a LEFT JOIN geo_geo_node b ON b.id=a.parent_id WHERE a.parent_id IS NOT NULL AND b.id IS NULL LIMIT 1"},
        {"visible map node","SELECT 1 FROM geo_style_binding b JOIN geo_catalog_visibility v ON v.style_id=b.style_id AND v.visible=1 LEFT JOIN geo_geo_node n ON n.id=b.node_id WHERE n.id IS NULL LIMIT 1"},
        {"calibration node","SELECT 1 FROM cal_calibration a LEFT JOIN geo_geo_node n ON n.id=a.node_id WHERE a.node_id IS NOT NULL AND n.id IS NULL LIMIT 1"},
        {"calibration binding","SELECT 1 FROM cal_calibration a LEFT JOIN geo_style_binding b ON b.style_id=a.style_id WHERE b.style_id IS NULL LIMIT 1"},
        {"calibration style","SELECT 1 FROM cal_calibration a LEFT JOIN src_map_style b ON b.id=a.style_id WHERE b.id IS NULL LIMIT 1"},
        {"visible POI geometry","SELECT 1 FROM runtime_render_poi a LEFT JOIN runtime_map_instance m ON m.map_id=a.style_id WHERE m.map_id IS NULL LIMIT 1"},
        {"visible POI zone","SELECT 1 FROM runtime_render_poi a LEFT JOIN runtime_map_instance m ON m.map_id=a.zone_key AND m.node_id=a.node_id WHERE m.map_id IS NULL LIMIT 1"},
        {"POI node","SELECT 1 FROM poi a LEFT JOIN geo_geo_node n ON n.id=a.node_id WHERE a.node_id IS NOT NULL AND n.id IS NULL LIMIT 1"},
        {"cloud map","SELECT 1 FROM cloud_station a LEFT JOIN runtime_map_instance m ON m.map_id=a.style WHERE m.map_id IS NULL LIMIT 1"},
        {"composite projection","SELECT 1 FROM cal_composite_projection a LEFT JOIN geo_geo_node n ON n.id=a.node_id WHERE n.id IS NULL LIMIT 1"},
        {"node search reference","SELECT 1 FROM runtime_search_document a LEFT JOIN geo_geo_node n ON n.id=a.node_id WHERE a.kind='node' AND n.id IS NULL LIMIT 1"},
        {"POI search reference","SELECT 1 FROM runtime_search_document a LEFT JOIN poi p ON p.id=a.doc_id WHERE a.kind='poi' AND p.id IS NULL LIMIT 1"},
        {"article search reference","SELECT 1 FROM runtime_search_document a LEFT JOIN src_article_source s ON cast(s.id as text)=a.doc_id WHERE a.kind='article' AND s.id IS NULL LIMIT 1"},
        {"overview node","SELECT 1 FROM geo_overview a LEFT JOIN geo_geo_node n ON n.id=a.node_id WHERE n.id IS NULL LIMIT 1"},
        {"overview hotspot node","SELECT 1 FROM geo_overview_hotspot a LEFT JOIN geo_geo_node n ON n.id=a.node_id WHERE n.id IS NULL LIMIT 1"},
        {"overview hotspot map","SELECT 1 FROM geo_overview_hotspot a LEFT JOIN geo_overview n ON n.id=a.overview_id WHERE n.id IS NULL LIMIT 1"},
        {"overview navigation","SELECT 1 FROM geo_overview_navigation a LEFT JOIN geo_overview b ON b.id=a.overview_id LEFT JOIN geo_overview d ON d.id=a.target_overview_id WHERE b.id IS NULL OR d.id IS NULL LIMIT 1"},
        {"article link","SELECT 1 FROM src_article_link a LEFT JOIN src_article_source s ON s.id=a.article_id LEFT JOIN src_article_menu m ON m.id=a.menu_id WHERE (a.article_id IS NOT NULL AND s.id IS NULL) OR m.id IS NULL LIMIT 1"},
        {"POI source object","SELECT 1 FROM poi p LEFT JOIN source_object o ON o.id=p.object_id WHERE o.id IS NULL LIMIT 1"},
        {"POI category","SELECT 1 FROM poi_category p LEFT JOIN poi a ON a.id=p.poi_id LEFT JOIN runtime_category b ON b.category_key=p.category_key WHERE a.id IS NULL OR b.category_key IS NULL LIMIT 1"},
        {"POI cloud","SELECT 1 FROM poi_cloud_station a LEFT JOIN poi p ON p.id=a.poi_id LEFT JOIN cloud_station s ON s.id=a.station_id WHERE p.id IS NULL OR s.id IS NULL LIMIT 1"},
        {"src_article_source source","SELECT 1 FROM src_article_source a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_article_menu source","SELECT 1 FROM src_article_menu a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_graphic source","SELECT 1 FROM src_graphic a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_map_style source","SELECT 1 FROM src_map_style a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_map_frame source","SELECT 1 FROM src_map_frame a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"source_finder source","SELECT 1 FROM source_finder a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"source_object source","SELECT 1 FROM source_object a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_finder source","SELECT 1 FROM src_finder a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_map_layer source","SELECT 1 FROM src_map_layer a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"},
        {"src_map_object source","SELECT 1 FROM src_map_object a LEFT JOIN src_source_file s ON s.id=a.source_id WHERE a.source_id IS NOT NULL AND s.id IS NULL LIMIT 1"}
    };
    static void verify(SQLiteDatabase db)throws IOException {
        for(String[] check:CHECKS)try(Cursor c=db.rawQuery(check[1],null)){if(c.moveToFirst())throw new IOException("Invalid content relation: "+check[0]);}
    }
    private ContentRelations(){}
}
