package com.sanchiz.seguimientos;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/**
 * Tema de la app: claro, oscuro o seguir al sistema. La preferencia se guarda en las
 * preferencias privadas de la app, asi que se recuerda entre arranques.
 *
 * El tema se resuelve antes de construir la pantalla: {@link #aplicar(Activity)} fija el
 * estilo y despues MainActivity ya crea las vistas con los colores de {@link Paleta}.
 * La decision en si esta en {@link ModoTema}, que no depende de Android.
 */
public final class Tema {

    public static final int SISTEMA = ModoTema.SISTEMA;
    public static final int CLARO = ModoTema.CLARO;
    public static final int OSCURO = ModoTema.OSCURO;

    private static final String PREFS = "ajustes";
    private static final String CLAVE = "tema";

    private Tema() {
    }

    /** Modo guardado: SISTEMA, CLARO u OSCURO. Por defecto, seguir al sistema. */
    public static int leer(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return ModoTema.normaliza(p.getInt(CLAVE, SISTEMA));
    }

    public static void guardar(Context c, int modo) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(CLAVE, ModoTema.normaliza(modo)).apply();
    }

    /** Si ahora toca pintar oscuro: por preferencia o, en SISTEMA, por lo que diga el movil. */
    public static boolean esOscuro(Context c) {
        int ui = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return ModoTema.oscuro(leer(c), ui == Configuration.UI_MODE_NIGHT_YES);
    }

    public static String etiqueta(Context c, int modo) {
        String[] etiquetas = new String[] {
                c.getString(R.string.theme_system), c.getString(R.string.theme_light), c.getString(R.string.theme_dark)};
        return ModoTema.etiqueta(modo, etiquetas);
    }

    /**
     * Fija el estilo del tema. Se llama al principio de onCreate, antes de crear ninguna vista,
     * para que la ventana, los dialogos y los controles del sistema nazcan ya con el tema bueno.
     */
    public static void aplicar(Activity a) {
        a.setTheme(esOscuro(a) ? R.style.AppThemeOscuro : R.style.AppThemeClaro);
    }
}
