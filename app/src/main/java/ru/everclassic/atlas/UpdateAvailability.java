package ru.everclassic.atlas;

import java.util.*;

final class UpdateAvailability {
    static Set<String> compatible(UpdateScreenModel model){
        Set<String> result=new LinkedHashSet<>();
        for(String name:model.available()){
            try{result.addAll(model.plan(Collections.singleton(name)).selected);}catch(IllegalArgumentException ignored){}
        }
        return Collections.unmodifiableSet(result);
    }
    static String fingerprint(String digest,Set<String> available){
        if(!GenerationFiles.hash(digest)||!ReleaseManifest.NAMES.containsAll(available))throw new IllegalArgumentException("Invalid update summary");
        StringBuilder value=new StringBuilder(digest);
        for(String name:ReleaseManifest.NAMES)if(available.contains(name))value.append(':').append(name);
        return value.toString();
    }
    private UpdateAvailability(){}
}
