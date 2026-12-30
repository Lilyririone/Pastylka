package pl.leki.zapas;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;

/** Codzienny alert o zapasie i przypomnienia o dawkach. */
public class Alerts extends BroadcastReceiver {
    private static final String CHECK = "pl.leki.zapas.CHECK", DOSE = "pl.leki.zapas.DOSE",
            TAKE = "pl.leki.zapas.TAKE", SKIP = "pl.leki.zapas.SKIP",
            SNOOZE = "pl.leki.zapas.SNOOZE", AGAIN = "pl.leki.zapas.AGAIN";
    private static final int SNOOZE_MINUTES = 15;

    /** Ustawiane, gdy apka jest na ekranie, żeby odświeżyła się po przycisku z powiadomienia. */
    static Runnable onChange;

    @Override
    public void onReceive(Context c, Intent i) {
        String action = i.getAction();
        long day = i.getLongExtra("day", 0);
        int minute = i.getIntExtra("minute", 0);
        int done = i.getIntExtra("done", 0);   // ile ponowień już było
        if (CHECK.equals(action)) notifyLow(c);
        else if (TAKE.equals(action)) mark(c, day, minute, Book.TAKEN);
        else if (SKIP.equals(action)) mark(c, day, minute, Book.SKIPPED);
        else if (SNOOZE.equals(action)) snooze(c, day, minute, done);
        else if (AGAIN.equals(action)) {
            // cisza nocna wycisza tylko automatyczne ponowienia, nie drzemkę
            boolean silent = i.getBooleanExtra("auto", false) && quietNow(c);
            remindAgain(c, day, minute, done, silent);
        }
        else {
            if (DOSE.equals(action)) remindAgain(c, day, minute, 0, false);
            schedule(c);
        }
    }

    /** Dawka jeszcze nieoznaczona; po północy liczy się też ta zapisana automatycznie. */
    private static boolean open(Book.Entry e, long day, long today) {
        return e.status == Book.PENDING || (day < today && e.status == Book.AUTO);
    }

    private static Intent dose(Context c, String action, long day, int minute) {
        return new Intent(c, Alerts.class).setAction(action).putExtra("day", day).putExtra("minute", minute);
    }

