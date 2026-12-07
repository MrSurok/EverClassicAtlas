package ru.everclassic.atlas;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

final class ArticleReader {
    private final Context context;
    private final DesignProfile profile;
    private final ArticleMetrics metrics;
    private final EntityRows.TextFactory text;
    ArticleReader(Context context,DesignProfile profile,EntityRows.TextFactory text){
        this.context=context;this.profile=profile;this.metrics=ArticleMetrics.forProfile(profile);this.text=text;
    }
    private int dp(int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    void append(LinearLayout parent,String body,String sourcePath){
        LinearLayout reader=new LinearLayout(context);reader.setOrientation(LinearLayout.VERTICAL);
        reader.setPadding(dp(metrics.horizontalDp),dp(metrics.verticalDp),dp(metrics.horizontalDp),dp(metrics.verticalDp));
        TextView content=text.create(body==null?"":body,metrics.bodySp,profile.text,false);
        content.setGravity(Gravity.START);content.setTextIsSelectable(true);
        content.setLineSpacing(0,metrics.lineMultiplier);
        reader.addView(content,new LinearLayout.LayoutParams(-1,-2));
        if(sourcePath!=null&&!sourcePath.trim().isEmpty()){
            TextView source=text.create("Источник: "+sourcePath,metrics.sourceSp,profile.muted,false);
            source.setGravity(Gravity.START);source.setTextIsSelectable(true);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(metrics.paragraphGapDp);
            reader.addView(source,lp);
        }
        parent.addView(reader,new LinearLayout.LayoutParams(-1,-2));
    }
}
