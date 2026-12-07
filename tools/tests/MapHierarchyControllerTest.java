package ru.everclassic.atlas;
import java.util.*;
public final class MapHierarchyControllerTest {
 static int count;static void check(boolean ok){count++;if(!ok)throw new AssertionError("case "+count);}
 static MapHierarchyRegistry.Ring ring(double... v){return new MapHierarchyRegistry.Ring(v);}
 static MapHierarchyRegistry.Region region(){return new MapHierarchyRegistry.Region(ring(0,0,1,0,1,1,0,1),Arrays.asList(ring(.4,.4,.6,.4,.6,.6,.4,.6)));}
 static MapHierarchyRegistry registry(boolean on){
 return new MapHierarchyRegistry("world",on,Arrays.asList(new MapHierarchyRegistry.Node("world",0),new MapHierarchyRegistry.Node("qeynos",1),new MapHierarchyRegistry.Node("antonica",2)),Arrays.asList(new MapHierarchyRegistry.Link("world","qeynos",true,10,Arrays.asList(region())),new MapHierarchyRegistry.Link("qeynos","antonica",true,10,Arrays.asList(region()))));}
 static MapHierarchyController.Request zoom(MapHierarchyController c,double z,double u,long g,Set<String>a){return c.request(z,u,u,.2,.3,g,true,a);}
 public static void main(String[] args){
 Set<String>a=new HashSet<>(Arrays.asList("world","qeynos","antonica","floor","other"));
 MapHierarchyController c=new MapHierarchyController(registry(true));
 check(!MapHierarchyRegistry.FEATURE_ENABLED);
 check(zoom(c,1.3,.2,1,a)==null);check(zoom(c,1.31,.5,2,a)==null);
 check(zoom(c,1.31,.4,3,a)==null);check(zoom(c,1.31,-.1,4,a)==null);
 check(c.request(2,.2,.2,.2,.3,5,false,a)==null);
 MapHierarchyController.Request r=zoom(c,1.31,.2,6,a);check(r!=null&&r.target.equals("qeynos"));check(c.state().map.equals("world"));check(zoom(c,2,.2,7,a)==null);check(!c.finish(r.token+1,true,a));check(c.finish(r.token,true,a));check(c.state().map.equals("qeynos")&&c.state().z==1);
 check(zoom(c,2,.2,6,a)==null);r=zoom(c,2,.2,8,a);check(r!=null);check(c.finish(r.token,true,a));check(c.state().map.equals("antonica"));check(zoom(c,10,.2,9,a)==null&&c.state().z==1.3);
 check(c.zone("other",a));check(!c.state().hierarchy);check(zoom(c,12,.2,10,a)==null&&c.state().z==12);c.back(11,a);check(c.state().map.equals("antonica")&&c.state().hierarchy);
 check(c.floor("floor",a));r=zoom(c,.7,.2,12,a);check(r!=null&&r.up);check(c.finish(r.token,true,a));check(c.state().map.equals("qeynos")&&c.state().z==1.25&&c.state().u==.2);
 r=c.back(13,a);check(r!=null);c.cancel();check(!c.finish(r.token,true,a)&&c.state().map.equals("qeynos"));r=c.back(14,a);check(!c.finish(r.token,false,a));r=c.back(15,a);check(c.finish(r.token,true,a));check(zoom(c,.1,.2,16,a)==null&&c.state().z==1);
 a.remove("qeynos");check(zoom(c,2,.2,17,a)==null);a.add("qeynos");r=zoom(c,2,.2,18,a);a.remove("qeynos");check(!c.finish(r.token,true,a)&&c.state().map.equals("world"));
 c=new MapHierarchyController(registry(false));check(zoom(c,2,.2,19,a)==null&&c.state().z==2);
 System.out.println("Map hierarchy core: "+count+" checks PASS");
 }
}
