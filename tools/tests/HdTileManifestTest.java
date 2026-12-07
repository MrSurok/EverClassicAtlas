package ru.everclassic.atlas;
import java.util.*;
public final class HdTileManifestTest {
    static int checks;
    static final String HASH=String.join("",Collections.nCopies(64,"a"));
    static Map<String,Object> obj(Object... pairs){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<pairs.length;i+=2)m.put((String)pairs[i],pairs[i+1]);return m;}
    static Map<String,Object> fixture(){
        List<Object> levels=new ArrayList<>();
        for(int i=0;i<2;i++){int d=2-i,w=(513+d-1)/d,h=(517+d-1)/d;List<Object> tiles=new ArrayList<>();
            for(int y=0;y<(h+511)/512;y++)for(int x=0;x<(w+511)/512;x++)tiles.add(obj("x",x,"y",y,"width",Math.min(512,w-x*512),"height",Math.min(512,h-y*512),"path",i+"/"+x+"_"+y+".png","sha256",HASH));
            levels.add(obj("width",w,"height",h,"scaleDivisor",d,"tiles",tiles));}
        return obj("schemaVersion",1,"nodeId","n","mapId","m","attribution","Автор","sourceRevision","r","calibrationRef","c","status","experimental","sourceSha256",HASH,"rasterWidth",513,"rasterHeight",517,"tileSize",512,"logicalBounds",Arrays.asList(-10,-20,503,497),"levels",levels);
    }
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    static void reject(Map<String,Object> m,boolean approved,String name){try{new HdTileManifest(m,approved);throw new AssertionError(name);}catch(IllegalArgumentException ex){check(true,name);}}
    @SuppressWarnings("unchecked") static Map<String,Object> level(Map<String,Object> m,int i){return (Map<String,Object>)((List<?>)m.get("levels")).get(i);}
    @SuppressWarnings("unchecked") static Map<String,Object> tile(Map<String,Object> m,int i){return (Map<String,Object>)((List<?>)level(m,1).get("tiles")).get(i);}
    public static void main(String[] args){
        Map<String,Object> m=fixture();HdTileManifest v=new HdTileManifest(m,false);
        check(v.tiles.size()==5&&v.tiles.get("1/1_1.png").width==1&&v.tiles.get("1/1_1.png").height==5,"valid rectangular package");
        check(v.matches("n","m",-10,-20,503,497)&&!v.matches("n","m2",-10,-20,503,497)&&!v.matches("n","m",0,-20,503,497),"identity and bounds");
        check(v.selector().select(-10,-20,503,497,1).size()==4,"selector compatibility");
        try{v.tiles.clear();throw new AssertionError();}catch(UnsupportedOperationException ex){check(true,"immutable tile index");}
        reject(m,true,"experimental publication rejected");m.put("status","approved");check(new HdTileManifest(m,true).status.equals("approved"),"approved accepted");
        for(Object bad:Arrays.asList(true,1.0,"1")){m=fixture();m.put("schemaVersion",bad);reject(m,false,"strict schema type "+bad.getClass().getSimpleName());}
        m=fixture();m.put("logicalBounds",Arrays.asList(0,0,Double.NaN,1));reject(m,false,"nonfinite bounds");
        m=fixture();m.put("rasterWidth",4097);reject(m,false,"oversize raster");
        m=fixture();level(m,0).put("scaleDivisor",1);reject(m,false,"incorrect LOD");
        m=fixture();tile(m,0).put("path","../bad.png");reject(m,false,"path traversal");
        m=fixture();tile(m,1).putAll(tile(m,0));reject(m,false,"duplicate tile");
        m=fixture();tile(m,3).put("width",512);reject(m,false,"incorrect edge dimensions");
        m=fixture();tile(m,0).put("sha256","bad");reject(m,false,"invalid checksum syntax");
        m=fixture();level(m,1).put("tiles",Collections.emptyList());reject(m,false,"missing tiles");
        System.out.println("TOTAL "+checks);
    }
}
