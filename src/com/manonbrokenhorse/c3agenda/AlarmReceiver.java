package com.manonbrokenhorse.c3agenda;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Runs when a reminder alarm goes off. Public: Android creates it by name. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (Alarms.TEST.equals(i.getAction())) {
            Alarms.post(c, 1, "Test reminder", "This is what a session reminder looks like.", 0);
            return;
        }
        Uri u = i.getData();
        String id = u == null ? null : u.getLastPathSegment();
        Store st = Store.get(c);
        Ev e = id == null ? null : st.by.get(id);
        long now = System.currentTimeMillis();
        // The session can have moved or lost its star since the alarm was set.
        if (e != null && st.has(e.id) && !st.fired.contains(e.id + e.s) && now < e.E
                && e.S - st.lead() * 60000L <= now + 60000) Alarms.show(c, e);
        Alarms.sync(c);
    }
}
