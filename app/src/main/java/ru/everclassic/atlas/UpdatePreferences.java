package ru.everclassic.atlas;

public final class UpdatePreferences {
    public static final String CHECK_KEY="update_check_mode";
    public static final String DOWNLOAD_KEY="update_download_mode";
    public static final String NOTIFY_KEY="update_notifications";
    public static final int CHECK_MANUAL=0, CHECK_START=1, CHECK_DAILY=2, CHECK_WEEKLY=3;
    public static final int DOWNLOAD_MANUAL=0, DOWNLOAD_WIFI=1, DOWNLOAD_ANY=2;
    public static final int DEFAULT_CHECK=CHECK_START, DEFAULT_DOWNLOAD=DOWNLOAD_MANUAL;
    public static final boolean DEFAULT_NOTIFY=true;
    public static final long DAY_MS=86400000L;
    private UpdatePreferences(){}
    public static int checkMode(int value){return value>=CHECK_MANUAL&&value<=CHECK_WEEKLY?value:DEFAULT_CHECK;}
    public static int downloadMode(int value){return value>=DOWNLOAD_MANUAL&&value<=DOWNLOAD_ANY?value:DEFAULT_DOWNLOAD;}
    public static long intervalMs(int mode){switch(checkMode(mode)){case CHECK_START:case CHECK_DAILY:return DAY_MS;case CHECK_WEEKLY:return 7*DAY_MS;default:return 0;}}
    public static boolean due(int mode,long lastAttempt,long now){long interval=intervalMs(mode);return interval>0&&now>0&&(lastAttempt<=0||(now>=lastAttempt&&now-lastAttempt>=interval));}
    public static boolean automaticDownloadAllowed(int mode,boolean connected,boolean wifi){return connected&&(downloadMode(mode)==DOWNLOAD_ANY||(downloadMode(mode)==DOWNLOAD_WIFI&&wifi));}
}
