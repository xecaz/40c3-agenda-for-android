package com.manonbrokenhorse.c3agenda;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Sets the alarms again after a restart, an app update or a clock change. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Alarms.sync(c);
        UpdateJob.ensure(c);
    }
}
