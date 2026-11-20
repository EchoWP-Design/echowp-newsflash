package de.echowp.newsflash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Löst um 06:00 Uhr die Briefing-Benachrichtigung aus und plant den nächsten Tag ein. */
public class BriefingReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        try {
            if (i != null && Briefing.ACTION.equals(i.getAction())) {
                if (c.getSharedPreferences("p", Context.MODE_PRIVATE).getBoolean("briefing", true))
                    Notif.showBriefing(c);
            }
        } catch (Throwable ignored) {
        }
        // nach Auslösung, Neustart, Zeit-/Zeitzonenwechsel oder App-Update neu einplanen
        Briefing.schedule(c);
    }
}
