package pl.leki.zapas;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

/** Raz dziennie sprawdza zapas i wysyła powiadomienie. */
public class Alerts extends BroadcastReceiver {
    private static final String CHECK = "pl.leki.zapas.CHECK";
    private static final String CHANNEL = "low";

    @Override
    public void onReceive(Context c, Intent i) {
        if (CHECK.equals(i.getAction())) notifyLow(c);
        else schedule(c);
    }

    static void schedule(Context c) {
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, Store.prefs(c).getInt("hour", 10));
        t.set(Calendar.MINUTE, Store.prefs(c).getInt("minute", 0));
        t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_MONTH, 1);
        PendingIntent p = PendingIntent.getBroadcast(c, 0,
                new Intent(c, Alerts.class).setAction(CHECK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE))
                .setInexactRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, p);
    }

    /** Kanały są od API 26, a android.jar z apt to API 23, stąd refleksja. */
    static void createChannel(Context c) {
        try {
            Class<?> ch = Class.forName("android.app.NotificationChannel");
            Object channel = ch.getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance(CHANNEL, "Kończące się leki", 3);
            NotificationManager.class.getMethod("createNotificationChannel", ch)
                    .invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), channel);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static void notifyLow(Context c) {
        StringBuilder text = new StringBuilder();
        long today = Store.today();
        for (Med m : Store.load(c)) {
            if (!m.low(today)) continue;
            if (text.length() > 0) text.append('\n');
            text.append(m.name).append(": ");
            if (m.interval <= 0) text.append("zostało ").append(MainActivity.num(m.stock)).append(" szt.");
            else text.append("zapas na ").append(m.daysLeft(today)).append(" dni");
        }
        if (text.length() == 0) return;
        createChannel(c);
        try {
            Notification.Builder b = new Notification.Builder(c);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, CHANNEL);
            b.setSmallIcon(R.drawable.notif).setContentTitle("Kończą się leki")
                    .setContentText(text.toString().replace("\n", ", "))
                    .setStyle(new Notification.BigTextStyle().bigText(text.toString()))
                    .setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(c, 0,
                            new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(1, b.build());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
