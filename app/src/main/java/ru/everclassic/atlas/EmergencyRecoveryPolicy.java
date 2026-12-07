package ru.everclassic.atlas;

import java.io.IOException;

final class EmergencyRecoveryPolicy {
    static void require(long expectedRevision,long actualRevision,boolean apkPending,boolean activeValid,boolean backupValid,boolean seedPinned)throws IOException {
        if(expectedRevision!=actualRevision)throw new IOException("Stale recovery request");
        if(apkPending)throw new IOException("Resolve pending APK installation first");
        if(activeValid||backupValid)throw new IOException("Verified local content is available");
        if(seedPinned)throw new IOException("Bundled generation is still in use");
    }
    private EmergencyRecoveryPolicy(){}
}
