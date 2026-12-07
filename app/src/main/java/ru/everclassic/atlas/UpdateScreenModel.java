package ru.everclassic.atlas;

import java.util.*;


final class UpdateScreenModel {
    final ReleaseManifest release;
    final Map<String,ReleaseManifest.Component> installed;
    final int api;
    UpdateScreenModel(ReleaseManifest release, Map<String,ReleaseManifest.Component> installed, int api) {
        if(!installed.keySet().equals(new HashSet<>(ReleaseManifest.NAMES)))throw ReleaseManifest.bad("component set");
        this.release=Objects.requireNonNull(release);
        this.installed=Collections.unmodifiableMap(new LinkedHashMap<>(installed));
        this.api=api;
    }
    boolean newer(String name) {
        ReleaseManifest.Component old=installed.get(name), next=release.components.get(name);
        int order=ReleaseManifest.compare(next.version,old.version);
        return name.equals("app") ? order>=0 && next.code>old.code : order>0;
    }
    Set<String> available() {
        Set<String> result=new LinkedHashSet<>();
        for(String name:ReleaseManifest.NAMES)if(newer(name))result.add(name);
        return result;
    }
    boolean repairable(String name) {
        return ReleaseManifest.NAMES.subList(1,4).contains(name)&&ReleaseManifest.compare(release.components.get(name).version,installed.get(name).version)==0;
    }
    Set<String> repairs(Set<String> requested) {
        Set<String> result=new LinkedHashSet<>();
        for(String name:requested)if(repairable(name))result.add(name);
        return result;
    }
    CompatibilityPlanner.Plan selectedPlan(Set<String> requested) {return plan(requested,repairs(requested));}
    CompatibilityPlanner.Plan plan(Set<String> requested) {return plan(requested,Collections.emptySet());}
    CompatibilityPlanner.Plan plan(Set<String> requested,Set<String> repair) {
        if(!requested.containsAll(repair)||!repairs(repair).equals(repair))throw ReleaseManifest.bad("invalid repair selection");
        Set<String> allowed=available();allowed.addAll(repair);
        if(!allowed.containsAll(requested))throw ReleaseManifest.bad("component not newer");
        Map<String,Set<Integer>> schemas=new LinkedHashMap<>();
        for(String name:ReleaseManifest.NAMES.subList(1,4))schemas.put(name,Collections.singleton(1));
        CompatibilityPlanner.Plan plan=CompatibilityPlanner.plan(release,installed,requested,api,schemas);
        if(!allowed.containsAll(plan.selected)||(!repair.isEmpty()&&plan.apkFirst))throw ReleaseManifest.bad("dependency is not newer");
        return plan;
    }
    long downloadBytes(CompatibilityPlanner.Plan plan) {
        long total=0;
        for(String name:plan.selected)total=Math.addExact(total,release.components.get(name).full.bytes);
        return total;
    }
    long remainingBytes(CompatibilityPlanner.Plan plan,Set<String> cached) {
        long total=0;
        for(String name:plan.selected)if((!plan.apkFirst||name.equals("app"))&&!cached.contains(name))total=Math.addExact(total,release.components.get(name).full.bytes);
        return total;
    }
    static String label(String name) {
        switch(name){case "app":return "Приложение";case "maps":return "Карты";case "poi":return "Точки интереса";case "infocenter":return "Инфоцентр";default:throw ReleaseManifest.bad("component name");}
    }
}
