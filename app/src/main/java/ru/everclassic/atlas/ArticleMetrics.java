package ru.everclassic.atlas;

final class ArticleMetrics {
    final int bodySp, sourceSp, horizontalDp, verticalDp, paragraphGapDp;
    final float lineMultiplier;
    private ArticleMetrics(int bodySp,int sourceSp,int horizontalDp,int verticalDp,int paragraphGapDp,float lineMultiplier){
        this.bodySp=bodySp;this.sourceSp=sourceSp;this.horizontalDp=horizontalDp;this.verticalDp=verticalDp;this.paragraphGapDp=paragraphGapDp;this.lineMultiplier=lineMultiplier;
    }
    static ArticleMetrics forProfile(DesignProfile profile){
        return profile==DesignProfile.EVERCLASSIC?new ArticleMetrics(16,12,10,8,8,1.12f):new ArticleMetrics(16,13,16,12,12,1.25f);
    }
}
