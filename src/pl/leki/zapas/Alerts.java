package pl.leki.zapas;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

/** Codzienny alert o zapasie i przypomnienia o dawkach. */
public class Alerts extends BroadcastReceiver {
    private static final String CHECK = "pl.leki.zapas.CHECK", DOSE = "pl.leki.zapas.DOSE";

    @Override
    public void onReceive(Context c, Intent i) {
        if (CHECK.equals(i.getAction())) notifyLow(c);
        else {
            if (DOSE.equals(i.getAction())) notifyDose(c, i.getLongExtra("day", 0), i.getIntExtra("minute", 0));
            schedule(c);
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
                PendingIntent p = pending(c, 1, new Intent(c, Alerts.class).setAction(DOSE)
                        .putExtra("day", day).putExtra("minute", e.minute));
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                } catch (SecurityException denied) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                }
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

    private static void show(Context c, String channel, int id, String title, String text) {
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
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id, b.build());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void notifyDose(Context c, long day, int minute) {
        Book b = Store.load(c);
        if (day != Store.today()) return;
        StringBuilder text = new StringBuilder();
        for (Book.Entry e : b.day(day, day)) {
            Med m = b.find(e.med);
            if (e.minute != minute || e.status != Book.PENDING || m == null || !m.remind) continue;
            if (text.length() > 0) text.append('\n');
            text.append(e.name).append(": ").append(MainActivity.num(e.qty)).append(" szt.");
        }
        if (text.length() > 0) show(c, "dose", 2, "Pora na leki", text.toString());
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
        if (text.length() > 0) show(c, "low", 1, "Kończą się leki", text.toString());
    }
}
