package ru.everclassic.atlas;

public final class ZoneDisplayNamesTest {
    private static int cases;
    private static void check(String expected,String actual){
        if(!java.util.Objects.equals(expected,actual))throw new AssertionError("Expected "+expected+", got "+actual);
        cases++;
    }
    public static void main(String[] args){
        ZoneDisplayNames names=new ZoneDisplayNames();
        names.add("exp02_rgn_realm_of_twilight","Тенистый Лабиринт");
        check("Тенистый Лабиринт",names.resolve("exp02_rgn_realm_of_twilight","Tenebrous Tangle (Realm of Twilight)"));
        names.add("exp02_rgn_realm_of_twilight","Тенистый Лабиринт");
        check("Тенистый Лабиринт",names.resolve("exp02_rgn_realm_of_twilight","Tenebrous Tangle"));
        check("Other",names.resolve("other","Other"));
        names.add("only_en","English name");
        check("Original",names.resolve("only_en","Original"));
        names.add("other","  ");
        check("Other",names.resolve("other","Other"));
        names.add("other","Храм Чешуи");
        check("Храм Чешуи",names.resolve("other","Other"));
        names.add("other","Другая зона");
        check("Other",names.resolve("other","Other"));
        names.add("other","Храм Чешуи");
        check("Other",names.resolve("other","Other"));
        check("Article category",names.resolve(null,"Article category"));
        check(null,names.resolve("unknown",null));
        names.add("","Имя");
        check("Original",names.resolve("","Original"));
        System.out.println("PASS: ZoneDisplayNames "+cases+" cases");
    }
}
