package ru.everclassic.atlas;

final class EntityRowMetrics {
    final int minimumDp, horizontalDp, verticalDp, gapDp, iconDp, chevronDp, marginDp, titleSp, subtitleSp;
    private EntityRowMetrics(int minimumDp,int horizontalDp,int verticalDp,int gapDp,int iconDp,int chevronDp,int marginDp,int titleSp,int subtitleSp){
        this.minimumDp=minimumDp;this.horizontalDp=horizontalDp;this.verticalDp=verticalDp;this.gapDp=gapDp;this.iconDp=iconDp;this.chevronDp=chevronDp;this.marginDp=marginDp;this.titleSp=titleSp;this.subtitleSp=subtitleSp;
    }
    static EntityRowMetrics forProfile(DesignProfile profile){
        return profile==DesignProfile.EVERCLASSIC?new EntityRowMetrics(48,10,8,10,24,20,4,16,13):new EntityRowMetrics(56,16,10,12,24,20,4,16,14);
    }
}
