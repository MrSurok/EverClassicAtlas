package ru.everclassic.atlas;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;


public final class MainActivity extends Activity {
    private int GOLD = Color.rgb(226,197,138);
    private int TEXT = Color.rgb(229,223,206);
    private int MUTED = Color.rgb(168,173,159);
    private static final String[] TITLES = {"", "Главное меню", "Поиск", "Карта мира", "Региональная карта", "Карта города", "Каталог", "Подробная карта", "Точка интереса", "Поиск объектов", "Инфоцентр", "Статья", "Избранное", "Задачи", "План посещения", "Настройки", "Обновления", "О приложении", "Личный кабинет", "Заметки", "Новая точка"};
    private static final int[] NAV = {3,2,10,13,12};
    private static final String[] NAV_NAMES = {"maps","search","info","tasks","favorites"};
    private static final String[] NAV_TEXT = {"Карты","Поиск","Инфоцентр","Задачи","Избранное"};
    private int screen = 3;
    private DesignManager designManager;
    private DesignProfile design=DesignProfile.MATERIAL;
    private boolean material(){return DesignRegistry.entry(design).layout==DesignRegistry.Layout.MATERIAL;}
    private int homeScreen(){return ReleaseUiPolicy.WORLD_SCREEN;}
    private void applyDesign(){
        design=designManager.current(); GOLD=design.accent; TEXT=design.text; MUTED=design.muted;
        getWindow().setStatusBarColor(design.background);getWindow().setNavigationBarColor(design.background);
    }
    private void chooseDesign(){
        DesignProfile[] profiles=DesignRegistry.profiles();String[] labels=new String[profiles.length];int selected=0;
        for(int i=0;i<profiles.length;i++){labels[i]=profiles[i].label;if(profiles[i]==design)selected=i;}
        AtlasDialogs.builder(this,design).setTitle("Дизайн интерфейса").setSingleChoiceItems(labels,selected,(d,i)->{designManager.select(profiles[i]);applyDesign();d.dismiss();render();}).setNegativeButton("Отмена",null).show();
    }
    private android.graphics.drawable.GradientDrawable materialShape(int color,int radius){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private void openHome(){
        norrathSnapshot=null;
        norrathPilot=null;
        norrathFailed=false;
        norrathArtwork=false;
        transitionHistory.clear();
        selectedNode="norrath";selectedMap="world";focusId=null;mapFullscreen=false;screen=7;render();
    }
    private final ArrayList<Integer> history = new ArrayList<>();
    private final MapTransitionHistory transitionHistory=new MapTransitionHistory();
    private IconRegistry icons;
    private ContentDb contentDb;
    private AtlasDb userDb;
    private boolean showDone;
    private android.content.SharedPreferences prefs;
    private int prefInt(String key,int fallback){int value=prefs.getInt(key,fallback);return "text_percent".equals(key)?Math.max(50,Math.min(150,Math.round(value/10f)*10)):value;}
    private boolean prefBool(String key,boolean fallback){return prefs.getBoolean(key,fallback);}
    private void choice(LinearLayout parent,String title,String key,String[] labels,int[] values,int fallback){
        int current=prefInt(key,fallback), selected=0;for(int i=0;i<values.length;i++)if(values[i]==current)selected=i;
        final int index=selected;
        catalogRow(parent,title+": "+labels[index],()->AtlasDialogs.builder(this,design).setTitle(title).setSingleChoiceItems(labels,index,(d,i)->{prefs.edit().putInt(key,values[i]).apply();if(UpdatePreferences.CHECK_KEY.equals(key))AndroidUpdateScheduler.reconcile(this);if(UpdatePreferences.DOWNLOAD_KEY.equals(key))AndroidUpdateScheduler.reconcileDownload(this,null);d.dismiss();render();}).setNegativeButton("Отмена",null).show());
    }
    private void toggle(LinearLayout parent,String title,String key,boolean fallback){
        android.widget.Switch view=new android.widget.Switch(this);view.setText(title);view.setTextColor(TEXT);view.setTextSize(16*prefInt("text_percent",100)/100f);view.setPadding(dp(12),dp(8),dp(12),dp(8));view.setChecked(prefBool(key,fallback));parent.addView(view,new LinearLayout.LayoutParams(-1,-2));view.setOnCheckedChangeListener((b,on)->{prefs.edit().putBoolean(key,on).apply();if(UpdatePreferences.NOTIFY_KEY.equals(key)){if(!on)AndroidUpdateStatus.clear(this);else requestUpdateNotifications();render();}});
    }
    private String aboutAsset(String name) throws java.io.IOException {
        try(java.io.InputStream in=getAssets().open("about/"+name);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()) {
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
        }
    }
    private void aboutText(LinearLayout parent,String value){
        TextView t=text(value,15,TEXT,false);t.setGravity(Gravity.START);t.setPadding(dp(8),dp(6),dp(8),dp(12));t.setTextIsSelectable(true);android.text.util.Linkify.addLinks(t,android.text.util.Linkify.WEB_URLS);parent.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    private void renderAbout(LinearLayout content){
        boolean en=prefBool("about_english",false);
        ImageView logo=image("atlas_logo");content.addView(logo,new LinearLayout.LayoutParams(-1,dp(96)));
        LinearLayout languages=row();content.addView(languages,new LinearLayout.LayoutParams(-1,-2));
        for(boolean english:new boolean[]{false,true}){TextView b=text(english?"English":"Русский",16,english==en?GOLD:TEXT,false);buttonBackground(b,"button_main");b.setSelected(english==en);b.setFocusable(true);languages.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));b.setOnClickListener(v->{prefs.edit().putBoolean("about_english",english).apply();render();});}
        try {
            org.json.JSONArray sections=new org.json.JSONArray(aboutAsset(en?"en.json":"ru.json"));
            for(int i=0;i<sections.length();i++){
                org.json.JSONObject section=sections.getJSONObject(i);TextView title=text(section.getString("title"),19,GOLD,true);title.setGravity(Gravity.START);title.setPadding(dp(8),dp(12),dp(8),dp(4));content.addView(title);
                String value=section.getString("body");
                String sectionId=section.getString("id");
                if(sectionId.equals("versions")){String apk=getPackageManager().getPackageInfo(getPackageName(),0).versionName;String unavailable=en?"not loaded":"не загружена";value="APK: "+apk+"\n"+(en?"Content schema: ":"Схема контента: ")+(contentDb==null?unavailable:contentDb.metadata("schema"))+"\n"+(en?"User database schema: ":"Схема пользовательской БД: ")+userDb.getReadableDatabase().getVersion();}
                if(sectionId.equals("versions")){
                    try(java.io.InputStream in=getAssets().open("build_identity.properties")){
                        java.util.Properties identity=new java.util.Properties();identity.load(in);
                        value+="\n"+(en?"Build: ":"Сборка: ")+identity.getProperty("build","unknown")+"\nGit: "+identity.getProperty("commit","unknown");
                    }catch(java.io.IOException missing){value+="\n"+(en?"Build identity unavailable":"Идентификатор сборки отсутствует");}
                }
                if(sectionId.equals("versions") && contentDb!=null){for(String component:new String[]{"maps","poi","infocenter"})value+="\n"+component+": "+contentDb.componentVersion(component);}
                aboutText(content,value);
                if(sectionId.equals("license"))aboutDocumentButton(content,"Apache-2.0","LICENSE",en);
                if(sectionId.equals("data_licenses")){
                    aboutDocumentButton(content,"CC BY 4.0","LICENSES/CC-BY-4.0.txt",en);
                    aboutDocumentButton(content,"CC0 1.0","LICENSES/CC0-1.0.txt",en);
                    aboutDocumentButton(content,en?"Data license policy":"Лицензии данных","DATA_LICENSES.md",en);
                }
                if(sectionId.equals("rights")){
                    aboutDocumentButton(content,"NOTICE","NOTICE",en);
                    aboutDocumentButton(content,en?"Third-party notices":"Уведомления третьих лиц","THIRD_PARTY_NOTICES.md",en);
                    aboutDocumentButton(content,en?"Content policy":"Политика материалов","CONTENT_POLICY.md",en);
                }
            }
        }catch(Exception e){android.util.Log.e("Atlas","About",e);aboutText(content,en?"Unable to load project information":"Не удалось загрузить информацию о проекте");}
    }
    private void aboutDocumentButton(LinearLayout content,String title,String asset,boolean en){
        TextView link=text(title,16,GOLD,false);buttonBackground(link,"button_main");content.addView(link,new LinearLayout.LayoutParams(-1,dp(48)));
        link.setOnClickListener(v->{try{ScrollView scroll=new ScrollView(this);LinearLayout body=column();scroll.addView(body);aboutText(body,aboutAsset(asset));AtlasDialogs.builder(this,design).setTitle(title).setView(scroll).setPositiveButton(en?"Close":"Закрыть",null).show();}catch(java.io.IOException e){android.util.Log.e("Atlas","About document",e);}});
    }
    private void renderSettings(LinearLayout content){
        content.addView(text("Общие",19,GOLD,true));
        catalogRow(content,"Дизайн интерфейса: "+design.label,this::chooseDesign);
        choice(content,"Размер текста","text_percent",new String[]{"50%","60%","70%","80%","90%","100%","110%","120%","130%","140%","150%"},new int[]{50,60,70,80,90,100,110,120,130,140,150},100);
        content.addView(text("Карты",19,GOLD,true));
        choice(content,"Начальный масштаб","initial_zoom",new String[]{"Вписать карту","2×","4×"},new int[]{1,2,4},1);
        choice(content,"Размер значков","icon_percent",new String[]{"75%","100%","125%","150%"},new int[]{75,100,125,150},100);
        toggle(content,"Оригинальные точки интереса","show_poi",true);
        toggle(content,"Личные отметки","show_marks",true);
        catalogRow(content,"Сбросить фильтры категорий",()->{prefs.edit().remove("hidden_categories").apply();viewportFilters=new ArrayList<>();viewportRevealed=null;android.widget.Toast.makeText(this,"Фильтры сброшены",android.widget.Toast.LENGTH_SHORT).show();});
        content.addView(text("Личный кабинет",19,GOLD,true));
        toggle(content,"При открытии задач показывать выполненные","default_done",false);
        content.addView(text("Обновления",19,GOLD,true));
        content.addView(text("Источник: GitHub Releases · MrSurok/EverClassicAtlas",14,MUTED,false));
        choice(content,"Проверка обновлений",UpdatePreferences.CHECK_KEY,new String[]{"Вручную","При запуске","Ежедневно","Еженедельно"},new int[]{UpdatePreferences.CHECK_MANUAL,UpdatePreferences.CHECK_START,UpdatePreferences.CHECK_DAILY,UpdatePreferences.CHECK_WEEKLY},UpdatePreferences.DEFAULT_CHECK);
        choice(content,"Загрузка обновлений",UpdatePreferences.DOWNLOAD_KEY,new String[]{"Вручную","Автоматически по Wi-Fi","Автоматически через любую сеть"},new int[]{UpdatePreferences.DOWNLOAD_MANUAL,UpdatePreferences.DOWNLOAD_WIFI,UpdatePreferences.DOWNLOAD_ANY},UpdatePreferences.DEFAULT_DOWNLOAD);
        toggle(content,"Уведомления об обновлениях",UpdatePreferences.NOTIFY_KEY,UpdatePreferences.DEFAULT_NOTIFY);
        if(prefBool(UpdatePreferences.NOTIFY_KEY,UpdatePreferences.DEFAULT_NOTIFY)&&!AndroidUpdateStatus.permissionGranted(this))catalogRow(content,"Разрешить системные уведомления",this::requestUpdateNotifications);
        mainButton(content,availableUpdateCount>0?"Обновления ("+availableUpdateCount+")":"Обновления","sys_info_normal",16);mainButton(content,"О приложении","sys_info_normal",17);
    }
    private int availableUpdateCount;
    private TextView settingsUpdateBadge;
    private ImageView settingsUpdateIcon;
    private boolean cachedRefreshRunning,cachedRefreshAgain;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener updateStatusListener=(p,key)->{
        if(AndroidUpdateStatus.EVENT_KEY.equals(key))runOnUiThread(this::refreshCachedUpdates);
    };
    private void requestUpdateNotifications(){
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1605);return;}
        if(!AndroidUpdateStatus.permissionGranted(this)){
            android.content.Intent intent=new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
            if(android.os.Build.VERSION.SDK_INT>=26)startActivity(intent);
            else startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));
            return;
        }
        new Thread(()->AndroidUpdateStatus.refresh(getApplicationContext()),"atlas-notifications").start();
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==1605){new Thread(()->AndroidUpdateStatus.refresh(getApplicationContext()),"atlas-notifications").start();if(screen==15)render();}
    }
    private void displayUpdateCount(){
        if(settingsUpdateBadge!=null&&settingsUpdateBadge.isAttachedToWindow()){
            settingsUpdateBadge.setText(Integer.toString(availableUpdateCount));settingsUpdateBadge.setVisibility(availableUpdateCount>0?View.VISIBLE:View.GONE);
        }
        if(settingsUpdateIcon!=null&&settingsUpdateIcon.isAttachedToWindow())settingsUpdateIcon.setContentDescription(availableUpdateCount>0?"Настройки. Доступны обновления: "+availableUpdateCount:"Настройки");
    }
    private void refreshCachedUpdates(){
        if(destroyed)return;
        if(cachedRefreshRunning){cachedRefreshAgain=true;return;}
        cachedRefreshRunning=true;
        new Thread(()->{
            AndroidUpdateScreen.Snapshot snapshot=null;java.util.Set<String> assets=java.util.Collections.emptySet();
            try{snapshot=AndroidUpdateScreen.cachedSnapshot(getApplicationContext(),()->false);if(snapshot!=null)assets=AndroidReleaseLoader.cachedComponents(getApplicationContext(),snapshot.release.manifest,()->false);}
            catch(Exception e){android.util.Log.w("Atlas","Saved release unavailable",e);snapshot=null;assets=java.util.Collections.emptySet();}
            final AndroidUpdateScreen.Snapshot ready=snapshot;final java.util.Set<String> verifiedAssets=assets;
            runOnUiThread(()->{
                cachedRefreshRunning=false;if(destroyed)return;
                if(!updateBusy){
                    boolean valid=ready!=null&&ready.revision==ContentMutations.revision();
                    if(updateSnapshot!=null&&(!valid||!java.util.Arrays.equals(updateSnapshot.release.signed.bytes(),ready.release.signed.bytes())||updateSnapshot.revision!=ready.revision)){
                        updateModel=null;updateSnapshot=null;updateRequested.clear();updateStatus="Повторите проверку обновлений.";
                    }
                    cachedRelease=valid?ready.release.manifest:null;cachedAssets=valid?verifiedAssets:java.util.Collections.emptySet();
                    availableUpdateCount=valid?UpdateAvailability.compatible(ready.model).size():0;
                    displayUpdateCount();if(screen==15||screen==16)render();
                }
                if(cachedRefreshAgain){cachedRefreshAgain=false;refreshCachedUpdates();}
            });
        },"atlas-release-cache").start();
    }
    private UpdateScreenModel updateModel;
    private ReleaseManifest cachedRelease;
    private java.util.Set<String> cachedAssets=java.util.Collections.emptySet();
    private AndroidUpdateScreen.Snapshot updateSnapshot;
    private final java.util.Set<String> updateRequested=new java.util.LinkedHashSet<>();
    private java.util.concurrent.atomic.AtomicBoolean updateCancellation;
    private String updateStatus="Проверка ещё не выполнена";
    private long updateRevision=-1;
    private boolean updateBusy;
    private void updateText(LinearLayout parent,String value,int color){
        TextView t=text(value,15,color,false);t.setGravity(Gravity.START);t.setPadding(dp(8),dp(6),dp(8),dp(6));parent.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    private void checkUpdates(){checkUpdates(false);}
    private void checkUpdates(boolean automatic){
        if(updateBusy||destroyed)return;
        if(automatic&&(prefInt(UpdatePreferences.CHECK_KEY,UpdatePreferences.DEFAULT_CHECK)!=UpdatePreferences.CHECK_START||AndroidApkInstaller.state(this).getInt("session",-1)>=0||!UpdatePreferences.due(UpdatePreferences.CHECK_START,prefs.getLong("updates_last_attempt",0),System.currentTimeMillis())))return;
        if(!UpdateCheckGate.acquire())return;
        updateBusy=true;updateModel=null;updateSnapshot=null;updateRequested.clear();updateStatus="Проверка подписанного манифеста…";
        final java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();updateCancellation=cancelled;
        if(screen==16)render();
        new Thread(()->{
            AndroidUpdateScreen.Snapshot result=null;String status;
            try{
                if(!prefs.edit().putLong("updates_last_attempt",System.currentTimeMillis()).commit())throw new java.io.IOException("Cannot save check time");
                android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
                if(cm==null||cm.getActiveNetwork()==null)throw new java.io.IOException("No network");
                result=AndroidUpdateScreen.check(getApplicationContext(),cancelled::get);
                status="Подписанный манифест проверен";
                if(!cancelled.get()&&!prefs.edit().putLong("updates_last_success",System.currentTimeMillis()).commit())throw new java.io.IOException("Cannot save check result");
                if(!cancelled.get()){
                    AndroidUpdateScheduler.reconcileDownload(getApplicationContext(),ReleaseHistory.digest(result.release.signed.bytes()));
                    try{AndroidUpdateStatus.publish(getApplicationContext(),result);}catch(Exception e){android.util.Log.w("Atlas","Update status unavailable",e);}
                }
            }
            catch(ReleaseNetwork.NoStableRelease e){status="Стабильный релиз пока не опубликован. Бета-версии доступны в GitHub Releases.";}
            catch(Exception e){android.util.Log.w("Atlas","Update check failed",e);status="Не удалось проверить обновления. Возможные причины: сеть, недоступный репозиторий, подпись или состояние локальных данных.";}
            finally{UpdateCheckGate.release();}
            java.util.Set<String> assets=java.util.Collections.emptySet();
            if(result!=null&&!cancelled.get())try{assets=AndroidReleaseLoader.cachedComponents(getApplicationContext(),result.release.manifest,cancelled::get);}catch(Exception ignored){}
            final java.util.Set<String> verifiedAssets=assets;
            final AndroidUpdateScreen.Snapshot ready=result;final String message=status;
            runOnUiThread(()->{
                if(destroyed)return;
                updateBusy=false;updateCancellation=null;
                if(cancelled.get()){updateStatus="Проверка отменена";}
                else if(ready!=null&&ready.revision!=ContentMutations.revision()){updateStatus="Локальные данные изменились. Повторите проверку.";}
                else{updateStatus=message;updateSnapshot=ready;updateModel=ready==null?null:ready.model;updateRevision=ready==null?-1:ready.revision;if(ready!=null){
                    cachedRelease=ready.release.manifest;cachedAssets=verifiedAssets;availableUpdateCount=UpdateAvailability.compatible(ready.model).size();displayUpdateCount();
                    android.content.SharedPreferences receipt=getSharedPreferences("apk_installed_receipt",MODE_PRIVATE);
                    try{updateRequested.addAll(UpdateContinuation.restore(receipt.getString("continuation",""),receipt.getString("continuation_digest",""),ready.release.signed.bytes(),ready.model));
                        if(!updateRequested.isEmpty())updateStatus="Восстановлен выбор после обновления APK. Проверьте план и подтвердите загрузку данных.";
                    }catch(Exception e){android.util.Log.w("Atlas","Saved selection not restored",e);}
                }}
                if(screen==16)render();
                refreshCachedUpdates();
            });
        },"atlas-update-check").start();
    }
    private void installSelectedData(){
        if(updateBusy||destroyed||updateSnapshot==null)return;
        final AndroidUpdateScreen.Snapshot snapshot=updateSnapshot;
        final java.util.Set<String> selected=new java.util.LinkedHashSet<>(updateRequested);
        if(selected.isEmpty()||snapshot.model.selectedPlan(selected).apkFirst)return;
        updateBusy=true;updateStatus="Подготовка загрузки…";
        final java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();updateCancellation=cancelled;
        render();
        new Thread(()->{
            String result;boolean installed=false;
            try{
                AndroidUpdateScreen.installData(getApplicationContext(),snapshot,selected,cancelled::get,message->runOnUiThread(()->{
                    if(!destroyed&&updateCancellation==cancelled&&!cancelled.get()){updateStatus=message;if(screen==16)render();}
                }));
                installed=true;result="Обновление данных установлено";
            }catch(Exception e){android.util.Log.w("Atlas","Data update failed",e);result=cancelled.get()?"Запрошена отмена. Проверьте установленные версии.":"Не удалось установить обновление. Проверьте сеть, свободное место и совместимость.";}
            if(!installed)UpdateJournal.attempt(getApplicationContext(),snapshot,selected,false,result);
            final String message=result;final boolean success=installed;
            runOnUiThread(()->{
                if(destroyed)return;
                updateBusy=false;updateCancellation=null;updateStatus=message;
                if(success)getSharedPreferences("apk_installed_receipt",MODE_PRIVATE).edit().remove("continuation").remove("continuation_digest").apply();
                if(success||snapshot.revision!=ContentMutations.revision()){updateSnapshot=null;updateModel=null;updateRequested.clear();}
                if(screen==16)render();refreshCachedUpdates();
            });
        },"atlas-update-data").start();
    }
    private void installSelectedApk(){
        if(updateBusy||destroyed||updateSnapshot==null)return;
        if(!AndroidApkInstaller.permissionGranted(this)){
            updateStatus=android.os.Build.VERSION.SDK_INT>=26?"Разрешите установку из этого источника, затем повторите действие.":"В настройках безопасности Android разрешите установку из неизвестных источников, если согласны, затем повторите действие. После установки можно снова отключить это разрешение.";
            try{startActivity(AndroidApkInstaller.permissionSettings(this));}catch(RuntimeException e){updateStatus="Не удалось открыть настройки разрешения.";}
            render();return;
        }
        final AndroidUpdateScreen.Snapshot snapshot=updateSnapshot;
        final java.util.Set<String> selected=new java.util.LinkedHashSet<>(updateRequested);
        updateBusy=true;updateStatus="Подготовка APK…";
        final java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();updateCancellation=cancelled;render();
        new Thread(()->{
            String result;boolean submitted=false;
            try{AndroidUpdateScreen.installApk(getApplicationContext(),snapshot,selected,cancelled::get,message->runOnUiThread(()->{
                if(!destroyed&&updateCancellation==cancelled&&!cancelled.get()){updateStatus=message;if(screen==16)render();}
            }));submitted=true;result="APK передан Android. Подтвердите установку в разделе ниже.";}
            catch(Exception e){android.util.Log.w("Atlas","APK update failed",e);result=cancelled.get()?"Запрошена отмена. Проверьте состояние установки.":"Не удалось подготовить APK.";}
            UpdateJournal.attempt(getApplicationContext(),snapshot,selected,true,result);
            final String message=result;final boolean success=submitted;
            runOnUiThread(()->{if(destroyed)return;updateBusy=false;updateCancellation=null;updateStatus=message;
                if(success){updateSnapshot=null;updateModel=null;updateRequested.clear();}if(screen==16)render();refreshCachedUpdates();});
        },"atlas-update-apk").start();
    }
    private void refreshApkState(boolean discard){
        if(updateBusy||destroyed)return;
        updateBusy=true;render();
        new Thread(()->{String result;
            try{ApkRecoveryPolicy.Decision d=ContentMutations.run(()->{if(discard)AndroidApkRecovery.discard(getApplicationContext());return AndroidApkRecovery.inspect(getApplicationContext());});result="Состояние APK: "+d;}
            catch(Exception e){android.util.Log.w("Atlas","APK recovery failed",e);result="Не удалось восстановить состояние APK.";}
            final String message=result;runOnUiThread(()->{if(destroyed)return;updateBusy=false;updateStatus=message;updateSnapshot=null;updateModel=null;updateRequested.clear();if(screen==16)render();});
        },"atlas-apk-state").start();
    }
    private void showUpdateJournal(){
        StringBuilder body=new StringBuilder();
        try{
            org.json.JSONArray rows=UpdateJournal.read(this);
            for(int i=0;i<rows.length();i++){
                org.json.JSONObject row=rows.getJSONObject(i), details=row.getJSONObject("details");
                body.append(java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(row.getLong("time")))).append(" — ").append(row.getString("kind")).append("\n").append(row.getString("result")).append("\n");
                org.json.JSONArray items=details.optJSONArray("components");
                if(items!=null)for(int j=0;j<items.length();j++){
                    org.json.JSONObject item=items.getJSONObject(j);
                    body.append(UpdateScreenModel.label(item.getString("name"))).append(": ").append(item.getString("from")).append(" → ").append(item.getString("to")).append(details.optBoolean("verified",false)?" (подтверждено)\n":" (цель операции)\n").append(item.optString("changes")).append("\n");
                }
                body.append("\n");
            }
        }catch(Exception e){body.setLength(0);body.append("Не удалось прочитать журнал.");}
        AtlasDialogs.builder(this,design).setTitle("История обновлений").setMessage(body.length()==0?"Записей пока нет":body.toString()).setPositiveButton("Закрыть",null).show();
    }
    private void inspectBackup(){
        if(updateBusy||destroyed)return;
        updateBusy=true;updateStatus="Проверка резервного комплекта…";render();
        new Thread(()->{
            ContentUpdateCoordinator.BackupSnapshot result=null;
            try{result=ContentUpdateCoordinator.backup(getApplicationContext());}catch(Exception e){android.util.Log.w("Atlas","Backup inspection failed",e);}
            final ContentUpdateCoordinator.BackupSnapshot backup=result;
            runOnUiThread(()->{
                if(destroyed)return;updateBusy=false;
                updateStatus=backup==null?"Не удалось проверить резервный комплект.":backup.previous==null?"Резервной копии нет.":"Резервный комплект проверен.";
                if(screen!=16)return;render();if(backup==null||backup.previous==null)return;
                StringBuilder details=new StringBuilder();
                for(String name:GenerationReceipts.DATA)details.append(UpdateScreenModel.label(name)).append(": ").append(backup.versions.get(name)).append("\n");
                details.append("Размер файлов: ").append(android.text.format.Formatter.formatFileSize(this,backup.bytes));
                if(backup.pinned)details.append("\nКомплект используется; удаление пока недоступно.");
                if(!backup.compatible)details.append("\nСовместимость с установленным приложением не подтверждена.");
                android.app.AlertDialog.Builder dialog=AtlasDialogs.builder(this,design).setTitle("Резервная копия данных").setMessage(details.toString()).setNegativeButton("Закрыть",null);
                if(backup.compatible)dialog.setPositiveButton("Восстановить",(a,b)->confirmBackup(backup,false));
                if(!backup.pinned)dialog.setNeutralButton("Удалить",(a,b)->confirmBackup(backup,true));dialog.show();
            });
        },"atlas-backup-inspect").start();
    }
    private void confirmBackup(ContentUpdateCoordinator.BackupSnapshot backup,boolean drop){
        if(updateBusy||destroyed)return;
        AtlasDialogs.builder(this,design).setTitle(drop?"Удалить резервную копию?":"Восстановить предыдущие данные?")
            .setMessage(drop?"Возможность отката к этому комплекту будет потеряна.":"Будут заменены карты, POI и Инфоцентр. Текущий комплект станет резервным. Пользовательские записи сохраняются.")
            .setNegativeButton("Нет",null).setPositiveButton("Да",(a,b)->mutateBackup(backup,drop)).show();
    }
    private void mutateBackup(ContentUpdateCoordinator.BackupSnapshot backup,boolean drop){
        if(updateBusy||destroyed)return;updateBusy=true;updateStatus="Обработка резервного комплекта…";render();
        new Thread(()->{String status;
            try{if(drop)ContentUpdateCoordinator.dropBackup(getApplicationContext(),backup);else ContentUpdateCoordinator.rollback(getApplicationContext(),backup);status=drop?"Резервная копия удалена.":"Предыдущий комплект восстановлен.";}
            catch(Exception e){android.util.Log.w("Atlas","Backup action failed",e);status="Операция не подтверждена. Повторно проверьте состояние резервного комплекта.";}
            final String message=status;runOnUiThread(()->{if(destroyed)return;updateBusy=false;updateStatus=message;updateSnapshot=null;updateModel=null;updateRequested.clear();if(screen==16)render();maybeRefreshContent();});
        },"atlas-backup-action").start();
    }
    private void confirmBundledRecovery(){
        if(updateBusy||destroyed||contentLoading)return;
        updateBusy=true;updateStatus="Проверка сохранённых данных…";render();
        new Thread(()->{
            ContentActivator.RepairOptions found=null;
            try{found=ContentUpdateCoordinator.repairOptions(getApplicationContext());}catch(Exception e){android.util.Log.w("Atlas","Recovery options",e);}
            final ContentActivator.RepairOptions options=found;
            runOnUiThread(()->{
                if(destroyed)return;updateBusy=false;updateStatus=options==null?"Не удалось проверить сохранённые данные.":"Выберите восстановление данных.";
                if(screen!=16)return;render();if(options==null)return;
                if(options.labels.isEmpty()){confirmRecovery(options,null);return;}
                String[] ids=options.labels.keySet().toArray(new String[0]);
                String[] labels=options.labels.values().toArray(new String[0]);
                AtlasDialogs.builder(this,design).setTitle("Выберите комплект данных").setItems(labels,(a,b)->confirmRecovery(options,ids[b])).setNegativeButton("Отмена",null).show();
            });
        },"atlas-recovery-options").start();
    }
    private void confirmRecovery(ContentActivator.RepairOptions options,String choice){
        AtlasDialogs.builder(this,design).setTitle("Восстановить данные?")
            .setMessage(choice==null?"Будут восстановлены встроенные данные. Пользовательские записи сохраняются.":options.labels.get(choice)+"\nПользовательские записи сохраняются.")
            .setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,w)->restoreBundled(options,choice)).show();
    }
    private void restoreBundled(ContentActivator.RepairOptions options,String choice){
        if(updateBusy||destroyed||contentLoading)return;
        updateBusy=true;updateStatus="Восстановление данных…";render();
        new Thread(()->{
            String result;boolean restored=false;
            try{ContentUpdateCoordinator.restoreBundled(getApplicationContext(),options,choice);restored=true;result="Данные восстановлены. Проверьте обновления.";}
            catch(Exception e){android.util.Log.w("Atlas","Bundled recovery",e);result="Не удалось восстановить данные. Повторите проверку комплектов и свободного места.";}
            final boolean success=restored;final String message=result;
            runOnUiThread(()->{if(destroyed)return;updateBusy=false;updateStatus=message;updateSnapshot=null;updateModel=null;updateRequested.clear();if(screen==16)render();if(success||contentDb==null)loadContent();else maybeRefreshContent();});
        },"atlas-bundled-recovery").start();
    }
    private void confirmRecoveryMaintenance(boolean resolve){
        if(updateBusy||destroyed||contentLoading)return;
        long revision=ContentMutations.revision();
        AtlasDialogs.builder(this,design).setTitle(resolve?"Завершить предыдущую операцию?":"Очистить повреждённые данные?")
            .setMessage(resolve?"Действующий комплект будет сохранён. Неподтверждённый результат предыдущей операции будет отмечен в истории.":"Будут удалены повреждённые и временные комплекты, не используемые приложением. Активные и резервные данные сохраняются.")
            .setNegativeButton("Отмена",null).setPositiveButton("Продолжить",(d,w)->runRecoveryMaintenance(resolve,revision)).show();
    }
    private void runRecoveryMaintenance(boolean resolve,long revision){
        if(updateBusy||destroyed||contentLoading)return;
        updateBusy=true;updateStatus="Проверка данных…";render();
        new Thread(()->{
            String result;boolean done=false;
            try{if(resolve){ContentUpdateCoordinator.resolveJournal(getApplicationContext(),revision);result="Предыдущая операция завершена.";}else result="Удалено комплектов: "+ContentUpdateCoordinator.cleanDamaged(getApplicationContext(),revision);done=true;}
            catch(Exception e){android.util.Log.w("Atlas","Recovery maintenance",e);result="Не удалось выполнить операцию. Проверьте состояние данных.";}
            final String message=result;final boolean success=done;
            runOnUiThread(()->{if(destroyed)return;updateBusy=false;updateStatus=message;updateSnapshot=null;updateModel=null;updateRequested.clear();if(screen==16)render();if(success&&resolve)loadContent();});
        },"atlas-recovery-maintenance").start();
    }
    private void renderUpdates(LinearLayout content){
        catalogRow(content,"История обновлений",this::showUpdateJournal);
        updateText(content,"Источник: GitHub Releases\nMrSurok/EverClassicAtlas · стабильные релизы",MUTED);
        long last=prefs.getLong("updates_last_success",0);
        updateText(content,"Последняя успешная проверка: "+(last==0?"нет данных":java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(last))),MUTED);
        if(!updateBusy&&updateModel!=null&&updateRevision!=ContentMutations.revision()){updateModel=null;updateSnapshot=null;updateRequested.clear();updateStatus="Локальные данные изменились. Повторите проверку.";}
        updateText(content,updateStatus,TEXT);
        if(updateBusy){android.widget.ProgressBar spinner=new android.widget.ProgressBar(this);content.addView(spinner,new LinearLayout.LayoutParams(dp(40),dp(40)));catalogRow(content,"Отменить операцию",()->{if(updateCancellation!=null){updateCancellation.set(true);updateStatus="Запрошена отмена…";render();}});}
        else {
            int pending=AndroidApkInstaller.state(this).getInt("session",-1);
            if(pending>=0){
                updateText(content,"Незавершённая установка APK. Сначала разрешите её состояние.",GOLD);
                catalogRow(content,"Обновить состояние установки",()->refreshApkState(false));
                catalogRow(content,"Подтвердить установку Android",()->{try{if(!AndroidApkRecovery.confirm(this,pending)){updateStatus="Подтверждение пока недоступно. Обновите состояние.";render();}}catch(RuntimeException e){updateStatus="Не удалось открыть подтверждение Android.";render();}});
                catalogRow(content,"Очистить завершённую или потерянную сессию",()->AtlasDialogs.builder(this,design).setMessage("Сбросить состояние неудачной установки? APK потребуется скачать заново.").setNegativeButton("Нет",null).setPositiveButton("Да",(d,w)->refreshApkState(true)).show());
                return;
            }
            catalogRow(content,"Проверить обновления",this::checkUpdates);
            catalogRow(content,"Резервная копия данных",this::inspectBackup);
            if(!contentLoading){
                if(DataJournal.unresolved(this))catalogRow(content,"Завершить предыдущую операцию",()->confirmRecoveryMaintenance(true));
                else catalogRow(content,"Очистить повреждённые данные",()->confirmRecoveryMaintenance(false));
            }
            if(!contentLoading&&(contentDb==null&&contentError!=null||contentDb!=null&&"bundled".equals(contentDb.generationId())))catalogRow(content,"Восстановить данные",this::confirmBundledRecovery);
            if(!getSharedPreferences("apk_installed_receipt",MODE_PRIVATE).getString("continuation","").isEmpty())catalogRow(content,"Сбросить сохранённый выбор после APK",()->{getSharedPreferences("apk_installed_receipt",MODE_PRIVATE).edit().remove("continuation").remove("continuation_digest").commit();updateRequested.clear();render();});
        }
        for(String name:ReleaseManifest.NAMES){
            content.addView(text(UpdateScreenModel.label(name),19,GOLD,true));
            String installed="—";
            if(updateModel!=null)installed=updateModel.installed.get(name).version;
            else if(name.equals("app")){try{installed=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}}
            else if(contentDb!=null)installed=contentDb.componentVersion(name);
            updateText(content,"Установлено: "+installed,TEXT);
            if(updateModel==null){
                ReleaseManifest.Component cached=cachedRelease==null?null:cachedRelease.components.get(name);
                updateText(content,cached==null?"Доступная версия: не проверена":"Последняя проверенная версия: "+cached.version+"\nПакет FULL: "+android.text.format.Formatter.formatFileSize(this,cached.full.bytes),MUTED);
                if(cached!=null&&cachedAssets.contains(name))updateText(content,"Пакет загружен",GOLD);
                continue;
            }
            ReleaseManifest.Component next=updateModel.release.components.get(name);
            updateText(content,"Доступно: "+next.version+(name.equals("app")?" (versionCode "+next.code+")":"")+"\nПакет FULL: "+android.text.format.Formatter.formatFileSize(this,next.full.bytes)+"\nОпубликовано: "+next.published,MUTED);
            if(cachedAssets.contains(name))updateText(content,"Пакет загружен",GOLD);
            if(!next.requires.isEmpty())updateText(content,"Зависимости: "+next.requires,MUTED);
            if(next.minApp!=null)updateText(content,"Минимальная версия приложения: "+next.minApp,MUTED);
            if(name.equals("app"))updateText(content,"Android API: от "+next.api,MUTED);
            catalogRow(content,"Описание изменений",()->AtlasDialogs.builder(this,design).setTitle(UpdateScreenModel.label(name)).setMessage(next.changes).setPositiveButton("Закрыть",null).show());
            if(updateModel.newer(name)||updateModel.repairable(name)){
                android.widget.CheckBox box=new android.widget.CheckBox(this);box.setText(updateModel.repairable(name)?"Повторно установить FULL":"Выбрать обновление");box.setTextColor(TEXT);box.setChecked(updateRequested.contains(name));box.setEnabled(!updateBusy);content.addView(box,new LinearLayout.LayoutParams(-1,-2));
                box.setOnCheckedChangeListener((b,on)->{if(on)updateRequested.add(name);else updateRequested.remove(name);render();});
            }else updateText(content,"Более новой версии нет",MUTED);
        }
        if(updateModel!=null&&!updateRequested.isEmpty()){
            try{
                CompatibilityPlanner.Plan plan=updateModel.selectedPlan(updateRequested);
                java.util.Set<String> extra=new java.util.LinkedHashSet<>(plan.selected);extra.removeAll(updateRequested);
                content.addView(text("План обновления",19,GOLD,true));
                for(String name:plan.selected)updateText(content,UpdateScreenModel.label(name)+(extra.contains(name)?" — необходимая зависимость":""),TEXT);
                updateText(content,"Осталось загрузить: "+android.text.format.Formatter.formatFileSize(this,updateModel.remainingBytes(plan,cachedAssets)),TEXT);
                if(plan.apkFirst)updateText(content,"Сначала требуется установить APK",GOLD);
                if(plan.apkFirst&&!updateBusy)catalogRow(content,"Загрузить APK и начать установку",this::installSelectedApk);
                else if(!updateBusy)catalogRow(content,"Загрузить и установить выбранные данные",()->{
                    if(updateModel.repairs(updateRequested).isEmpty())installSelectedData();
                    else {
                        final AndroidUpdateScreen.Snapshot confirmedSnapshot=updateSnapshot;
                        final java.util.Set<String> confirmedSelection=new java.util.LinkedHashSet<>(updateRequested);
                        AtlasDialogs.builder(this,design).setMessage("Повторно загрузить и установить выбранные полные пакеты данных?").setNegativeButton("Отмена",null).setPositiveButton("Установить",(d,w)->{
                            if(updateSnapshot==confirmedSnapshot&&updateRequested.equals(confirmedSelection))installSelectedData();
                            else {updateStatus="Выбор изменился. Подтвердите новый план.";render();}
                        }).show();
                    }
                });
            }catch(RuntimeException e){updateText(content,"Совместимый набор обновлений не найден",GOLD);}
        }
    }
    private String favoriteFilter="";
    private String contentError;
    private boolean destroyed;
    private String catalogNode="norrath";
    private final ArrayList<String> catalogHistory=new ArrayList<>();
    private String selectedMap;
    private String selectedNode;
    private boolean mapFullscreen;
    private AtlasMapView activeMapView;
    private String activeMapNode, activeMapId;
    private String viewportNode, viewportMap;
    private MapViewport viewport;
    private ArrayList<String> viewportFilters;
    private String viewportRevealed;
    private String pendingCardId,pendingCardNode,pendingCardMap;
    private PoiCard.State pendingCardState;
    private void queueCard(String node,String map,String id,PoiCard.State state){pendingCardId=id;pendingCardNode=node;pendingCardMap=map;pendingCardState=state==null?null:state.copy();}
    private void restoreQueuedCard(AtlasMapView map,String node,String mapId){
        if(pendingCardId==null)return;
        String id=pendingCardId;PoiCard.State state=pendingCardState;
        boolean same=java.util.Objects.equals(node,pendingCardNode)&&java.util.Objects.equals(mapId,pendingCardMap);
        queueCard(null,null,null,null);if(!same)return;
        ContentDb.Poi point=map.findPoi(id);if(point!=null)showPoiCard(point,map,state==null?new PoiCard.State():state);
    }
    private void captureMapViewport(){
        if(activeMapView==null)return;
        MapViewport snapshot=activeMapView.captureViewport();
        if(snapshot!=null){viewport=snapshot;viewportNode=activeMapNode;viewportMap=activeMapId;viewportFilters=activeMapView.hiddenCategories();viewportRevealed=activeMapView.revealedPoi();}
    }
    private String searchQuery="", searchMode="global", searchFilter="", infoCategory=null, articleId=null, focusId=null, detailId=null, detailFocusId=null;
    private String searchNode,searchMap;
    private final android.os.Handler searchHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable pendingSearch;
    private void startSearch(String mode){searchMode=mode;searchQuery="";searchFilter="";searchNode=selectedNode;searchMap=selectedMap;go(9);}

    private boolean contentLoading;
    private long failedRevision=-1;
    private final Runnable contentChanged=()->runOnUiThread(()->{maybeRefreshContent();refreshCachedUpdates();new Thread(()->AndroidUpdateStatus.refresh(getApplicationContext()),"atlas-update-status").start();});
    private boolean safeRefresh(){return hasWindowFocus()&&(screen==1||screen==16);}
    private void maybeRefreshContent(){
        if(destroyed||contentLoading||contentDb==null||!safeRefresh())return;
        long revision=ContentMutations.revision();
        if(contentDb.revision()!=revision&&failedRevision!=revision)loadContent();
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)maybeRefreshContent();}
    private void loadContent() {
        if(contentLoading||destroyed)return;
        contentLoading=true;
        final long requestedRevision=ContentMutations.revision();
        new Thread(()->{
            ContentDb opened=null; String failure=null;
            try {opened=ContentDb.open(this);} catch(Exception e){android.util.Log.e("Atlas","Content startup/refresh",e);failure="Не удалось открыть базу атласа";}
            final ContentDb ready=opened; final String error=failure;
            runOnUiThread(()->{
                contentLoading=false;
                if(destroyed){if(ready!=null)ready.close();return;}
                ContentDb old=contentDb;
                if(old!=null&&!safeRefresh()){if(ready!=null)ready.close();return;}
                if(old!=null&&ready==null){failedRevision=requestedRevision;android.widget.Toast.makeText(this,"Не удалось открыть обновлённые данные. Текущий комплект сохранён.",android.widget.Toast.LENGTH_LONG).show();maybeRefreshContent();return;}
                contentDb=ready;contentError=error;failedRevision=-1;
                if(pendingSearch!=null){searchHandler.removeCallbacks(pendingSearch);pendingSearch=null;}
                try {
                    if(ready!=null&&ready.recoveredGeneration())android.widget.Toast.makeText(this,"Активные данные повреждены. Открыта резервная версия.",android.widget.Toast.LENGTH_LONG).show();
                    if(old!=null||screen==3||screen==6||screen==7||screen==2||screen==9||screen==10||screen==11||screen==8||screen==17||screen==16)render();
                } finally {if(old!=null)old.close();}
                maybeRefreshContent();
            });
        },"atlas-content-install").start();
    }
    @Override protected void onDestroy(){destroyed=true;hdProbeExecutor.shutdownNow();if(updateCancellation!=null)updateCancellation.set(true);ContentMutations.unlisten(contentChanged);AndroidUpdateStatus.state(this).unregisterOnSharedPreferenceChangeListener(updateStatusListener);searchHandler.removeCallbacksAndMessages(null);if(contentDb!=null)contentDb.close();if(userDb!=null)userDb.close();super.onDestroy();}

    @Override protected void onResume(){
        super.onResume();
        new Thread(()->{try{ApkStaging.initialize(getCacheDir());ContentMutations.run(()->AndroidApkRecovery.inspect(getApplicationContext()));}
            catch(Exception e){android.util.Log.e("Atlas","APK recovery failed",e);}
            AndroidUpdateStatus.refresh(getApplicationContext());runOnUiThread(this::refreshCachedUpdates);
        },"atlas-apk-recovery").start();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        userDb=new AtlasDb(this);
        prefs=getSharedPreferences("atlas_settings",MODE_PRIVATE);
        prefs.edit().remove("update_url")
                .putInt(UpdatePreferences.CHECK_KEY,UpdatePreferences.checkMode(prefInt(UpdatePreferences.CHECK_KEY,UpdatePreferences.DEFAULT_CHECK)))
                .putInt(UpdatePreferences.DOWNLOAD_KEY,UpdatePreferences.downloadMode(prefInt(UpdatePreferences.DOWNLOAD_KEY,UpdatePreferences.DEFAULT_DOWNLOAD))).apply();
        designManager=new DesignManager(prefs);applyDesign();
        screen=homeScreen();selectedNode="norrath";selectedMap="world";showDone=prefBool("default_done",false);
        if (state != null) {
            int restored = state.getInt("screen",homeScreen());
            screen = ReleaseUiPolicy.normalizeScreen(restored);
            ArrayList<Integer> old = state.getIntegerArrayList("history");
            if (old != null) for(Integer entry:old) if(entry!=null && ReleaseUiPolicy.isAvailable(entry)) history.add(entry);
            catalogNode=state.getString("catalogNode","norrath");
            ArrayList<String> ch=state.getStringArrayList("catalogHistory");if(ch!=null)catalogHistory.addAll(ch);
            selectedMap=state.getString("selectedMap");selectedNode=state.getString("selectedNode");
            if(restored==1 || (screen==homeScreen() && (selectedMap==null||selectedNode==null))){selectedNode="norrath";selectedMap="world";}
            norrathSnapshot=state.getBundle("norrathHierarchy");
            mapFullscreen=state.getBoolean("mapFullscreen",false);
            viewportNode=state.getString("viewportNode");viewportMap=state.getString("viewportMap");
            viewport=MapViewport.validated(state.getFloat("viewportX",Float.NaN),state.getFloat("viewportY",Float.NaN),state.getFloat("viewportZoom",Float.NaN));
            if(!state.getBoolean("hdPixelViewport20261203",false)&&HdReviewPackage.supports(viewportNode,viewportMap))viewport=null;
            viewportFilters=state.getStringArrayList("viewportFilters");viewportRevealed=state.getString("viewportRevealed");
            searchQuery=state.getString("searchQuery","");searchMode=state.getString("searchMode","global");searchFilter=state.getString("searchFilter","");searchNode=state.getString("searchNode");searchMap=state.getString("searchMap");infoCategory=state.getString("infoCategory");articleId=state.getString("articleId");detailId=state.getString("detailId");detailFocusId=state.getString("detailFocusId");focusId=state.getString("focusId");
            if(screen==7&&state.getString("openPoiCard")!=null)queueCard(selectedNode,selectedMap,state.getString("openPoiCard"),new PoiCard.State(state.getBoolean("poiExpanded"),state.getInt("poiScroll")));
            ArrayList<String> transitionMaps=state.getStringArrayList("transitionMaps");float[] transitionViewports=state.getFloatArray("transitionViewports");
            if(transitionMaps!=null&&transitionViewports!=null&&transitionMaps.size()%4==0&&transitionMaps.size()/4<=64&&transitionViewports.length==transitionMaps.size()/4*3){
                ArrayList<MapTransitionHistory.Step> restoredSteps=new ArrayList<>();
                ArrayList<Bundle> contexts=state.getParcelableArrayList("transitionContexts");
                for(int i=0;i<transitionMaps.size()/4;i++){
                    Bundle extra=contexts!=null&&contexts.size()==transitionMaps.size()/4?contexts.get(i):null;
                    MapViewport v=MapViewport.validated(transitionViewports[i*3],transitionViewports[i*3+1],transitionViewports[i*3+2]);
                    if(!state.getBoolean("hdPixelViewport20261203",false)&&HdReviewPackage.supports(transitionMaps.get(i*4),transitionMaps.get(i*4+1)))v=null;
                    restoredSteps.add(new MapTransitionHistory.Step(transitionMaps.get(i*4),transitionMaps.get(i*4+1),transitionMaps.get(i*4+2),transitionMaps.get(i*4+3),v,extra==null?null:extra.getString("card"),extra!=null&&extra.getBoolean("expanded"),extra==null?0:extra.getInt("scroll"),extra!=null&&extra.getBoolean("fullscreen"),extra==null?null:extra.getStringArrayList("hidden"),extra==null?null:extra.getString("revealed")));
                }
                transitionHistory.restore(restoredSteps,selectedNode,selectedMap);
            }
        }
        try { icons = new IconRegistry(this); }
        catch (Exception e) { android.util.Log.e("Atlas", "Cannot load icon registry", e); }
        render();
        ContentMutations.listen(contentChanged);
        loadContent();
        AndroidUpdateStatus.state(this).registerOnSharedPreferenceChangeListener(updateStatusListener);
        if(getIntent().getBooleanExtra(AndroidUpdateStatus.OPEN_UPDATES,false)){getIntent().removeExtra(AndroidUpdateStatus.OPEN_UPDATES);go(16);}
        AndroidUpdateScheduler.reconcile(this);
        AndroidUpdateScheduler.reconcileDownload(this,null);
        checkUpdates(true);
    }
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);setIntent(intent);if(intent.getBooleanExtra(AndroidUpdateStatus.OPEN_UPDATES,false)){intent.removeExtra(AndroidUpdateStatus.OPEN_UPDATES);go(16);}
    }
    @Override public void onSaveInstanceState(Bundle out) {
        captureMapViewport();
        out.putBoolean("hdPixelViewport20261203",true);
        out.putBoolean("mapFullscreen",mapFullscreen);
        if(norrathPilot!=null&&(norrathArtwork&&screen==7&&worldAddress()||onNorrathGameMap()))out.putBundle("norrathHierarchy",norrathPilot.snapshot());
        else if(norrathSnapshot!=null)out.putBundle("norrathHierarchy",norrathSnapshot);
        if(viewport!=null){out.putString("viewportNode",viewportNode);out.putString("viewportMap",viewportMap);out.putFloat("viewportX",viewport.x);out.putFloat("viewportY",viewport.y);out.putFloat("viewportZoom",viewport.zoom);}
        out.putStringArrayList("viewportFilters",viewportFilters);out.putString("viewportRevealed",viewportRevealed);
        out.putString("searchQuery",searchQuery);out.putString("searchMode",searchMode);out.putString("searchFilter",searchFilter);out.putString("searchNode",searchNode);out.putString("searchMap",searchMap);out.putString("infoCategory",infoCategory);out.putString("articleId",articleId);out.putString("detailId",detailId);out.putString("detailFocusId",detailFocusId);out.putString("focusId",focusId);
        if(screen==7){String card=activeCardId!=null?activeCardId:pendingCardId;PoiCard.State state=activeCardId!=null?activeCardState:pendingCardState;if(card!=null&&state!=null){out.putString("openPoiCard",card);out.putBoolean("poiExpanded",state.expanded);out.putInt("poiScroll",state.scrollY);}}
        out.putInt("screen",screen);
        out.putString("catalogNode",catalogNode);out.putStringArrayList("catalogHistory",catalogHistory);
        out.putString("selectedMap",selectedMap);out.putString("selectedNode",selectedNode);
        out.putIntegerArrayList("history", new ArrayList<>(history));
        ArrayList<MapTransitionHistory.Step> savedTransitions=transitionHistory.snapshot();ArrayList<String> transitionMaps=new ArrayList<>();float[] transitionViewports=new float[savedTransitions.size()*3];
        java.util.Arrays.fill(transitionViewports,Float.NaN);
        for(int i=0;i<savedTransitions.size();i++){MapTransitionHistory.Step step=savedTransitions.get(i);transitionMaps.add(step.fromNode);transitionMaps.add(step.fromMap);transitionMaps.add(step.toNode);transitionMaps.add(step.toMap);if(step.viewport!=null){transitionViewports[i*3]=step.viewport.x;transitionViewports[i*3+1]=step.viewport.y;transitionViewports[i*3+2]=step.viewport.zoom;}}
        ArrayList<Bundle> contexts=new ArrayList<>();for(MapTransitionHistory.Step step:savedTransitions){Bundle extra=new Bundle();extra.putString("card",step.cardId);extra.putBoolean("expanded",step.expanded);extra.putInt("scroll",step.cardScroll);extra.putBoolean("fullscreen",step.fullscreen);extra.putStringArrayList("hidden",step.hidden==null?null:new ArrayList<>(step.hidden));extra.putString("revealed",step.revealedId);contexts.add(extra);}
        out.putParcelableArrayList("transitionContexts",contexts);
        out.putStringArrayList("transitionMaps",transitionMaps);out.putFloatArray("transitionViewports",transitionViewports);
        super.onSaveInstanceState(out);
    }
    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private int drawable(String name) { return getResources().getIdentifier(name,"drawable",getPackageName()); }
    private void background(View v,String name) {
        if(material()){
            if(name.equals("frame_window")||name.equals("frame_panel")){v.setBackgroundColor(Color.TRANSPARENT);return;}
            if(name.equals("surface_window")){v.setBackgroundColor(design.background);return;}
            if(name.equals("surface_panel")||name.equals("nav_bar")||name.equals("nav_active_glow")){v.setBackground(materialShape(name.equals("nav_active_glow")?design.selected:design.surface,name.equals("nav_bar")?0:16));return;}
        }
        int id=drawable(name);if(id!=0)v.setBackgroundResource(id);
    }
    private android.content.Context scaledTextContext(){
        android.content.res.Configuration config=new android.content.res.Configuration(getResources().getConfiguration());
        config.fontScale*=prefInt("text_percent",100)/100f;
        return new android.view.ContextThemeWrapper(createConfigurationContext(config),R.style.AtlasTheme);
    }
    private android.widget.EditText scaledInput(){return new android.widget.EditText(scaledTextContext());}
    private TextView text(String value, int sp, int color, boolean serif) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(sp*prefInt("text_percent",100)/100f); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setTypeface(serif&&!material()?Typeface.SERIF:Typeface.SANS_SERIF);
        return t;
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l; }
    private ImageView image(String name) { ImageView i=new ImageView(this);i.setImageResource(drawable(name));i.setScaleType(ImageView.ScaleType.FIT_CENTER);return i; }
    private void go(int id) { if(id==1){openHome();return;} if(!ReleaseUiPolicy.isAvailable(id))return; if(id==2&&screen!=2&&screen!=9){searchMode="global";searchQuery="";searchFilter="";} if(id==screen)return;if(id==13)showDone=prefBool("default_done",false);history.add(screen);screen=id;render(); }
    @Override public void onBackPressed() {
        if(poiOverlay!=null){closePoiCard();return;}
        if(screen==10&&infoCategory!=null){int slash=infoCategory.lastIndexOf('/');infoCategory=slash>"infocenter".length()?infoCategory.substring(0,slash):null;render();return;}
        if(screen==14&&viewPlan!=0){viewPlan=0;render();return;}
        if(screen==7&&worldAddress()&&norrathArtwork&&backFromNorrath())return;
        if(screen==7&&mapFullscreen){mapFullscreen=false;render();return;}
        if(screen==7){MapTransitionHistory.Step step=transitionHistory.back(selectedNode,selectedMap);if(step!=null){
            closePoiCard();activeMapView=null;selectedNode=step.fromNode;selectedMap=step.fromMap;focusId=null;viewport=step.viewport;viewportNode=selectedNode;viewportMap=selectedMap;viewportFilters=step.hidden==null?null:new ArrayList<>(step.hidden);viewportRevealed=step.revealedId;mapFullscreen=step.fullscreen;queueCard(selectedNode,selectedMap,step.cardId,new PoiCard.State(step.expanded,step.cardScroll));render();return;
        }}
        if(backFromNorrath())return;
        if((screen==3||screen==6)&&!catalogHistory.isEmpty()){catalogNode=catalogHistory.remove(catalogHistory.size()-1);render();return;}
        if(!history.isEmpty()){screen=history.remove(history.size()-1);render();}
        else if((screen==7&&worldAddress())||(screen==3&&contentDb==null))super.onBackPressed();else openHome();
    }
    private void buttonBackground(View v, String family) {
        StateListDrawable s = new StateListDrawable();
        if(material()){
            s.addState(new int[]{-android.R.attr.state_enabled},materialShape(design.background,12));
            s.addState(new int[]{android.R.attr.state_pressed},materialShape(design.selected,12));
            s.addState(new int[]{android.R.attr.state_selected},materialShape(design.selected,12));
            s.addState(new int[]{},materialShape(design.surface,12));v.setBackground(s);return;
        }
        int normal=drawable(family+"_normal"), pressed=drawable(family+"_pressed"), disabled=drawable(family+"_disabled");
        if(normal==0)return;
        if(disabled!=0)s.addState(new int[]{-android.R.attr.state_enabled},getDrawable(disabled));
        int selected=drawable(family+"_selected"),focused=drawable(family+"_focused");
        if(focused!=0)s.addState(new int[]{android.R.attr.state_focused},getDrawable(focused));
        if(pressed!=0)s.addState(new int[]{android.R.attr.state_pressed},getDrawable(pressed));
        if(selected!=0)s.addState(new int[]{android.R.attr.state_selected},getDrawable(selected));
        s.addState(new int[]{},getDrawable(normal));v.setBackground(s);
    }
    private void mainButton(LinearLayout parent,String name,String icon,int destination) {
        LinearLayout b=row();buttonBackground(b,"button_main");b.setGravity(Gravity.CENTER);b.setPadding(dp(12),0,dp(12),0);
        ImageView i=image(icon);b.addView(i,new LinearLayout.LayoutParams(dp(28),dp(28)));
        TextView t=text(name,18,TEXT,true);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-2,-2);tp.leftMargin=dp(12);b.addView(t,tp);
        b.setContentDescription(name);b.setFocusable(true);b.setOnClickListener(v->go(destination));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(56));p.topMargin=dp(5);p.bottomMargin=dp(5);parent.addView(b,p);
    }
    private ImageView iconButton(String name,String description,int destination) {
        ImageView b=image(name);buttonBackground(b,"button_square");b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setContentDescription(description);b.setFocusable(true);b.setOnClickListener(v->go(destination));return b;
    }
    private void normalizeMapAddresses(){
        if(contentDb==null||screen!=7)return;
        String old=selectedMap;
        selectedMap=contentDb.canonicalMap(selectedNode,selectedMap);
        viewportMap=contentDb.canonicalMap(viewportNode,viewportMap);
        pendingCardMap=contentDb.canonicalMap(pendingCardNode,pendingCardMap);
        if(!java.util.Objects.equals(old,selectedMap)){
            ArrayList<MapTransitionHistory.Step> steps=transitionHistory.snapshot();
            ArrayList<MapTransitionHistory.Step> normalized=new ArrayList<>();
            for(MapTransitionHistory.Step s:steps){
                String from=contentDb.canonicalMap(s.fromNode,s.fromMap),to=contentDb.canonicalMap(s.toNode,s.toMap);
                normalized.add(new MapTransitionHistory.Step(s.fromNode,from,s.toNode,to,s.viewport,s.cardId,s.expanded,s.cardScroll,s.fullscreen,s.hidden,s.revealedId));
            }
            transitionHistory.restore(normalized,selectedNode,selectedMap);
        }
    }
    private void render() { mapRenderEpoch++;captureMapViewport();normalizeMapAddresses();if(screen==7&&activeCardId!=null&&java.util.Objects.equals(selectedNode,activeMapNode)&&java.util.Objects.equals(selectedMap,activeMapId))queueCard(selectedNode,selectedMap,activeCardId,activeCardState);activeMapView=null;closePoiCard();if(screen==1){openHome();return;}screen=ReleaseUiPolicy.normalizeScreen(screen);if(screen==7&&contentDb==null&&contentError==null)showAtlasLoading("Подготовка базы атласа…");else if(screen==7&&contentDb!=null){if(worldAddress()&&norrathArtwork)renderNorrathArtwork();else if(!norrathFailed&&(worldAddress()||norrathSnapshot!=null&&norrathPilot==null))loadNorrath();else renderInteractiveMap();}else renderShell(); maybeRefreshContent(); }
    private void renderHome() {
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.rgb(20,25,20));
        ImageView bg=image("main_background");bg.setColorFilter(0x80000000,android.graphics.PorterDuff.Mode.SRC_OVER);bg.setScaleType(ImageView.ScaleType.CENTER_CROP);root.addView(bg,new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout body=column();body.setGravity(Gravity.CENTER_HORIZONTAL);body.setPadding(dp(12),dp(16),dp(12),dp(16));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        int usable=Math.max(200,getResources().getConfiguration().screenWidthDp-24);
        int menuWidth=Math.min(usable,360);
        ImageView logo=image("atlas_logo");logo.setContentDescription("EverClassic Atlas");body.addView(logo,new LinearLayout.LayoutParams(dp(Math.min(menuWidth,300)),dp(112)));
        TextView sub=text("Атлас и справочник EverQuest II",14,TEXT,true);sub.setShadowLayer(dp(2),0,dp(1),Color.BLACK);body.addView(sub,new LinearLayout.LayoutParams(-1,dp(30)));
        LinearLayout menu=column();body.addView(menu,new LinearLayout.LayoutParams(dp(menuWidth),-2));
        mainButton(menu,"Карты","nav_maps_normal",3);
        mainButton(menu,"Инфоцентр","nav_info_normal",10);
        mainButton(menu,"Поиск","nav_search_normal",2);
        ImageView sep=image("ornament_divider");body.addView(sep,new LinearLayout.LayoutParams(dp(192),dp(22)));
        TextView cabinet=text("Личный кабинет",21,GOLD,true);cabinet.setShadowLayer(dp(2),0,dp(1),Color.BLACK);cabinet.setFocusable(true);cabinet.setOnClickListener(v->go(18));body.addView(cabinet,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout personal=column();body.addView(personal,new LinearLayout.LayoutParams(dp(menuWidth),-2));
        mainButton(personal,"Избранное","nav_favorites_normal",12);
        mainButton(personal,"Задачи","nav_tasks_normal",13);
        mainButton(personal,"Планирование","poi_24dp_route",14);
        LinearLayout bottom=row();bottom.setGravity(Gravity.CENTER);body.addView(bottom,new LinearLayout.LayoutParams(-1,dp(64)));
        FrameLayout settingsFrame=new FrameLayout(this);bottom.addView(settingsFrame,new LinearLayout.LayoutParams(dp(48),dp(48)));
        settingsUpdateIcon=iconButton("sys_settings_normal","Настройки",15);settingsFrame.addView(settingsUpdateIcon,new FrameLayout.LayoutParams(-1,-1));
        settingsUpdateBadge=text(Integer.toString(availableUpdateCount),12,Color.BLACK,true);android.graphics.drawable.GradientDrawable badge=new android.graphics.drawable.GradientDrawable();badge.setColor(GOLD);badge.setShape(android.graphics.drawable.GradientDrawable.OVAL);settingsUpdateBadge.setBackground(badge);
        FrameLayout.LayoutParams badgeParams=new FrameLayout.LayoutParams(dp(18),dp(18),Gravity.TOP|Gravity.RIGHT);settingsFrame.addView(settingsUpdateBadge,badgeParams);settingsUpdateBadge.setVisibility(availableUpdateCount>0?View.VISIBLE:View.GONE);settingsUpdateIcon.setContentDescription(availableUpdateCount>0?"Настройки. Доступны обновления: "+availableUpdateCount:"Настройки");
        ImageView info=iconButton("sys_info_normal","О приложении",17);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(48),dp(48));ip.leftMargin=dp(16);bottom.addView(info,ip);
        setContentView(root);
    }
    private void renderShell() {
        ScreenShell shell=new ScreenShell(this,design,this::background);
        ImageView back=image("sys_back_normal");back.setPadding(dp(12),dp(12),dp(12),dp(12));back.setContentDescription("Назад");back.setFocusable(true);back.setOnClickListener(v->onBackPressed());shell.action(back);
        shell.title(text(screenTitle(),shell.spec.titleSp,GOLD,true));
        ImageView home=iconButton("sys_home_normal","Карта мира",1);home.setOnClickListener(v->openHome());shell.action(home);
        if(shell.spec.ornament)shell.ornament(image("ornament_header"));
        LinearLayout content=shell.content;
        if(screen==2||screen==9){renderSearch(content);
        } else if(screen==10||screen==11){renderInfo(content);
        } else if(screen==8){renderDetail(content);
        } else if(screen==3||screen==6||screen==7) {
            renderCatalog(content);
        } else if(screen==12||screen==13||screen==19){
            renderPersonal(content);
        } else if(screen==14){renderPlans(content);
        } else if(screen==18) {
            mainButton(content,"Избранное","nav_favorites_normal",12);mainButton(content,"Задачи","nav_tasks_normal",13);mainButton(content,"Заметки","poi_24dp_note",19);
        } else if(screen==15) {
            renderSettings(content);
        } else if(screen==16) {
            renderUpdates(content);
        } else if(screen==17) {
            renderAbout(content);
        } else {
            mainButton(content,"Карта мира","sys_home_normal",1);
        }
        shell.navigation(navigationBar(false));
        setContentView(shell.root);
    }
    private LinearLayout navigationBar(boolean mapScreen){
        LinearLayout nav=row();background(nav,"nav_bar");
        for(int k=0;k<NAV.length;k++){
            final int destination=NAV[k];boolean active=mapScreen?k==0:screen==destination||(destination==13&&screen==14);
            LinearLayout cell=column();cell.setGravity(Gravity.CENTER);if(active)background(cell,"nav_active_glow");
            ImageView glyph=image("nav_"+NAV_NAMES[k]+(active?"_active":"_normal"));cell.addView(glyph,new LinearLayout.LayoutParams(dp(24),dp(24)));
            cell.addView(text(NAV_TEXT[k],10,active?GOLD:TEXT,false),new LinearLayout.LayoutParams(-1,dp(20)));
            cell.setContentDescription(NAV_TEXT[k]);cell.setSelected(active);cell.setFocusable(true);
            cell.setOnClickListener(v->{if(mapScreen)mapFullscreen=false;go(destination);});nav.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
        }
        return nav;
    }
    private TextView mapControl(String label,Runnable action){return mapControl(label,label,action);}
    private TextView mapControl(String label,String description,Runnable action){TextView t=text(label,22,GOLD,false);buttonBackground(t,"button_square");t.setFocusable(true);t.setContentDescription(description);t.setOnClickListener(v->action.run());return t;}
    private LinearLayout buildMapHeader(ContentDb.MapEntry current){
        MapChrome chrome=new MapChrome(this,design);LinearLayout head=column();
        LinearLayout titleRow=chrome.header();
        chrome.headerAction(titleRow,mapControl("‹","Назад",this::onBackPressed));
        TextView title=text(current.title,18,GOLD,true);
        chrome.title(titleRow,title);
        head.addView(titleRow,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout actions=chrome.header();actions.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        ImageView home=iconButton("sys_home_normal","Карта мира",1);home.setOnClickListener(v->openHome());chrome.headerAction(actions,home);
        chrome.headerAction(actions,mapControl("⌕","Поиск на карте",()->startSearch("map")));
        chrome.headerAction(actions,mapControl("☆","Действия с картой",()->sourceActions("map",current.id,selectedNode,current.title)));
        chrome.headerAction(actions,iconButton("sys_settings_normal","Настройки",15));
        head.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        return head;
    }
    private View poiOverlay;
    private AtlasMapView cardMap;
    private String activeCardId;
    private PoiCard.State activeCardState;
    private void closePoiCard(){if(poiOverlay!=null&&poiOverlay.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)poiOverlay.getParent()).removeView(poiOverlay);poiOverlay=null;if(cardMap!=null)cardMap.selectPoi(null);cardMap=null;activeCardId=null;activeCardState=null;}
    // Bundled immutable HD packages only. Managed maps updates need a separate signed component integration.
    private final java.util.concurrent.ThreadPoolExecutor hdProbeExecutor=new java.util.concurrent.ThreadPoolExecutor(
        1,1,0L,java.util.concurrent.TimeUnit.MILLISECONDS,
        new java.util.concurrent.ArrayBlockingQueue<Runnable>(1),
        new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    private long mapRenderEpoch;
    private void renderInteractiveMap(){
        final long epoch=mapRenderEpoch;
        final ContentDb db=contentDb;
        final String node=selectedNode,map=selectedMap;
        if(db.missingMap(node,map)){LinearLayout body=column();background(body,"surface_window");body.addView(text("Карта пока отсутствует",18,GOLD,true));body.addView(text("Для этой локации ещё не подготовлена карта.",16,TEXT,false));body.addView(mapControl("Назад",this::onBackPressed));setContentView(body);return;}
        if(!db.requiresHd(node,map)){renderInteractiveMapReady(null);return;}
        final String revision=db.generationId();
        final android.content.res.AssetManager assets=getApplicationContext().getAssets();
        LinearLayout loading=column();background(loading,"surface_window");
        loading.addView(text("Загрузка HD-карты…",16,TEXT,false));
        loading.addView(mapControl("Назад",this::onBackPressed));setContentView(loading);
        hdProbeExecutor.execute(()->{
            try{
                HdReviewPackage hd=HdReviewPackage.open(assets,node,map,revision);
                runOnUiThread(()->{
                    if(!destroyed&&epoch==mapRenderEpoch&&screen==7&&contentDb==db&&
                       java.util.Objects.equals(node,selectedNode)&&java.util.Objects.equals(map,selectedMap))
                        renderInteractiveMapReady(hd);
                });
            }catch(Exception invalid){
                runOnUiThread(()->{
                    if(!destroyed&&epoch==mapRenderEpoch&&screen==7&&contentDb==db&&
                       java.util.Objects.equals(node,selectedNode)&&java.util.Objects.equals(map,selectedMap))
                        showRequiredHdError(invalid);
                });
            }
        });
    }
    private void showRequiredHdError(Exception invalid){
        android.util.Log.e("Atlas","Required HD map unavailable",invalid);
        LinearLayout body=column();background(body,"surface_window");
        body.addView(text("HD-карта недоступна",16,TEXT,false));
        body.addView(mapControl("Назад",this::onBackPressed));setContentView(body);
    }
    private void renderInteractiveMapReady(HdReviewPackage hd){
        final HdTileSource source=hd==null?null:hd.source;
        final android.graphics.RectF bounds=hd==null?null:hd.bounds();
        transitionHistory.retainAt(selectedNode,selectedMap);
        LinearLayout body=column();background(body,"surface_window");
        try {
            ArrayList<ContentDb.MapEntry> entries=contentDb.maps(selectedNode);ContentDb.MapEntry chosen=null;
            for(ContentDb.MapEntry m:entries)if(m.id.equals(selectedMap))chosen=m;
            if(chosen==null)throw new java.io.IOException("Missing map");
            final ContentDb.MapEntry current=chosen;
            AtlasMapView map=new AtlasMapView(this,source==null?contentDb.tiles(selectedNode,current):new ArrayList<ContentDb.Tile>(),contentDb.pois(selectedNode,current,hd),design,bounds);
            if(source!=null){
                android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
                if(!map.attachHd(source,selectedNode,"@review",am!=null&&am.isLowRamDevice()))
                    throw new java.io.IOException("HD map attachment failed");
            }
            final String node=selectedNode, mapId=current.id;
            if(onNorrathGameMap())map.setHierarchyExit(()->{
                if(activeMapView==map&&onNorrathGameMap())backFromNorrath();
            });
            activeMapView=map;activeMapNode=node;activeMapId=mapId;
            if(java.util.Objects.equals(node,viewportNode)&&java.util.Objects.equals(mapId,viewportMap)){
                map.restoreHiddenCategories(viewportFilters);map.restoreRevealedPoi(viewportRevealed);if(focusId==null&&viewport!=null)map.restoreViewport(viewport);
            }
            refreshMarks(map,node,mapId);map.setMarkListener((x,y)->{AtlasDb.Mark m=new AtlasDb.Mark();m.node=node;m.map=hd==null?contentDb.markScope(node,mapId):HdMarkGeometry.SCOPE;m.x=x;m.y=y;m.title="";m.body="";m.category="Личная отметка";double[] w=hd==null?contentDb.worldPosition(node,mapId,x,y):HdMarkGeometry.forNode(node).worldPosition(x,y);if(w!=null){m.wx=w[0];m.wz=w[1];}editMark(m,map,mapId);});
            LinearLayout head=buildMapHeader(current);body.addView(head);head.setVisibility(mapFullscreen?View.GONE:View.VISIBLE);
            FrameLayout panel=new FrameLayout(this);body.addView(panel,new LinearLayout.LayoutParams(-1,0,1));panel.addView(map,new FrameLayout.LayoutParams(-1,-1));if(focusId!=null){final String target=focusId;focusId=null;map.post(()->map.focusPoi(target));}
            LinearLayout nav=navigationBar(true);body.addView(nav,new LinearLayout.LayoutParams(-1,dp(design.navHeightDp)));nav.setVisibility(mapFullscreen?View.GONE:View.VISIBLE);
            MapChrome chrome=new MapChrome(this,design);
            LinearLayout controls=chrome.controls();ScrollView controlScroll=new ScrollView(this);controlScroll.setVerticalScrollBarEnabled(false);controlScroll.addView(controls,new ScrollView.LayoutParams(-1,-2));panel.addView(controlScroll,chrome.controlPlacement());
            chrome.add(controls,mapControl("+","Увеличить масштаб",()->map.zoom(1.5f)));
            chrome.add(controls,mapControl("−","Уменьшить масштаб",()->map.zoom(1/1.5f)));
            chrome.add(controls,mapControl("Ф","Фильтр точек",()->map.filter()));
            chrome.add(controls,mapControl("↺","Сбросить масштаб",()->map.reset()));
            ImageView full=image(mapFullscreen?"map_restore_normal":"map_fullscreen_normal");buttonBackground(full,"button_square");full.setFocusable(true);full.setContentDescription(mapFullscreen?"Выйти из полноэкранного режима":"Полноэкранный режим");full.setOnClickListener(v->{mapFullscreen=!mapFullscreen;head.setVisibility(mapFullscreen?View.GONE:View.VISIBLE);nav.setVisibility(mapFullscreen?View.GONE:View.VISIBLE);full.setImageResource(drawable(mapFullscreen?"map_restore_normal":"map_fullscreen_normal"));full.setContentDescription(mapFullscreen?"Выйти из полноэкранного режима":"Полноэкранный режим");});chrome.add(controls,full);
            ArrayList<ContentDb.MapEntry> floors=contentDb.orderedFloors(node,mapId);
            if(!floors.isEmpty()){
                int index=0;while(!floors.get(index).id.equals(mapId))index++;
                final int floorIndex=index;
                if(floorIndex+1<floors.size())chrome.add(controls,mapControl("▲","Подняться на уровень выше",()->switchFloor(floors.get(floorIndex+1).id)));
                TextView layer=mapControl((floorIndex+1)+"/"+floors.size(),"Выбрать этаж, снизу вверх",()->{
                    String[] names=new String[floors.size()];for(int i=0;i<names.length;i++)names[i]=(i+1)+" · "+floors.get(i).title;
                    AtlasDialogs.builder(this,design).setTitle("Уровни снизу вверх").setSingleChoiceItems(names,floorIndex,(d,i)->{d.dismiss();if(i!=floorIndex)switchFloor(floors.get(i).id);}).setNegativeButton("Закрыть",null).show();
                });layer.setTextSize(12*prefInt("text_percent",100)/100f);chrome.add(controls,layer);
                if(floorIndex>0)chrome.add(controls,mapControl("▼","Спуститься на уровень ниже",()->switchFloor(floors.get(floorIndex-1).id)));
            }
            else if(entries.size()>1&&!"seam_part".equals(current.role)){TextView layer=mapControl("Слой","Выбрать уровень карты",()->{String[] names=new String[entries.size()];for(int i=0;i<names.length;i++)names[i]=entries.get(i).title;AtlasDialogs.builder(this,design).setTitle("Уровень карты").setItems(names,(d,i)->switchFloor(entries.get(i).id)).show();});layer.setTextSize(12*prefInt("text_percent",100)/100f);chrome.add(controls,layer);}
            if(source!=null){
                TextView credit=mapControl("©","Авторы карты",()->AtlasDialogs.builder(this,design)
                    .setTitle("Авторы карты").setMessage(source.manifest.attribution).setPositiveButton("Закрыть",null).show());
                chrome.add(controls,credit);
            }
            restoreQueuedCard(map,node,mapId);
        }catch(Exception e){android.util.Log.e("Atlas","Map",e);body.addView(text("Ошибка загрузки карты",16,TEXT,false));body.addView(mapControl("Назад",()->onBackPressed()));}
        setContentView(body);
    }
    private void switchFloor(String target){
        target=contentDb.canonicalMap(selectedNode,target);
        if(target.equals(selectedMap))return;
        ArrayList<String> filters=activeMapView==null?null:activeMapView.hiddenCategories();
        MapViewport previous=activeMapView==null?null:activeMapView.captureViewport();
        MapViewport next=activeMapView==null?null:contentDb.transferFloorViewport(selectedNode,selectedMap,target,previous,activeMapView.getWidth(),activeMapView.getHeight());
        transitionHistory.changeFloor(selectedNode,selectedMap,target);
        closePoiCard();queueCard(null,null,null,null);activeMapView=null;
        selectedMap=target;focusId=null;viewport=next;viewportNode=selectedNode;viewportMap=target;viewportFilters=filters;viewportRevealed=null;
        render();
    }
    void showPoiCard(ContentDb.Poi point,AtlasMapView map){showPoiCard(point,map,new PoiCard.State());}
    private void showPoiCard(ContentDb.Poi point,AtlasMapView map,PoiCard.State state){
        closePoiCard();if(!(map.getParent() instanceof FrameLayout))return;FrameLayout parent=(FrameLayout)map.getParent();cardMap=map;activeCardId=point.id;activeCardState=state;map.selectPoi(point.id);
        String[] presentation=contentDb.poiPresentation(point.id);String title=point.title==null?"Точка интереса":point.title;String ref=point.id,node="";
        PoiCard.Model model=new PoiCard.Model(title,presentation[1],point.description,point.coordinates,contentDb.poiTechnical(ref)+(contentDb.merchantAssortment(ref).isEmpty()?"":"\nАссортимент: "+contentDb.merchantAssortment(ref)),icons==null?0:icons.drawable(presentation[0],42),!point.uncertain&&point.coordinates!=null&&!point.coordinates.isEmpty()&&!"Координаты не установлены".equals(point.coordinates),userDb.find("favorite","poi",ref,node)!=null);
        final String sourceNode=selectedNode,sourceMap=selectedMap;
        ArrayList<TransitionRegistry.Target> targets=contentDb.transitionTargets(ref,sourceNode,sourceMap);
        PoiCard card=new PoiCard(this,design,this::text,this::background,this::buttonBackground,drawable("sys_close_normal"));
        poiOverlay=card.attach(parent,model,this::closePoiCard,()->{AtlasDb.Entry f=userDb.find("favorite","poi",ref,node);if(f==null)userDb.save(newEntry("favorite","poi",ref,node,title));else userDb.remove(f);return f==null;},()->{AtlasDb.Entry t=userDb.find("task","poi",ref,node);editEntry(t==null?newEntry("task","poi",ref,node,title):t);},null,null,()->{android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(clipboard!=null){clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Координаты",point.coordinates));android.widget.Toast.makeText(this,"Координаты скопированы",android.widget.Toast.LENGTH_SHORT).show();}},targets.size()>1?"Выбрать локацию":"Перейти в локацию",transitionSummary(targets),transitionIcon(),targets.isEmpty()?null:()->chooseTransition(ref,sourceNode,sourceMap),state,contentDb.duplicateAliases.members(ref).isEmpty()?null:()->showDuplicateVariants(ref),questRows(ref));
    }
    private int transitionIcon(){return icons==null?drawable("poi_24dp_transition_ring"):icons.drawable("zone_transition",24);}
    private String transitionSummary(ArrayList<TransitionRegistry.Target> targets){
        if(targets.isEmpty())return "";if(targets.size()==1)return targets.get(0).title;
        if(targets.size()==2)return targets.get(0).title+" · "+targets.get(1).title;
        return targets.get(0).title+" · ещё "+(targets.size()-1);
    }
    private void chooseTransition(String id,String node,String map){
        if(contentDb==null)return;
        ArrayList<TransitionRegistry.Target> targets=contentDb.transitionTargets(id,node,map);
        if(targets.isEmpty()){android.widget.Toast.makeText(this,"Переход недоступен",android.widget.Toast.LENGTH_SHORT).show();return;}
        if(targets.size()==1){openTransition(id,node,map,targets.get(0));return;}
        ScrollView scroll=new ScrollView(this);LinearLayout choices=column();choices.setPadding(dp(8),dp(4),dp(8),dp(8));scroll.addView(choices);
        android.app.AlertDialog dialog=AtlasDialogs.builder(this,design).setTitle("Перейти в локацию").setView(scroll).setNegativeButton("Отмена",null).create();
        for(TransitionRegistry.Target t:targets)entityRow(choices,t.title,"",transitionIcon(),()->{dialog.dismiss();openTransition(id,node,map,t);});
        dialog.show();
    }
    private void openTransition(String id,String sourceNode,String sourceMap,TransitionRegistry.Target requested){
        if(contentDb==null)return;
        if(screen==7&&(!java.util.Objects.equals(selectedNode,sourceNode)||!java.util.Objects.equals(selectedMap,sourceMap)))return;
        if(screen!=7&&(screen!=8||!java.util.Objects.equals(detailId,id)))return;
        TransitionRegistry.Target chosen=null;
        for(TransitionRegistry.Target t:contentDb.transitionTargets(id,sourceNode,sourceMap))if(t.node.equals(requested.node)&&t.map.equals(requested.map)){chosen=t;break;}
        if(chosen!=null&&contentDb.missingMap(chosen.node,chosen.map)){showMissingMap(chosen.title);return;}
        if(chosen==null||!contentDb.mapAvailable(chosen.node,chosen.map)){android.widget.Toast.makeText(this,"Карта назначения недоступна",android.widget.Toast.LENGTH_SHORT).show();return;}
        if(screen==7){MapViewport previous=activeMapView==null?null:activeMapView.captureViewport();PoiCard.State card=activeCardState;
            transitionHistory.push(new MapTransitionHistory.Step(selectedNode,selectedMap,chosen.node,chosen.map,previous,id,card!=null&&card.expanded,card==null?0:card.scrollY,mapFullscreen,activeMapView==null?null:activeMapView.hiddenCategories(),activeMapView==null?null:activeMapView.revealedPoi()));}
        else transitionHistory.clear();
        closePoiCard();queueCard(null,null,null,null);activeMapView=null;viewport=null;viewportNode=null;viewportMap=null;viewportFilters=null;viewportRevealed=null;
        selectedNode=chosen.node;selectedMap=chosen.map;focusId=chosen.arrival;mapFullscreen=false;
        if(screen==7)render();else go(7);
    }
    private void chooseTransport(AtlasMapView map,String node,String mapId){if(!ReleaseUiPolicy.ROUTE_CALCULATION_ENABLED)return;ArrayList<ContentDb.Station> stations=contentDb.stations(node,mapId);String[] names=new String[stations.size()];for(int i=0;i<names.length;i++)names[i]=stations.get(i).title;AtlasDialogs.builder(this,design).setTitle("Облачные станции: откуда").setItems(names,(d,i)->AtlasDialogs.builder(this,design).setTitle("Куда").setItems(names,(e,k)->{ArrayList<String> path=contentDb.cloudRoute(stations.get(i).id,stations.get(k).id);map.setTransportRoute(path);StringBuilder msg=new StringBuilder();if(path.isEmpty())msg.append("Подтверждённая цепочка не найдена.");else{msg.append("Перелётов: ").append(path.size()-1).append("\n\n");for(int n=0;n<path.size();n++)msg.append(n+1).append(". ").append(contentDb.stationTitle(path.get(n))).append("\n");}msg.append("\nДоступность на сервере неизвестна. Линии показывают связи из исходных описаний, а не траекторию полёта.");AtlasDialogs.builder(this,design).setTitle("Облачный маршрут").setMessage(msg.toString()).setPositiveButton("Закрыть",null).show();}).setNegativeButton("Отмена",null).show()).setNeutralButton("Убрать маршрут",(d,w)->map.setTransportRoute(new ArrayList<>())).setNegativeButton("Отмена",null).show();}
    private boolean ready(LinearLayout content){if(contentDb!=null)return true;content.addView(text(contentError==null?"Подготовка базы…":contentError,16,TEXT,false));return false;}
    // Only search tabs: shared edges, profile palette, no transparent NinePatch gaps.
    private android.graphics.drawable.GradientDrawable searchTabShape(int color,int index,int count){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        float radius=dp(material()?12:4),left=index==0?radius:0,right=index==count-1?radius:0;
        d.setCornerRadii(new float[]{left,left,right,right,right,right,left,left});
        d.setStroke(dp(1),design.selected);
        return d;
    }
    private StateListDrawable searchTabBackground(int index,int count){
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},searchTabShape(design.background,index,count));
        states.addState(new int[]{android.R.attr.state_pressed},searchTabShape(design.selected,index,count));
        states.addState(new int[]{android.R.attr.state_selected},searchTabShape(design.selected,index,count));
        states.addState(new int[]{android.R.attr.state_focused},searchTabShape(design.selected,index,count));
        states.addState(new int[]{},searchTabShape(design.surface,index,count));
        return states;
    }
    private void renderSearch(LinearLayout content){
        if(!ready(content))return;
        android.widget.EditText input=scaledInput();input.setSingleLine(true);input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setHint("Поиск");input.setText(searchQuery);input.setSelection(input.length());input.setBackground(materialShape(Color.rgb(65,49,35),8));input.setTextColor(Color.rgb(245,233,212));input.setHintTextColor(Color.rgb(210,192,166));input.setTextSize(16);input.setPadding(dp(12),0,dp(12),0);content.addView(input,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout filters=row();String[] keys={"","node","poi","article"};String[] labels={"Все","Локации","Объекты","Статьи"};content.addView(filters,new LinearLayout.LayoutParams(-1,-2));
        TextView[] tabs=new TextView[keys.length];for(int i=0;i<keys.length;i++){tabs[i]=text(labels[i],12,TEXT,false);tabs[i].setMinHeight(dp(48));tabs[i].setBackground(searchTabBackground(i,keys.length));tabs[i].setPadding(dp(2),dp(4),dp(2),dp(4));tabs[i].setFocusable(true);tabs[i].setSelected(keys[i].equals(searchFilter));filters.addView(tabs[i],new LinearLayout.LayoutParams(0,-2,1));}
        TextView categoryFilter=text("Категории POI",14,TEXT,false);buttonBackground(categoryFilter,"button_action");content.addView(categoryFilter,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout results=column();content.addView(results,new LinearLayout.LayoutParams(-1,-2));
        Runnable update=()->{if(destroyed||!results.isAttachedToWindow())return;results.removeAllViews();int min=searchMode.equals("global")?1:4;if(searchQuery.trim().length()<min){results.addView(text(min==4?"Введите не менее четырёх символов":"Введите запрос",15,MUTED,false));return;}try{ArrayList<ContentDb.Result> rows=contentDb.search(searchQuery,searchMode,searchNode,searchMap,searchFilter);if(searchFilter.isEmpty()||searchFilter.equals("poi")){String q=normMark(searchQuery);for(AtlasDb.Mark m:userDb.marks(null,null)){if(normMark(m.title+" "+m.body).contains(q))catalogRow(results,m.title+" · Личная точка",()->openMark(m));}}if(rows.isEmpty()&&results.getChildCount()==0)results.addView(text("Ничего не найдено",15,MUTED,false));for(ContentDb.Result r:rows)entityRow(results,r.title,resultSubtitle(r),resultIcon(r),()->openResult(r));if(rows.size()>=200)results.addView(text("Уточните запрос для более точной выдачи.",14,MUTED,false));}catch(Exception e){android.util.Log.e("Atlas","Search",e);results.addView(text("Ошибка поиска",15,TEXT,false));}};
        input.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){searchQuery=s.toString();if(pendingSearch!=null)searchHandler.removeCallbacks(pendingSearch);pendingSearch=update;searchHandler.postDelayed(update,250);}public void afterTextChanged(android.text.Editable e){}});
        for(int i=0;i<keys.length;i++){final int index=i;tabs[i].setOnClickListener(v->{searchFilter=keys[index];categoryFilter.setText("Категории POI");for(int k=0;k<tabs.length;k++)tabs[k].setSelected(k==index);update.run();});}categoryFilter.setOnClickListener(v->{String[][] cats=contentDb.poiCategoryFilters();String[] names=new String[cats.length];for(int i=0;i<cats.length;i++)names[i]=cats[i][1];AtlasDialogs.builder(this,design).setTitle("Категории POI").setItems(names,(d,i)->{searchFilter="category:"+cats[i][0];categoryFilter.setText(names[i]);for(TextView tab:tabs)tab.setSelected(false);update.run();}).setNegativeButton("Отмена",null).show();});if(searchFilter.startsWith("category:"))for(String[] cat:contentDb.poiCategoryFilters())if(searchFilter.equals("category:"+cat[0]))categoryFilter.setText(cat[1]);results.post(update);
    }
    private String resultSubtitle(ContentDb.Result r){if("poi".equals(r.kind)){String[] m=contentDb.poiPresentation(r.id);return m[1]+(r.detail==null||r.detail.isEmpty()?"":" · "+r.detail);}return "article".equals(r.kind)?"Статья · "+infoLabel(r.detail):"Локация"+(r.detail==null||r.detail.isEmpty()?"":" · "+r.detail);}
    private int resultIcon(ContentDb.Result r){if("poi".equals(r.kind)&&icons!=null)return icons.drawable(contentDb.poiPresentation(r.id)[0],24);return drawable("article".equals(r.kind)?infoIcon(r.detail):"nav_maps_normal");}
    private EntityRows entityRows(){return new EntityRows(this,design,this::text,this::buttonBackground,drawable("sys_chevron_right_normal"));}
    void showClusterPoints(java.util.List<ContentDb.Poi> points,java.util.function.Consumer<ContentDb.Poi> select){
        if(points.isEmpty())return;
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        LinearLayout rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(12),dp(4),dp(12),dp(8));scroll.addView(rows,new android.widget.ScrollView.LayoutParams(-1,-2));
        android.app.AlertDialog dialog=AtlasDialogs.builder(this,design).setTitle("Точки интереса · "+points.size()).setView(scroll).setNegativeButton("Закрыть",null).create();
        for(ContentDb.Poi p:points){
            boolean personal=p.id.startsWith("user:");
            String[] presentation=personal?new String[]{"user.marker",p.label}:contentDb.poiPresentation(p.id);
            String category=personal?"Личная отметка":presentation[1];
            if(category==null||category.isEmpty())category=p.label==null?"Точка интереса":p.label;
            if(p.uncertain)category+=" · позиция неизвестна";
            int resource=icons==null?drawable("poi_24dp_question"):icons.drawable(presentation[0],24);
            String name=p.title==null||p.title.trim().isEmpty()?"Точка интереса":p.title;
            entityRow(rows,name,category,resource,()->{dialog.dismiss();select.accept(p);});
        }
        dialog.show();
    }
    private void showDuplicateVariants(String id){
        java.util.List<String> ids=contentDb.duplicateAliases.members(id);
        if(ids.isEmpty())return;
        ScrollView scroll=new ScrollView(this);LinearLayout rows=column();scroll.addView(rows);
        android.app.AlertDialog dialog=AtlasDialogs.builder(this,design).setTitle("Исходные записи объекта").setView(scroll).setNegativeButton("Закрыть",null).create();
        for(String variant:ids){
            String[] data=contentDb.poiDetails(variant);if(data==null)continue;
            String detail=contentDb.poiTechnical(variant);
            entityRow(rows,data[0],detail,icons==null?0:icons.drawable(contentDb.poiPresentation(variant)[0],24),()->{dialog.dismiss();detailId=variant;detailFocusId=variant;if(screen==8)render();else go(8);});
        }
        dialog.show();
    }
    private void entityRow(LinearLayout parent,String name,String subtitle,int resource,Runnable action){entityRows().entity(parent,name,subtitle,resource,action);}
    private void openResult(ContentDb.Result r){if("article".equals(r.kind)){articleId=r.id;go(11);}else if("poi".equals(r.kind)){detailId=r.id;detailFocusId=r.poi;go(8);}else{if(r.map==null)showMissingMap(r.title);else openCatalogMap(r.node,r.map);}}
    private LinearLayout questRows(String poiId){
        ArrayList<ContentDb.Result> quests=contentDb.relatedQuests(poiId);
        if(quests.isEmpty())return null;
        LinearLayout rows=column();TextView heading=text("Квесты:",14,GOLD,false);heading.setGravity(Gravity.START);rows.addView(heading);
        for(ContentDb.Result quest:quests)entityRow(rows,quest.title,resultSubtitle(quest),resultIcon(quest),()->openResult(quest));
        return rows;
    }
    private void renderDetail(LinearLayout content){if(!ready(content)||detailId==null)return;String[] d=contentDb.poiDetails(detailId);if(d==null)return;content.addView(text(d[0],22,GOLD,true));String body=PoiCardText.description(d[0],d[1],contentDb.poiTechnical(detailId));if(!body.isEmpty())content.addView(text(body,16,TEXT,false));String source=detailId;LinearLayout quests=questRows(source);if(quests!=null)content.addView(quests);if(!contentDb.duplicateAliases.members(source).isEmpty())catalogRow(content,"Исходные записи объекта",()->showDuplicateVariants(source));String assortment=contentDb.merchantAssortment(source);if(!assortment.isEmpty())content.addView(text("Ассортимент: "+assortment,14,MUTED,false));ArrayList<TransitionRegistry.Target> destinations=contentDb.transitionTargets(source,d[2],d[3]);if(!destinations.isEmpty())entityRow(content,destinations.size()>1?"Выбрать локацию":"Перейти в локацию",transitionSummary(destinations),transitionIcon(),()->chooseTransition(source,d[2],d[3]));catalogRow(content,"Личные действия",()->sourceActions("poi",detailFocusId==null?detailId:detailFocusId,"",d[0]));catalogRow(content,"На карте",()->{String target=detailFocusId==null?detailId:detailFocusId;String[] t=contentDb.poiDetails(target);if(t==null)return;if(contentDb.missingMap(t[2],t[3])){showMissingMap(t[0]);return;}selectedNode=t[2];selectedMap=t[3];focusId=target;mapFullscreen=false;go(7);});}
    private static final String[] INFO_KEYS={"miscellany","spells","writs","quests","harvesting","cookbook","alchemy","houses","socials","notes"}, INFO_LABELS={"Разное","Умения","Поручения","Задания","Добыча ресурсов","Кулинария","Алхимия","Жилища","Социальные команды","Заметки"}, INFO_ICONS={"folder","book","nav_tasks","scroll","mine","gu34_008","gu34_027","house","npc","note"};
    private String infoLabel(String key){if(key==null)return "Инфоцентр";if(contentDb!=null){CatalogIndex.Entry e=contentDb.catalog.info.get(key.replaceFirst("^infocenter/",""));if(e!=null)return e.title;}String k=key.replaceFirst("^infocenter/","");String[] parts=k.split("/");String label=parts[0];for(int i=0;i<INFO_KEYS.length;i++)if(INFO_KEYS[i].equals(parts[0]))label=INFO_LABELS[i];if(parts.length>1){String sub=parts[1];switch(sub){case "displayprofiles":sub="Профили отображения";break;case "hos":sub="Героические возможности";break;case "tiwike":sub="TIWIKE";break;case "claymore":sub="Клеймор";break;case "heritagewt":sub="Задания наследия";break;case "otherquests":sub="Другие задания";break;case "peacock":sub="Павлин";break;case "prismatic":sub="Призматические задания";break;case "signaturewt":sub="Знаковые задания";break;}label+=" / "+sub;}return label;}
    private String infoIcon(String key){String k=key==null?"":key.replaceFirst("^infocenter/","").split("/")[0];for(int i=0;i<INFO_KEYS.length;i++)if(INFO_KEYS[i].equals(k))return "poi_24dp_"+INFO_ICONS[i];return "poi_24dp_book";}
    private String screenTitle(){if(screen==3||screen==6){if(contentDb!=null&&!"norrath".equals(catalogNode)){CatalogIndex.Entry entry=contentDb.catalog.zones.get(catalogNode);if(entry!=null)return entry.title;}return "Карты";}if(screen==11&&articleId!=null&&contentDb!=null)return contentDb.article(articleId)[0];if(screen==10&&infoCategory!=null)return infoLabel(infoCategory);return screen==17&&prefBool("about_english",false)?"About":TITLES[screen];}
    private TextView articleControl(LinearLayout bar,String glyph,String label,boolean selected,Runnable action){
        TextView b=text(glyph,20,selected?GOLD:TEXT,false);b.setContentDescription(label);b.setSelected(selected);b.setFocusable(true);buttonBackground(b,"button_action");bar.addView(b,new LinearLayout.LayoutParams(dp(48),dp(48)));b.setOnClickListener(v->action.run());return b;
    }
    private void articleActions(LinearLayout content,String id,String title){
        LinearLayout bar=row();content.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        AtlasDb.Entry favorite=userDb.find("favorite","article",id,""),task=userDb.find("task","article",id,"");
        articleControl(bar,favorite==null?"☆":"★",favorite==null?"В избранное":"Удалить из избранного",favorite!=null,()->{if(favorite==null)userDb.save(newEntry("favorite","article",id,"",title));else userDb.remove(favorite);render();});
        articleControl(bar,task==null?"☐":"☑",task==null?"Добавить задачу":"Редактировать задачу",task!=null,()->editEntry(task==null?newEntry("task","article",id,"",title):task));
        bar.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        int percent=prefInt("text_percent",100);
        articleControl(bar,"−","Уменьшить размер текста",false,()->changeTextPercent(-10)).setEnabled(percent>50);
        articleControl(bar,"+","Увеличить размер текста",false,()->changeTextPercent(10)).setEnabled(percent<150);
    }
    private void changeTextPercent(int delta){prefs.edit().putInt("text_percent",Math.max(50,Math.min(150,prefInt("text_percent",100)+delta))).apply();render();}
    private void renderInfo(LinearLayout content){if(!ready(content))return;catalogRow(content,"Поиск",()->startSearch("info"));if(screen==11&&articleId!=null){String[] a=contentDb.article(articleId);articleActions(content,articleId,a[0]);new ArticleReader(this,design,this::text).append(content,a[1],a[2]);String canonical=contentDb.catalog.canonical.getOrDefault(articleId,articleId);ArrayList<String> versions=contentDb.catalog.variants.get(canonical);if(versions!=null&&versions.size()>1)for(int i=0;i<versions.size();i++){String id=versions.get(i);if(!id.equals(articleId))catalogRow(content,"Вариант текста "+(i+1),()->{articleId=id;render();});}return;}String parent=infoCategory==null?"":infoCategory.replaceFirst("^infocenter/","");if(!parent.isEmpty())catalogRow(content,"Все разделы",()->{infoCategory=null;render();});for(CatalogIndex.Entry e:contentDb.catalog.children(contentDb.catalog.info,parent)){entityRow(content,e.title,e.detail,drawable(infoIcon(e.id)),()->{if(e.folder){infoCategory="infocenter/"+e.id;render();}else if(e.article!=null){articleId=e.article;go(11);}else android.widget.Toast.makeText(this,"Материал недоступен",android.widget.Toast.LENGTH_SHORT).show();});}}



    private String normMark(String s){return s.toLowerCase(java.util.Locale.ROOT).replace('ё','е');}
    private String markCoords(AtlasDb.Mark m){return m.wx==null||m.wz==null?"Игровые координаты неизвестны":String.format(java.util.Locale.ROOT,"X: %.2f   Y: %s   Z: %.2f",m.wx,m.wy==null?"неизвестна":String.format(java.util.Locale.ROOT,"%.2f",m.wy),m.wz);}
    private void refreshMarks(AtlasMapView map,String node,String mapId){
        ArrayList<ContentDb.Poi> list=new ArrayList<>();
        HdMarkGeometry geometry=contentDb.requiresHd(node,mapId)?HdMarkGeometry.forNode(node):null;
        ArrayList<AtlasDb.Mark> marks=userDb.marks(node,contentDb.markScope(node,mapId));
        if(geometry!=null)marks.addAll(userDb.marks(node,HdMarkGeometry.SCOPE));
        for(AtlasDb.Mark m:marks){
            double[] p=geometry==null?new double[]{m.x,m.y}:HdMarkGeometry.SCOPE.equals(m.map)?
                (geometry.contains(m.x,m.y)?new double[]{m.x,m.y}:null):geometry.legacyToHd(m.x,m.y);
            if(p==null)continue; // keep the saved mark; never clamp it to a false position
            list.add(new ContentDb.Poi("user:"+m.id,m.title,m.body,"personal:"+m.category,m.category,markCoords(m),null,(float)p[0],(float)p[1],16,16,null,false));
        }
        map.setUserPoints(list);
    }
    private void editMark(AtlasDb.Mark m,AtlasMapView map,String mapId){LinearLayout form=column();form.setPadding(dp(16),dp(8),dp(16),dp(8));android.widget.EditText title=scaledInput(),body=scaledInput(),category=scaledInput();title.setHint("Название");title.setText(m.title);body.setHint("Описание");body.setText(m.body);category.setHint("Категория");category.setText(m.category);form.addView(title);form.addView(body);form.addView(category);android.widget.EditText height=scaledInput();height.setHint("Высота Y (необязательно)");height.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);if(m.wy!=null)height.setText(m.wy.toString());form.addView(height);form.addView(text(markCoords(m),14,MUTED,false));form.addView(text(m.node+" · "+mapId,12,MUTED,false));android.app.AlertDialog d=AtlasDialogs.builder(this,design).setTitle(m.id==0?"Новая точка":"Редактировать точку").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();d.show();d.getButton(-1).setOnClickListener(v->{String name=title.getText().toString().trim();if(name.isEmpty()){title.setError("Введите название");return;}String h=height.getText().toString().trim();try{m.wy=h.isEmpty()?null:Double.valueOf(h.replace(',','.'));if(m.wy!=null&&(m.wy.isNaN()||m.wy.isInfinite()))throw new NumberFormatException();}catch(NumberFormatException ex){height.setError("Введите число");return;}m.title=name;m.body=body.getText().toString();m.category=category.getText().toString().trim();if(m.category.isEmpty())m.category="Личная отметка";userDb.saveMark(m);refreshMarks(map,m.node,mapId);d.dismiss();});}
    void markCard(String id,AtlasMapView map){AtlasDb.Mark m=userDb.mark(id);if(m==null)return;final String mapId=selectedMap;AtlasDialogs.builder(this,design).setTitle(m.title).setItems(new String[]{"Описание: "+m.body+"\n"+markCoords(m),"Редактировать","Личные действия","Удалить"},(d,i)->{if(i==1)editMark(m,map,mapId);else if(i==2)sourceActions("mark",id,m.node,m.title);else if(i==3)AtlasDialogs.builder(this,design).setMessage("Удалить точку? Связанные задачи и заметки сохранятся, но источник будет недоступен.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dd,w)->{userDb.removeMark(m);refreshMarks(map,m.node,mapId);}).show();}).show();}
    private void openMark(AtlasDb.Mark m){for(ContentDb.MapEntry e:contentDb.maps(m.node))if(e.id.equals(m.map)||m.map.equals("@composite")&&"seam_part".equals(e.role)||HdMarkGeometry.SCOPE.equals(m.map)&&contentDb.requiresHd(m.node,e.id)){selectedNode=m.node;selectedMap=e.id;focusId="user:"+m.id;mapFullscreen=false;if(screen==7)render();else go(7);return;}android.widget.Toast.makeText(this,"Карта недоступна",android.widget.Toast.LENGTH_SHORT).show();}
    private AtlasDb.Entry newEntry(String bucket,String kind,String ref,String node,String title){AtlasDb.Entry e=new AtlasDb.Entry();e.bucket=bucket;e.kind=kind;e.ref=ref;e.node=node;e.title=title==null?"Без названия":title;e.body="";return e;}
    void sourceActions(String kind,String ref,String node,String title){
        AtlasDb.Entry f=userDb.find("favorite",kind,ref,node),t=userDb.find("task",kind,ref,node);
        String[] actions=new String[]{f==null?"В избранное":"Удалить из избранного",t==null?"В задачи":"Редактировать задачу","Добавить заметку"};
        AtlasDialogs.builder(this,design).setTitle(title).setItems(actions,(d,i)->{if(i==0){if(f==null)userDb.save(newEntry("favorite",kind,ref,node,title));else userDb.remove(f);android.widget.Toast.makeText(this,f==null?"Добавлено":"Удалено",android.widget.Toast.LENGTH_SHORT).show();}else if(i==1)editEntry(t==null?newEntry("task",kind,ref,node,title):t);else if(i==2)editEntry(newEntry("note",kind,ref,node,title));}).show();
    }
    private void editEntry(AtlasDb.Entry e){
        LinearLayout form=column();form.setPadding(dp(16),dp(8),dp(16),dp(8));
        android.widget.EditText name=scaledInput(),body=scaledInput();name.setSingleLine(true);name.setHint("Название");name.setText(e.title);body.setHint("Заметка");body.setText(e.body);body.setMinLines(3);form.addView(name);form.addView(body);
        android.widget.Spinner priority=new android.widget.Spinner(scaledTextContext());priority.setAdapter(new android.widget.ArrayAdapter<String>(scaledTextContext(),android.R.layout.simple_spinner_dropdown_item,new String[]{"Обычный","Высокий","Низкий"}));priority.setSelection(Math.max(0,Math.min(2,e.priority)));if(e.bucket.equals("task"))form.addView(priority);
        android.app.AlertDialog dialog=AtlasDialogs.builder(this,design).setTitle(e.bucket.equals("task")?"Задача":"Заметка").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();dialog.show();dialog.getButton(-1).setOnClickListener(v->{String value=name.getText().toString().trim();if(value.isEmpty()){name.setError("Введите название");return;}e.title=value;e.body=body.getText().toString();e.priority=priority.getSelectedItemPosition();userDb.save(e);dialog.dismiss();if(screen==11||screen==12||screen==13||screen==19)render();});
    }
    private void openPersonal(AtlasDb.Entry e){if(contentDb==null){android.widget.Toast.makeText(this,"База ещё не готова",android.widget.Toast.LENGTH_SHORT).show();return;}if(e.kind.equals("mark")){AtlasDb.Mark m=userDb.mark(e.ref);if(m!=null)openMark(m);else android.widget.Toast.makeText(this,"Точка удалена",android.widget.Toast.LENGTH_SHORT).show();}else if(e.kind.equals("poi")&&contentDb.poiDetails(e.ref)!=null){detailId=e.ref;detailFocusId=e.ref;go(8);}else if(e.kind.equals("article")){articleId=e.ref;go(11);}else if(e.kind.equals("map")){if(contentDb.missingMap(e.node,e.ref)){showMissingMap(e.title);return;}for(ContentDb.MapEntry m:contentDb.maps(e.node))if(m.id.equals(e.ref)){selectedNode=e.node;selectedMap=e.ref;mapFullscreen=false;go(7);return;}android.widget.Toast.makeText(this,"Источник недоступен",android.widget.Toast.LENGTH_SHORT).show();}else if(e.kind.equals("free"))editEntry(e);else android.widget.Toast.makeText(this,"Источник недоступен",android.widget.Toast.LENGTH_SHORT).show();}

    private long viewPlan=0, mapPlan=0;
    private void namePlan(long id,String initial,java.util.function.LongConsumer done){android.widget.EditText name=scaledInput();name.setSingleLine(true);name.setText(initial);name.setHint("Название плана");android.app.AlertDialog d=AtlasDialogs.builder(this,design).setTitle(id==0?"Новый план":"Переименовать план").setView(name).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();d.show();d.getButton(-1).setOnClickListener(v->{String title=name.getText().toString().trim();if(title.isEmpty()){name.setError("Введите название");return;}long saved=userDb.savePlan(id,title);d.dismiss();done.accept(saved);});}
    private String nextPlanName(){java.util.HashSet<String> names=new java.util.HashSet<>();for(AtlasDb.Plan p:userDb.listPlans())names.add(p.title);int n=1;while(names.contains("План "+n))n++;return "План "+n;}
    private void addToPlan(String kind,String ref,String node,String title){if(!ReleaseUiPolicy.PLANNING_ENABLED)return;ArrayList<AtlasDb.Plan> plans=userDb.listPlans();if(plans.isEmpty()){long id=userDb.savePlan(0,"План 1");userDb.addStep(id,kind,ref,node,title==null?"Без названия":title);android.widget.Toast.makeText(this,"Добавлено в План 1",android.widget.Toast.LENGTH_SHORT).show();return;}String[] labels=new String[plans.size()+1];labels[0]="Новый план";for(int i=0;i<plans.size();i++)labels[i+1]=plans.get(i).title;AtlasDialogs.builder(this,design).setTitle("Добавить в план").setItems(labels,(d,i)->{java.util.function.LongConsumer add=id->{boolean ok=userDb.addStep(id,kind,ref,node,title==null?"Без названия":title);if(!ok){AtlasDialogs.builder(this,design).setMessage("Объект уже в плане").setNegativeButton("Закрыть",null).setPositiveButton("Открыть план",(dd,w)->{viewPlan=id;if(screen==14)render();else go(14);}).show();return;}android.widget.Toast.makeText(this,"Добавлено в план",android.widget.Toast.LENGTH_SHORT).show();if(screen==7&&mapPlan==id)render();};if(i==0)namePlan(0,nextPlanName(),add);else add.accept(plans.get(i-1).id);}).show();}
    private String planProgress(long id){ArrayList<AtlasDb.Step> steps=userDb.steps(id);int done=0;String next="Нет";boolean found=false;for(AtlasDb.Step t:steps){if(t.done)done++;else if(!found){next=t.title;found=true;}}return done+" / "+steps.size()+"\nСледующая цель: "+next;}
    private void renderPlans(LinearLayout content){ArrayList<AtlasDb.Plan> plans=userDb.listPlans();AtlasDb.Plan selected=null;for(AtlasDb.Plan p:plans)if(p.id==viewPlan)selected=p;if(selected==null){viewPlan=0;catalogRow(content,"Новый план",()->namePlan(0,nextPlanName(),id->{viewPlan=id;render();}));for(AtlasDb.Plan p:plans)catalogRow(content,p.title+" · "+planProgress(p.id),()->{viewPlan=p.id;render();});return;}final AtlasDb.Plan p=selected;content.addView(text(p.title,22,GOLD,true));catalogRow(content,"Все планы",()->{viewPlan=0;render();});catalogRow(content,"Переименовать",()->namePlan(p.id,p.title,id->render()));catalogRow(content,mapPlan==p.id?"Скрыть план на карте":"Показывать на карте",()->{mapPlan=mapPlan==p.id?0:p.id;render();});catalogRow(content,"Добавить объект через поиск",()->startSearch("global"));ArrayList<AtlasDb.Step> steps=userDb.steps(p.id);for(AtlasDb.Step next:steps)if(!next.done){catalogRow(content,"Следующая цель: "+next.title,()->openPlanStep(next));break;}int number=0;for(AtlasDb.Step t:steps){catalogRow(content,(++number)+". "+(t.done?"✓ ":"")+t.title,()->AtlasDialogs.builder(this,design).setTitle(t.title).setItems(new String[]{"Открыть на карте",t.done?"Не посещён":"Посещён","Выше","Ниже","Удалить из плана"},(d,i)->{if(i==0){openPlanStep(t);return;}if(i==1)userDb.doneStep(t);else if(i==2)userDb.moveStep(t,-1);else if(i==3)userDb.moveStep(t,1);else userDb.deleteStep(t);render();}).show());}if(steps.isEmpty())content.addView(text("Добавьте POI или личную точку через «Личные действия»",16,MUTED,false));catalogRow(content,"Удалить план",()->AtlasDialogs.builder(this,design).setMessage("Удалить план и его пункты? Исходные точки сохранятся.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->{userDb.deletePlan(p.id);if(mapPlan==p.id)mapPlan=0;viewPlan=0;render();}).show());}
    private void openPlanStep(AtlasDb.Step t){if(contentDb==null)return;if(t.kind.equals("article")){articleId=t.ref;go(11);return;}if(t.kind.equals("mark")){AtlasDb.Mark m=userDb.mark(t.ref);if(m!=null){mapPlan=t.plan;openMark(m);return;}}else{String[] a=contentDb.poiDetails(t.ref);if(a!=null){mapPlan=t.plan;selectedNode=a[2];selectedMap=a[3];focusId=t.ref;mapFullscreen=false;go(7);return;}}android.widget.Toast.makeText(this,"Источник недоступен",android.widget.Toast.LENGTH_SHORT).show();}
    private String activePlanLabel(){for(AtlasDb.Plan p:userDb.listPlans())if(p.id==mapPlan)return " · "+p.title;return "";}
    private void chooseMapPlan(AtlasMapView map){if(!ReleaseUiPolicy.PLANNING_ENABLED)return;ArrayList<AtlasDb.Plan> plans=userDb.listPlans();String[] names=new String[plans.size()+1];names[0]="Не показывать";for(int i=0;i<plans.size();i++)names[i+1]=plans.get(i).title;AtlasDialogs.builder(this,design).setTitle("План посещения (не игровой маршрут)").setItems(names,(d,i)->{mapPlan=i==0?0:plans.get(i-1).id;refreshPlan(map);android.widget.Toast.makeText(this,i==0?"План скрыт":names[i]+" · порядок посещения",android.widget.Toast.LENGTH_SHORT).show();}).show();}
    private void refreshPlan(AtlasMapView map){ArrayList<String> ids=new ArrayList<>();ArrayList<Boolean> done=new ArrayList<>();if(mapPlan!=0)for(AtlasDb.Step t:userDb.steps(mapPlan)){ids.add(t.kind.equals("mark")?"user:"+t.ref:t.ref);done.add(t.done);}map.setPlan(ids,done);}
    private void renderPersonal(LinearLayout content){
        String bucket=screen==12?"favorite":screen==13?"task":"note";
        if(screen==12){String[] kinds={"","map","poi","article","mark"},labels={"Все","Карты","Объекты","Статьи","Личные точки"};android.widget.Spinner f=new android.widget.Spinner(scaledTextContext());f.setAdapter(new android.widget.ArrayAdapter<String>(scaledTextContext(),android.R.layout.simple_spinner_dropdown_item,labels));for(int i=0;i<kinds.length;i++)if(kinds[i].equals(favoriteFilter))f.setSelection(i);content.addView(f);f.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){if(!favoriteFilter.equals(kinds[pos])){favoriteFilter=kinds[pos];render();}}});}
        else {catalogRow(content,screen==13?"Новая задача":"Новая заметка",()->editEntry(newEntry(bucket,"free","","","")));if(screen==13){catalogRow(content,showDone?"Активные":"Выполненные",()->{showDone=!showDone;render();});}}
        int count=0;for(AtlasDb.Entry e:userDb.list(bucket)){if(screen==13&&e.done!=showDone)continue;if(screen==12&&!favoriteFilter.isEmpty()&&!favoriteFilter.equals(e.kind))continue;count++;catalogRow(content,(e.done?"✓ ":"")+e.title+(e.body.isEmpty()?"":"\n"+e.body),()->{String[] actions=screen==12?new String[]{"Открыть","В задачи","Удалить"}:screen==13?new String[]{"Открыть источник","Редактировать",e.done?"Восстановить":"Выполнено","Удалить"}:new String[]{"Открыть источник","Редактировать","Удалить"};AtlasDialogs.builder(this,design).setTitle(e.title).setItems(actions,(d,i)->{String a=actions[i];if(a.equals("Удалить"))AtlasDialogs.builder(this,design).setMessage("Удалить запись?").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dd,w)->{userDb.remove(e);render();}).show();else if(a.equals("Редактировать"))editEntry(e);else if(a.equals("Выполнено")||a.equals("Восстановить")){e.done=!e.done;userDb.save(e);render();}else if(a.equals("В задачи")){AtlasDb.Entry t=userDb.find("task",e.kind,e.ref,e.node);editEntry(t==null?newEntry("task",e.kind,e.ref,e.node,e.title):t);}else openPersonal(e);}).show();});}if(count==0)content.addView(text("Нет записей",16,MUTED,false));
    }
    private void catalogRow(LinearLayout parent,String name,Runnable action){entityRows().plain(parent,name,action);}
    private void showMissingMap(String title){AtlasDialogs.builder(this,design).setTitle("Карта пока отсутствует").setMessage((title==null||title.isEmpty()?"":title+"\n\n")+"Для этой локации ещё не подготовлена карта.").setPositiveButton("Вернуться",null).show();}
    private void openCatalogMap(String node,String map){norrathArtwork=false;norrathPilot=null;norrathSnapshot=null;if(contentDb.missingMap(node,map)){showMissingMap(null);return;}if(node!=null&&map!=null)for(ContentDb.MapEntry m:contentDb.maps(node))if(map.equals(m.id)){selectedNode=node;selectedMap=contentDb.canonicalMap(node,map);focusId=null;mapFullscreen=false;if(screen==7)render();else go(7);return;}android.widget.Toast.makeText(this,"Карта недоступна",android.widget.Toast.LENGTH_SHORT).show();}
    private NorrathPilot norrathPilot;
    private boolean norrathArtwork,norrathLoading,norrathFailed;
    private String norrathGameNode,norrathGameMap;
    private Bundle norrathSnapshot;

    private boolean worldAddress(){
        return "norrath".equals(selectedNode)&&"world".equals(selectedMap);
    }

    private boolean onNorrathGameMap(){
        return norrathPilot!=null&&!norrathArtwork&&screen==7
                &&java.util.Objects.equals(norrathGameNode,selectedNode)
                &&java.util.Objects.equals(norrathGameMap,selectedMap);
    }

    private void loadNorrath(){
        showAtlasLoading("Загрузка карты Норрата…");
        if(norrathLoading)return;
        final ContentDb db=contentDb;
        final Bundle snapshot=norrathSnapshot;
        norrathLoading=true;
        new Thread(()->{
            NorrathPilot loaded=null;
            try{loaded=NorrathPilot.load(getAssets(),db,snapshot);}
            catch(Exception e){android.util.Log.w("Atlas","Norrath map unavailable",e);}
            NorrathPilot result=loaded;
            runOnUiThread(()->{
                norrathLoading=false;
                if(destroyed||db!=contentDb||screen!=7||!worldAddress()&&norrathSnapshot==null)return;
                norrathPilot=result;
                norrathFailed=result==null;
                if(result!=null)updateNorrathDestination();
                norrathSnapshot=null;
                render();
            });
        },"atlas-norrath-pilot").start();
    }

    private void showAtlasLoading(String message){
        FrameLayout loading=new FrameLayout(this);
        background(loading,"surface_window");
        ImageView artwork=new ImageView(this);
        artwork.setScaleType(ImageView.ScaleType.MATRIX);
        try(java.io.InputStream in=getAssets().open("norrath/atlas_loading.webp")){
            android.graphics.drawable.Drawable splash=
                    android.graphics.drawable.Drawable.createFromStream(in,null);
            if(splash!=null&&splash.getIntrinsicWidth()>0&&splash.getIntrinsicHeight()>0){
                artwork.setImageDrawable(splash);
                artwork.addOnLayoutChangeListener((view,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->{
                    float scale=(bottom-top)/(float)splash.getIntrinsicHeight();
                    float offsetX=((right-left)-splash.getIntrinsicWidth()*scale)/2f;
                    android.graphics.Matrix transform=new android.graphics.Matrix();
                    transform.setScale(scale,scale);
                    transform.postTranslate(offsetX,0);
                    artwork.setImageMatrix(transform);
                });
                loading.addView(artwork,new FrameLayout.LayoutParams(-1,-1));
            }
        }catch(java.io.IOException e){android.util.Log.w("Atlas","Atlas splash unavailable",e);}
        TextView status=text(message,16,TEXT,false);
        status.setShadowLayer(dp(4),0,dp(1),0xff000000);
        status.setPadding(dp(16),dp(12),dp(16),dp(12));
        FrameLayout.LayoutParams position=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        loading.addView(status,position);
        setContentView(loading);
    }

    private void renderNorrathArtwork(){
        android.graphics.Bitmap image=norrathPilot.currentArtwork();
        if(image==null){
            android.util.Log.e("Atlas","Missing Norrath artwork for "+norrathPilot.controller.state().map);
            norrathPilot=null;norrathArtwork=false;norrathFailed=true;
            renderInteractiveMap();
            return;
        }
        LinearLayout body=column();
        background(body,"surface_window");
        LinearLayout header=row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(mapControl("‹","Назад",this::onBackPressed),new LinearLayout.LayoutParams(dp(48),dp(48)));
        boolean english=prefBool("about_english",false);
        String title=NorrathPilot.label(norrathPilot.controller.state().map,english);
        TextView heading=text(title,18,GOLD,true);
        heading.setGravity(Gravity.CENTER);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(iconButton("sys_settings_normal","Настройки",15),new LinearLayout.LayoutParams(dp(48),dp(48)));
        header.addView(iconButton("sys_info_normal","О приложении",17),new LinearLayout.LayoutParams(dp(48),dp(48)));
        float labelSize=heading.getTextSize()*.75f;
        NorrathPilot.ArtworkView artwork=norrathPilot.new ArtworkView(this,image,labelSize,english,this::showNorrathDestination);
        body.addView(header,new LinearLayout.LayoutParams(-1,-2));
        body.addView(artwork,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(navigationBar(true),new LinearLayout.LayoutParams(-1,dp(design.navHeightDp)));
        setContentView(body);
    }

    private void updateNorrathDestination(){
        org.json.JSONObject target=norrathPilot.current();
        norrathArtwork=!"game_map".equals(target.optString("type"));
        if(norrathArtwork){
            selectedNode="norrath";selectedMap="world";
            norrathGameNode=null;norrathGameMap=null;
        }else{
            norrathGameNode=target.optString("node_id");
            norrathGameMap=contentDb.canonicalMap(norrathGameNode,target.optString("map_id"));
            selectedNode=norrathGameNode;selectedMap=norrathGameMap;
        }
    }

    private void showNorrathDestination(){
        updateNorrathDestination();
        focusId=null;mapFullscreen=false;
        if(!norrathArtwork){viewport=null;transitionHistory.clear();}
        render();
        View current=findViewById(android.R.id.content);
        current.setAlpha(.65f);
        current.animate().alpha(1f).setDuration(300).start();
    }

    private boolean backFromNorrath(){
        if(norrathPilot==null||!(norrathArtwork&&worldAddress())&&!onNorrathGameMap()||!norrathPilot.back())return false;
        showNorrathDestination();
        return true;
    }

    private void renderCatalog(LinearLayout content) {
        if(contentDb==null){content.addView(text(contentError==null?"Подготовка базы атласа…":contentError,16,TEXT,false));return;}
        try {
            if(screen==7&&selectedMap!=null&&selectedNode!=null){
                for(ContentDb.MapEntry m:contentDb.maps(selectedNode))if(m.id.equals(selectedMap)){
                    content.addView(text(m.title,18,GOLD,true));
                    ImageView preview=new ImageView(this);preview.setImageBitmap(contentDb.bitmap(m));preview.setAdjustViewBounds(true);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);content.addView(preview,new LinearLayout.LayoutParams(-1,-2));
                    content.addView(text("Карта",13,MUTED,false));return;
                }
                content.addView(text("Карта не найдена",16,TEXT,false));return;
            }
            String parent="norrath".equals(catalogNode)?"":catalogNode;
            for(CatalogIndex.Entry e:contentDb.catalog.children(contentDb.catalog.zones,parent))entityRow(content,e.title,e.detail+(e.folder||e.map!=null?"":(e.detail.isEmpty()?"":" · ")+"Карта недоступна"),drawable(e.folder?"poi_24dp_folder":"nav_maps_normal"),()->{if(e.folder){ArrayList<CatalogIndex.Entry> children=contentDb.catalog.children(contentDb.catalog.zones,e.id);if(children.size()==1&&!children.get(0).folder){CatalogIndex.Entry leaf=children.get(0);if(leaf.map==null)showMissingMap(leaf.title);else openCatalogMap(leaf.node,leaf.map);}else{catalogHistory.add(catalogNode);catalogNode=e.id;render();}}else if(e.map==null)showMissingMap(e.title);else openCatalogMap(e.node,e.map);});
        }catch(Exception e){android.util.Log.e("Atlas","Catalog",e);content.addView(text("Ошибка загрузки карты",16,TEXT,false));}
    }
}
