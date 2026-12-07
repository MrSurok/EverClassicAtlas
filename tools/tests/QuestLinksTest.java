package ru.everclassic.atlas;
import java.util.*;
public final class QuestLinksTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        QuestLinks q=new QuestLinks();q.add("a","1");q.add("a","1");q.add("b","2");q.add("b","3");q.add("c","4");
        Map<String,String> canonical=new HashMap<>();canonical.put("1","1");canonical.put("2","1");canonical.put("4","4");
        check(q.resolve("a",Collections.emptyList(),canonical).equals(Arrays.asList("1")));
        check(q.resolve("b",Arrays.asList("a","b"),canonical).equals(Arrays.asList("1")));
        check(q.resolve("a",Arrays.asList("b","c"),canonical).equals(Arrays.asList("1","4")));
        check(q.resolve("missing",Collections.emptyList(),canonical).isEmpty());
        check(q.resolve("a",Collections.emptyList(),Collections.emptyMap()).isEmpty());
        System.out.println("PASS: QuestLinks 5 cases");
    }
}
