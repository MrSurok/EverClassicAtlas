package ru.everclassic.atlas;
public final class MapViewportHierarchyTest {
 public static void main(String[] args){
  if(MapViewport.validated(0,0,.7f).zoom!=1f||MapViewport.validated(0,0,20f).zoom!=16f)throw new AssertionError("ordinary");
  if(MapViewport.hierarchy(0,0,.5f,true).zoom!=1f||MapViewport.hierarchy(0,0,.5f,false).zoom!=.7f||MapViewport.hierarchy(0,0,16f,false).zoom!=1.3f)throw new AssertionError("hierarchy");
  if(MapViewport.hierarchy(Float.NaN,0,1,false)!=null||MapViewport.hierarchy(0,0,Float.POSITIVE_INFINITY,false)!=null)throw new AssertionError("invalid");
  System.out.println("Viewport hierarchy PASS");
 }
}
