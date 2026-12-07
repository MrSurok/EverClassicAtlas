package ru.everclassic.atlas;

public final class PoiCardTextTest {
    private static int cases;
    private static void check(String title,String source,String tech,String expected){
        String actual=PoiCardText.description(title,source,tech);
        if(!expected.equals(actual))throw new AssertionError("Expected ["+expected+"], got ["+actual+"]");
        cases++;
    }
    public static void main(String[] args){
        String t="UID: 626\nКарта: befallen_1";
        check("Дверь","UID: 626 Дверь",t,"");
        check("Дверь","UID: 626 Дверь: Выход в Антонику",t,"Выход в Антонику");
        check("Дверь","UID: 626\nДверь\nВыход",t,"Выход");
        check("Дверь","UID: 626 Дверь в Антонику",t,"Дверь в Антонику");
        check("Дверь","UID: 6260 Дверь",t,"UID: 6260 Дверь");
        check("Дверь","UID: 626 Дверь","Карта: befallen_1","UID: 626 Дверь");
        check("Дверь","UID: 626, 627 Дверь",t,"UID: 626, 627 Дверь");
        check("Дверь","Дверь: другой UID: 627",t,"другой UID: 627");
        check("Дверь","UID: 626 Door to Antonica",t,"Door to Antonica");
        check("Дверь","Секретная Дверь",t,"Секретная Дверь");
        check("Дверь","Дверь",t,"");
        check("Дверь",null,t,"");
        check(null,"UID: 626 Door",t,"Door");
        check("Дверь","UID: 626 Дверь",null,"UID: 626 Дверь");
        check("Дверь","UID: 626",t,"");
        check("Дверь","Дверь\r\nОписание",t,"Описание");
        System.out.println("PASS: PoiCardText "+cases+" cases");
    }
}
