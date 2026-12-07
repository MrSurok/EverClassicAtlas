package ru.everclassic.atlas;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

final class MapChrome {
    private final Context context;
    private final MapChromeMetrics metrics;
    MapChrome(Context context, DesignProfile profile) {
        this.context=context;
        this.metrics=MapChromeMetrics.forProfile(profile);
    }
    private int dp(int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    LinearLayout header(){
        LinearLayout row=new LinearLayout(context);row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(metrics.headerDp));return row;
    }
    void headerAction(LinearLayout row, View action){
        row.addView(action,new LinearLayout.LayoutParams(dp(metrics.touchDp),dp(metrics.headerDp)));
    }
    void title(LinearLayout row, TextView title){
        title.setMaxLines(Integer.MAX_VALUE);
        title.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        title.setPadding(dp(8),dp(4),dp(8),dp(4));
        title.setMinHeight(dp(metrics.headerDp));
        row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
    }
    LinearLayout controls(){
        LinearLayout column=new LinearLayout(context);column.setOrientation(LinearLayout.VERTICAL);return column;
    }
    FrameLayout.LayoutParams controlPlacement(){
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(metrics.touchDp),-2,Gravity.END|Gravity.CENTER_VERTICAL);
        p.setMarginEnd(dp(metrics.edgeDp));return p;
    }
    void add(LinearLayout column,View action){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(metrics.touchDp));
        if(column.getChildCount()>0)p.topMargin=dp(metrics.gapDp);
        column.addView(action,p);
    }
}
