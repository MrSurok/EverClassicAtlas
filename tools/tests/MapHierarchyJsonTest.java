package ru.everclassic.atlas;
import java.io.*;
public final class MapHierarchyJsonTest {
 public static void main(String[] args)throws Exception{
  MapHierarchyJson.Resources never=new MapHierarchyJson.Resources(){
   public boolean artwork(String p,String h,int w,int t){throw new AssertionError("disabled artwork probe");}
   public boolean game(String n,String m){throw new AssertionError("disabled game probe");}
  };
  try(InputStream in=new FileInputStream(args[0])){
   MapHierarchyJson.Loaded x=MapHierarchyJson.load(in,never);
   if(x.registry.enabled||!x.available.isEmpty()||x.descriptors.size()!=75||!x.registry.root.equals("norrath_world"))throw new AssertionError("registry");
   if(!x.registry.contains("game:antonica:antonica_0")||x.registry.select("norrath_world",.25,.4,x.descriptors.keySet())!=null)throw new AssertionError("disabled pilot");
   if(x.descriptors.get("zek").has("asset_path")||
      !"orcishwastes".equals(x.descriptors.get("zek").getString("map_id")))throw new AssertionError("Zek working map");
  }
  try(InputStream in=new FileInputStream(args[0])){
   MapHierarchyJson.Loaded pilot=MapHierarchyJson.load(in,new MapHierarchyJson.Resources(){
    public boolean artwork(String p,String h,int w,int t)throws Exception{
     if(args.length<2)return true;
     java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
     try(InputStream asset=new FileInputStream(new File(args[1],p))){
      byte[] bytes=new byte[32768];
      for(int n;(n=asset.read(bytes))!=-1;)digest.update(bytes,0,n);
     }
     StringBuilder actual=new StringBuilder();
     for(byte value:digest.digest())actual.append(String.format(java.util.Locale.ROOT,"%02x",value&255));
     return h.equals(actual.toString());
    }
    public boolean game(String n,String m){return true;}
   },true);
   if(!pilot.registry.enabled||pilot.available.size()!=72)throw new AssertionError("bounded pilot");
   if(pilot.registry.children("norrath_world").size()!=14)throw new AssertionError("world destinations");
   for(MapHierarchyRegistry.Link link:pilot.registry.children("norrath_world"))
    if(!link.enabled||!pilot.available.contains(link.target))throw new AssertionError("Missing world destination: "+link.target);
   MapHierarchyController zek=new MapHierarchyController(pilot.registry);
   MapHierarchyController.Request zekRequest=zek.resizeArtwork(12,.366,.3,.366,.3,.04,.04,true,31,pilot.available);
   if(zekRequest==null||!"zek".equals(zekRequest.target)||!zek.finish(zekRequest.token,true,pilot.available)
      ||zek.path().size()!=2||!"game_map".equals(pilot.descriptors.get(zek.state().map).getString("type")))
    throw new AssertionError("Zek zoom opens the working map directly");
   int regionalDestinations=0;
   for(MapHierarchyRegistry.Link region:pilot.registry.children("norrath_world")){
    if("zek".equals(region.target))continue;
    int enabled=0;
    for(MapHierarchyRegistry.Link link:pilot.registry.children(region.target)){
     if(!link.enabled)continue;
     enabled++;
     if(!pilot.descriptors.get(link.target).optBoolean("pilot_regional"))continue;
     regionalDestinations++;
     if(pilot.descriptors.get(link.target).optString("title_ru").isEmpty()
        ||pilot.descriptors.get(link.target).optString("title_en").isEmpty()
        ||!pilot.available.contains(link.target))throw new AssertionError("regional target metadata: "+link.target);
     MapHierarchyController trial=new MapHierarchyController(pilot.registry);
     MapHierarchyController.Request parent=trial.selectLabel(region.target,101,pilot.available);
     if(parent==null||!trial.finish(parent.token,true,pilot.available))
      throw new AssertionError("open artwork: "+region.target);
     MapHierarchyController.Request label=trial.selectLabel(link.target,102,pilot.available);
     if(label==null||!trial.finish(label.token,true,pilot.available))
      throw new AssertionError("open regional label: "+link.target);
     boolean zoomReachable=false;
     for(MapHierarchyRegistry.Region polygon:link.regions){
      double[] b=polygon.outer.bounds();
      double[] anchor=polygon.labelAnchor();
      if(!polygon.hit(anchor[0],anchor[1]))throw new AssertionError("regional caption outside zone: "+link.target);
      for(int y=0;y<16&&!zoomReachable;y++)for(int x=0;x<16&&!zoomReachable;x++){
       double u=b[0]+(b[2]-b[0])*(x+.5)/16,v=b[1]+(b[3]-b[1])*(y+.5)/16;
       zoomReachable=link.target.equals(pilot.registry.selectVisible(region.target,u,v,.01,.01,pilot.available));
      }
     }
     if(!zoomReachable)throw new AssertionError("unreachable zoom target: "+link.target);
    }
    if(enabled==0)throw new AssertionError("empty artwork: "+region.target);
   }
   if(regionalDestinations!=25)throw new AssertionError("regional destination count");
   if(pilot.registry.enabledLink("freeport_region","game:neriak:neriak"))
    throw new AssertionError("unregistered Neriak entrance");
   if(!"qeynos_region".equals(pilot.registry.select("norrath_world",.25,.36,pilot.available)))throw new AssertionError("world to region");
   if(pilot.registry.enabledLink("qeynos_region","game:qeynos:qeynos"))throw new AssertionError("city overview must not open");
   if(!"game:antonica:antonica_0".equals(pilot.registry.select("qeynos_region",.439,.229,pilot.available)))throw new AssertionError("region to Antonica");
   if(!"game:steppes:steppes".equals(pilot.registry.select("qeynos_region",.766,.682,pilot.available)))throw new AssertionError("region to Steppes");
   MapHierarchyController first=new MapHierarchyController(pilot.registry);
   MapHierarchyController.Request enter=first.request(1.31,.25,.36,.48,.52,1,true,pilot.available);
   if(enter==null||!first.finish(enter.token,true,pilot.available))throw new AssertionError("enter region");
   first.move(.51,.49);
   MapHierarchyController restored=new MapHierarchyController(pilot.registry);
   if(!restored.restore(first.path(),pilot.available)||restored.state().u!=.51)throw new AssertionError("restore center");
   MapHierarchyController.Request back=restored.request(.70,.5,.5,.5,.5,2,true,pilot.available);
   if(back==null||!restored.finish(back.token,true,pilot.available)||restored.state().u!=.48||restored.state().z!=1.25)
    throw new AssertionError("return to parent viewport");
   if(!"freeport_region".equals(pilot.registry.select("norrath_world",.66,.45,pilot.available)))throw new AssertionError("world to Freeport");
   if(!"qeynos_region".equals(pilot.registry.selectVisible("norrath_world",.25,.36,.35,.35,pilot.available))
      ||pilot.registry.selectVisible("norrath_world",.25,.36,.40,.35,pilot.available)!=null
      ||pilot.registry.selectVisible("norrath_world",.25,.36,.35,.45,pilot.available)!=null
      ||pilot.registry.selectVisible("norrath_world",.50,.50,.15,.15,pilot.available)!=null)
    throw new AssertionError("70 percent on both axes at pinch focus");
   MapHierarchyController taps=new MapHierarchyController(pilot.registry);
   MapHierarchyController.Request tap=taps.selectLabel("freeport_region",10,pilot.available);
   if(tap==null||!taps.finish(tap.token,true,pilot.available)||taps.selectLabel("game:freeport:freeport",11,pilot.available)!=null)
    throw new AssertionError("label opens available destination only");
   MapHierarchyController.Request district=taps.selectLabel("game:fprt_west:fprt_west",12,pilot.available);
   if(district==null||!taps.finish(district.token,true,pilot.available))
    throw new AssertionError("district label opens its working map");
   if(!"game:qey_village03:qey_village03".equals(
         pilot.registry.selectVisible("qeynos_region",.059031,.205557,.01,.01,pilot.available)))
    throw new AssertionError("pinch chooses nearest district anchor in overlapping source boxes");
   MapHierarchyController sized=new MapHierarchyController(pilot.registry);
   if(sized.resizeArtwork(1.7,.25,.36,.25,.36,.50,.40,true,1,pilot.available)!=null)
    throw new AssertionError("area smaller than viewport must not open");
   if(sized.resizeArtwork(4,.25,.36,.25,.36,.15,.15,false,2,pilot.available)!=null)
    throw new AssertionError("pan or resize must not open a level");
   MapHierarchyController.Request next=sized.resizeArtwork(5,.25,.36,.25,.36,.15,.15,true,3,pilot.available);
   if(next==null||!sized.finish(next.token,true,pilot.available)||!"qeynos_region".equals(sized.state().map))
    throw new AssertionError("viewport sized transition");
   MapHierarchyController.Request up=sized.resizeArtwork(.98,.5,.5,.5,.5,.8,.8,false,4,pilot.available);
   if(up==null||!sized.finish(up.token,true,pilot.available)||sized.state().z!=4)
    throw new AssertionError("return to exact parent zoom");
  }
  System.out.println("Actual 75-map runtime registry parsed; production gate PASS");
 }
}
