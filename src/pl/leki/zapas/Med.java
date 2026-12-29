package pl.leki.zapas;

import java.util.ArrayList;

/** Jeden lek. Bez zależności od Androida, żeby dało się testować. */
public class Med {
    public static class Dose {
        public int slot;     // stały numer pory, nie zmienia się przy edycji godziny
        public int minute;   // minuty od północy
        public double qty;
        public Dose(int slot, int minute, double qty) { this.slot = slot; this.minute = minute; this.qty = qty; }
    }

    public int id;
    public String name = "";
    public int interval = 1;   // co ile dni; 0 = doraźnie
    public int perPack = 28;
    public double stock = 0;
    public int alert = 7;      // próg: dni, a dla doraźnych sztuki
    public int color = 0;
    public long start = 0;     // od kiedy brany
    public long first = 0;     // dzień dawki, od którego liczy się co ile dni
    public long end = 0;       // ostatni dzień, tylko dla archiwum
    public boolean archived = false;
    public boolean remind = false;
    public long rolled = 0;    // dni wcześniejsze są już rozliczone
    public final ArrayList<Dose> doses = new ArrayList<Dose>();

    public boolean due(long day) {
        if (interval <= 0 || day < start || day < first) return false;
        if (archived && day > end) return false;
        return (day - first) % interval == 0;
    }

    public double perDay() {
        double s = 0;
        for (Dose d : doses) s += d.qty;
        return s;
    }

    public boolean planned(long today) { return !archived && start > today; }
}
