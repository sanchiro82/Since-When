package com.sanchiz.seguimientos;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Textos que llevan números y cambian con el idioma: días, avisos y contadores.
 *
 * La lógica (cuántos días faltan, cuánto se retrasó) vive en {@link Avisos} y {@link Elapsed},
 * sin Android, para poder probarla en la JVM. Aquí solo se pone en palabras con los recursos,
 * así que en inglés sale «12 days» y en español «12 días».
 */
public final class Textos {

    private Textos() {
    }

    /** Idioma con el que la app está pintando ahora mismo. */
    private static Locale idioma(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0);
    }

    /** «12 días» / «12 days». */
    public static String dias(Context c, long n) {
        return c.getResources().getQuantityString(R.plurals.dias, (int) n, (int) n);
    }

    /** «52 días, 4 h 12 min» / «52 days, 4 h 12 min». */
    public static String elapsed(Context c, long ms) {
        long[] p = Elapsed.parts(ms);
        String dias = p[0] > 0L ? dias(c, p[0]) : null;
        return Elapsed.format(ms, dias);
    }

    /** «faltan 12 días» / «12 days to go» / «ya ha llegado». */
    public static String faltan(Context c, long ahoraMs, long venceMs) {
        long dias = Avisos.diasQueFaltan(ahoraMs, venceMs);
        if (dias < 0L) {
            return c.getString(R.string.ya_ha_llegado);
        }
        return c.getResources().getQuantityString(R.plurals.faltan, (int) dias, (int) dias);
    }

    /** Texto de la notificación, con el retraso si lo hubo. */
    public static String cuerpoAviso(Context c, int dias, long retrasoMs) {
        String base = c.getResources().getQuantityString(R.plurals.aviso_cuerpo, dias, dias);
        long tarde = Avisos.retrasoDias(retrasoMs);
        if (tarde <= 0L) {
            return base;
        }
        return c.getResources().getQuantityString(R.plurals.aviso_cuerpo_tarde, (int) tarde, base, (int) tarde);
    }

    /** Línea de aviso de la tarjeta, o null si el seguimiento no tiene aviso. */
    public static String avisoLinea(Context c, Tracker t, long ahoraMs) {
        if (!Avisos.tieneAviso(t)) {
            return null;
        }
        String base = c.getResources().getQuantityString(R.plurals.aviso_linea, t.avisoDias, t.avisoDias);
        if (t.avisoHechoMs > 0L) {
            SimpleDateFormat f = new SimpleDateFormat(c.getString(R.string.date_day_pattern), idioma(c));
            return base + c.getString(R.string.avisado_el, f.format(new Date(t.avisoHechoMs)));
        }
        long vence = Avisos.venceMs(t.startedAtMs, t.avisoDias);
        String cola = faltan(c, ahoraMs, vence);
        if (!Notificaciones.permitido(c)) {
            cola = cola + c.getString(R.string.sin_permiso);
        }
        return base + " · " + cola;
    }
}
