package ru.everclassic.atlas;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.File;
import java.util.*;

final class AndroidUpdateStatus {
    static final String EVENT_KEY="update_status_event";
    static final String OPEN_UPDATES="open_updates";
    private static final String PREFS="atlas_update_status",NOTIFIED="notified",CHANNEL="atlas_updates";
    private static final int ID=1605;
    static boolean permissionGranted(Context c){
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        return manager!=null&&(Build.VERSION.SDK_INT<24||manager.areNotificationsEnabled())&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);
    }
    static void changed(Context c){c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(EVENT_KEY,UUID.randomUUID().toString()).apply();}
    static SharedPreferences state(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    static void publish(Context context,AndroidUpdateScreen.Snapshot snapshot)throws Exception {
        Context c=context.getApplicationContext();
        ContentMutations.run(()->{
            ReleaseHistoryStore.requireCurrent(new File(c.getFilesDir(),"atlas_content"),snapshot.release.signed);
            if(snapshot.revision!=ContentMutations.revision())return null;
            Set<String> available=UpdateAvailability.compatible(snapshot.model);
            SharedPreferences p=state(c);
            NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            synchronized(AndroidUpdateStatus.class){if(manager!=null){
                if(!c.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE).getBoolean(UpdatePreferences.NOTIFY_KEY,UpdatePreferences.DEFAULT_NOTIFY)||available.isEmpty()||!permissionGranted(c)){
                    manager.cancel(ID);p.edit().remove(NOTIFIED).apply();
                }else {
                    String fingerprint=UpdateAvailability.fingerprint(ReleaseHistory.digest(snapshot.release.signed.bytes()),available);
                    if(!fingerprint.equals(p.getString(NOTIFIED,""))){
                        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Обновления Atlas",NotificationManager.IMPORTANCE_LOW));
                        if(Build.VERSION.SDK_INT<26||(manager.getNotificationChannel(CHANNEL)!=null&&manager.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE)){
                            Intent intent=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(OPEN_UPDATES,true);
                            PendingIntent open=PendingIntent.getActivity(c,ID,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                            StringBuilder names=new StringBuilder();for(String name:available){if(names.length()>0)names.append(", ");names.append(UpdateScreenModel.label(name));}
                            Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
                            manager.notify(ID,builder.setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("Доступны обновления EverClassic Atlas").setContentText(names.toString()).setStyle(new Notification.BigTextStyle().bigText(names.toString())).setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).setPriority(Notification.PRIORITY_LOW).build());
                            p.edit().putString(NOTIFIED,fingerprint).apply();
                        }
                    }
                }
            }}
            return null;
        });
    }
    static synchronized void clear(Context c){
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(manager!=null)manager.cancel(ID);
        state(c).edit().remove(NOTIFIED).apply();
    }
    static void refresh(Context context){
        Context c=context.getApplicationContext();
        try{AndroidUpdateScreen.Snapshot snapshot=AndroidUpdateScreen.cachedSnapshot(c,()->false);if(snapshot!=null)publish(c,snapshot);else clear(c);}
        catch(Exception e){clear(c);android.util.Log.w("Atlas","Update status unavailable",e);}
    }
    private AndroidUpdateStatus(){}
}
