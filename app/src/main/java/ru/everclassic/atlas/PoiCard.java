package ru.everclassic.atlas;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class PoiCard {
    interface Favorite { boolean toggle(); }
    static final class State {
        boolean expanded; int scrollY;
        State(){this(false,0);}
        State(boolean expanded,int scrollY){this.expanded=expanded;this.scrollY=Math.max(0,scrollY);}
        State copy(){return new State(expanded,scrollY);}
    }
    static final class Model {
        final String title,category,description,coordinates,technical;
        final int icon;
        final boolean canCopy,favorite;
        Model(String title,String category,String description,String coordinates,String technical,int icon,boolean canCopy,boolean favorite){
            this.title=title;this.category=category;this.description=description;this.coordinates=coordinates;this.technical=technical;this.icon=icon;this.canCopy=canCopy;this.favorite=favorite;
        }
    }
    private final Context context;
    private final DesignProfile profile;
    private final PoiCardMetrics m;
    private final EntityRows.TextFactory text;
    private final EntityRows.Background surface,button;
    private final int closeIcon;
    PoiCard(Context context,DesignProfile profile,EntityRows.TextFactory text,EntityRows.Background surface,EntityRows.Background button,int closeIcon){
        this.context=context;this.profile=profile;this.m=PoiCardMetrics.forProfile(profile);this.text=text;this.surface=surface;this.button=button;this.closeIcon=closeIcon;
    }
    private int dp(int n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    private LinearLayout layout(int orientation){LinearLayout l=new LinearLayout(context);l.setOrientation(orientation);if(orientation==LinearLayout.HORIZONTAL)l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView label(String value,int sp,int color,boolean serif){TextView v=text.create(value==null?"":value,sp,color,serif);v.setGravity(Gravity.START);return v;}
    private TextView action(LinearLayout parent,String name,String description,Runnable run,boolean weighted){
        TextView v=text.create(name,14,profile.accent,false);button.apply(v,"button_action");v.setContentDescription(description);v.setMinHeight(dp(m.touch));v.setFocusable(true);v.setOnClickListener(w->run.run());parent.addView(v,new LinearLayout.LayoutParams(weighted?0:-1,-2,weighted?1:0));return v;
    }
    // Wrap short descriptions; retain a scrollable maximum for long cards.
    private ScrollView boundedDetails(State state){
        return new ScrollView(context){
            @Override protected void onMeasure(int widthMeasureSpec,int heightMeasureSpec){
                int limit=dp(state.expanded?m.expanded:m.compact);
                int mode=View.MeasureSpec.getMode(heightMeasureSpec);
                if(mode!=View.MeasureSpec.UNSPECIFIED)limit=Math.min(limit,View.MeasureSpec.getSize(heightMeasureSpec));
                super.onMeasure(widthMeasureSpec,View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
            }
        };
    }
    View attach(FrameLayout parent,Model model,Runnable close,Favorite favorite,Runnable task,Runnable plan,Runnable note,Runnable copy,String transitionLabel,String transitionSubtitle,int transitionIcon,Runnable transition,State state,Runnable variants,LinearLayout quests){
        LinearLayout outer=layout(LinearLayout.VERTICAL);surface.apply(outer,"frame_panel");outer.setPadding(dp(m.frame),dp(m.frame),dp(m.frame),dp(m.frame));
        LinearLayout body=layout(LinearLayout.VERTICAL);surface.apply(body,"surface_panel");body.setPadding(dp(m.horizontal),dp(m.vertical),dp(m.horizontal),dp(m.vertical));outer.addView(body,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout header=layout(LinearLayout.HORIZONTAL);body.addView(header);if(model.icon!=0){ImageView icon=new ImageView(context);icon.setImageResource(model.icon);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);header.addView(icon,new LinearLayout.LayoutParams(dp(m.icon),dp(m.icon)));}
        LinearLayout labels=layout(LinearLayout.VERTICAL);labels.setPadding(dp(m.gap),0,0,0);labels.addView(label(model.title,m.title,profile.accent,true));labels.addView(label(model.category,m.subtitle,profile.muted,false));header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        ImageView x=new ImageView(context);x.setImageResource(closeIcon);x.setContentDescription("Закрыть карточку");x.setPadding(dp(12),dp(12),dp(12),dp(12));x.setFocusable(true);x.setOnClickListener(v->close.run());header.addView(x,new LinearLayout.LayoutParams(dp(m.touch),dp(m.touch)));
        ScrollView scroll=boundedDetails(state);LinearLayout details=layout(LinearLayout.VERTICAL);scroll.addView(details);String description=PoiCardText.description(model.title,model.description,model.technical);TextView desc=label(description,14,profile.text,false);desc.setVisibility(description.isEmpty()?View.GONE:View.VISIBLE);desc.setMaxLines(state.expanded?Integer.MAX_VALUE:3);details.addView(desc);details.addView(label(model.coordinates,m.subtitle,profile.muted,false));TextView technical=label(model.technical,m.subtitle,profile.muted,false);technical.setVisibility(state.expanded?View.VISIBLE:View.GONE);details.addView(technical);if(quests!=null){quests.setVisibility(state.expanded?View.VISIBLE:View.GONE);details.addView(quests);}body.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        final int initialScroll=state.scrollY;scroll.setOnScrollChangeListener((v,scrollX,scrollY,oldX,oldY)->state.scrollY=scrollY);if(initialScroll>0)scroll.post(()->scroll.scrollTo(0,initialScroll));
        TextView expand=action(body,state.expanded?"Свернуть":"Подробнее",state.expanded?"Свернуть":"Подробнее",()->{},false);expand.setOnClickListener(v->{boolean open=!state.expanded;state.expanded=open;technical.setVisibility(open?View.VISIBLE:View.GONE);if(quests!=null)quests.setVisibility(open?View.VISIBLE:View.GONE);desc.setMaxLines(open?Integer.MAX_VALUE:3);scroll.requestLayout();expand.setText(open?"Свернуть":"Подробнее");expand.setContentDescription(open?"Свернуть":"Подробнее");});
        LinearLayout actions=layout(LinearLayout.HORIZONTAL);body.addView(actions);TextView star=action(actions,model.favorite?"★":"☆","Избранное",()->{},true);star.setOnClickListener(v->star.setText(favorite.toggle()?"★":"☆"));action(actions,"Задача","Задача",task,true);if(plan!=null)action(actions,"План","Добавить в план",plan,true);if(note!=null)action(actions,"Заметка","Создать заметку",note,true);
        if(transition!=null){
            LinearLayout link=layout(LinearLayout.HORIZONTAL);button.apply(link,"button_action");link.setMinimumHeight(dp(m.touch));link.setPadding(dp(m.gap),dp(4),dp(m.gap),dp(4));
            if(transitionIcon!=0){ImageView icon=new ImageView(context);icon.setImageResource(transitionIcon);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);link.addView(icon,new LinearLayout.LayoutParams(dp(24),dp(24)));}
            LinearLayout names=layout(LinearLayout.VERTICAL);names.setPadding(dp(m.gap),0,0,0);names.addView(label(transitionLabel,14,profile.accent,false));names.addView(label(transitionSubtitle,m.subtitle,profile.text,false));link.addView(names,new LinearLayout.LayoutParams(0,-2,1));
            link.setContentDescription(transitionLabel+". "+transitionSubtitle);link.setFocusable(true);link.setOnClickListener(v->transition.run());body.addView(link,new LinearLayout.LayoutParams(-1,-2));
        }
        if(variants!=null)action(body,"Исходные записи","Исходные записи объекта",variants,false);
        if(model.canCopy)action(body,"Копировать координаты","Копировать координаты",copy,false);
        boolean wide=context.getResources().getConfiguration().screenWidthDp>=600;FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(wide?dp(m.wide):-1,-2,wide?Gravity.RIGHT|Gravity.CENTER_VERTICAL:Gravity.BOTTOM);pos.setMargins(dp(m.edge),dp(m.edge),dp(m.edge),dp(m.edge));parent.addView(outer,pos);return outer;
    }
}
