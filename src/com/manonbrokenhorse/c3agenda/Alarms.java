package com.manonbrokenhorse.c3agenda;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import java.util.HashSet;
import java.util.Set;

/** Sets one alarm per starred session and shows the notification when it goes off. */
final class Alarms {
    static final String CH = "sessions";
    static final String ACT = "com.manonbrokenhorse.c3agenda.REMIND";
    static final String TEST = "com.manonbrokenhorse.c3agenda.TEST";

    private static PendingIntent pi(Context c, String action, String id, int flags) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action).setData(Uri.parse("c3agenda://session/" + Uri.encode(id)));
        return PendingIntent.getBroadcast(c, 0, i, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void at(Context c, long when, PendingIntent p) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
    }

    /** Brings the alarms in line with the stars, the lead time and the schedule. */
    static synchronized void sync(Context c) {
        Store st = Store.get(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long now = System.currentTimeMillis(), lead = st.lead() * 60000L;
        Set<String> old = new HashSet<>(st.sp.getStringSet("alarms", new HashSet<>())), set = new HashSet<>();
        for (Ev e : st.picks()) {
            if (e.S <= now || st.fired.contains(e.id + e.s)) continue;
            if (e.S - lead <= now) {
                show(c, e);
                continue;
            }
            at(c, e.S - lead, pi(c, ACT, e.id, PendingIntent.FLAG_UPDATE_CURRENT));
            set.add(e.id);
        }
        for (String id : old)
            if (!set.contains(id)) {
                PendingIntent p = pi(c, ACT, id, PendingIntent.FLAG_NO_CREATE);
                if (p != null) {
                    am.cancel(p);
                    p.cancel();
                }
            }
        st.sp.edit().putStringSet("alarms", set).apply();
    }

    static void test(Context c) {
        at(c, System.currentTimeMillis() + 5000, pi(c, TEST, "test", PendingIntent.FLAG_UPDATE_CURRENT));
    }

    static void channel(Context c) {
        NotificationChannel ch = new NotificationChannel(CH, "Session reminders", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("A reminder before each starred session");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 200, 100, 200, 100, 400});
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    static void post(Context c, int nid, String title, String text, long when) {
        post(c, nid, title, text, when, null);
    }

    /** With a room: the notification gets a "Show on map" button for it. */
    static void post(Context c, int nid, String title, String text, long when, String room) {
        channel(c);
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).putExtra("view", "mine").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_star)
                .setColor(0xffff5136)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open)
                .setAutoCancel(true);
        if (when > 0) b.setWhen(when).setShowWhen(true);
        if (room != null) {
            PendingIntent map = PendingIntent.getActivity(c, 0, new Intent(Intent.ACTION_VIEW, Uri.parse(Store.mapUrl(room))),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(null, Store.onMap(room) ? "Show on map" : "Venue map", map).build());
        }
        try {
            c.getSystemService(NotificationManager.class).notify(nid, b.build());
        } catch (SecurityException ignored) {
        }
    }

    static void show(Context c, Ev e) {
        Store st = Store.get(c);
        long now = System.currentTimeMillis();
        long m = (long) Math.ceil((e.S - now) / 60000.0);
        String text = Store.where(e) + " at " + Store.hm(e.S) + (m > 0 ? ", in " + m + " min" : ", starting now")
                + ". Until " + Store.hm(e.E) + ".";
        post(c, e.id.hashCode(), e.t, text, e.S, e.r);
        st.markFired(e.id + e.s);
    }
}
