package pl.leki.zapas;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private ArrayList<Med> meds;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll = new ScrollView(this);
        list = column(16);
        scroll.addView(list);
        setContentView(scroll);
        Alerts.createChannel(this);
        Alerts.schedule(this);
        // Android 13+: zgoda na powiadomienia
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override
    protected void onResume() {
        super.onResume();
        meds = Store.load(this);
        refresh();
    }

    static String num(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(Math.round(d * 100) / 100.0).replace('.', ',');
    }

    private static String date(long day) {
        SimpleDateFormat f = new SimpleDateFormat("d.MM.yyyy", new Locale("pl"));
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(day * 86400000L));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        return l;
    }

    private TextView text(LinearLayout parent, String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        parent.addView(t);
        return t;
    }

    private Button button(LinearLayout parent, String s, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(s);
        x.setAllCaps(false);
        x.setOnClickListener(l);
        boolean row = parent.getOrientation() == LinearLayout.HORIZONTAL;
        parent.addView(x, new LinearLayout.LayoutParams(row ? 0 : -1, -2, row ? 1 : 0));
        return x;
    }

    private EditText field(LinearLayout parent, String label, String value, boolean number) {
        TextView t = text(parent, label, 13);
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(value);
        e.setTag(t);
        parent.addView(e);
        return e;
    }

    private static double read(EditText e) {
        return Double.parseDouble(e.getText().toString().trim().replace(',', '.'));
    }

    private static int whole(EditText e) {
        return Integer.parseInt(e.getText().toString().trim());
    }

    private void changed() {
        Store.save(this, meds);
        refresh();
    }

    private void refresh() {
        list.removeAllViews();
        long today = Store.today();
        button(list, "+ Dodaj lek", new View.OnClickListener() {
            public void onClick(View v) { edit(null); }
        });
        final int hour = Store.prefs(this).getInt("hour", 10), minute = Store.prefs(this).getInt("minute", 0);
        button(list, String.format(Locale.US, "Powiadomienia o %02d:%02d", hour, minute), new View.OnClickListener() {
            public void onClick(View v) {
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker p, int h, int m) {
                        Store.prefs(MainActivity.this).edit().putInt("hour", h).putInt("minute", m).apply();
                        Alerts.schedule(MainActivity.this);
                        refresh();
                    }
                }, hour, minute, true).show();
            }
        });
        if (meds.isEmpty()) text(list, "\nNie masz jeszcze żadnych leków.", 16);
        for (final Med m : meds) card(m, today);
    }

    private void card(final Med m, long today) {
        LinearLayout c = column(12);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(Color.parseColor(m.low(today) ? "#FFDAD6" : "#E8F2F0"));
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        list.addView(c, lp);

        text(c, m.name, 20).setTextColor(Color.BLACK);
        long packs = (long) (m.stock / m.perPack);
        text(c, "Zostało: " + num(m.stock) + " szt. (" + packs + " × " + m.perPack + " + " + num(m.stock - packs * m.perPack) + ")", 15);
        if (m.interval <= 0) {
            text(c, "Doraźnie" + (m.low(today) ? " • MAŁO" : ""), 15);
        } else {
            String how = m.interval == 1 ? "codziennie" : "co " + m.interval + " dni";
            text(c, num(m.dose) + " szt. " + how, 15);
            text(c, "Na " + m.daysLeft(today) + " dni, brakuje od " + date(m.runOut()) + (m.low(today) ? " • MAŁO" : ""), 15);
        }

        LinearLayout row = new LinearLayout(this);
        c.addView(row);
        button(row, "Kupione", new View.OnClickListener() {
            public void onClick(View v) { bought(m); }
        });
        button(row, m.interval <= 0 ? "Zużyte" : "Stan", new View.OnClickListener() {
            public void onClick(View v) { if (m.interval <= 0) used(m); else edit(m); }
        });
        button(row, "Edytuj", new View.OnClickListener() {
            public void onClick(View v) { edit(m); }
        });
        button(row, "Usuń", new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Usunąć „" + m.name + "”?")
                        .setPositiveButton("Usuń", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { meds.remove(m); changed(); }
                        }).setNegativeButton("Anuluj", null).show();
            }
        });
    }

    private interface Action { void run(); }

    /** Okienko, które nie zamyka się przy błędnych danych. */
    private void form(String title, View body, final Action save) {
        ScrollView s = new ScrollView(this);
        s.addView(body);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(s)
                .setPositiveButton("Zapisz", null).setNegativeButton("Anuluj", null).create();
        d.show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    save.run();
                } catch (IllegalArgumentException e) {
                    Toast.makeText(MainActivity.this, "Sprawdź pola", Toast.LENGTH_SHORT).show();
                    return;
                }
                d.dismiss();
                changed();
            }
        });
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException();
    }

    private void bought(final Med m) {
        LinearLayout l = column(20);
        final EditText packs = field(l, "Liczba opakowań (po " + m.perPack + " szt.)", "1", true);
        form("Kupione: " + m.name, l, new Action() {
            public void run() {
                int n = whole(packs);
                require(n > 0);
                m.stock += (double) n * m.perPack;
            }
        });
    }

    private void used(final Med m) {
        LinearLayout l = column(20);
        final EditText count = field(l, "Ile sztuk", "1", true);
        form("Zużyte: " + m.name, l, new Action() {
            public void run() {
                double n = read(count);
                require(n > 0);
                m.stock = Math.max(0, m.stock - n);
            }
        });
    }

    private void edit(final Med old) {
        final Med m = old != null ? old : new Med();
        final long today = Store.today();
        final long[] next = {old != null && m.interval > 0 ? m.next : today};
        LinearLayout l = column(20);
        final EditText name = field(l, "Nazwa", m.name, false);
        final EditText perPack = field(l, "Sztuk w opakowaniu", String.valueOf(m.perPack), true);
        long full = old == null ? 0 : (long) (m.stock / m.perPack);
        final EditText packs = field(l, "Nieotwarte opakowania", String.valueOf(full), true);
        final EditText open = field(l, "Sztuki w otwartych", num(m.stock - full * m.perPack), true);
        final CheckBox asNeeded = new CheckBox(this);
        asNeeded.setText("Doraźnie (nic nie schodzi samo)");
        l.addView(asNeeded);
        final LinearLayout regular = column(0);
        l.addView(regular);
        final EditText dose = field(regular, "Ile sztuk dziennie (w dzień brania)", num(m.dose), true);
        final EditText interval = field(regular, "Co ile dni (1 = codziennie)", String.valueOf(Math.max(1, m.interval)), true);
        final Button when = button(regular, "Następna dawka: " + date(next[0]), null);
        text(regular, "Jeśli dzisiejsza dawka już wzięta, wybierz następny termin.", 12);
        when.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Calendar u = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
                u.setTimeInMillis(next[0] * 86400000L);
                new DatePickerDialog(MainActivity.this, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker p, int y, int mo, int d) {
                        next[0] = Math.max(today, Store.day(y, mo, d));
                        when.setText("Następna dawka: " + date(next[0]));
                    }
                }, u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH)).show();
            }
        });
        final EditText alert = field(l, "", String.valueOf(m.alert), true);
        final CompoundButton.OnCheckedChangeListener mode = new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                regular.setVisibility(on ? View.GONE : View.VISIBLE);
                ((TextView) alert.getTag()).setText(on ? "Alert, gdy zostanie tyle sztuk" : "Alert, gdy zapas na tyle dni");
            }
        };
        asNeeded.setOnCheckedChangeListener(mode);
        asNeeded.setChecked(m.interval == 0);
        mode.onCheckedChanged(asNeeded, m.interval == 0);

        form(old == null ? "Nowy lek" : "Edytuj", l, new Action() {
            public void run() {
                String n = name.getText().toString().trim();
                int size = whole(perPack), count = whole(packs), threshold = whole(alert);
                double loose = read(open);
                int every = asNeeded.isChecked() ? 0 : whole(interval);
                double amount = asNeeded.isChecked() ? 1 : read(dose);
                require(n.length() > 0 && size > 0 && count >= 0 && loose >= 0 && threshold >= 0
                        && amount > 0 && (asNeeded.isChecked() || every > 0));
                m.name = n;
                m.perPack = size;
                m.stock = (double) count * size + loose;
                m.interval = every;
                m.dose = amount;
                m.next = next[0];
                m.alert = threshold;
                if (old == null) meds.add(m);
            }
        });
    }
}
