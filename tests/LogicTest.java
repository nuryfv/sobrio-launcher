package app.sobrio.launcher;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** ./test.sh */
public final class LogicTest {
    private static int checks;
    private static void eq(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError("esperado " + expected + ", fue " + actual);
    }
    public static void main(String[] args) {
        String cam = Logic.normalize("Cámara"), maps = Logic.normalize("Google Maps");
        eq("camara", cam);
        eq(0, Logic.rank(cam, Logic.normalize("CÁM")));
        eq(1, Logic.rank(maps, "ma"));
        eq(2, Logic.rank(maps, "oog"));
        eq(-1, Logic.rank(maps, "zz"));
        eq(0, Logic.rank(maps, ""));
        eq(0, Logic.rank("", ""));
        eq(-1, Logic.rank("", "a"));
        eq(8, Logic.columns(0, 1200, 98, 8));
        eq(5, Logic.columns(0, 520, 98, 8));
        eq(1, Logic.columns(0, 50, 98, 8));
        eq(6, Logic.columns(6, 520, 98, 8));
        eq(160, Logic.coerce("clock_size", 9999));
        eq(40, Logic.coerce("clock_size", -3L));
        eq(true, Logic.coerce("clock_size", "88") == null);
        eq(true, Logic.coerce("theme", "rosa") == null);
        eq("black", Logic.coerce("theme", "black"));
        eq(true, Logic.coerce("desconocida", 1) == null);
        for (Map.Entry<String, Logic.Spec> e : Logic.SPECS.entrySet())
            eq(e.getValue().def, Logic.coerce(e.getKey(), e.getValue().def));
        List<String> all = Arrays.asList("a", "x", "b", "c"), here = Arrays.asList("a", "b", "c");
        eq(Arrays.asList("b", "x", "a", "c"), Logic.move(all, here, "a", 1));
        eq(Arrays.asList("b", "x", "a", "c"), Logic.move(all, here, "b", -1));
        eq(all, Logic.move(all, here, "a", -1));
        eq(all, Logic.move(all, here, "c", 1));
        Map<String, String> r = Logic.parseRenames("k#0\tMi\tapp\nroto\n\tz\nj#0\t");
        eq(1, r.size());
        eq("k#0\tMi app", Logic.formatRenames(r));
        eq(true, Logic.parseRenames("").isEmpty());
        eq(Arrays.asList("a", "b"), Logic.lines("a\n\nb\na"));
        List<Logic.Card> cards = Logic.parseCards("clock:1:150\nwidget#12:2:9999\nclock:1:90\nmal\nx:a:b");
        eq("clock:1:150\nwidget#12:2:720\nx:1:160", Logic.formatCards(cards));
        eq(12, cards.get(1).widgetId());
        eq(-1, cards.get(0).widgetId());
        eq("clock:1:150\nx:1:160", Logic.withoutWidgets(Logic.formatCards(cards)));
        eq("[[0, 0, 1], [1, 0, 1], [1, 60, 1], [0, 120, 2], [0, 150, 0]]", Arrays.deepToString(
                Logic.pack(new int[]{1, 1, 1, 5}, new int[]{100, 50, 50, 30}, 2, 10)));
        eq("clock:1:150\nwidget#3:1:100", Logic.importCards("clock:1:150\nwidget#9:1:100", "music:1:110\nwidget#3:1:100"));
        eq("[[0, 0, 0]]", Arrays.deepToString(Logic.pack(new int[0], new int[0], 3, 10)));
        long[] bins = new long[2];
        Logic.addUsage(bins, new long[]{0, 100, 200}, 80, 130);
        Logic.addUsage(bins, new long[]{0, 100, 200}, 50, 40);
        eq("[20, 30]", Arrays.toString(bins));
        eq(1, Logic.skyKind(0, false));
        eq(5, Logic.skyKind(81, true));
        eq(6, Logic.skyKind(86, true));
        eq(7, Logic.skyKind(95, true));
        List<Logic.Card> two = Logic.parseCards("a:1:120\npage#1:1:120\nb:1:120\nc:1:120");
        eq(2, Logic.pages(two).size());
        eq(2, Logic.pages(two).get(1).size());
        eq(1, Logic.endOfPage(two, 0));
        eq(4, Logic.endOfPage(two, 1));
        eq("page#2", Logic.freeKey(two, "page#"));
        eq(1, Logic.pages(new java.util.ArrayList<Logic.Card>()).size());
        eq(8, Logic.glassColumns(1216, 118, 16));
        eq(6, Logic.glassColumns(736, 118, 16));
        eq(4, Logic.glassColumns(347, 118, 16));
        eq(2, Logic.rows(240));
        eq(1, Logic.rows(20));
        String glass = (String) Logic.SPECS.get("glass_cards").def;
        eq(glass, Logic.formatCards(Logic.parseCards(glass)));
        eq(1, Logic.parseCards("app@com.a/.B$C#0:1:120").size());
        System.out.println("OK: " + checks + " comprobaciones");
    }
}
