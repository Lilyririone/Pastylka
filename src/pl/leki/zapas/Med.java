package pl.leki.zapas;

/** Jeden lek i całe liczenie. Bez zależności od Androida, żeby dało się testować. */
public class Med {
    public String name = "";
    public double dose = 1;      // sztuk na jeden dzień z dawką
    public int interval = 1;     // co ile dni; 0 = doraźnie
    public int perPack = 28;
    public double stock = 0;     // wszystkie sztuki (nieotwarte + otwarte)
    public long next = 0;        // dzień następnej dawki, jeszcze nieodjętej
    public int alert = 7;        // próg: dni, a dla doraźnych sztuki

    /** Odejmuje dawki z dni, które już minęły. */
    public void roll(long today) {
        if (interval <= 0 || next >= today) return;
        long passed = (today - 1 - next) / interval + 1;
        stock = Math.max(0, stock - passed * dose);
        next += passed * interval;
    }

    /** Pierwszy dzień, na który zabraknie pełnej dawki. */
    public long runOut() {
        long doses = (long) Math.floor(stock / dose + 1e-9);
        return next + doses * interval;
    }

    public long daysLeft(long today) {
        return Math.max(0, runOut() - today);
    }

    public boolean low(long today) {
        if (interval <= 0) return stock <= alert;
        return daysLeft(today) <= alert;
    }
}
