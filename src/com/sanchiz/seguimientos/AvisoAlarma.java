package com.sanchiz.seguimientos;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Programa en el sistema el instante del proximo aviso.
 *
 * Usa setAndAllowWhileIdle, que no necesita el permiso de alarmas exactas: para un aviso de
 * dias de margen, los minutos de diferencia con los que Android puede ajustarlo no importan.
 * Si el movil se reinicia, las alarmas se pierden y las vuelve a poner BootReceiver.
 */
public final class AvisoAlarma {

    private static final int REQ_AVISO = 7301;

    private AvisoAlarma() {
    }

    private static PendingIntent pendiente(Context c) {
        Intent i = new Intent(c, AvisoReceiver.class);
        i.setAction(AvisoReceiver.ACTION_AVISO);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(c, REQ_AVISO, i, flags);
    }

    /** Programa el aviso para cuandoMs; con -1 o 0 lo quita. */
    public static void programar(Context c, long cuandoMs) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = pendiente(c);
        am.cancel(pi);
        if (cuandoMs <= 0L) {
            return;
        }
        long ahora = System.currentTimeMillis();
        long t = cuandoMs <= ahora ? ahora + 2000L : cuandoMs;
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC_WAKEUP, t, pi);
        }
    }

    /** Quita el aviso programado (por ejemplo, si ya no queda ninguno pendiente). */
    public static void cancelar(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        am.cancel(pendiente(c));
    }
}
