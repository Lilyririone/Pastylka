package pl.leki.zapas;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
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

    /** Wczytuje leki i od razu odejmuje minione dawki. */
    static ArrayList<Med> load(Context c) {
        ArrayList<Med> list = new ArrayList<Med>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("meds", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Med m = new Med();
                m.name = o.getString("name");
                m.dose = o.getDouble("dose");
                m.interval = o.getInt("interval");
                m.perPack = o.getInt("perPack");
                m.stock = o.getDouble("stock");
                m.next = o.getLong("next");
                m.alert = o.getInt("alert");
                m.roll(today());
                list.add(m);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Uszkodzone dane", e);
        }
        return list;
    }

    static void save(Context c, ArrayList<Med> list) {
        try {
            JSONArray a = new JSONArray();
            for (Med m : list) {
                a.put(new JSONObject().put("name", m.name).put("dose", m.dose)
                        .put("interval", m.interval).put("perPack", m.perPack)
                        .put("stock", m.stock).put("next", m.next).put("alert", m.alert));
            }
            prefs(c).edit().putString("meds", a.toString()).apply();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
