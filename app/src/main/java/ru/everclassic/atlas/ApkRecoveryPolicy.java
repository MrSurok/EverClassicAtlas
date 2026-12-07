package ru.everclassic.atlas;

final class ApkRecoveryPolicy {
 enum Decision { NONE, INSTALLED, WAIT, RETRY_CONFIRMATION, TERMINAL, LOST, MISMATCH }
 static Decision decide(int id,long expected,String version,long actual,String actualVersion,String phase,boolean session,boolean confirmation){
  if(id<0)return Decision.NONE;
  if(expected<=0||version==null)return Decision.MISMATCH;
  if(actual==expected)return version.equals(actualVersion)?Decision.INSTALLED:Decision.MISMATCH;
  if(actual>expected)return Decision.MISMATCH;
  if("cancelled".equals(phase)||"failed".equals(phase))return Decision.TERMINAL;
  if("system_success".equals(phase))return Decision.MISMATCH;
  if(!session)return Decision.LOST;
  if("confirmation_required".equals(phase)||"confirmation_launch_failed".equals(phase))return confirmation?Decision.WAIT:Decision.RETRY_CONFIRMATION;
  return Decision.WAIT;
 }
 private ApkRecoveryPolicy(){}
}
