package app.flow.assistant.domain;

/** Russian noun forms after a number: «1 прогул», «2 прогула», «5 прогулов», «21 прогул», «12 прогулов». */
public final class RussianPlural {

    private RussianPlural() {}

    /**
     * The number followed by the right form of the noun.
     *
     * @param one form after 1, 21, 31… («задача»)
     * @param few form after 2–4, 22–24… («задачи»)
     * @param many form after 0, 5–20, 25–30… («задач»)
     */
    public static String of(long count, String one, String few, String many) {
        return count + " " + form(count, one, few, many);
    }

    static String form(long count, String one, String few, String many) {
        long n = Math.abs(count);
        long lastTwo = n % 100;
        if (lastTwo >= 11 && lastTwo <= 14) {
            return many;
        }
        long last = n % 10;
        if (last == 1) {
            return one;
        }
        return last >= 2 && last <= 4 ? few : many;
    }
}
