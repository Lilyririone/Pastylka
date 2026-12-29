package pl.leki.zapas;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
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
        list = column(20);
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

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        int mode = Store.prefs(base).getInt("theme", 0); // 0 system, 1 jasny, 2 ciemny
        if (mode != 0) {
            Configuration c = new Configuration();
            c.uiMode = mode == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            applyOverrideConfiguration(c);
        }
    }

    private int color(int id) {
        return getResources().getColor(id, getTheme());
    }

    private GradientDrawable shape(int colorId, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color(colorId));
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView label(LinearLayout parent, String s, int size, int colorId, boolean bold) {
        TextView t = text(parent, s, size);
        t.setTextColor(color(colorId));
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView chip(ViewGroup parent, String s, int fg, int bg, ViewGroup.LayoutParams lp, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(color(fg));
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(9), dp(14), dp(9));
        t.setBackground(l == null ? shape(bg, 99)
                : new RippleDrawable(ColorStateList.valueOf(0x33888888), shape(bg, 99), null));
        if (l != null) {
            t.setMinHeight(dp(48));
            t.setOnClickListener(l);
        }
        parent.addView(t, lp);
        return t;
    }

    private LinearLayout.LayoutParams params(int w, int h, int weight, int left, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h, weight);
        lp.leftMargin = dp(left);
        lp.topMargin = dp(top);
        return lp;
    }

    private LinearLayout row(LinearLayout parent, int top) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(r, params(-1, -2, 0, 0, top));
        return r;
    }

    private void refresh() {
        list.removeAllViews();
        long today = Store.today();
        int low = 0;
        for (Med m : meds) if (m.low(today)) low++;

        label(list, "Zapas leków", 30, R.color.text, true);
        label(list, meds.isEmpty() ? "Dodaj pierwszy lek" : low == 0 ? "Wszystko pod kontrolą ✨" : "Do uzupełnienia: " + low,
                15, low == 0 ? R.color.muted : R.color.bad, false);

        final int hour = Store.prefs(this).getInt("hour", 10), minute = Store.prefs(this).getInt("minute", 0);
        final int theme = Store.prefs(this).getInt("theme", 0);
        LinearLayout settings = row(list, 14);
        chip(settings, String.format(Locale.US, "🔔 %02d:%02d", hour, minute), R.color.text, R.color.card,
                params(-2, -2, 0, 0, 0), new View.OnClickListener() {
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
        final String[] themes = {"Jak w telefonie", "Jasny", "Ciemny"};
        chip(settings, "🎨 " + themes[theme], R.color.text, R.color.card,
                params(-2, -2, 0, 8, 0), new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Motyw")
                        .setSingleChoiceItems(themes, theme, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Store.prefs(MainActivity.this).edit().putInt("theme", w).apply();
                                d.dismiss();
                                recreate();
                            }
                        }).show();
            }
        });

        for (final Med m : meds) card(m, today);

        chip(list, "+ Dodaj lek", R.color.on_accent, R.color.accent, params(-1, -2, 0, 0, 18), new View.OnClickListener() {
            public void onClick(View v) { edit(null); }
        });
    }

    private void card(final Med m, long today) {
        boolean low = m.low(today);
        LinearLayout c = column(18);
        c.setBackground(shape(R.color.card, 22));
        c.setElevation(dp(2));
        list.addView(c, params(-1, -2, 0, 0, 14));

        LinearLayout head = row(c, 0);
        LinearLayout title = column(0);
        head.addView(title, params(0, -2, 1, 0, 0));
        label(title, m.name, 20, R.color.text, true);
        label(title, m.interval <= 0 ? "doraźnie" : num(m.dose) + " szt. " + (m.interval == 1 ? "codziennie" : "co " + m.interval + " dni"),
                14, R.color.muted, false);
        chip(head, m.interval <= 0 ? num(m.stock) + " szt." : m.daysLeft(today) + " dni",
                low ? R.color.bad : R.color.ok, low ? R.color.bad_bg : R.color.ok_bg, params(-2, -2, 0, 10, 0), null);

        if (m.interval > 0) {
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(30); // pełny pasek = miesiąc lub więcej
            bar.setProgress((int) Math.min(30, m.daysLeft(today)));
            bar.setProgressTintList(ColorStateList.valueOf(color(low ? R.color.bad : R.color.accent)));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(color(R.color.track)));
            c.addView(bar, params(-1, dp(8), 0, 0, 14));
        }

        long packs = (long) (m.stock / m.perPack);
        label(c, num(m.stock) + " szt.  •  " + packs + " × " + m.perPack + " + " + num(m.stock - packs * m.perPack), 14, R.color.text, false)
                .setPadding(0, dp(10), 0, 0);
        if (m.interval > 0) label(c, "Zabraknie " + date(m.runOut()), 13, low ? R.color.bad : R.color.muted, false);

        LinearLayout actions = row(c, 12);
        chip(actions, "+ Kupione", R.color.accent, R.color.tonal, params(0, -2, 1, 0, 0), new View.OnClickListener() {
            public void onClick(View v) { bought(m); }
        });
        if (m.interval <= 0) chip(actions, "− Zużyte", R.color.accent, R.color.tonal, params(0, -2, 1, 8, 0), new View.OnClickListener() {
            public void onClick(View v) { used(m); }
        });
        chip(actions, "⋯", R.color.accent, R.color.tonal, params(dp(56), -2, 0, 8, 0), new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle(m.name)
                        .setItems(new String[]{"Edytuj / popraw stan", "Usuń"}, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                if (which == 0) edit(m);
                                else confirmDelete(m);
                            }
                        }).show();
            }
        });
    }

    private void confirmDelete(final Med m) {
        new AlertDialog.Builder(this).setTitle("Usunąć „" + m.name + "”?")
                .setPositiveButton("Usuń", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { meds.remove(m); changed(); }
                }).setNegativeButton("Anuluj", null).show();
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
