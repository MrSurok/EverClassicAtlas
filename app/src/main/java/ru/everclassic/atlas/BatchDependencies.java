package ru.everclassic.atlas;
import java.util.*;
import java.io.IOException;

final class BatchDependencies {
 static Map<String,String> resolve(Map<String,String> base,Map<String,Map<String,String>> incoming,Map<String,Map<String,String>> deps)throws IOException{
  return resolve(base,incoming,deps,Collections.emptySet());
 }
 static Map<String,String> resolve(Map<String,String> base,Map<String,Map<String,String>> incoming,Map<String,Map<String,String>> deps,Set<String> independent)throws IOException{
  if(incoming.isEmpty()||!incoming.keySet().equals(deps.keySet())||!incoming.keySet().containsAll(independent))throw new IOException("Batch coverage");
  Map<String,String> result=new TreeMap<>(base);
  for(String c:incoming.keySet()){
   if(!Arrays.asList("maps","poi","infocenter").contains(c)||!incoming.get(c).keySet().equals(new TreeSet<>(ComponentOwnership.tables(c))))throw new IOException("Component coverage");
   for(Map.Entry<String,String> e:incoming.get(c).entrySet()){if(!base.containsKey(e.getKey())||!e.getValue().matches("[0-9a-f]{64}"))throw new IOException("Invalid table hash");result.put(e.getKey(),e.getValue());}
  }
  for(String c:deps.keySet()){
   if(!deps.get(c).keySet().equals(ComponentOwnership.dependencies(c,independent.contains(c))))throw new IOException("Dependency coverage");
   for(Map.Entry<String,String> e:deps.get(c).entrySet())if(!Objects.equals(e.getValue(),result.get(e.getKey())))throw new IOException("Final dependency mismatch: "+c+"/"+e.getKey());
  }
  return result;
 }
 private BatchDependencies(){}
}
