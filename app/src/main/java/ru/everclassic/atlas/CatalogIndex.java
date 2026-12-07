package ru.everclassic.atlas;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.io.*;
import java.util.*;

final class CatalogIndex {
    static final class Entry {
        final String id,parent,title,detail,node,map,article;
        final boolean folder;
        Entry(String i,String p,String t,String d,String n,String m,String a,boolean f){id=i;parent=p;title=t;detail=d;node=n;map=m;article=a;folder=f;}
    }
    final Map<String,ContentDb.MapEntry> inspectionMaps=new HashMap<>();
    final Map<String,Entry> zones=new LinkedHashMap<>(),info=new LinkedHashMap<>();
    final Map<String,String> articleTitles=new HashMap<>();
    final Map<String,String[]> menuArticles=new LinkedHashMap<>();
    final Map<String,ArrayList<String>> variants=new HashMap<>();
    final Map<String,String> canonical=new HashMap<>();
    final ArrayList<ContentDb.Result> zoneResults=new ArrayList<>();
    final Map<String,String> zoneAliases=new HashMap<>();
    final ZoneDisplayNames zoneDisplayNames=new ZoneDisplayNames();
    static String value(JSONObject o,String k){return o.isNull(k)?"":o.optString(k,"");}
    static String norm(String s){return s==null?"":s.toLowerCase(Locale.ROOT).replace('ё','е').trim().replaceAll("\\s+"," ");}
    static String read(Context c,String name)throws Exception{try(InputStream in=c.getAssets().open("catalog/"+name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
    static String levels(JSONObject o){String a=value(o,"levelMin"),b=value(o,"levelMax");return a.isEmpty()?"":a.equals(b)||b.isEmpty()?"Уровень "+a:"Уровни "+a+"–"+b;}
    CatalogIndex(Context c,SQLiteDatabase db)throws Exception{
        Map<String,String> maps=new HashMap<>();try(Cursor q=db.rawQuery("SELECT map_id,node_id,png_path FROM runtime_map_instance ORDER BY map_id,node_id",null)){while(q.moveToNext()){if(HdSeedResources.placeholder(q.getString(2)))continue;String id=q.getString(0),node=q.getString(1);if(maps.containsKey(id)&&!Objects.equals(maps.get(id),node))maps.put(id,null);else if(!maps.containsKey(id))maps.put(id,node);}}
        // A planned overview can now be backed by an actual composite, never by a guessed style.
        Map<String,String> compositeByStyle=new HashMap<>();
        Map<String,String> firstPart=new HashMap<>();
        try(Cursor q=db.rawQuery("SELECT p.style_id,p.node_id FROM runtime_composite_part p JOIN runtime_map_instance m ON m.node_id=p.node_id AND m.map_id=p.style_id AND m.role='seam_part' ORDER BY p.node_id,p.style_id",null)){
            while(q.moveToNext()){String style=q.getString(0),node=q.getString(1);if(node.equals(maps.get(style))){compositeByStyle.put(style,node);if(!firstPart.containsKey(node))firstPart.put(node,style);}}
        }
        JSONArray zn=new JSONObject(read(c,"zone_index.json")).getJSONArray("nodes");
        Map<String,Set<String>> compositesByParent=new HashMap<>();
        for(int i=0;i<zn.length();i++){JSONObject o=zn.getJSONObject(i);String node=compositeByStyle.get(value(o,"mapStyle"));if(node!=null&&"existing_style".equals(value(o,"status")))compositesByParent.computeIfAbsent(value(o,"parentId"),k->new HashSet<>()).add(node);}

        for(int i=0;i<zn.length();i++){JSONObject o=zn.getJSONObject(i);String id=value(o,"id"),parent=value(o,"parentId"),style=value(o,"mapStyle"),status=value(o,"status");boolean folder=status.equals("container");String node=(status.equals("existing_style")||parent.equals("folder:problem_maps"))?maps.get(style):null;if(node==null&&parent.equals("folder:problem_maps")){ContentDb.MapEntry preview=inspectionMap(db,style,value(o,"name"));if(preview!=null){node=style;inspectionMaps.put(node,preview);}}if(node==null&&"planned".equals(status)&&"Общая карта".equals(value(o,"name"))){Set<String> candidates=compositesByParent.get(parent);if(candidates!=null&&candidates.size()==1){node=candidates.iterator().next();style=firstPart.get(node);}}zones.put(id,new Entry(id,parent,value(o,"name"),levels(o),node,node==null?null:style,null,folder));}
        // Use the existing localized catalog only for exact, real map bindings.
        // A general-map child identifies its parent location, not the generic label.
        for(int i=0;i<zn.length();i++){
            JSONObject o=zn.getJSONObject(i);
            if(!"existing_style".equals(value(o,"status")))continue;
            String node=maps.get(value(o,"mapStyle"));
            if(node==null)continue;
            String name=value(o,"name");
            if("Общая карта".equals(name)){
                Entry folder=zones.get(value(o,"parentId"));
                if(folder!=null&&folder.folder)zoneDisplayNames.add(node,folder.title);
            }else if(!value(o,"nameRu").isEmpty()){
                zoneDisplayNames.add(node,value(o,"nameRu"));
            }
        }
        // Keep source records intact, but hide proven technical placeholders and duplicate filename artifacts.
        zones.remove("map:z_blank");
        zones.remove("node:487");
        if(zones.containsKey("map:exp03_dun_kaladim")&&zones.get("map:exp03_dun_kaladim").map!=null)zones.remove("node:489");
        // HD replacement scope: only the verified seam families, never independent layers
        // such as antonica_2 (Gnoll Cave). Keep the existing source IDs for navigation.
        Map<String,String> hdCatalogAliases=new HashMap<>();
        Map<String,String> hdCatalogTitles=new HashMap<>();
        String[] hdNodes={"antonica","commonlands","enchanted","feerrott","rivervale","varsoon"};
        for(String hdNode:hdNodes){
            int count="varsoon".equals(hdNode)?3:2;
            String first=hdNode+"_0";
            String parent=null;
            ArrayList<Entry> parts=new ArrayList<>();
            for(int i=0;i<count;i++){
                String style=hdNode+"_"+i;
                Entry part=zones.get("map:"+style);
                if(part==null||!hdNode.equals(part.node)||!hdNode.equals(compositeByStyle.get(style))||
                    (parent!=null&&!parent.equals(part.parent)))break;
                parent=part.parent;parts.add(part);
            }
            if(parts.size()!=count)continue;
            Entry overview=null;
            for(Entry e:zones.values())if(parent.equals(e.parent)&&"Общая карта".equals(e.title)&&
                hdNode.equals(e.node)&&hdNode.equals(compositeByStyle.get(e.map))){overview=e;break;}
            Entry folder=zones.get(parent);
            if(folder==null)continue;
            String canonicalId=overview==null?parts.get(0).id:overview.id;
            String detail=overview==null?parts.get(0).detail:overview.detail;
            zones.put(canonicalId,new Entry(canonicalId,parent,"Общая карта",detail,hdNode,first,null,false));
            hdCatalogTitles.put(canonicalId,folder.title+" — общая карта");
            hdCatalogAliases.put(canonicalId,canonicalId);
            for(Entry part:parts){
                hdCatalogAliases.put(part.id,canonicalId);
                if(!canonicalId.equals(part.id))zones.remove(part.id);
            }
        }
        JSONArray zs=new JSONArray(read(c,"zone_search.json"));
        // Hide technical seam-part rows only where an accessible unified map already exists.
        Set<String> unifiedParents=new HashSet<>();
        for(Entry e:zones.values())if("Общая карта".equals(e.title)&&e.node!=null&&e.map!=null&&e.node.equals(compositeByStyle.get(e.map)))unifiedParents.add(e.parent);
        Set<String> hiddenParts=new HashSet<>();
        for(int i=0;i<zn.length();i++){JSONObject o=zn.getJSONObject(i);String parent=value(o,"parentId"),style=value(o,"mapStyle");if(unifiedParents.contains(parent)&&compositeByStyle.containsKey(style)&&"existing_style".equals(value(o,"status"))&&!hdCatalogTitles.containsKey(value(o,"id")))hiddenParts.add(value(o,"id"));}
        for(String id:hiddenParts)zones.remove(id);
        Set<String> emittedHd=new HashSet<>();
        for(int i=0;i<zs.length();i++){
            JSONObject o=zs.getJSONObject(i);
            String original=value(o,"id"),id=hdCatalogAliases.getOrDefault(original,original);
            Entry e=zones.get(id);if(e==null||e.folder)continue;
            boolean hd=hdCatalogTitles.containsKey(id);
            String title=hd?hdCatalogTitles.get(id):value(o,"name");
            String detail=hd?e.detail:levels(o);
            if(e.map==null)detail+=(detail.isEmpty()?"":" · ")+"Карта недоступна";
            if(!hd||emittedHd.add(id))zoneResults.add(new ContentDb.Result("node",e.id,e.node,title,detail,e.map,null));
            JSONArray a=o.optJSONArray("aliases");StringBuilder aliases=new StringBuilder();
            if(a!=null)for(int j=0;j<a.length();j++)aliases.append(' ').append(a.optString(j));
            if(hd)aliases.append(' ').append(value(o,"name")).append(' ').append(original);
            zoneAliases.put(e.id,norm((hd?zoneAliases.getOrDefault(e.id,""):"")+" "+aliases+" "+detail));
        }
        Map<String,ArrayList<String>> byKey=new HashMap<>();Map<String,String[]> raw=new LinkedHashMap<>();
        try(Cursor q=db.rawQuery("SELECT id,category,article_key,format,source_path,display_title,body FROM runtime_article_display ORDER BY CASE WHEN format='TXT' THEN 0 ELSE 1 END,id",null)){while(q.moveToNext()){String[] a=new String[7];for(int j=0;j<7;j++)a[j]=q.getString(j);raw.put(a[0],a);String path=a[4].replaceFirst("(?i)^infocenter/","").replaceFirst("(?i)\\.(txt|xml)$","");String key="TXT".equals(a[3])?path:path+"/"+a[2];key=norm(key);byKey.computeIfAbsent(key,k->new ArrayList<>()).add(a[0]);}}
        JSONArray items=new JSONObject(read(c,"infocenter_index.json")).getJSONArray("items");Set<String> used=new HashSet<>();
        for(int i=0;i<items.length();i++){JSONObject o=items.getJSONObject(i);String id=value(o,"id"),parent=value(o,"parentId"),title=value(o,"name");boolean folder=!"article".equals(value(o,"type"));ArrayList<String> ids=new ArrayList<>();if(!folder){ArrayList<String> exact=byKey.get(norm(id));if(exact!=null)ids.addAll(exact);String key=norm(id);if(key.matches("quests/heritagewt/hq[0-9]+")){ArrayList<String> alt=byKey.get(key.replace("/hq","/h"));if(alt!=null)ids.addAll(0,alt);}if(key.matches("quests/heritagewt/h[0-9]+")){ArrayList<String> alt=byKey.get(key.replace("/h","/hq"));if(alt!=null)ids.addAll(alt);}}
            ids.removeIf(used::contains);ids=new ArrayList<>(new LinkedHashSet<>(ids));ids.sort(Comparator.comparingInt(a->articleLanguageRank(raw.get(a))));String first=ids.isEmpty()?null:ids.get(0);if(first!=null){used.addAll(ids);variants.put(first,ids);for(String a:ids){canonical.put(a,first);articleTitles.put(a,title);}}info.put(id,new Entry(id,parent,title,first==null&&!folder?"Материал недоступен":"",null,null,first,folder));}
        restoreMenuArticle(db,"miscellany/credits","credits",true);
        restoreMenuArticle(db,"socials/voice","voice",false);
        restoreMenuArticle(db,"socials/anim1","anim1",false);
        restoreMenuArticle(db,"socials/anim2","anim2",false);
        restoreMenuArticle(db,"socials/unanim","unanim",false);
        // Old UI sample notes and editing instructions are not Atlas user notes.
        // Keep their source rows intact, but do not publish them in the catalog or search.
        for(String[] a:raw.values())if(!used.contains(a[0])){
            String key=norm(a[1]);
            if(key.equals("infocenter/notes")||key.equals("infocenter/miscellany/displayprofiles"))continue;
            String cat=a[1].replaceFirst("^infocenter/","");
            String parent=cat;while(!info.containsKey(parent)&&parent.contains("/"))parent=parent.substring(0,parent.lastIndexOf('/'));
            if(!info.containsKey(parent))continue;
            String id="legacy:"+a[0];info.put(id,new Entry(id,parent,a[5],"",null,null,a[0],false));
            canonical.put(a[0],a[0]);articleTitles.put(a[0],a[5]);
        }
        // Proven duplicate articles retain their original source IDs as search aliases.
        mergeDuplicate("writs/qfactionrewards","houses/qfactionrewards");
        mergeDuplicate("writs/ffactionrewards","houses/ffactionrewards");
        mergeDuplicate("writs/kfactionrewards","houses/kfactionrewards");
        mergeDuplicate("quests/heritagewt/index","quests/heritage");

    }
    private void restoreMenuArticle(SQLiteDatabase db,String key,String page,boolean links){
        Entry entry=info.get(key);if(entry==null||entry.article!=null||entry.folder)return;
        StringBuilder body=new StringBuilder();String source=null;
        String sql="SELECT m.title,m.target_script,s.path FROM src_article_menu m JOIN src_source_file s ON s.id=m.source_id WHERE m.category=? AND m.node_path LIKE ? AND m.target_script IS NOT NULL ORDER BY m.id";
        try(Cursor q=db.rawQuery(sql,new String[]{links?"infocenter/miscellany":"infocenter/socials","%/Page[Task]%/Page["+page+"]/%/Button[%"})){
            while(q.moveToNext()){
                String title=q.getString(0),command=q.getString(1);if(title==null||command==null||command.trim().isEmpty())continue;
                if(source==null)source=q.getString(2);
                if(body.length()>0)body.append("\n\n");
                if(links&&command.startsWith("browser '")&&command.endsWith("'"))command=command.substring(9,command.length()-1);
                else if(!links&&command.matches("[a-zA-Z]+"))command="/"+command;
                body.append(title).append("\n").append(command);
            }
        }
        if(body.length()==0)return;
        String id="menu:"+key;
        if(links)body.insert(0,"Исторические ссылки из оригинального Инфоцентра. Актуальность адресов не проверена.\n\n");
        menuArticles.put(id,new String[]{entry.title,body.toString(),source});
        canonical.put(id,id);articleTitles.put(id,entry.title);
        info.put(key,new Entry(entry.id,entry.parent,entry.title,"",null,null,id,false));
    }
    private void mergeDuplicate(String keepId,String oldId){
        Entry keep=info.get(keepId),old=info.get(oldId);
        if(keep==null||old==null||keep.article==null||old.article==null)return;
        ArrayList<String> all=variants.computeIfAbsent(keep.article,k->new ArrayList<>(Collections.singletonList(k)));
        ArrayList<String> previous=variants.remove(old.article);
        if(previous==null)previous=new ArrayList<>(Collections.singletonList(old.article));
        for(String id:previous){canonical.put(id,keep.article);articleTitles.put(id,keep.title);if(!all.contains(id))all.add(id);}
        info.remove(oldId);
    }
    // Prefer a substantive Russian article, not merely a translated title.
    private static int articleLanguageRank(String[] row){
        if(row==null||row[6]==null||row[6].trim().isEmpty())return 3;
        int ru=0,latin=0;for(int i=0;i<row[6].length();i++){char ch=row[6].charAt(i);if(Character.UnicodeBlock.of(ch)==Character.UnicodeBlock.CYRILLIC&&Character.isLetter(ch))ru++;else if((ch>='a'&&ch<='z')||(ch>='A'&&ch<='Z'))latin++;}
        return ru>0&&ru>=latin?0:ru>0?1:2;
    }
    private static ContentDb.MapEntry inspectionMap(SQLiteDatabase db,String style,String title){
        // The source ImageFrame for lavastorm_1 names map_lavastorm_2.dds.
        // Reuse its exact crop only when the resource identity is proven.
        if(!"lavastorm_2".equals(style))return null;
        String sql="SELECT m.png_path,m.crop_l,m.crop_t,m.crop_r,m.crop_b FROM runtime_map_instance m JOIN src_graphic g ON g.png_path=m.png_path WHERE m.map_id=? AND g.resource=?";
        try(Cursor q=db.rawQuery(sql,new String[]{"lavastorm_1","EQ2MAP/images/maps/map_lavastorm_2.dds"})){
            if(q.moveToFirst()){ContentDb.MapEntry m=new ContentDb.MapEntry(style,title,q.getString(0),q.getInt(1),q.getInt(2),q.getInt(3),q.getInt(4));m.role="inspection";return m;}
        }
        return null;
    }
    ArrayList<Entry> children(Map<String,Entry> entries,String parent){ArrayList<Entry> out=new ArrayList<>();for(Entry e:entries.values())if(e.parent.equals(parent))out.add(e);return out;}
    static int rank(String title,String aliases,String query){String t=norm(title);if(t.equals(query))return 0;if(t.startsWith(query))return 1;if(t.contains(query))return 2;String all=t+" "+norm(aliases);for(String w:query.split(" "))if(!all.contains(w))return 99;return 3;}
}
