package com.sanchiz.seguimientos;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** Canal y notificacion del aviso. Todo local: no hace falta internet ni cuenta. */
public final class Notificaciones {

    public static final String CANAL = "avisos";

    private static final int REQ_ABRIR = 7401;

    private Notificaciones() {
    }

    /** Crea el canal una sola vez (Android 8 o superior). */
    public static void canal(Context c) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CANAL) != null) {
            return;
        }
        NotificationChannel ch = new NotificationChannel(CANAL,
                c.getString(R.string.canal_avisos), NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription(c.getString(R.string.canal_avisos_desc));
        nm.createNotificationChannel(ch);
    }

    /** Se pueden mostrar notificaciones: permiso concedido (Android 13+) y canal activo. */
    public static boolean permitido(Context c) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return false;
        }
        return Build.VERSION.SDK_INT < 24 || nm.areNotificationsEnabled();
    }

    /** Muestra el aviso de un seguimiento. */
    public static void mostrar(Context c, Tracker t, long ahoraMs) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        Intent abrir = new Intent(c, MainActivity.class);
        abrir.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(c, REQ_ABRIR, abrir, flags);
        long vence = Avisos.venceMs(t.startedAtMs, t.avisoDias);
        String cuerpo = Textos.cuerpoAviso(c, t.avisoDias, ahoraMs - vence);
        Notification.Builder b = new Notification.Builder(c, CANAL);
        b.setSmallIcon(R.drawable.ic_aviso);
        b.setContentTitle(t.name == null ? c.getString(R.string.app_titulo) : t.name);
        b.setContentText(cuerpo);
        b.setStyle(new Notification.BigTextStyle().bigText(cuerpo));
        b.setContentIntent(pi);
        b.setAutoCancel(true);
        b.setCategory(Notification.CATEGORY_REMINDER);
        b.setShowWhen(true);
        b.setWhen(ahoraMs);
        nm.notify(idAviso(t), b.build());
    }

    /** Quita la notificacion de un seguimiento (al borrarlo o al reiniciarlo). */
    public static void cancelar(Context c, Tracker t) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(idAviso(t));
        }
    }

    private static int idAviso(Tracker t) {
        return t == null || t.id == null ? 1 : (t.id.hashCode() & 0x0FFFFFFF);
    }
}
