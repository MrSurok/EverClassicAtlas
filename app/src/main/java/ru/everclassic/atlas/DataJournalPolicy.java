package ru.everclassic.atlas;


final class DataJournalPolicy {
    enum Outcome { ACTIVATED, INTERRUPTED, UNRESOLVED }
    static Outcome decide(String before,String target,String verifiedActive){
        if(before==null||target==null||before.equals(target)||verifiedActive==null)return Outcome.UNRESOLVED;
        if(target.equals(verifiedActive))return Outcome.ACTIVATED;
        if(before.equals(verifiedActive))return Outcome.INTERRUPTED;
        return Outcome.UNRESOLVED;
    }
    private DataJournalPolicy(){}
}
