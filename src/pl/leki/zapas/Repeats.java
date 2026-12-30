package pl.leki.zapas;

/** Ponawianie przypomnień: kiedy następne i czy trwa cisza nocna. Bez Androida, żeby dało się testować. */
public class Repeats {
    /** Minuty do kolejnego ponowienia po już wykonanych, albo -1, gdy to koniec. */
    public static int delay(int done, int count, int first, int every) {
        if (done >= count) return -1;
        return done == 0 ? first : every;
    }

    /** Minuta doby w przedziale [from, to), także przez północ. */
    public static boolean quiet(int now, int from, int to) {
        if (from <= to) return now >= from && now < to;
        return now >= from || now < to;
    }
}
