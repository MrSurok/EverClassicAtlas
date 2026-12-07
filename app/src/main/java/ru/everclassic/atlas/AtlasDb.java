package ru.everclassic.atlas;

import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;


public final class AtlasDb extends SQLiteOpenHelper {
    public AtlasDb(Context context) { super(context, "atlas_user.db", null, 4); }
    @Override public void onConfigure(SQLiteDatabase db) { db.setForeignKeyConstraintsEnabled(true); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE app_metadata (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)");
        migrate(db);
        marks(db);
        plans(db);
    }
    private void migrate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE personal (id INTEGER PRIMARY KEY AUTOINCREMENT, bucket TEXT NOT NULL CHECK(bucket IN ('favorite','task','note')), kind TEXT NOT NULL, ref TEXT NOT NULL, node TEXT NOT NULL DEFAULT '', title TEXT NOT NULL, body TEXT NOT NULL DEFAULT '', done INTEGER NOT NULL DEFAULT 0, priority INTEGER NOT NULL DEFAULT 0, modified INTEGER NOT NULL)");
        db.execSQL("CREATE UNIQUE INDEX personal_link ON personal(bucket,kind,ref,node) WHERE bucket IN ('favorite','task') AND ref<>''");
        db.execSQL("INSERT OR REPLACE INTO app_metadata(key,value) VALUES ('schema','personal-2')");
    }
    private void marks(SQLiteDatabase db){db.execSQL("CREATE TABLE user_mark(id INTEGER PRIMARY KEY AUTOINCREMENT,node TEXT NOT NULL,map TEXT NOT NULL,title TEXT NOT NULL,body TEXT NOT NULL,category TEXT NOT NULL,x REAL NOT NULL,y REAL NOT NULL,world_x REAL,world_z REAL,world_y REAL)");db.execSQL("CREATE INDEX mark_scope ON user_mark(node,map)");}
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){if(oldVersion==1)migrate(db);if(oldVersion<=2)marks(db);if(oldVersion<=3)plans(db);}
    public static final class Mark {long id;String node,map,title,body,category;float x,y;Double wx,wz,wy;}
    private Mark readMark(Cursor c){Mark m=new Mark();m.id=c.getLong(0);m.node=c.getString(1);m.map=c.getString(2);m.title=c.getString(3);m.body=c.getString(4);m.category=c.getString(5);m.x=c.getFloat(6);m.y=c.getFloat(7);m.wx=c.isNull(8)?null:c.getDouble(8);m.wz=c.isNull(9)?null:c.getDouble(9);m.wy=c.isNull(10)?null:c.getDouble(10);return m;}
    public ArrayList<Mark> marks(String node,String map){ArrayList<Mark> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery(node==null?"SELECT * FROM user_mark ORDER BY id":"SELECT * FROM user_mark WHERE node=? AND map=? ORDER BY id",node==null?null:new String[]{node,map})){while(c.moveToNext())out.add(readMark(c));}return out;}
    public Mark mark(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM user_mark WHERE id=?",new String[]{id})){return c.moveToFirst()?readMark(c):null;}}
    public void saveMark(Mark m){ContentValues v=new ContentValues();v.put("node",m.node);v.put("map",m.map);v.put("title",m.title);v.put("body",m.body);v.put("category",m.category);v.put("x",m.x);v.put("y",m.y);v.put("world_x",m.wx);v.put("world_z",m.wz);v.put("world_y",m.wy);if(m.id==0)m.id=getWritableDatabase().insertOrThrow("user_mark",null,v);else getWritableDatabase().update("user_mark",v,"id=?",new String[]{Long.toString(m.id)});}
    public void removeMark(Mark m){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{String[] a={Long.toString(m.id)};db.delete("personal","bucket='favorite' AND kind='mark' AND ref=?",a);db.delete("user_mark","id=?",a);db.setTransactionSuccessful();}finally{db.endTransaction();}}
    public static final class Entry {
        long id; String bucket,kind,ref,node,title,body; boolean done; int priority; long modified;
    }
    public Entry find(String bucket,String kind,String ref,String node) {
        try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM personal WHERE bucket=? AND kind=? AND ref=? AND node=?",new String[]{bucket,kind,ref,node})){return c.moveToFirst()?read(c):null;}
    }
    private Entry read(Cursor c){Entry e=new Entry();e.id=c.getLong(0);e.bucket=c.getString(1);e.kind=c.getString(2);e.ref=c.getString(3);e.node=c.getString(4);e.title=c.getString(5);e.body=c.getString(6);e.done=c.getInt(7)!=0;e.priority=c.getInt(8);e.modified=c.getLong(9);return e;}
    public ArrayList<Entry> list(String bucket){ArrayList<Entry> rows=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM personal WHERE bucket=? ORDER BY modified DESC,id DESC",new String[]{bucket})){while(c.moveToNext())rows.add(read(c));}return rows;}
    public void save(Entry e){ContentValues v=new ContentValues();v.put("bucket",e.bucket);v.put("kind",e.kind);v.put("ref",e.ref);v.put("node",e.node);v.put("title",e.title);v.put("body",e.body);v.put("done",e.done?1:0);v.put("priority",e.priority);v.put("modified",System.currentTimeMillis());if(e.id==0)e.id=getWritableDatabase().insertOrThrow("personal",null,v);else getWritableDatabase().update("personal",v,"id=?",new String[]{Long.toString(e.id)});}
    public void remove(Entry e){getWritableDatabase().delete("personal","id=?",new String[]{Long.toString(e.id)});}

    private void plans(SQLiteDatabase db){
        db.execSQL("CREATE TABLE visit_plan(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL)");
        db.execSQL("CREATE TABLE visit_step(id INTEGER PRIMARY KEY AUTOINCREMENT,plan INTEGER NOT NULL REFERENCES visit_plan(id) ON DELETE CASCADE,kind TEXT NOT NULL,ref TEXT NOT NULL,node TEXT NOT NULL,title TEXT NOT NULL,pos INTEGER NOT NULL,done INTEGER NOT NULL DEFAULT 0,UNIQUE(plan,kind,ref))");
    }
    static final class Plan {long id;String title;}
    static final class Step {long id,plan;String kind,ref,node,title;int pos;boolean done;}
    ArrayList<Plan> listPlans(){ArrayList<Plan> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,title FROM visit_plan ORDER BY id",null)){while(c.moveToNext()){Plan p=new Plan();p.id=c.getLong(0);p.title=c.getString(1);a.add(p);}}return a;}
    long savePlan(long id,String title){ContentValues v=new ContentValues();v.put("title",title);if(id==0)return getWritableDatabase().insertOrThrow("visit_plan",null,v);getWritableDatabase().update("visit_plan",v,"id=?",new String[]{""+id});return id;}
    void deletePlan(long id){getWritableDatabase().delete("visit_plan","id=?",new String[]{""+id});}
    ArrayList<Step> steps(long plan){ArrayList<Step> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,plan,kind,ref,node,title,pos,done FROM visit_step WHERE plan=? ORDER BY pos,id",new String[]{""+plan})){while(c.moveToNext()){Step t=new Step();t.id=c.getLong(0);t.plan=c.getLong(1);t.kind=c.getString(2);t.ref=c.getString(3);t.node=c.getString(4);t.title=c.getString(5);t.pos=c.getInt(6);t.done=c.getInt(7)!=0;a.add(t);}}return a;}
    boolean addStep(long plan,String kind,String ref,String node,String title){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{int pos=0;try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(pos),0)+1 FROM visit_step WHERE plan=?",new String[]{""+plan})){if(c.moveToFirst())pos=c.getInt(0);}ContentValues v=new ContentValues();v.put("plan",plan);v.put("kind",kind);v.put("ref",ref);v.put("node",node);v.put("title",title);v.put("pos",pos);long id=db.insertWithOnConflict("visit_step",null,v,SQLiteDatabase.CONFLICT_IGNORE);db.setTransactionSuccessful();return id!=-1;}finally{db.endTransaction();}}
    void doneStep(Step s){ContentValues v=new ContentValues();v.put("done",s.done?0:1);getWritableDatabase().update("visit_step",v,"id=?",new String[]{""+s.id});}
    void deleteStep(Step s){getWritableDatabase().delete("visit_step","id=?",new String[]{""+s.id});}
    void moveStep(Step s,int delta){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{ArrayList<Step> a=steps(s.plan);for(int i=0;i<a.size();i++)if(a.get(i).id==s.id){int k=i+delta;if(k>=0&&k<a.size()){Step other=a.get(k);ContentValues v=new ContentValues();v.put("pos",other.pos);db.update("visit_step",v,"id=?",new String[]{""+s.id});v.put("pos",s.pos);db.update("visit_step",v,"id=?",new String[]{""+other.id});}break;}db.setTransactionSuccessful();}finally{db.endTransaction();}}
}
