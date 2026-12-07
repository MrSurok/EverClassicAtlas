package ru.everclassic.atlas;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.IOException;

final class RuntimeContentPolicy {
    private static final String[][] RULES={
        {"DELETE FROM cal_calibration_review WHERE 1","SELECT 1 FROM cal_calibration_review WHERE 1 LIMIT 1"},
        {"DELETE FROM cal_review_resolution WHERE 1","SELECT 1 FROM cal_review_resolution WHERE 1 LIMIT 1"},
        {"DELETE FROM category_review_v03 WHERE 1","SELECT 1 FROM category_review_v03 WHERE 1 LIMIT 1"},
        {"DELETE FROM cloud_review WHERE 1","SELECT 1 FROM cloud_review WHERE 1 LIMIT 1"},
        {"DELETE FROM finder_import_review WHERE 1","SELECT 1 FROM finder_import_review WHERE 1 LIMIT 1"},
        {"DELETE FROM finder_resolution WHERE 1","SELECT 1 FROM finder_resolution WHERE 1 LIMIT 1"},
        {"DELETE FROM finder_review WHERE 1","SELECT 1 FROM finder_review WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_catalog_group_review WHERE 1","SELECT 1 FROM geo_catalog_group_review WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_group_candidate WHERE 1","SELECT 1 FROM geo_group_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_hotspot_candidate WHERE 1","SELECT 1 FROM geo_hotspot_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_parent_candidate WHERE 1","SELECT 1 FROM geo_parent_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_parent_decision WHERE 1","SELECT 1 FROM geo_parent_decision WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_parent_decision_evidence WHERE 1","SELECT 1 FROM geo_parent_decision_evidence WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_pending_geography_review WHERE 1","SELECT 1 FROM geo_pending_geography_review WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_prior_parent_review WHERE 1","SELECT 1 FROM geo_prior_parent_review WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_reciprocal_candidate WHERE 1","SELECT 1 FROM geo_reciprocal_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_semantic_review WHERE 1","SELECT 1 FROM geo_semantic_review WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_semantic_target WHERE 1","SELECT 1 FROM geo_semantic_target WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_shared_entrance_review WHERE 1","SELECT 1 FROM geo_shared_entrance_review WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_source_evidence WHERE 1","SELECT 1 FROM geo_source_evidence WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_title_exclusion WHERE 1","SELECT 1 FROM geo_title_exclusion WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_transition_evidence WHERE 1","SELECT 1 FROM geo_transition_evidence WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_transition_target_candidate WHERE 1","SELECT 1 FROM geo_transition_target_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_unresolved_zone_variant WHERE 1","SELECT 1 FROM geo_unresolved_zone_variant WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_v07_instance_note WHERE 1","SELECT 1 FROM geo_v07_instance_note WHERE 1 LIMIT 1"},
        {"DELETE FROM geo_v07_node_decision WHERE 1","SELECT 1 FROM geo_v07_node_decision WHERE 1 LIMIT 1"},
        {"DELETE FROM member_position_candidate WHERE 1","SELECT 1 FROM member_position_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM member_resolution_v03 WHERE 1","SELECT 1 FROM member_resolution_v03 WHERE 1 LIMIT 1"},
        {"DELETE FROM poi_finder_candidate WHERE 1","SELECT 1 FROM poi_finder_candidate WHERE 1 LIMIT 1"},
        {"DELETE FROM transport_audit_v03 WHERE 1","SELECT 1 FROM transport_audit_v03 WHERE 1 LIMIT 1"},
        {"UPDATE geo_catalog_visibility SET reason='' WHERE reason IS NULL OR reason<>''","SELECT 1 FROM geo_catalog_visibility WHERE reason IS NULL OR reason<>'' LIMIT 1"},
        {"UPDATE geo_style_alias_candidate SET evidence='' WHERE evidence IS NULL OR evidence<>''","SELECT 1 FROM geo_style_alias_candidate WHERE evidence IS NULL OR evidence<>'' LIMIT 1"},
        {"UPDATE poi_identity_review SET reason='' WHERE reason IS NULL OR reason<>''","SELECT 1 FROM poi_identity_review WHERE reason IS NULL OR reason<>'' LIMIT 1"},
        {"UPDATE uid_role SET reason='' WHERE reason IS NULL OR reason<>''","SELECT 1 FROM uid_role WHERE reason IS NULL OR reason<>'' LIMIT 1"},
        {"UPDATE geo_transition_policy SET reason='' WHERE reason IS NULL OR reason<>''","SELECT 1 FROM geo_transition_policy WHERE reason IS NULL OR reason<>'' LIMIT 1"},
        {"UPDATE geo_transport_duplicate SET reason='' WHERE reason IS NULL OR reason<>''","SELECT 1 FROM geo_transport_duplicate WHERE reason IS NULL OR reason<>'' LIMIT 1"},
        {"UPDATE transport_duplicate SET reason='' WHERE reason IS NULL OR reason<>''","SELECT 1 FROM transport_duplicate WHERE reason IS NULL OR reason<>'' LIMIT 1"},
        {"DELETE FROM runtime_metadata WHERE key NOT IN ('schema','user_database')","SELECT 1 FROM runtime_metadata WHERE key NOT IN ('schema','user_database') LIMIT 1"},
        {"UPDATE runtime_ui_icon SET source_json='{}' WHERE source_json IS NULL OR source_json<>'{}'","SELECT 1 FROM runtime_ui_icon WHERE source_json IS NULL OR source_json<>'{}' LIMIT 1"},
        {"UPDATE geo_style_alias_candidate SET status='shared_geometry_separate_zone' WHERE status='runtime_switch_pending'","SELECT 1 FROM geo_style_alias_candidate WHERE status='runtime_switch_pending' LIMIT 1"},
        {"UPDATE cal_variant_projection SET status='shared_geometry_separate_zone' WHERE status='shared_geometry_separate_zone_runtime_pending'","SELECT 1 FROM cal_variant_projection WHERE status='shared_geometry_separate_zone_runtime_pending' LIMIT 1"},
        {"UPDATE geo_style_binding SET status='named_family' WHERE status='named_family_calibration_pending'","SELECT 1 FROM geo_style_binding WHERE status='named_family_calibration_pending' LIMIT 1"},
        {"UPDATE geo_style_binding SET status='grouped_family' WHERE status='grouped_calibration_pending'","SELECT 1 FROM geo_style_binding WHERE status='grouped_calibration_pending' LIMIT 1"},
        {"UPDATE geo_geo_node SET relation_status='provisional' WHERE relation_status='provisional_review'","SELECT 1 FROM geo_geo_node WHERE relation_status='provisional_review' LIMIT 1"},
        {"UPDATE geo_geo_node SET title_source=replace(title_source,'TZ v0.5','Atlas catalog') WHERE title_source LIKE 'TZ v0.5%'","SELECT 1 FROM geo_geo_node WHERE title_source LIKE 'TZ v0.5%' LIMIT 1"},
        {"UPDATE geo_geo_node SET title_source='Atlas catalog' WHERE title_source='prototype v0.2 (candidate; no new translation)'","SELECT 1 FROM geo_geo_node WHERE title_source='prototype v0.2 (candidate; no new translation)' LIMIT 1"},
        {"UPDATE geo_geo_node SET title_source='named height layers' WHERE title_source='derived common label from current named height layers'","SELECT 1 FROM geo_geo_node WHERE title_source='derived common label from current named height layers' LIMIT 1"},
        {"UPDATE geo_style_title SET source='Atlas catalog' WHERE source='prototype v0.2 candidate'","SELECT 1 FROM geo_style_title WHERE source='prototype v0.2 candidate' LIMIT 1"},
        {"UPDATE geo_overview_hotspot SET evidence='texture_anchor' WHERE evidence='manual anchor on texture; source label identity'","SELECT 1 FROM geo_overview_hotspot WHERE evidence='manual anchor on texture; source label identity' LIMIT 1"},
        {"UPDATE geo_overview_hotspot SET evidence='source_label_rectangle' WHERE evidence='original English label rectangle center; visually reviewed overlay'","SELECT 1 FROM geo_overview_hotspot WHERE evidence='original English label rectangle center; visually reviewed overlay' LIMIT 1"},
        {"UPDATE cloud_edge SET direction_status='unknown' WHERE direction_status='not_runtime_verified'","SELECT 1 FROM cloud_edge WHERE direction_status='not_runtime_verified' LIMIT 1"},
        {"UPDATE cloud_edge SET evidence='original_overlay' WHERE evidence='visual_trace_original_overlay'","SELECT 1 FROM cloud_edge WHERE evidence='visual_trace_original_overlay' LIMIT 1"}
    };
    static void clean(SQLiteDatabase db)throws IOException {
        try(Cursor c=db.rawQuery("PRAGMA secure_delete=ON",null)){if(!c.moveToFirst()||c.getInt(0)!=1)throw new IOException("SQLite secure deletion unavailable");}
        for(String[] rule:RULES)db.execSQL(rule[0]);
        requireClean(db);
    }
    static void requireClean(SQLiteDatabase db)throws IOException {
        for(String[] rule:RULES)try(Cursor c=db.rawQuery(rule[1],null)){if(c.moveToFirst())throw new IOException("Invalid runtime content");}
        try(Cursor c=db.rawQuery("SELECT count(*) FROM runtime_metadata WHERE (key='schema' AND value='runtime-0.1') OR (key='user_database' AND value='atlas_user.db')",null)){if(!c.moveToFirst()||c.getInt(0)!=2)throw new IOException("Invalid runtime metadata");}
    }
    private RuntimeContentPolicy(){}
}
