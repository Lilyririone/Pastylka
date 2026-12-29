package pl.leki.zapas;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TimeZone;

class Store {
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("leki", Context.MODE_PRIVATE);
    }

    static long day(int year, int month, int dayOfMonth) {
        Calendar u = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        u.clear();
        u.set(year, month, dayOfMonth);
        return u.getTimeInMillis() / 86400000L;
    }

    static long today() {
        Calendar n = Calendar.getInstance();
        return day(n.get(Calendar.YEAR), n.get(Calendar.MONTH), n.get(Calendar.DAY_OF_MONTH));
    }

    /** Wczytuje dane, przy pierwszym starcie przenosi je z 1.x i rozlicza minione dni. */
    static Book load(Context c) {
        try {
            String data = prefs(c).getString("v2", null);
            Book b;
            if (data != null) b = parse(new JSONObject(data));
            else {
                b = new Book();
                // stary klucz "meds" zostaje nietknięty na wszelki wypadek
                JSONArray a = new JSONArray(prefs(c).getString("meds", "[]"));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    b.fromV1(o.getString("name"), o.getDouble("dose"), o.getInt("interval"), o.getInt("perPack"),
                            o.getDouble("stock"), o.getLong("next"), o.getInt("alert"), today());
                }
            }
            b.roll(today());
            save(c, b);
            return b;
        } catch (JSONException e) {
            throw new IllegalStateException("Uszkodzone dane", e);
        }
    }

    static void save(Context c, Book b) {
        try {
            prefs(c).edit().putString("v2", json(b).toString()).apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static JSONObject json(Book b) throws JSONException {
        JSONArray meds = new JSONArray();
        for (Med m : b.meds) {
            JSONArray doses = new JSONArray();
            for (Med.Dose d : m.doses)
                doses.put(new JSONObject().put("slot", d.slot).put("minute", d.minute).put("qty", d.qty));
            meds.put(new JSONObject().put("id", m.id).put("name", m.name).put("interval", m.interval)
                    .put("perPack", m.perPack).put("stock", m.stock).put("alert", m.alert).put("color", m.color)
                    .put("start", m.start).put("first", m.first).put("end", m.end).put("archived", m.archived)
                    .put("remind", m.remind).put("rolled", m.rolled).put("doses", doses));
        }
        JSONObject log = new JSONObject();
        for (Map.Entry<Long, LinkedHashMap<String, Book.Entry>> day : b.log.entrySet()) {
            JSONArray a = new JSONArray();
            for (Book.Entry e : day.getValue().values())
                a.put(new JSONObject().put("med", e.med).put("slot", e.slot).put("minute", e.minute)
                        .put("color", e.color).put("status", e.status).put("name", e.name).put("qty", e.qty));
            log.put(String.valueOf(day.getKey()), a);
        }
        return new JSONObject().put("version", 2).put("meds", meds).put("log", log);
    }

    static Book parse(JSONObject root) throws JSONException {
        if (root.getInt("version") != 2) throw new JSONException("zła wersja");
        Book b = new Book();
        JSONArray meds = root.getJSONArray("meds");
        for (int i = 0; i < meds.length(); i++) {
            JSONObject o = meds.getJSONObject(i);
            Med m = new Med();
            m.id = o.getInt("id"); m.name = o.getString("name"); m.interval = o.getInt("interval");
            m.perPack = o.getInt("perPack"); m.stock = o.getDouble("stock"); m.alert = o.getInt("alert");
            m.color = o.getInt("color"); m.start = o.getLong("start"); m.first = o.getLong("first");
            m.end = o.getLong("end"); m.archived = o.getBoolean("archived"); m.remind = o.getBoolean("remind");
            m.rolled = o.getLong("rolled");
            if (m.perPack <= 0 || m.interval < 0) throw new JSONException("zły lek");
            JSONArray doses = o.getJSONArray("doses");
            for (int j = 0; j < doses.length(); j++) {
                JSONObject d = doses.getJSONObject(j);
                m.doses.add(new Med.Dose(d.getInt("slot"), d.getInt("minute"), d.getDouble("qty")));
            }
            b.meds.add(m);
        }
        JSONObject log = root.getJSONObject("log");
        for (Iterator<String> it = log.keys(); it.hasNext(); ) {
            String key = it.next();
            JSONArray a = log.getJSONArray(key);
            LinkedHashMap<String, Book.Entry> day = new LinkedHashMap<String, Book.Entry>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Book.Entry e = new Book.Entry();
                e.med = o.getInt("med"); e.slot = o.getInt("slot"); e.minute = o.getInt("minute");
                e.color = o.getInt("color"); e.status = o.getInt("status"); e.name = o.getString("name");
                e.qty = o.getDouble("qty");
                day.put(Book.key(e.med, e.slot), e);
            }
            b.log.put(Long.parseLong(key), day);
        }
        return b;
    }
}
