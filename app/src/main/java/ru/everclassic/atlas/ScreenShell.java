package ru.everclassic.atlas;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Presentation-only shell; callers supply the actual screen content and actions. */
final class ScreenShell {
    interface Surface { void apply(View view, String name); }
    final FrameLayout root;
    final LinearLayout body, header, content;
    final ScrollView scroll;
    final DesignRegistry.Entry spec;
    private final Context context;
    ScreenShell(Context context, DesignProfile profile, Surface surface) {
        this.context=context; spec=DesignRegistry.entry(profile);
        root=new FrameLayout(context); surface.apply(root,"surface_window");
        if(spec.textured){ View frame=new View(context); surface.apply(frame,"frame_window"); root.addView(frame,new FrameLayout.LayoutParams(-1,-1)); }
        body=column(); body.setPadding(dp(spec.shellInset),dp(spec.shellTop),dp(spec.shellInset),dp(spec.shellInset));
        root.addView(body,new FrameLayout.LayoutParams(-1,-1));
        header=new LinearLayout(context);header.setOrientation(LinearLayout.HORIZONTAL);header.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(header,new LinearLayout.LayoutParams(-1,dp(spec.headerHeight)));
        scroll=new ScrollView(context);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content=column();content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(spec.contentInset),dp(spec.contentVertical),dp(spec.contentInset),dp(spec.contentVertical));
        scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
    }
    void action(View view){header.addView(view,new LinearLayout.LayoutParams(dp(48),dp(spec.headerHeight)));}
    void title(View view){header.addView(view,new LinearLayout.LayoutParams(0,-1,1));}
    void ornament(View view){if(spec.ornament)root.addView(view,new FrameLayout.LayoutParams(dp(96),dp(21),Gravity.TOP|Gravity.CENTER_HORIZONTAL));}
    void navigation(View view){body.addView(view,new LinearLayout.LayoutParams(-1,dp(spec.profile.navHeightDp)));}
    private LinearLayout column(){LinearLayout l=new LinearLayout(context);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private int dp(int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
}
