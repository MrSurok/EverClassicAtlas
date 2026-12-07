package ru.everclassic.atlas;

import java.util.*;

/** Pure state machine. Completion is explicit; stale resource callbacks never commit. */
public final class MapHierarchyController {
    public static final double ENTER=1.30, EXIT=0.70;
    static final double MAX_ARTWORK_ZOOM=64;
    public static final class State {
        public final String map;public final double z,u,v;public final boolean hierarchy;
        State(String map,double z,double u,double v,boolean hierarchy){this.map=map;this.z=z;this.u=u;this.v=v;this.hierarchy=hierarchy;}
    }
    public static final class Request {
        public final long token;public final String target;public final boolean up;
        private final State parent;
        private State lastViewport;
        Request(long token,String target,boolean up,State parent){this.token=token;this.target=target;this.up=up;this.parent=parent;}
    }
    private final MapHierarchyRegistry registry;
    private final Deque<State> parents=new ArrayDeque<>(),travel=new ArrayDeque<>();
    private State state;private Request pending;private long serial;private Long consumed;
    public MapHierarchyController(MapHierarchyRegistry registry){this.registry=Objects.requireNonNull(registry);open(registry.root,registry.enabled);}
    public State state(){return state;}
    public Request pending(){return pending;}
    void move(double u,double v){
        if(pending==null&&MapHierarchyRegistry.uv(u)&&MapHierarchyRegistry.uv(v))
            state=new State(state.map,state.z,u,v,state.hierarchy);
    }
    List<State> path(){
        ArrayList<State> path=new ArrayList<>(parents);
        Collections.reverse(path);
        path.add(state);
        return path;
    }
    boolean restore(List<State> path,Set<String> available){
        if(!registry.enabled||path.isEmpty()||!registry.root.equals(path.get(0).map))return false;
        String previous=null;
        for(State entry:path){
            if(!available.contains(entry.map)||!MapHierarchyRegistry.uv(entry.u)||!MapHierarchyRegistry.uv(entry.v)
                    ||!(entry.z>=(previous==null?1:EXIT)&&entry.z<=MAX_ARTWORK_ZOOM)
                    ||previous!=null&&!registry.enabledLink(previous,entry.map))return false;
            previous=entry.map;
        }
        open(registry.root,true);
        for(int i=0;i<path.size()-1;i++)parents.push(path.get(i));
        state=path.get(path.size()-1);
        return true;
    }
    public void cancel(){pending=null;serial++;}
    public void open(String map,boolean hierarchy){if(map==null||map.isEmpty()||hierarchy&&!registry.contains(map))throw new IllegalArgumentException("map");cancel();parents.clear();travel.clear();consumed=null;state=new State(map,1,.5,.5,hierarchy&&registry.enabled);}
    private Request begin(String target,boolean up,long gesture){consumed=gesture;pending=new Request(++serial,target,up,state);return pending;}
    private static double clamp(double z,double lo,double hi){return Math.max(lo,Math.min(hi,z));}
    public Request request(double z,double focusU,double focusV,double centerU,double centerV,long gesture,boolean user,Set<String> available){
        if(!user||pending!=null||Objects.equals(consumed,gesture)||Double.isNaN(z)||Double.isInfinite(z)||z<=0||!MapHierarchyRegistry.uv(centerU)||!MapHierarchyRegistry.uv(centerV))return null;
        if(!state.hierarchy){state=new State(state.map,clamp(z,1,16),centerU,centerV,false);return null;}
        double lower=parents.isEmpty()?1:EXIT;
        state=new State(state.map,clamp(z,lower,ENTER),centerU,centerV,true);
        if(z<=EXIT&&!parents.isEmpty()&&available.contains(parents.peek().map))return begin(parents.peek().map,true,gesture);
        if(z>ENTER){String target=registry.select(state.map,focusU,focusV,available);if(target!=null)return begin(target,false,gesture);}
        return null;
    }
    Request resizeArtwork(double requested,double focusU,double focusV,double centerU,double centerV,
                          double viewWidth,double viewHeight,boolean zoomIn,long gesture,Set<String> available){
        if(!state.hierarchy||pending!=null||Objects.equals(consumed,gesture)
                ||!(requested>0&&requested<Double.POSITIVE_INFINITY)
                ||!MapHierarchyRegistry.uv(centerU)||!MapHierarchyRegistry.uv(centerV))return null;
        State previous=state;
        state=new State(state.map,clamp(requested,1,MAX_ARTWORK_ZOOM),centerU,centerV,true);
        if(requested<1&&!parents.isEmpty()&&available.contains(parents.peek().map))
            return begin(parents.peek().map,true,gesture);
        if(!zoomIn)return null;
        String target=registry.selectVisible(state.map,focusU,focusV,viewWidth,viewHeight,available);
        if(target==null)return null;
        Request request=begin(target,false,gesture);
        request.lastViewport=previous;
        return request;
    }
    Request selectLabel(String target,long gesture,Set<String> available){
        if(!state.hierarchy||pending!=null||!available.contains(target)||!registry.enabledLink(state.map,target))return null;
        Request request=begin(target,false,gesture);
        request.lastViewport=state;
        return request;
    }
    void positionArtwork(double zoom,double u,double v){
        if(pending==null&&MapHierarchyRegistry.uv(u)&&MapHierarchyRegistry.uv(v))
            state=new State(state.map,clamp(zoom,1,MAX_ARTWORK_ZOOM),u,v,state.hierarchy);
    }
    public boolean finish(long token,boolean success,Set<String> available){
        if(pending==null||pending.token!=token)return false;Request r=pending;pending=null;
        if(!success||!available.contains(r.target))return false;
        if(r.up){if(parents.isEmpty()||!parents.peek().map.equals(r.target))return false;state=parents.pop();}
        else{parents.push(r.lastViewport!=null?r.lastViewport:new State(r.parent.map,1.25,r.parent.u,r.parent.v,true));state=new State(r.target,1,.5,.5,true);}
        return true;
    }
    public boolean floor(String target,Set<String> available){if(pending!=null||!available.contains(target))return false;state=new State(target,1,.5,.5,state.hierarchy);return true;}
    public boolean zone(String target,Set<String> available){if(pending!=null||!available.contains(target))return false;travel.push(state);state=new State(target,1,.5,.5,false);return true;}
    public Request back(long gesture,Set<String> available){
        if(pending!=null){cancel();return null;}
        if(!travel.isEmpty()){if(available.contains(travel.peek().map))state=travel.pop();return null;}
        if(state.hierarchy&&!parents.isEmpty()&&available.contains(parents.peek().map))return begin(parents.peek().map,true,gesture);
        return null;
    }
}
