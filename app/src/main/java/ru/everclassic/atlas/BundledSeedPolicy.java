package ru.everclassic.atlas;

final class BundledSeedPolicy {
    static final String STAGE16_HASH="194a1b321c72f7f17c5cf974c1cf63396ad4494fd1f629c618bd67f082dd763a", STAGE16_ID="194a1b321c72f7f17c5cf974c1cf6339";
    static final String HASH="1489cc1c0a0486f247b09d05deeed6b8f7173e65b18fad92c5aa5b253622b00f", ID="1489cc1c0a0486f247b09d05deeed6b8";
    static final String PRE_LANGUAGE_HASH="132fcbce156f65d780d61f9f2c36bbb3a67cbdb2fdd1e38b8b6b54c8738e9227", PRE_LANGUAGE_ID="132fcbce156f65d780d61f9f2c36bbb3";
    static final String STAGE17_HASH="821687341a5e6753d41f9723d0aef418440865d3198b28acb21188f47e4eb0c2", PRE_CLEANUP_ID="488f53b789e1c2b3fd4200ba70f62214";
    static final String PRIOR_HD_ID="c2d6f7a590ce4f10af068cfbbf2c31dd";
    static final String STAGE17_ID="821687341a5e6753d41f9723d0aef418";
    static final long SIZE=93544448L;
    static final String PRIOR_HASH="fe57a144b305f1747f9659a34724ef4d183474a2ccffeff7bdbf06a1eb6033a1", PRIOR_ID="fe57a144b305f1747f9659a34724ef4d";
    static final String LEGACY_HASH="dec239a46eefecb5179ae5690820dfcb8d6fc050d13f990a3bba8d2b7991315a", LEGACY_ID="6a3f8087c26e138b468d1a9a1ebdbee0";
    static boolean hd(String id){return ID.equals(id)||PRE_LANGUAGE_ID.equals(id)||PRE_CLEANUP_ID.equals(id)||PRIOR_HD_ID.equals(id);}
    static boolean known(String id){return hd(id)||STAGE17_ID.equals(id)||STAGE16_ID.equals(id)||PRIOR_ID.equals(id)||LEGACY_ID.equals(id);}
    static String hash(String id){if(ID.equals(id))return HASH;if(PRE_LANGUAGE_ID.equals(id))return PRE_LANGUAGE_HASH;if(hd(id)||STAGE17_ID.equals(id))return STAGE17_HASH;if(STAGE16_ID.equals(id))return STAGE16_HASH;if(PRIOR_ID.equals(id))return PRIOR_HASH;if(LEGACY_ID.equals(id))return LEGACY_HASH;throw new IllegalArgumentException("Unknown seed");}
    static String version(String id,String component){
        if(!known(id)||!("maps".equals(component)||"poi".equals(component)||"infocenter".equals(component)))throw new IllegalArgumentException("Unknown seed component");
        if("infocenter".equals(component)||LEGACY_ID.equals(id))return "0.1.0";
        return "poi".equals(component)?(ID.equals(id)?"0.1.5":PRE_LANGUAGE_ID.equals(id)?"0.1.4":(hd(id)||STAGE17_ID.equals(id))?"0.1.3":STAGE16_ID.equals(id)?"0.1.2":"0.1.1"):(hd(id)?"0.1.2":"0.1.1");
    }
    static boolean mayUpgrade(String id,boolean recovered,boolean done,boolean priorDone,boolean backup,boolean apkPending){
        return (PRE_LANGUAGE_ID.equals(id)&&!recovered&&!backup&&!apkPending)||((PRE_CLEANUP_ID.equals(id)||PRIOR_HD_ID.equals(id)||STAGE17_ID.equals(id)||STAGE16_ID.equals(id)||PRIOR_ID.equals(id)||LEGACY_ID.equals(id)&&!priorDone)&&!recovered&&!done&&!backup&&!apkPending);
    }
    private BundledSeedPolicy(){}
}
