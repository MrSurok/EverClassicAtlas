package ru.everclassic.atlas;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class EntityRows {
    interface TextFactory { TextView create(String value,int sp,int color,boolean serif); }
    interface Background { void apply(View view,String family); }
    private final Context context;
    private final DesignProfile profile;
    private final EntityRowMetrics metrics;
    private final TextFactory text;
    private final Background background;
    private final int chevron;
    EntityRows(Context context,DesignProfile profile,TextFactory text,Background background,int chevron){
        this.context=context;this.profile=profile;this.metrics=EntityRowMetrics.forProfile(profile);this.text=text;this.background=background;this.chevron=chevron;
    }
    private int dp(int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    private TextView label(String value,int sp,int color){
        TextView view=text.create(value,sp,color,false);view.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);return view;
    }
    private ImageView icon(int resource){
        ImageView view=new ImageView(context);view.setImageResource(resource);view.setScaleType(ImageView.ScaleType.FIT_CENTER);view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return view;
    }
    private void attach(LinearLayout parent,View item,Runnable action){
        background.apply(item,"row");item.setMinimumHeight(dp(metrics.minimumDp));item.setFocusable(true);item.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(metrics.marginDp);parent.addView(item,lp);
    }
    void entity(LinearLayout parent,String name,String subtitle,int resource,Runnable action){
        LinearLayout item=new LinearLayout(context);item.setOrientation(LinearLayout.HORIZONTAL);item.setGravity(Gravity.CENTER_VERTICAL);
        attach(parent,item,action);item.setPadding(dp(metrics.horizontalDp),dp(metrics.verticalDp),dp(metrics.horizontalDp),dp(metrics.verticalDp));
        if(resource!=0)item.addView(icon(resource),new LinearLayout.LayoutParams(dp(metrics.iconDp),dp(metrics.iconDp)));
        LinearLayout labels=new LinearLayout(context);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(resource==0?0:dp(metrics.gapDp),0,dp(metrics.gapDp),0);
        labels.addView(label(name,metrics.titleSp,profile.text));
        if(subtitle!=null&&!subtitle.isEmpty())labels.addView(label(subtitle,metrics.subtitleSp,profile.muted));
        item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        if(chevron!=0){ImageView arrow=icon(chevron);if(profile==DesignProfile.MATERIAL)arrow.setColorFilter(profile.muted);item.addView(arrow,new LinearLayout.LayoutParams(dp(metrics.chevronDp),dp(metrics.chevronDp)));}
    }
    void plain(LinearLayout parent,String name,Runnable action){
        TextView item=label(name,metrics.titleSp,profile.text);attach(parent,item,action);
        int horizontal=profile==DesignProfile.EVERCLASSIC?12:metrics.horizontalDp;
        int vertical=profile==DesignProfile.EVERCLASSIC?10:metrics.verticalDp;
        item.setPadding(dp(horizontal),dp(vertical),dp(horizontal),dp(vertical));
    }
}
