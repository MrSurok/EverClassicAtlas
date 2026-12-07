package ru.everclassic.atlas;
import java.io.*;
import java.util.*;

final class ActivationTrust {
 static final String SEED_ID=BundledSeedPolicy.ID, LEGACY_SEED_ID=BundledSeedPolicy.LEGACY_ID;
 static boolean isSeed(String id){return BundledSeedPolicy.known(id);}
 static String seedVersion(String id,String name){return BundledSeedPolicy.version(id,name);}
 static boolean knownBundledVersion(String name,String version){return GenerationReceipts.DATA.contains(name)&&(seedVersion(SEED_ID,name).equals(version)||seedVersion(BundledSeedPolicy.STAGE17_ID,name).equals(version)||seedVersion(BundledSeedPolicy.STAGE16_ID,name).equals(version)||seedVersion(BundledSeedPolicy.PRIOR_ID,name).equals(version)||seedVersion(LEGACY_SEED_ID,name).equals(version));}
 static void coverage(Map<String,String> versions,Set<String> receipts)throws IOException {
  GenerationReceipts.check(versions.keySet().equals(new HashSet<>(GenerationReceipts.DATA))&&GenerationReceipts.DATA.containsAll(receipts),"Invalid component coverage");
  GenerationReceipts.check(!receipts.isEmpty(),"Missing signed receipts");
  for(String name:GenerationReceipts.DATA)if(!receipts.contains(name))GenerationReceipts.check(knownBundledVersion(name,versions.get(name)),"Missing signed receipt: "+name);
 }
 static Map<String,GenerationReceipts.Receipt> read(File dir,String id,ReleaseNetwork.Auth auth)throws Exception {
  Map<String,GenerationReceipts.Receipt> receipts=GenerationReceipts.read(dir,id,auth);
  coverage(GenerationReceipts.versions(dir,id),receipts.keySet());return receipts;
 }
 static void exactPlan(CompatibilityPlanner.Plan plan,Set<String> archives)throws IOException {
  GenerationReceipts.check(!archives.isEmpty()&&GenerationReceipts.DATA.containsAll(archives)&&!plan.apkFirst&&new HashSet<>(plan.selected).equals(archives),"Plan changed or APK required");
 }
 private ActivationTrust(){}
}
