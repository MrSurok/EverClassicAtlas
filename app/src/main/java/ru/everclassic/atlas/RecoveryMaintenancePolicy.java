package ru.everclassic.atlas;

final class RecoveryMaintenancePolicy {
    static boolean removable(String name,String active,String previous,boolean pinned,boolean damaged){
        if(!GenerationFiles.id(active)||pinned||name==null||name.equals(active)||name.equals(previous))return false;
        if(name.matches("\\.(update|seed)-[0-9a-f]{32}")||name.matches("\\.damaged-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))return true;
        return GenerationFiles.id(name)&&damaged;
    }
    static boolean confirmedDamage(String message){
        return message!=null&&(message.startsWith("Checksum mismatch: ")||message.startsWith("Missing file: ")||message.equals("Generation ID mismatch")||message.equals("Resource set mismatch"));
    }
    static void require(long expected,long actual,boolean apkPending,boolean verified)throws java.io.IOException{
        if(expected!=actual||apkPending||!verified)throw new java.io.IOException("Recovery maintenance unavailable");
    }
    private RecoveryMaintenancePolicy(){}
}
