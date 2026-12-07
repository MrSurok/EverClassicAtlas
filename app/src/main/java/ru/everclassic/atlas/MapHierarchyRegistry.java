package ru.everclassic.atlas;

import java.util.*;

/** Runtime hierarchy model. Independent of Android, renderer and SQL. */
public final class MapHierarchyRegistry {
    public static final boolean FEATURE_ENABLED = false;
    static final double VIEWPORT_COVERAGE = .70;
    public static final class Node {
        public final String id; public final int lod;
        public Node(String id,int lod){if(id==null||id.isEmpty()||lod<0||lod>2)throw new IllegalArgumentException("node");this.id=id;this.lod=lod;}
    }
    static boolean uv(double x){return !Double.isNaN(x)&&!Double.isInfinite(x)&&x>=0&&x<=1;}
    public static final class Ring {
        private final double[] xy;
        final double area;
        public Ring(double... values){
            if(values.length<6||values.length%2!=0)throw new IllegalArgumentException("ring");
            xy=values.clone();for(double v:xy)if(!uv(v))throw new IllegalArgumentException("UV");
            double a=0;for(int i=0;i<xy.length;i+=2){int j=(i+2)%xy.length;a+=xy[i]*xy[j+1]-xy[j]*xy[i+1];}
            area=Math.abs(a)/2;if(area<=1e-12)throw new IllegalArgumentException("degenerate ring");
        }
        double[] bounds(){
            double left=1,top=1,right=0,bottom=0;
            for(int i=0;i<xy.length;i+=2){
                left=Math.min(left,xy[i]);top=Math.min(top,xy[i+1]);
                right=Math.max(right,xy[i]);bottom=Math.max(bottom,xy[i+1]);
            }
            return new double[]{left,top,right,bottom};
        }
        boolean contains(double x,double y){
            boolean hit=false;
            for(int i=0;i<xy.length;i+=2){int j=(i+2)%xy.length;double a=xy[i],b=xy[i+1],c=xy[j],d=xy[j+1];
                if(Math.abs((x-a)*(d-b)-(y-b)*(c-a))<1e-10&&x>=Math.min(a,c)-1e-10&&x<=Math.max(a,c)+1e-10&&y>=Math.min(b,d)-1e-10&&y<=Math.max(b,d)+1e-10)return true;
                if((b>y)!=(d>y)&&x<(c-a)*(y-b)/(d-b)+a)hit=!hit;
            }return hit;
        }
    }
    public static final class Region {
        final Ring outer; final List<Ring> holes; final double area;
        public Region(Ring outer,List<Ring> holes){this.outer=Objects.requireNonNull(outer);this.holes=Collections.unmodifiableList(new ArrayList<>(holes));double a=outer.area;for(Ring h:holes)a-=h.area;if(a<=0)throw new IllegalArgumentException("holes");area=a;}
        boolean hit(double x,double y){if(!outer.contains(x,y))return false;for(Ring h:holes)if(h.contains(x,y))return false;return true;}
        double[] labelAnchor(){
            double[] bounds=outer.bounds();
            double cx=(bounds[0]+bounds[2])*.5,cy=(bounds[1]+bounds[3])*.5;
            if(hit(cx,cy))return new double[]{cx,cy};
            double x=outer.xy[0],y=outer.xy[1],best=Double.POSITIVE_INFINITY;
            for(int row=0;row<12;row++)for(int col=0;col<12;col++){
                double u=bounds[0]+(bounds[2]-bounds[0])*(col+.5)/12;
                double v=bounds[1]+(bounds[3]-bounds[1])*(row+.5)/12;
                double distance=(u-cx)*(u-cx)+(v-cy)*(v-cy);
                if(distance<best&&hit(u,v)){best=distance;x=u;y=v;}
            }
            return new double[]{x,y};
        }
    }
    public static final class Link {
        public final String parent,target; public final boolean enabled; public final int priority;
        final List<Region> regions; final double area;
        final double[] anchor;
        final String districtOf;
        public Link(String parent,String target,boolean enabled,int priority,List<Region> regions){
            this(parent,target,enabled,priority,regions,null,null);
        }
        Link(String parent,String target,boolean enabled,int priority,List<Region> regions,double[] anchor,String districtOf){
            this.anchor=anchor;
            this.districtOf=districtOf;
            this.parent=parent;this.target=target;this.enabled=enabled;this.priority=priority;this.regions=Collections.unmodifiableList(new ArrayList<>(regions));
            double a=0;for(Region r:regions)a+=r.area;area=a;if(enabled&&regions.isEmpty())throw new IllegalArgumentException("empty enabled region");
        }
        boolean hit(double x,double y){for(Region r:regions)if(r.hit(x,y))return true;return false;}
    }
    public final String root; public final boolean enabled;
    private final Map<String,Node> nodes;private final List<Link> links;
    public MapHierarchyRegistry(String root,boolean enabled,List<Node> nodes,List<Link> links){
        this.root=root;this.enabled=enabled;Map<String,Node> m=new HashMap<>();
        for(Node n:nodes)if(m.put(n.id,n)!=null)throw new IllegalArgumentException("duplicate node");
        if(!m.containsKey(root)||m.get(root).lod!=0)throw new IllegalArgumentException("root");
        Set<String> incoming=new HashSet<>();
        for(Link l:links){Node a=m.get(l.parent),b=m.get(l.target);if(a==null||b==null||b.lod!=a.lod+1||!incoming.add(l.target))throw new IllegalArgumentException("invalid tree");}
        if(incoming.size()!=m.size()-1||incoming.contains(root))throw new IllegalArgumentException("orphan");
        this.nodes=Collections.unmodifiableMap(m);this.links=Collections.unmodifiableList(new ArrayList<>(links));
    }
    public boolean contains(String id){return nodes.containsKey(id);}
    boolean enabledLink(String parent,String target){
        for(Link link:links)if(link.enabled&&link.parent.equals(parent)&&link.target.equals(target))return true;
        return false;
    }
    List<Link> children(String parent){
        List<Link> result=new ArrayList<>();
        for(Link link:links)if(link.parent.equals(parent)&&!link.regions.isEmpty())result.add(link);
        return result;
    }