    private static void dismiss(Context c, int minute) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(1000 + minute);
    }

    private static void mark(Context c, long day, int minute, int status) {
        Book b = Store.load(c);
        long today = Store.today();
        for (Book.Entry e : b.day(day, today)) {
            Med m = b.find(e.med);
            if (e.minute == minute && m != null && m.remind && open(e, day, today)) b.setStatus(day, e, status, today);
        }
        Store.save(c, b);
        dismiss(c, minute);
        schedule(c);
        if (onChange != null) onChange.run();
    }

    /** Drzemka zastępuje zaplanowane ponowienie (ten sam kod), a potem seria idzie dalej. */
    private static void snooze(Context c, long day, int minute, int done) {
        dismiss(c, minute);
        exact(c, System.currentTimeMillis() + SNOOZE_MINUTES * 60000L,
                pending(c, 10000 + minute, dose(c, AGAIN, day, minute).putExtra("done", done)));
    }

    private static boolean quietNow(Context c) {
        SharedPreferences s = Store.prefs(c);
        if (!s.getBoolean("quiet", true)) return false;
        Calendar n = Calendar.getInstance();
        return Repeats.quiet(n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE),
                s.getInt("quietFrom", 0), s.getInt("quietTo", 7 * 60));
    }

    /** Pokazuje przypomnienie i, jeśli dawka dalej nieoznaczona, planuje następne. */
    private static void remindAgain(Context c, long day, int minute, int done, boolean silent) {
        if (!notifyDose(c, day, minute, done, silent)) return;
        SharedPreferences s = Store.prefs(c);
        if (!s.getBoolean("repeat", true)) return;
        int wait = Repeats.delay(done, s.getInt("repeatCount", 2), s.getInt("repeatFirst", 15), s.getInt("repeatEvery", 15));
        if (wait < 0) return;
        exact(c, System.currentTimeMillis() + wait * 60000L, pending(c, 10000 + minute,
                dose(c, AGAIN, day, minute).putExtra("done", done + 1).putExtra("auto", true)));
    }

    /** Usuwa z paska przypomnienia o dzisiejszych dawkach oznaczonych już w apce. */
    static void tidy(Context c, Book b) {
        long today = Store.today();
        java.util.HashSet<Integer> open = new java.util.HashSet<Integer>(), all = new java.util.HashSet<Integer>();
        for (Book.Entry e : b.day(today, today)) {
            all.add(e.minute);
            if (e.status == Book.PENDING) open.add(e.minute);
        }
        for (int minute : all) if (!open.contains(minute)) dismiss(c, minute);
    }

    static boolean test(Context c) {
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        try { // od API 24, stąd refleksja
            if (!(Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(n)) return false;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        show(c, "dose", 2, "Test powiadomienia", "Działa! Tak będą wyglądać przypomnienia.", -1, 0, 0);
        return true;
    }

    private static void exact(Context c, long at, PendingIntent p) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (SecurityException denied) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        }
    }

    private static PendingIntent pending(Context c, int code, Intent i) {
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static long millis(long day, int minute) {
        Calendar t = Calendar.getInstance();
        t.add(Calendar.DAY_OF_MONTH, (int) (day - Store.today()));
        t.set(Calendar.HOUR_OF_DAY, minute / 60);
        t.set(Calendar.MINUTE, minute % 60);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        return t.getTimeInMillis();
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        int minute = Store.prefs(c).getInt("hour", 10) * 60 + Store.prefs(c).getInt("minute", 0);
        long first = millis(Store.today(), minute);
        if (first <= System.currentTimeMillis()) first = millis(Store.today() + 1, minute);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, first, AlarmManager.INTERVAL_DAY,
                pending(c, 0, new Intent(c, Alerts.class).setAction(CHECK)));

        am.cancel(pending(c, 1, new Intent(c, Alerts.class).setAction(DOSE)));
        Book b = Store.load(c);
        long today = Store.today();
        for (long day = today; day < today + 60; day++) {
            for (Book.Entry e : b.day(day, today)) {
                Med m = b.find(e.med);
                if (e.status != Book.PENDING || m == null || !m.remind) continue;
                long at = millis(day, e.minute);
                if (at <= System.currentTimeMillis()) continue;
                exact(c, at, pending(c, 1, dose(c, DOSE, day, e.minute)));
                return;
            }
        }
    }

    /** Kanały są od API 26, a android.jar z apt to API 23, stąd refleksja. */
    private static void channel(Context c, String id, String name, int importance) {
        try {
            Class<?> ch = Class.forName("android.app.NotificationChannel");
            Object channel = ch.getConstructor(String.class, CharSequence.class, int.class).newInstance(id, name, importance);
            NotificationManager.class.getMethod("createNotificationChannel", ch)
                    .invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), channel);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static void createChannels(Context c) {
        channel(c, "low", "Kończące się leki", 3);
        channel(c, "dose", "Pory brania", 4);
    }

    @SuppressWarnings("deprecation")
    private static void action(Context c, Notification.Builder b, String label, String action, long day, int minute, int done) {
        b.addAction(0, label, pending(c, 1000 + minute, dose(c, action, day, minute).putExtra("done", done)));
    }

    /** day < 0 oznacza powiadomienie bez przycisków. */
    private static void show(Context c, String channel, int id, String title, String text, long day, int minute, int done) {
        createChannels(c);
        try {
            Notification.Builder b = new Notification.Builder(c);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, channel);
            b.setSmallIcon(R.drawable.notif).setContentTitle(title)
                    .setContentText(text.replace("\n", ", "))
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(c, 0,
                            new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
            if (day >= 0) {
                action(c, b, text.indexOf('\n') >= 0 ? "Wzięte wszystkie" : "Wzięte", TAKE, day, minute, done);
                action(c, b, "Pomiń", SKIP, day, minute, done);
                action(c, b, "Za " + SNOOZE_MINUTES + " min", SNOOZE, day, minute, done);
            }
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id, b.build());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** false, gdy nie ma już czego przypominać. */
    private static boolean notifyDose(Context c, long day, int minute, int done, boolean silent) {
        Book b = Store.load(c);
        long today = Store.today();
        if (day < today - 1 || day > today) return false;
        StringBuilder text = new StringBuilder();
        for (Book.Entry e : b.day(day, today)) {
            Med m = b.find(e.med);
            if (e.minute != minute || !open(e, day, today) || m == null || !m.remind) continue;
            if (text.length() > 0) text.append('\n');
            text.append(e.name).append(": ").append(MainActivity.num(e.qty)).append(" szt.");
        }
        if (text.length() == 0) return false;
        if (!silent) show(c, "dose", 1000 + minute, "Pora na leki (" + String.format("%02d:%02d", minute / 60, minute % 60) + ")",
                text.toString(), day, minute, done);
        return true;
    }

    private static void notifyLow(Context c) {
        Book b = Store.load(c);
        long today = Store.today();
        StringBuilder text = new StringBuilder();
        for (Med m : b.meds) {
            if (!b.low(m, today)) continue;
            if (text.length() > 0) text.append('\n');
            text.append(m.name).append(": ");
            if (m.interval <= 0) text.append("zostało ").append(MainActivity.num(m.stock)).append(" szt.");
            else text.append("zapas na ").append(b.daysLeft(m, today)).append(" dni");
        }
        if (text.length() > 0) show(c, "low", 1, "Kończą się leki", text.toString(), -1, 0, 0);
    }
}
