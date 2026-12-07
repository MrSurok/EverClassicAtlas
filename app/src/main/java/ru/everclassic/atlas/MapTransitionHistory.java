package ru.everclassic.atlas;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

final class MapTransitionHistory {
    static final class Step {
        final String fromNode,fromMap,toNode,toMap;
        final MapViewport viewport;
        final String cardId,revealedId;
        final boolean expanded,fullscreen;
        final int cardScroll;
        final List<String> hidden;
        Step(String fn,String fm,String tn,String tm,MapViewport v){this(fn,fm,tn,tm,v,null,false,0,false,null,null);}
        Step(String fn,String fm,String tn,String tm,MapViewport v,String cardId,boolean expanded,int cardScroll,boolean fullscreen,Collection<String> hidden,String revealedId){
            fromNode=fn;fromMap=fm;toNode=tn;toMap=tm;viewport=v;this.cardId=cardId;this.expanded=expanded;this.cardScroll=Math.max(0,cardScroll);this.fullscreen=fullscreen;this.hidden=hidden==null?null:Collections.unmodifiableList(new ArrayList<>(hidden));this.revealedId=revealedId;
        }
        boolean endsAt(String n,String m){return toNode.equals(n)&&toMap.equals(m);}
    }
    private final ArrayList<Step> steps=new ArrayList<>();
    void clear(){steps.clear();}
    void retainAt(String n,String m){if(!steps.isEmpty()&&!steps.get(steps.size()-1).endsAt(n,m))clear();}
    // A floor change stays inside the current map visit. Preserve the incoming
    // location transition, but retarget it to the currently displayed floor.
    void changeFloor(String node,String fromMap,String toMap){
        retainAt(node,fromMap);
        if(steps.isEmpty()||fromMap.equals(toMap))return;
        int i=steps.size()-1;
        Step s=steps.get(i);
        steps.set(i,new Step(s.fromNode,s.fromMap,node,toMap,s.viewport,s.cardId,s.expanded,s.cardScroll,s.fullscreen,s.hidden,s.revealedId));
    }
    void push(String fn,String fm,String tn,String tm,MapViewport v){push(new Step(fn,fm,tn,tm,v));}
    void push(Step step){retainAt(step.fromNode,step.fromMap);if(steps.size()>=64)steps.remove(0);steps.add(step);}
    Step back(String n,String m){retainAt(n,m);return steps.isEmpty()?null:steps.remove(steps.size()-1);}
    ArrayList<Step> snapshot(){return new ArrayList<>(steps);}
    void restore(ArrayList<Step> saved,String node,String map){
        clear();if(saved==null||saved.size()>64)return;
        for(Step s:saved){
            if(s==null||empty(s.fromNode)||empty(s.fromMap)||empty(s.toNode)||empty(s.toMap)||(s.fromNode.equals(s.toNode)&&s.fromMap.equals(s.toMap))){clear();return;}
            if(!steps.isEmpty()&&!steps.get(steps.size()-1).endsAt(s.fromNode,s.fromMap)){clear();return;}
            steps.add(s);
        }
        retainAt(node,map);
    }
    private static boolean empty(String value){return value==null||value.isEmpty();}
}
