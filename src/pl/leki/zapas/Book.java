package pl.leki.zapas;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.TreeMap;

/** Leki i historia dawek oraz całe liczenie. */
public class Book {
    public static final int PENDING = 0, TAKEN = 1, SKIPPED = 2, AUTO = 3;
    public static final long NEVER = Long.MAX_VALUE;

    /** Jedna dawka konkretnego dnia. Nazwa i kolor zostają nawet po usunięciu leku. */
    public static class Entry {
        public int med, slot, minute, color, status;
        public String name;
        public double qty;
    }

    public final ArrayList<Med> meds = new ArrayList<Med>();
    public final TreeMap<Long, LinkedHashMap<String, Entry>> log = new TreeMap<Long, LinkedHashMap<String, Entry>>();

    public static String key(int med, int slot) { return med + "#" + slot; }

    public Med find(int id) {
        for (Med m : meds) if (m.id == id) return m;
        return null;
    }

    public int nextId() {
        int max = 0;
        for (Med m : meds) max = Math.max(max, m.id);
        for (LinkedHashMap<String, Entry> d : log.values())
            for (Entry e : d.values()) max = Math.max(max, e.med);
        return max + 1;
    }

    private static Entry entry(Med m, Med.Dose d, int status) {
        Entry e = new Entry();
        e.med = m.id; e.slot = d.slot; e.minute = d.minute; e.color = m.color;
        e.name = m.name; e.qty = d.qty; e.status = status;
        return e;
    }

    private Entry logged(long day, int med, int slot) {
        LinkedHashMap<String, Entry> d = log.get(day);
        return d == null ? null : d.get(key(med, slot));
    }

    private void put(long day, Entry e) {
        LinkedHashMap<String, Entry> d = log.get(day);
        if (d == null) log.put(day, d = new LinkedHashMap<String, Entry>());
        d.put(key(e.med, e.slot), e);
    }

    /** Minione dni: co nieoznaczone, liczy się jako wzięte automatycznie. */
    public void roll(long today) {
        for (Med m : meds) {
            for (long day = m.rolled; day < today; day++) {
                if (!m.due(day)) continue;
                for (Med.Dose d : m.doses) {
                    if (logged(day, m.id, d.slot) != null) continue;
                    put(day, entry(m, d, AUTO));
                    m.stock = Math.max(0, m.stock - d.qty);
                }
            }
            m.rolled = Math.max(m.rolled, today);
        }
    }

    /** Dawki danego dnia: zapisane w historii plus te z planu, posortowane po godzinie. */
    public ArrayList<Entry> day(long day, long today) {
        ArrayList<Entry> out = new ArrayList<Entry>();
        LinkedHashMap<String, Entry> saved = log.get(day);
        if (saved != null) out.addAll(saved.values());
        if (day >= today) {
            for (Med m : meds) {
                if (!m.due(day)) continue;
                for (Med.Dose d : m.doses)
                    if (saved == null || !saved.containsKey(key(m.id, d.slot))) out.add(entry(m, d, PENDING));
            }
        }
        java.util.Collections.sort(out, new java.util.Comparator<Entry>() {
            public int compare(Entry a, Entry b) { return a.minute != b.minute ? a.minute - b.minute : a.med - b.med; }
        });
        return out;
    }

    private static boolean deducted(int status, boolean past) {
        return status == TAKEN || (past && status != SKIPPED);
    }

    /** Zmiana statusu z poprawką stanu. Przyszłych dni nie ruszamy. */
    public void setStatus(long day, Entry e, int status, long today) {
        if (day > today) return;
        boolean past = day < today;
        Med m = find(e.med);
        if (m != null) {
            double diff = (deducted(e.status, past) ? e.qty : 0) - (deducted(status, past) ? e.qty : 0);
            m.stock = Math.max(0, m.stock + diff);
        }
        e.status = status;
        if (status == PENDING) {
            LinkedHashMap<String, Entry> d = log.get(day);
            if (d != null) d.remove(key(e.med, e.slot));
        } else put(day, e);
    }

    /** Pierwszy dzień, na który zabraknie pełnej dawki. */
    public long runOut(Med m, long today) {
        if (m.interval <= 0 || m.archived || m.doses.isEmpty()) return NEVER;
        double s = m.stock;
        long day = Math.max(today, Math.max(m.start, m.first));
        long off = (day - m.first) % m.interval;
        if (off != 0) day += m.interval - off;
        for (int i = 0; i < 5000; i++, day += m.interval) {
            for (Med.Dose d : m.doses) {
                if (day == today && logged(day, m.id, d.slot) != null) continue;
                if (s + 1e-9 < d.qty) return day;
                s -= d.qty;
            }
        }
        return NEVER;
    }

    public long daysLeft(Med m, long today) {
        long r = runOut(m, today);
        return r == NEVER ? NEVER : Math.max(0, r - today);
    }

    public boolean low(Med m, long today) {
        if (m.archived) return false;
        if (m.interval <= 0) return m.stock <= m.alert;
        return daysLeft(m, today) <= m.alert;
    }

    /** Lek z wersji 1.x: next to dzień pierwszej jeszcze nieodjętej dawki. */
    public Med fromV1(String name, double dose, int interval, int perPack, double stock, long next, int alert, long today) {
        if (interval > 0 && next < today) {
            long passed = (today - 1 - next) / interval + 1;
            stock = Math.max(0, stock - passed * dose);
            next += passed * interval;
        }
        Med m = new Med();
        m.id = nextId(); m.name = name; m.interval = interval; m.perPack = perPack; m.stock = stock;
        m.alert = alert; m.color = meds.size(); m.start = today; m.rolled = today;
        m.first = interval > 0 ? next : today;
        if (interval > 0) m.doses.add(new Med.Dose(1, 10 * 60, dose));
        meds.add(m);
        return m;
    }
}
