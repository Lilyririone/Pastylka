package pl.leki.zapas;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final String[] FONTS = {"Z telefonu", "Comic (à la Comic Sans)", "Szeryfowa", "Maszynowa", "Odręczna", "Luźna"};
    private static final String[] MODES = {"Jak w telefonie", "Jasny", "Ciemny"};
    private static final int EXPORT = 1, IMPORT = 2;

    private Book book;
    private String loaded;
    private long loadedDay;
    private Palette p;
    private Typeface font, bold;
    private LinearLayout content, nav;
    private ScrollView scroll;
    private int tab = 0, medTab = 0, monthShift = 0;
    private LinearLayout undoBar;
    private final Runnable hideUndo = new Runnable() {
        public void run() { undoBar.setVisibility(View.GONE); }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        int mode = Store.prefs(base).getInt("theme", 0);
        if (Store.prefs(base).getInt("palette", 0) == 5) mode = 2;
        if (mode != 0) {
            Configuration c = new Configuration();
            c.uiMode = mode == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            applyOverrideConfiguration(c);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        int theme = Store.prefs(this).getInt("palette", 0);
        int[] styles = {R.style.T0, R.style.T1, R.style.T2, R.style.T3, R.style.T4, R.style.T5};
        setTheme(styles[theme]);
        super.onCreate(state);
        if (state != null) { tab = state.getInt("tab"); medTab = state.getInt("medTab"); monthShift = state.getInt("month"); }
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        p = new Palette(theme, night);
        loadFont(Store.prefs(this).getInt("font", 0));

        LinearLayout root = column(0);
        root.setBackgroundColor(p.bg);
        scroll = new ScrollView(this);
        content = column(18);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        undoBar = new LinearLayout(this);
        undoBar.setGravity(Gravity.CENTER_VERTICAL);
        undoBar.setPadding(dp(18), dp(6), dp(12), dp(6));
        undoBar.setBackgroundColor(p.tonal);
        undoBar.setVisibility(View.GONE);
        root.addView(undoBar);
        nav = new LinearLayout(this);
        nav.setBackgroundColor(p.card);
        nav.setPadding(dp(6), dp(6), dp(6), dp(6));
        root.addView(nav);
        setContentView(root);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.card);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        Alerts.createChannels(this);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("tab", tab); state.putInt("medTab", medTab); state.putInt("month", monthShift);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // bez zmian w danych zostają te same obiekty, żeby otwarty formularz nie zapisał w próżnię
        Book fresh = Store.load(this);
        String data = Store.prefs(this).getString("v2", "");
        if (book == null || !data.equals(loaded) || loadedDay != Store.today()) book = fresh;
        loaded = data;
        loadedDay = Store.today();
        Alerts.schedule(this);
        Alerts.onChange = new Runnable() {
            public void run() {
                book = Store.load(MainActivity.this);
                loaded = Store.prefs(MainActivity.this).getString("v2", "");
                refresh();
            }
        };
        refresh();
    }

    @Override
    protected void onPause() {
        Alerts.onChange = null;
        super.onPause();
    }

    private void loadFont(int f) {
        if (f == 1) {
            font = Typeface.createFromAsset(getAssets(), "comic.ttf");
            bold = Typeface.createFromAsset(getAssets(), "comic_bold.ttf");
            return;
        }
        String[] family = {"sans-serif", null, "serif", "monospace", "cursive", "casual"};
        font = Typeface.create(family[f], Typeface.NORMAL);
        bold = Typeface.create(family[f], Typeface.BOLD);
    }

    // ---------- klocki ----------

    static String num(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(Math.round(d * 100) / 100.0).replace('.', ',');
    }

    private static String fmt(String pattern, long day) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, new Locale("pl"));
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(day * 86400000L));
    }

    private static String date(long day) { return fmt("d.MM.yyyy", day); }

    private static String time(int minute) { return String.format(Locale.US, "%02d:%02d", minute / 60, minute % 60); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private int medColor(int i) { return Palette.MEDS[i % Palette.MEDS.length]; }

    private LinearLayout column(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        return l;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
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

    private TextView label(LinearLayout parent, String s, int size, int color, boolean strong) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(strong ? bold : font);
        parent.addView(t);
        return t;
    }

    private TextView chip(LinearLayout parent, String s, int fg, int bg, LinearLayout.LayoutParams lp, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(fg);
        t.setTypeface(bold);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setBackground(l == null ? shape(bg, 99)
                : new RippleDrawable(ColorStateList.valueOf(0x33888888), shape(bg, 99), null));
        if (l != null) { t.setMinHeight(dp(46)); t.setOnClickListener(l); }
        parent.addView(t, lp);
        return t;
    }

    private LinearLayout card(LinearLayout parent, int top) {
        LinearLayout c = column(16);
        c.setBackground(shape(p.card, 22));
        c.setElevation(dp(2));
        parent.addView(c, params(-1, -2, 0, 0, top));
        return c;
    }

    private void font(View v) {
        if (v instanceof TextView) ((TextView) v).setTypeface(font);
        if (v instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) font(((ViewGroup) v).getChildAt(i));
    }

    private AlertDialog show(AlertDialog.Builder b) {
        AlertDialog d = b.create();
        d.show();
        font(d.getWindow().getDecorView());
        return d;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void changed() {
        Store.save(this, book);
        loaded = Store.prefs(this).getString("v2", "");
        Alerts.schedule(this);
        Alerts.tidy(this, book);
        refresh();
    }

    /** Zmienia status dawek i przez kilka sekund pozwala to cofnąć. */
    private void mark(final long day, List<Book.Entry> entries, int status) {
        final LinkedHashMap<String, Integer> before = new LinkedHashMap<String, Integer>();
        for (Book.Entry e : entries) {
            before.put(Book.key(e.med, e.slot), e.status);
            book.setStatus(day, e, status, Store.today());
        }
        changed();
        String what = status == Book.TAKEN ? "Wzięte: " : status == Book.SKIPPED ? "Pominięte: " : "Odznaczone: ";
        undoBar.removeAllViews();
        label(undoBar, what + (entries.size() == 1 ? entries.get(0).name : entries.size() + " leki/leków"), 14, p.text, false)
                .setLayoutParams(params(0, -2, 1, 0, 0));
        chip(undoBar, "↩ Cofnij", p.onAccent, p.accent, params(-2, -2, 0, 8, 0), new View.OnClickListener() {
            public void onClick(View v) {
                // wpisy szukane na nowo, bo dane mogły się w międzyczasie przeładować
                for (Book.Entry e : book.day(day, Store.today())) {
                    Integer old = before.get(Book.key(e.med, e.slot));
                    if (old != null) book.setStatus(day, e, old, Store.today());
                }
                undoBar.setVisibility(View.GONE);
                changed();
            }
        });
        undoBar.setVisibility(View.VISIBLE);
        undoBar.removeCallbacks(hideUndo);
        undoBar.postDelayed(hideUndo, 6000);
    }

    // ---------- ekrany ----------

    private void refresh() {
        content.removeAllViews();
        nav.removeAllViews();
        String[] titles = {"Dziś", "Kalendarz", "Leki", "Ustawienia"}, icons = {"☀️", "📅", "💊", "⚙️"};
        for (int i = 0; i < 4; i++) {
            final int n = i;
            TextView t = chip(nav, icons[i] + "\n" + titles[i], i == tab ? p.accent : p.muted, i == tab ? p.tonal : p.card,
                    params(0, -2, 1, 0, 0), new View.OnClickListener() {
                public void onClick(View v) { tab = n; refresh(); scroll.scrollTo(0, 0); }
            });
            t.setTextSize(12);
            t.setPadding(0, dp(6), 0, dp(6));
        }
        label(content, titles[tab], 30, p.text, true);
        if (tab == 0) today();
        else if (tab == 1) calendar();
        else if (tab == 2) medicines();
        else settings();
    }

    private void today() {
        final long today = Store.today();
        label(content, fmt("EEEE, d MMMM", today), 15, p.muted, false);
        for (Med m : book.meds) {
            if (!book.low(m, today)) continue;
            String left = m.interval <= 0 ? num(m.stock) + " szt." : "na " + book.daysLeft(m, today) + " dni";
            chip(content, "⚠️ " + m.name + ": zostało " + left, p.bad(), p.card, params(-1, -2, 0, 0, 8), null);
        }
        ArrayList<Book.Entry> list = book.day(today, today);
        if (list.isEmpty()) label(content, "\nNa dziś nic nie ma ✨", 16, p.muted, false);
        int last = -1;
        LinearLayout column = null;
        for (final Book.Entry e : list) {
            if (e.minute != last) {
                LinearLayout line = row(content, 14);
                line.setGravity(Gravity.TOP);
                label(line, time(e.minute), 15, p.text, true).setMinWidth(dp(54));
                column = column(0);
                line.addView(column, params(0, -2, 1, 0, 0));
                last = e.minute;
                final ArrayList<Book.Entry> waiting = new ArrayList<Book.Entry>();
                for (Book.Entry other : list) if (other.minute == e.minute && other.status == Book.PENDING) waiting.add(other);
                if (waiting.size() > 1) chip(column, "✅ Weź wszystkie (" + waiting.size() + ")", p.onAccent, p.accent,
                        params(-1, -2, 0, 0, 0), new View.OnClickListener() {
                    public void onClick(View v) { mark(today, waiting, Book.TAKEN); }
                });
            }
            LinearLayout outer = new LinearLayout(this);
            outer.setBackground(shape(p.card, 18));
            column.addView(outer, params(-1, -2, 0, 0, column.getChildCount() == 0 ? 0 : 8));
            View stripe = new View(this);
            stripe.setBackground(shape(medColor(e.color), 4));
            LinearLayout.LayoutParams sp = params(dp(6), -1, 0, 10, 0);
            sp.topMargin = sp.bottomMargin = dp(12);
            outer.addView(stripe, sp);
            LinearLayout body = column(12);
            outer.addView(body, params(0, -2, 1, 0, 0));
            label(body, e.name, 18, p.text, true);
            label(body, num(e.qty) + " szt." + (e.status == Book.TAKEN ? "  •  ✅ wzięte" : e.status == Book.SKIPPED ? "  •  ❌ pominięte" : ""),
                    14, p.muted, false);
            LinearLayout actions = row(body, 8);
            toggle(actions, today, e, Book.TAKEN, "✅ Wzięte", p.good(), 0);
            toggle(actions, today, e, Book.SKIPPED, "❌ Pomiń", p.bad(), 8);
        }
        boolean header = false;
        for (final Med m : book.meds) {
            if (m.archived || m.interval != 0) continue;
            if (!header) { label(content, "Doraźne", 18, p.text, true).setPadding(0, dp(18), 0, 0); header = true; }
            chip(content, "− Zużyte: " + m.name + " (" + num(m.stock) + " szt.)", p.accent, p.tonal, params(-1, -2, 0, 0, 8),
                    new View.OnClickListener() { public void onClick(View v) { used(m); } });
        }
    }

    private void toggle(LinearLayout row, final long day, final Book.Entry e, final int status, String text, int color, int left) {
        boolean on = e.status == status;
        chip(row, text, on ? p.card : p.text, on ? color : p.tonal, params(0, -2, 1, left, 0), new View.OnClickListener() {
            public void onClick(View v) {
                mark(day, Collections.singletonList(e), e.status == status ? Book.PENDING : status);
            }
        });
    }

    private void calendar() {
        final long today = Store.today();
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(today * 86400000L);
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, monthShift);
        long first = c.getTimeInMillis() / 86400000L;
        int length = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        int blank = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        LinearLayout head = row(content, 8);
        chip(head, "‹", p.accent, p.tonal, params(dp(52), -2, 0, 0, 0), new View.OnClickListener() {
            public void onClick(View v) { monthShift--; refresh(); }
        });
        label(head, fmt("LLLL yyyy", first), 18, p.text, true).setGravity(Gravity.CENTER);
        head.getChildAt(1).setLayoutParams(params(0, -2, 1, 0, 0));
        chip(head, "›", p.accent, p.tonal, params(dp(52), -2, 0, 0, 0), new View.OnClickListener() {
            public void onClick(View v) { monthShift++; refresh(); }
        });

        Set<Long> ends = new HashSet<Long>();
        for (Med m : book.meds) {
            long r = book.runOut(m, today);
            if (r != Book.NEVER) ends.add(r);
        }
        LinearLayout grid = card(content, 12);
        grid.setPadding(dp(6), dp(10), dp(6), dp(10));
        LinearLayout week = row(grid, 0);
        for (String s : new String[]{"pn", "wt", "śr", "cz", "pt", "so", "nd"}) {
            label(week, s, 12, p.muted, false).setGravity(Gravity.CENTER);
            week.getChildAt(week.getChildCount() - 1).setLayoutParams(params(0, -2, 1, 0, 0));
        }
        for (int cell = 0; cell < blank + length || cell % 7 != 0; cell++) {
            if (cell % 7 == 0) week = row(grid, 4);
            int n = cell - blank + 1;
            if (n < 1 || n > length) { week.addView(new View(this), params(0, dp(52), 1, 0, 0)); continue; }
            final long day = first + n - 1;
            PieDay pie = new PieDay(this, p, font, n, book.day(day, today), day == today, ends.contains(day));
            pie.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { dayDialog(day); }
            });
            week.addView(pie, params(0, dp(52), 1, 0, 0));
        }
        label(content, "🟢 wzięte   ⚪ automatycznie   🔴 pominięte\nPusty pierścień: jeszcze przed Tobą\nCzerwona kropka: coś się kończy",
                13, p.muted, false).setPadding(0, dp(12), 0, 0);
    }

    private void dayDialog(final long day) {
        final long today = Store.today();
        final ArrayList<Book.Entry> list = book.day(day, today);
        StringBuilder ending = new StringBuilder();
        for (Med m : book.meds) if (book.runOut(m, today) == day) ending.append("🔴 Kończy się: ").append(m.name).append('\n');
        String[] items = new String[list.size()];
        for (int i = 0; i < items.length; i++) {
            Book.Entry e = list.get(i);
            String s = e.status == Book.TAKEN ? "✅ " : e.status == Book.SKIPPED ? "❌ " : e.status == Book.AUTO ? "☑️ " : "◻️ ";
            items[i] = s + time(e.minute) + "  " + e.name + ", " + num(e.qty) + " szt.";
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(fmt("d MMMM yyyy", day)).setPositiveButton("Zamknij", null);
        LinearLayout body = column(16);
        if (ending.length() > 0) label(body, ending.toString().trim(), 15, p.bad(), true);
        if (items.length == 0) label(body, "Brak dawek", 15, p.muted, false);
        final AlertDialog[] dialog = new AlertDialog[1];
        for (int i = 0; i < items.length; i++) {
            final Book.Entry e = list.get(i);
            chip(body, items[i], p.text, p.tonal, params(-1, -2, 0, 0, 8), day > today ? null : new View.OnClickListener() {
                public void onClick(View v) {
                    dialog[0].dismiss();
                    final int none = day < today ? Book.AUTO : Book.PENDING;
                    show(new AlertDialog.Builder(MainActivity.this).setTitle(e.name)
                            .setItems(new String[]{"✅ Wzięte", "❌ Pominięte", day < today ? "☑️ Automatycznie" : "◻️ Nieoznaczone"},
                                    new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            book.setStatus(day, e, w == 0 ? Book.TAKEN : w == 1 ? Book.SKIPPED : none, today);
                            changed();
                            dayDialog(day);
                        }
                    }));
                }
            });
        }
        ScrollView s = new ScrollView(this);
        s.addView(body);
        dialog[0] = show(b.setView(s));
    }

    private void medicines() {
        final long today = Store.today();
        LinearLayout tabs = row(content, 10);
        String[] names = {"Biorę", "Planowane", "Archiwum"};
        for (int i = 0; i < 3; i++) {
            final int n = i;
            chip(tabs, names[i], i == medTab ? p.onAccent : p.text, i == medTab ? p.accent : p.tonal, params(0, -2, 1, i == 0 ? 0 : 8, 0),
                    new View.OnClickListener() { public void onClick(View v) { medTab = n; refresh(); } });
        }
        chip(content, "📈 Oś zapasu", p.accent, p.card, params(-1, -2, 0, 0, 10), new View.OnClickListener() {
            public void onClick(View v) { timeline(); }
        });
        int shown = 0;
        for (final Med m : book.meds) {
            if ((m.archived ? 2 : m.planned(today) ? 1 : 0) != medTab) continue;
            shown++;
            boolean low = book.low(m, today);
            LinearLayout c = card(content, 12);
            LinearLayout head = row(c, 0);
            View dot = new View(this);
            dot.setBackground(shape(medColor(m.color), 99));
            head.addView(dot, params(dp(14), dp(14), 0, 0, 0));
            LinearLayout title = column(0);
            head.addView(title, params(0, -2, 1, 10, 0));
            label(title, m.name, 20, p.text, true);
            StringBuilder how = new StringBuilder();
            if (m.interval == 0) how.append("doraźnie");
            else {
                how.append(m.interval == 1 ? "codziennie" : "co " + m.interval + " dni");
                for (Med.Dose d : m.doses) how.append('\n').append(time(d.minute)).append(" • ").append(num(d.qty)).append(" szt.");
                if (m.remind) how.append("\n🔔 przypomnienia");
            }
            label(title, how.toString(), 14, p.muted, false);
            if (!m.archived) {
                long left = book.daysLeft(m, today);
                chip(head, m.interval == 0 ? num(m.stock) + " szt." : left == Book.NEVER ? "∞" : left + " dni",
                        low ? p.bad() : p.good(), p.tonal, params(-2, -2, 0, 8, 0), null);
            }
            long packs = (long) (m.stock / m.perPack);
            label(c, num(m.stock) + " szt.  •  " + packs + " × " + m.perPack + " + " + num(m.stock - packs * m.perPack), 14, p.text, false)
                    .setPadding(0, dp(8), 0, 0);
            long runOut = book.runOut(m, today);
            if (m.archived) label(c, date(m.start) + " – " + date(Math.max(m.start, m.end)), 13, p.muted, false);
            else if (m.planned(today)) label(c, "Od " + date(m.start), 13, p.muted, false);
            if (runOut != Book.NEVER) label(c, "Zabraknie " + date(runOut), 13, low ? p.bad() : p.muted, false);
            LinearLayout actions = row(c, 12);
            if (m.archived) chip(actions, "↩ Przywróć", p.accent, p.tonal, params(0, -2, 1, 0, 0), new View.OnClickListener() {
                public void onClick(View v) {
                    m.archived = false; m.end = 0;
                    m.start = m.first = m.rolled = today;
                    medTab = 0;
                    changed();
                }
            });
            else chip(actions, "+ Kupione", p.accent, p.tonal, params(0, -2, 1, 0, 0), new View.OnClickListener() {
                public void onClick(View v) { bought(m); }
            });
            chip(actions, "⋯", p.accent, p.tonal, params(dp(56), -2, 0, 8, 0), new View.OnClickListener() {
                public void onClick(View v) { menu(m); }
            });
        }
        if (shown == 0) label(content, "\nPusto tutaj", 16, p.muted, false);
        chip(content, "+ Dodaj lek", p.onAccent, p.accent, params(-1, -2, 0, 0, 16), new View.OnClickListener() {
            public void onClick(View v) { edit(null); }
        });
    }

    private void menu(final Med m) {
        final String[] items = m.archived ? new String[]{"Usuń"}
                : new String[]{"Edytuj / popraw stan", "Przenieś do archiwum", "Usuń"};
        show(new AlertDialog.Builder(this).setTitle(m.name).setItems(items, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int w) {
                if (items[w].startsWith("Edytuj")) edit(m);
                else if (items[w].startsWith("Przenieś")) {
                    m.archived = true; m.end = Store.today() - 1;
                    changed();
                } else show(new AlertDialog.Builder(MainActivity.this).setTitle("Usunąć „" + m.name + "”?")
                        .setMessage("Historia w kalendarzu zostanie.")
                        .setPositiveButton("Usuń", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d2, int w2) { book.meds.remove(m); changed(); }
                        }).setNegativeButton("Anuluj", null));
            }
        }));
    }

    /** Paski od dziś do końca zapasu, czerwona końcówka to próg alertu. */
    private void timeline() {
        long today = Store.today(), max = 30;
        for (Med m : book.meds) {
            long left = book.daysLeft(m, today);
            if (left != Book.NEVER) max = Math.max(max, Math.min(365, left));
        }
        LinearLayout body = column(18);
        label(body, "dziś → " + date(today + max), 13, p.muted, false);
        for (Med m : book.meds) {
            long left = book.daysLeft(m, today);
            if (left == Book.NEVER) continue;
            label(body, m.name + ": do " + date(today + left), 15, p.text, true).setPadding(0, dp(14), 0, dp(4));
            float shown = Math.min(left, max), red = Math.min(shown, m.alert);
            LinearLayout bar = new LinearLayout(this);
            bar.setBackground(shape(p.tonal, 8));
            body.addView(bar, params(-1, dp(14), 0, 0, 0));
            View ok = new View(this), end = new View(this), rest = new View(this);
            ok.setBackgroundColor(medColor(m.color));
            end.setBackgroundColor(p.bad());
            bar.addView(ok, new LinearLayout.LayoutParams(0, -1, shown - red));
            bar.addView(end, new LinearLayout.LayoutParams(0, -1, red));
            bar.addView(rest, new LinearLayout.LayoutParams(0, -1, max - shown));
        }
        ScrollView s = new ScrollView(this);
        s.addView(body);
        show(new AlertDialog.Builder(this).setTitle("Oś zapasu").setView(s).setPositiveButton("Zamknij", null));
    }

    private void choose(String title, final String[] items, final String key, int current) {
        show(new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items, current, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int w) {
                Store.prefs(MainActivity.this).edit().putInt(key, w).apply();
                d.dismiss();
                recreate();
            }
        }));
    }

    private void setting(int icon, String title, String value, View.OnClickListener l) {
        LinearLayout c = card(content, 10);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setColorFilter(p.accent);
        c.addView(image, params(dp(24), dp(24), 0, 0, 0));
        LinearLayout text = column(0);
        c.addView(text, params(0, -2, 1, 14, 0));
        label(text, title, 17, p.text, true);
        label(text, value, 14, p.muted, false);
        c.setOnClickListener(l);
    }

    private void settings() {
        final int palette = Store.prefs(this).getInt("palette", 0), mode = Store.prefs(this).getInt("theme", 0),
                f = Store.prefs(this).getInt("font", 0),
                hour = Store.prefs(this).getInt("hour", 10), minute = Store.prefs(this).getInt("minute", 0);
        setting(R.drawable.set_theme, "Motyw", Palette.NAMES[palette], new View.OnClickListener() {
            public void onClick(View v) { choose("Motyw", Palette.NAMES, "palette", palette); }
        });
        if (palette != 5) setting(R.drawable.set_mode, "Jasny / ciemny", MODES[mode], new View.OnClickListener() {
            public void onClick(View v) { choose("Jasny / ciemny", MODES, "theme", mode); }
        });
        setting(R.drawable.set_font, "Czcionka", FONTS[f], new View.OnClickListener() {
            public void onClick(View v) { choose("Czcionka", FONTS, "font", f); }
        });
        setting(R.drawable.set_bell, "Alert o kończącym się zapasie", time(hour * 60 + minute), new View.OnClickListener() {
            public void onClick(View v) {
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker t, int h, int m) {
                        Store.prefs(MainActivity.this).edit().putInt("hour", h).putInt("minute", m).apply();
                        Alerts.schedule(MainActivity.this);
                        refresh();
                    }
                }, hour, minute, true).show();
            }
        });
        setting(R.drawable.set_repeat, "Ponawianie przypomnień", repeatSummary(), new View.OnClickListener() {
            public void onClick(View v) { repeats(); }
        });
        setting(R.drawable.set_test, "Test powiadomienia", "Wyślij próbne teraz", new View.OnClickListener() {
            public void onClick(View v) {
                if (Alerts.test(MainActivity.this)) return;
                toast("Powiadomienia są wyłączone. Włącz je dla Pastylki.");
                startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                        .putExtra("android.provider.extra.APP_PACKAGE", getPackageName()));
            }
        });
        setting(R.drawable.set_save, "Zapisz kopię", "Leki i historia do pliku", new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_TITLE, "pastylka-" + fmt("yyyy-MM-dd", Store.today()) + ".json"), EXPORT);
            }
        });
        setting(R.drawable.set_restore, "Przywróć z kopii", "Zastępuje obecne leki i historię", new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*"), IMPORT);
            }
        });
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
        label(content, "Pastylka " + version, 13, p.muted, false).setPadding(0, dp(14), 0, 0);
    }

    private String repeatSummary() {
        SharedPreferences s = Store.prefs(this);
        if (!s.getBoolean("repeat", true)) return "Wyłączone";
        String text = "Ile razy: " + s.getInt("repeatCount", 2) + ", po " + s.getInt("repeatFirst", 15)
                + " min, potem co " + s.getInt("repeatEvery", 15) + " min";
        if (s.getBoolean("quiet", true))
            text += "\nCisza nocna " + time(s.getInt("quietFrom", 0)) + "–" + time(s.getInt("quietTo", 7 * 60));
        return text;
    }

    private TextView clock(LinearLayout parent, final String prefix, final int[] value) {
        final TextView[] t = new TextView[1];
        t[0] = chip(parent, prefix + time(value[0]), p.text, p.tonal, params(-1, -2, 0, 0, 6), new View.OnClickListener() {
            public void onClick(View v) {
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker picker, int h, int m) {
                        value[0] = h * 60 + m;
                        t[0].setText(prefix + time(value[0]));
                    }
                }, value[0] / 60, value[0] % 60, true).show();
            }
        });
        return t[0];
    }

    private void repeats() {
        final SharedPreferences s = Store.prefs(this);
        LinearLayout l = column(20);
        final CheckBox on = new CheckBox(this);
        on.setText("Przypominaj ponownie, gdy nie oznaczę dawki");
        on.setChecked(s.getBoolean("repeat", true));
        l.addView(on);
        final EditText count = field(l, "Ile razy ponowić (1–20)", String.valueOf(s.getInt("repeatCount", 2)), true);
        final EditText first = field(l, "Pierwsze po ilu minutach", String.valueOf(s.getInt("repeatFirst", 15)), true);
        final EditText every = field(l, "Kolejne co ile minut", String.valueOf(s.getInt("repeatEvery", 15)), true);
        label(l, "Przy odstępach poniżej 10 min uśpiony telefon może opóźniać przypomnienia.", 13, p.muted, false);
        final CheckBox quiet = new CheckBox(this);
        quiet.setText("Cisza nocna dla ponowień");
        quiet.setChecked(s.getBoolean("quiet", true));
        l.addView(quiet);
        final int[] from = {s.getInt("quietFrom", 0)}, to = {s.getInt("quietTo", 7 * 60)};
        clock(l, "Od ", from);
        clock(l, "Do ", to);
        font(l);
        form("Ponawianie przypomnień", l, new Action() {
            public void run() {
                int n = whole(count), a = whole(first), b = whole(every);
                require(n >= 1 && n <= 20 && a >= 1 && a <= 720 && b >= 1 && b <= 720);
                s.edit().putBoolean("repeat", on.isChecked()).putInt("repeatCount", n).putInt("repeatFirst", a)
                        .putInt("repeatEvery", b).putBoolean("quiet", quiet.isChecked())
                        .putInt("quietFrom", from[0]).putInt("quietTo", to[0]).apply();
            }
        });
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (request == EXPORT) {
                OutputStream out = getContentResolver().openOutputStream(uri, "wt");
                try { out.write(Store.json(Store.load(this)).toString().getBytes("UTF-8")); }
                finally { out.close(); }
                toast("Kopia zapisana");
            } else if (request == IMPORT) {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try {
                    byte[] buf = new byte[8192];
                    for (int n; (n = in.read(buf)) > 0; ) {
                        bytes.write(buf, 0, n);
                        if (bytes.size() > 10000000) throw new IOException("za duży plik");
                    }
                } finally { in.close(); }
                final Book loaded = Store.parse(new JSONObject(bytes.toString("UTF-8")));
                show(new AlertDialog.Builder(this).setTitle("Przywrócić kopię?")
                        .setMessage("Leków w kopii: " + loaded.meds.size() + ". Obecne dane zostaną zastąpione.")
                        .setPositiveButton("Przywróć", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                loaded.roll(Store.today());
                                book = loaded;
                                changed();
                            }
                        }).setNegativeButton("Anuluj", null));
            }
        } catch (Exception e) {
            toast(request == EXPORT ? "Nie udało się zapisać kopii" : "To nie wygląda na kopię z tej apki");
        }
    }

    // ---------- formularze ----------

    private EditText field(LinearLayout parent, String text, String value, boolean number) {
        TextView t = label(parent, text, 13, p.muted, false);
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(value);
        e.setTag(t);
        parent.addView(e);
        return e;
    }

    private static double read(EditText e) { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); }

    private static int whole(EditText e) { return Integer.parseInt(e.getText().toString().trim()); }

    private static void require(boolean ok) { if (!ok) throw new IllegalArgumentException(); }

    private interface Action { void run(); }

    /** Okienko, które nie zamyka się przy błędnych danych. */
    private void form(String title, View body, final Action save) {
        ScrollView s = new ScrollView(this);
        s.addView(body);
        final AlertDialog d = show(new AlertDialog.Builder(this).setTitle(title).setView(s)
                .setPositiveButton("Zapisz", null).setNegativeButton("Anuluj", null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try { save.run(); }
                catch (IllegalArgumentException e) { toast("Sprawdź pola"); return; }
                d.dismiss();
                changed();
            }
        });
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

    private static class DoseRow {
        int slot, minute;
        EditText qty;
        View view;
    }

    private void doseRow(final LinearLayout parent, final ArrayList<DoseRow> rows, int slot, int minute, double qty) {
        final DoseRow r = new DoseRow();
        r.slot = slot; r.minute = minute;
        LinearLayout line = row(parent, 4);
        r.view = line;
        final TextView[] clock = new TextView[1];
        clock[0] = chip(line, "🕒 " + time(minute), p.text, p.tonal, params(-2, -2, 0, 0, 0), new View.OnClickListener() {
            public void onClick(View v) {
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker t, int h, int m) {
                        r.minute = h * 60 + m;
                        clock[0].setText("🕒 " + time(r.minute));
                    }
                }, r.minute / 60, r.minute % 60, true).show();
            }
        });
        r.qty = new EditText(this);
        r.qty.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        r.qty.setText(num(qty));
        r.qty.setGravity(Gravity.CENTER);
        line.addView(r.qty, params(0, -2, 1, 8, 0));
        label(line, "szt.", 14, p.muted, false);
        chip(line, "✕", p.bad(), p.tonal, params(dp(46), -2, 0, 8, 0), new View.OnClickListener() {
            public void onClick(View v) {
                rows.remove(r);
                parent.removeView(r.view);
            }
        });
        rows.add(r);
        font(line);
    }

    private void edit(final Med old) {
        final long today = Store.today();
        final Med m = old != null ? old : new Med();
        if (old == null) {
            m.id = book.nextId(); m.color = book.meds.size() % Palette.MEDS.length;
            m.start = m.first = today;
        }
        long upcoming = Math.max(today, m.first);
        if (m.interval > 0) {
            long off = (upcoming - m.first) % m.interval;
            if (off != 0) upcoming += m.interval - off;
        }
        final long shownDay = upcoming;
        final long[] next = {upcoming};
        final int[] color = {m.color};

        LinearLayout l = column(20);
        final EditText name = field(l, "Nazwa", m.name, false);
        label(l, "Kolor", 13, p.muted, false);
        final LinearLayout colors = row(l, 4);
        final Runnable[] paint = new Runnable[1];
        paint[0] = new Runnable() {
            public void run() {
                colors.removeAllViews();
                for (int i = 0; i < Palette.MEDS.length; i++) {
                    final int n = i;
                    TextView t = new TextView(MainActivity.this);
                    t.setText(i == color[0] ? "✓" : "");
                    t.setGravity(Gravity.CENTER);
                    t.setTextColor(0xFFFFFFFF);
                    t.setBackground(shape(Palette.MEDS[i], 99));
                    t.setContentDescription("Kolor " + (i + 1));
                    t.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) { color[0] = n; paint[0].run(); }
                    });
                    colors.addView(t, params(0, dp(34), 1, i == 0 ? 0 : 4, 0));
                }
            }
        };
        paint[0].run();
        final EditText perPack = field(l, "Sztuk w opakowaniu", String.valueOf(m.perPack), true);
        long full = (long) (m.stock / m.perPack);
        final EditText packs = field(l, "Nieotwarte opakowania", String.valueOf(full), true);
        final EditText open = field(l, "Sztuki w otwartych", num(m.stock - full * m.perPack), true);
        final CheckBox asNeeded = new CheckBox(this);
        asNeeded.setText("Doraźnie (nic nie schodzi samo)");
        l.addView(asNeeded);

        final LinearLayout regular = column(0);
        l.addView(regular);
        final EditText interval = field(regular, "Co ile dni (1 = codziennie)", String.valueOf(Math.max(1, m.interval)), true);
        label(regular, "Pierwsza / następna dawka", 13, p.muted, false);
        final TextView[] when = new TextView[1];
        when[0] = chip(regular, date(next[0]), p.text, p.tonal, params(-1, -2, 0, 0, 4), new View.OnClickListener() {
            public void onClick(View v) {
                Calendar u = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
                u.setTimeInMillis(next[0] * 86400000L);
                new DatePickerDialog(MainActivity.this, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker d, int y, int mo, int day) {
                        next[0] = Math.max(today, Store.day(y, mo, day));
                        when[0].setText(date(next[0]));
                    }
                }, u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH)).show();
            }
        });
        label(regular, "Pory brania", 13, p.muted, false).setPadding(0, dp(10), 0, 0);
        final LinearLayout doses = column(0);
        regular.addView(doses);
        final ArrayList<DoseRow> rows = new ArrayList<DoseRow>();
        final int[] slot = {0};
        for (Med.Dose d : m.doses) {
            doseRow(doses, rows, d.slot, d.minute, d.qty);
            slot[0] = Math.max(slot[0], d.slot);
        }
        if (rows.isEmpty()) doseRow(doses, rows, ++slot[0], 10 * 60, 1);
        chip(regular, "+ Dodaj porę", p.accent, p.tonal, params(-1, -2, 0, 0, 6), new View.OnClickListener() {
            public void onClick(View v) { doseRow(doses, rows, ++slot[0], 20 * 60, 1); }
        });
        final CheckBox remind = new CheckBox(this);
        remind.setText("Przypominaj o porach brania");
        remind.setChecked(m.remind);
        regular.addView(remind);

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
        font(l);

        form(old == null ? "Nowy lek" : "Edytuj", l, new Action() {
            public void run() {
                String n = name.getText().toString().trim();
                int size = whole(perPack), count = whole(packs), threshold = whole(alert);
                double loose = read(open);
                int every = asNeeded.isChecked() ? 0 : whole(interval);
                require(n.length() > 0 && size > 0 && count >= 0 && loose >= 0 && threshold >= 0
                        && (asNeeded.isChecked() || (every > 0 && !rows.isEmpty())));
                ArrayList<Med.Dose> list = new ArrayList<Med.Dose>();
                if (every > 0) for (DoseRow r : rows) {
                    double q = read(r.qty);
                    require(q > 0);
                    list.add(new Med.Dose(r.slot, r.minute, q));
                }
                // data ruszona, nowy lek albo zmiana częstotliwości: liczymy od wybranego dnia
                if (old == null || next[0] != shownDay || every != m.interval) {
                    boolean notStarted = old == null || m.start > today;
                    m.first = next[0];
                    if (notStarted) m.start = next[0];
                }
                m.name = n;
                m.color = color[0];
                m.perPack = size;
                m.stock = (double) count * size + loose;
                m.interval = every;
                m.alert = threshold;
                m.remind = every > 0 && remind.isChecked();
                m.doses.clear();
                m.doses.addAll(list);
                m.rolled = today;
                if (old == null) {
                    book.meds.add(m);
                    medTab = m.planned(today) ? 1 : 0;
                }
            }
        });
    }
}
