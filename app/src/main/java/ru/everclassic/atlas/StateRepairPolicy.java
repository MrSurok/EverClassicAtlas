package ru.everclassic.atlas;

import java.io.IOException;
import java.util.Collection;

final class StateRepairPolicy {
    static String target(Collection<String> candidates,String seed)throws IOException {
        if(candidates.size()>1)throw new IOException("Multiple verified generations");
        return candidates.isEmpty()?seed:candidates.iterator().next();
    }
    static String selected(Collection<String> candidates,String seed,String choice)throws IOException {
        if(choice==null)return target(candidates,seed);
        if(candidates.isEmpty()&&seed.equals(choice)||candidates.contains(choice))return choice;
        throw new IOException("Recovery target changed");
    }
    static boolean committed(String target,String active,String previous){return target.equals(active)&&previous==null;}
    static void require(String expected,String actual,boolean apkPending)throws IOException {
        if(expected==null||!expected.equals(actual)||apkPending)throw new IOException("Recovery state changed or APK pending");
    }
    private StateRepairPolicy(){}
}
