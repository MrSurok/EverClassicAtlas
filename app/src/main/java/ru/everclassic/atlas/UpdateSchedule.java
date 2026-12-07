package ru.everclassic.atlas;

final class UpdateSchedule {
    static long period(int mode){return mode==UpdatePreferences.CHECK_DAILY||mode==UpdatePreferences.CHECK_WEEKLY?UpdatePreferences.intervalMs(mode):0;}
    static boolean eligible(int scheduled,int current,long last,long now){return scheduled==current&&period(current)>0&&UpdatePreferences.due(current,last,now);}
    private UpdateSchedule(){}
}