    static boolean fills(double[] bounds,double viewWidth,double viewHeight){
        return bounds[2]-bounds[0]+1e-9>=VIEWPORT_COVERAGE*viewWidth
                &&bounds[3]-bounds[1]+1e-9>=VIEWPORT_COVERAGE*viewHeight;
    }

    static double distance(Link link,double u,double v){
        double x=link.anchor[0]-u,y=link.anchor[1]-v;
        return x*x+y*y;
    }

    String selectVisible(String parent,double focusU,double focusV,
                         double viewWidth,double viewHeight,Set<String> available){
        if(!enabled)return null;
        List<Link> children=children(parent);
        Link best=null;
        Link district=null;
        for(Link link:children){
            if(!link.enabled||!available.contains(link.target))continue;
            for(Region region:link.regions){
                if(!region.hit(focusU,focusV))continue;
                if(link.districtOf!=null){
                    if(!groupFills(children,link.districtOf,viewWidth,viewHeight))continue;
                    int proximity=district==null?-1:Double.compare(distance(link,focusU,focusV),distance(district,focusU,focusV));
                    if(proximity<0||proximity==0&&better(link,district))district=link;
                }else if(fills(region.outer.bounds(),viewWidth,viewHeight)&&better(link,best))best=link;
            }
        }
        if(district!=null){
            for(Region region:district.regions)if(region.hit(focusU,focusV)&&fills(region.outer.bounds(),viewWidth,viewHeight))return district.target;
            return null;
        }
        return best==null?null:best.target;
    }

    static boolean groupFills(List<Link> children,String target,double viewWidth,double viewHeight){
        for(Link link:children)if(link.target.equals(target))
            for(Region region:link.regions)if(fills(region.outer.bounds(),viewWidth,viewHeight))return true;
        return false;
    }

    private static boolean better(Link link,Link best){
        return best==null||link.priority>best.priority||link.priority==best.priority
                &&(link.area<best.area||link.area==best.area&&link.target.compareTo(best.target)<0);
    }

    public String select(String parent,double u,double v,Set<String> available){
        if(!enabled||!uv(u)||!uv(v))return null;Link best=null;
        for(Link l:links)if(l.enabled&&l.parent.equals(parent)&&available.contains(l.target)&&l.hit(u,v)){
            if(better(l,best))best=l;
        }return best==null?null:best.target;
    }
}
