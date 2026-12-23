package pl.dom.amtv;

/** Offline tests. The default SDK jar has JSON stubs, so the optional JSON checks use a real org.json jar. */
public class LookupTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        String url = LyricsLookup.request("Pieśń & coś", "A+B", null, 215);
        check(url.equals("https://lrclib.net/api/get?track_name=Pie%C5%9B%C5%84+%26+co%C5%9B&artist_name=A%2BB&duration=215"));
        check(LyricsLookup.request("Test", "A", "A#1", 15).endsWith("&album_name=A%231&duration=15"));
        check(LyricsLookup.request("Test", "", "", 250) == null);
        check(LyricsLookup.request("Test", "A", "", 0) == null);
        check(LyricsLookup.request("Test", "A", "", 3601) == null);
        check(LyricsLookup.request("Test\n", "A", "", 100) == null);
        check(LyricsLookup.request("https://example.org", "A", "", 100) == null);
        check(LyricsLookup.matches("I’m", "A", "Y - Single", 215, "I'M", "a", "Y", 217));
        check(!LyricsLookup.matches("X", "A", "Y", 215, "X", "A", "Y", 217.1));
        check(!LyricsLookup.matches("X", "A", "Y", 215, "X", "B", "Y", 215));
        check(!LyricsLookup.matches("X", "A", "Y", 215, "X (Live)", "A", "Y", 215));
        check(!LyricsLookup.matches("X", "A", "Y", 215, "X", "A", "Y (Deluxe)", 215));
        check(!LyricsLookup.matches("X", "A", "", 215, "X", "A", "Y (Live)", 215));
        check(!LyricsLookup.matches("X", "A", null, 215, "X", "A", "Y", 216.1));
        check(LyricsLookup.matches("X", "A", null, 215, "X", "A", "Y", 216));
        if (args.length > 0 && args[0].equals("--json")) {
            String fixture = "{\"trackName\":\"X\",\"artistName\":\"A\",\"albumName\":\"Y\",\"duration\":215,"
                    + "\"instrumental\":false,\"plainLyrics\":\"test\",\"syncedLyrics\":\"[00:02.03] test\"}";
            check(LyricsLookup.select(fixture, "X", "A", "Y", 215).contains("[00:02.03] test"));
            check(LyricsLookup.select(fixture.replace("false", "true"), "X", "A", "Y", 215).equals("{}"));
            check(LyricsLookup.select(fixture.replace("\"[00:02.03] test\"", "null"), "X", "A", "Y", 215)
                    .contains("\"plain\":\"test\""));
            check(LyricsLookup.select(fixture, "X", "B", "Y", 215).equals("{}"));
        }
        System.out.println("Lyrics request, edition and duration checks OK");
    }
}
