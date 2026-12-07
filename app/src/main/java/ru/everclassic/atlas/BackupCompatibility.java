package ru.everclassic.atlas;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import java.util.*;

final class BackupCompatibility {
    static void verify(Context c,ActiveContent candidate)throws Exception {
        ReleaseNetwork.Auth auth=(raw,sig)->ReleaseManifestTrust.authenticate(c,raw,sig);
        Map<String,GenerationReceipts.Receipt> local=ActivationTrust.isSeed(candidate.id)?Collections.emptyMap():ActivationTrust.read(candidate.directory,candidate.id,auth);
        Map<String,SignedManifest> receipts=new LinkedHashMap<>(GenerationReceipts.validate(candidate.versions,local,auth));
        AndroidApkRecovery.inspect(c);
        GenerationReceipts.Receipt app=AndroidApkRecovery.currentReceipt(c);
        if(app!=null)receipts.put("app",app.authenticate(auth));
        PackageInfo pi=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
        long code=Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode;
        Map<String,ReleaseManifest.Component> installed=BundledComponents.resolve(candidate.versions,pi.versionName,code,receipts);
        Map<String,Set<Integer>> schemas=new LinkedHashMap<>();
        for(String name:GenerationReceipts.DATA)schemas.put(name,Collections.singleton(1));
        CompatibilityPlanner.requireCompatible(installed,Build.VERSION.SDK_INT,schemas);
    }
    private BackupCompatibility(){}
}
