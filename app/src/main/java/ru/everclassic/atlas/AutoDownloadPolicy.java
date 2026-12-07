package ru.everclassic.atlas;

import java.util.*;

final class AutoDownloadPolicy {
    static Set<String> selected(UpdateScreenModel model){
        Set<String> candidates=model.available();
        List<String> names=new ArrayList<>(candidates);
        CompatibilityPlanner.Plan best=null;
        int bestCount=-1;
        for(int mask=1;mask<(1<<names.size());mask++){
            Set<String> requested=new LinkedHashSet<>();
            for(int i=0;i<names.size();i++)if((mask&(1<<i))!=0)requested.add(names.get(i));
            try{
                CompatibilityPlanner.Plan plan=model.plan(requested);
                if(plan.selected.size()>bestCount||(plan.selected.size()==bestCount&&best!=null&&best.apkFirst&&!plan.apkFirst)){
                    best=plan;bestCount=plan.selected.size();
                }
            }catch(IllegalArgumentException ignored){}
        }
        if(best==null)return Collections.emptySet();
        return best.apkFirst?Collections.singleton("app"):new LinkedHashSet<>(best.selected);
    }
    static boolean retry(boolean stopped,int scheduled,int current,boolean complete){return !stopped&&scheduled==current&&UpdatePreferences.downloadMode(current)!=UpdatePreferences.DOWNLOAD_MANUAL&&!complete;}
    private AutoDownloadPolicy(){}
}
