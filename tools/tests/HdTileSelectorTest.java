package ru.everclassic.atlas;
import java.util.List;
public final class HdTileSelectorTest {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        HdTileSelector s=new HdTileSelector(4096,4096,0,0,4096,4096);
        check(s.divisor(.125)==8,"LOD 0");check(s.divisor(.126)==4,"LOD threshold");check(s.divisor(2)==1,"maximum detail");
        check(s.select(0,0,4096,4096,.125).size()==1,"overview");
        check(s.select(0,0,4096,4096,1).size()==64,"all full resolution tiles");
        check(s.select(0,0,512,512,1).size()==1,"exclusive edges");
        check(s.select(4096,0,4100,100,1).isEmpty(),"outside map");
        check(s.select(-10,-10,10,10,1).size()==1,"partially outside");
        check(s.select(400,400,1400,1400,1).get(0).path().equals("3/1_1.png"),"center priority");
        HdTileSelector odd=new HdTileSelector(1025,769,-100,-50,925,719);
        List<HdTileSelector.Tile> edge=odd.select(924,718,925,719,1);
        check(edge.size()==1&&edge.get(0).width==1&&edge.get(0).height==257,"partial edge tile");
        check(edge.get(0).right==925&&edge.get(0).bottom==719,"logical bounds");
        check(odd.select(-100,-50,925,719,.1).size()==1,"odd overview");
        HdTileSelector narrow=new HdTileSelector(4096,1,0,0,4096,1);
        check(narrow.select(0,0,4096,1,.1).size()==1,"narrow raster");
        try{s.select(0,0,1,1,Double.NaN);throw new AssertionError();}catch(IllegalArgumentException e){check(true,"reject invalid zoom");}
        try{new HdTileSelector(4097,1,0,0,1,1);throw new AssertionError();}catch(IllegalArgumentException e){check(true,"reject oversize");}
        System.out.println("TOTAL "+checks);
    }
}
