package ru.everclassic.atlas;

/** Existing handoff transforms composed with the original part crops; no recalibration.
 * Legacy positions follow the original style-id paint order. Inverse world positions
 * are withheld when overlapping source parts disagree by more than one HD pixel.
 */
final class HdMarkGeometry {
    static final String SCOPE="@hd:2026-12-03";
    private final int width,height;
    private final double zoneL,zoneT;
    private final Part[] parts;
    private static final class Part {
        final double l,t,r,b,a,c,tx,d,e,ty;
        Part(double l,double t,double r,double b,double a,double c,double tx,double d,double e,double ty){
            this.l=l;this.t=t;this.r=r;this.b=b;this.a=a;this.c=c;this.tx=tx;this.d=d;this.e=e;this.ty=ty;
        }
        boolean contains(double x,double y){return x>=l&&x<r&&y>=t&&y<b;}
        double[] forward(double x,double y){return new double[]{a*x+c*y+tx,d*x+e*y+ty};}
        double[] inverse(double x,double y){
            double det=a*e-c*d,u=x-tx,v=y-ty;
            return new double[]{(e*u-c*v)/det,(a*v-d*u)/det};
        }
    }
    private HdMarkGeometry(int width,int height,double zoneL,double zoneT,Part... parts){
        this.width=width;this.height=height;this.zoneL=zoneL;this.zoneT=zoneT;this.parts=parts;
    }
    boolean contains(double x,double y){return x>=0&&x<width&&y>=0&&y<height;}
    double[] legacyToHd(double x,double y){
        for(int i=parts.length-1;i>=0;i--){
            Part p=parts[i];if(!p.contains(x,y))continue;
            double[] v=p.forward(x,y);return contains(v[0],v[1])?v:null;
        }
        return null;
    }
    double[] worldPosition(double x,double y){
        if(!contains(x,y))return null;
        double[] chosen=null;
        for(int i=parts.length-1;i>=0;i--){
            Part p=parts[i];double[] v=p.inverse(x,y);
            if(!p.contains(v[0],v[1]))continue;
            if(chosen==null){chosen=v;continue;}
            double[] q=p.forward(chosen[0],chosen[1]);
            if(Math.hypot(q[0]-x,q[1]-y)>1.0)return null;
        }
        return chosen==null?null:new double[]{-zoneL-chosen[0],zoneT+chosen[1]};
    }
    static HdMarkGeometry forNode(String node){
        if(node==null)return null;
        switch(node){
case "antonica":return new HdMarkGeometry(4096,3081,-581.0,-1221.0,
 new Part(0.0,88.0,2213.0,2662.0,1.1573890929641142,0.0,0.0,0.0,1.157350694080687,0.0),
 new Part(1347.0,0.0,3539.0,2550.0,1.1573890929641142,0.0,-2.2737367544323206e-13,0.0,1.157350694080687,0.0));
case "commonlands":return new HdMarkGeometry(4096,2779,-1620.0,-1090.0,
 new Part(0.0,0.0,1910.0,2210.0,1.2564417177914111,0.0,0.0,0.0,1.2577189982902544,0.0),
 new Part(1360.0,0.0,3260.0,2210.0,1.2564417177914111,0.0,2.2737367544323206e-13,0.0,1.2577189982902544,0.0));
case "enchanted":return new HdMarkGeometry(4096,3203,-761.0,-1288.0,
 new Part(607.0,0.0,1927.0,1525.0,2.0910683340358767,0.0,66.51132031286602,0.0,2.100327868852459,0.0),
 new Part(0.0,1.0,1319.0,1522.0,2.092653677731127,0.0,0.0,0.0,2.105851413543721,-2.105851413543721));
case "feerrott":return new HdMarkGeometry(4096,2797,-299.0,-309.0,
 new Part(0.0,0.0,1403.0,1623.0,1.7108653499796904,0.0,0.0,0.0,1.7165669679460125,0.0),
 new Part(1020.0,0.0,2450.0,1624.0,1.6749360392741095,-0.006287551276917281,-9.707176453884585,0.012196590767885781,1.7095130482898342,-11.751356034118547));
case "rivervale":return new HdMarkGeometry(4096,3147,-108.0,-450.0,
 new Part(0.0,62.0,608.0,771.0,4.051397459165154,0.0,0.0,0.0,4.0322349479505615,38.146855130117245),
 new Part(448.0,0.0,1008.0,771.0,4.375690548770412,4.1334452001977826e-05,-320.12390283210334,0.018386679077865672,3.7011222533577017,-7.657250035589641));
case "varsoon":return new HdMarkGeometry(4096,1985,-311.0,-165.0,
 new Part(371.0,0.0,632.0,305.0,6.541453301392644,0.0,-38.19848648015068,0.0,6.495360041387784,0.0),
 new Part(169.0,0.0,424.0,305.0,6.695369849660705,0.0,-70.31673977430364,0.0,6.495360041387784,0.0),
 new Part(0.0,0.0,258.0,305.0,6.617516711873953,0.0,0.0,0.0,6.495360041387784,3.915187376725838));
default:return null;
        }
    }
}
