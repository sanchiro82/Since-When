package com.sanchiz.seguimientos;

import android.content.Context;
import android.content.res.Resources;

/**
 * Colores de la interfaz, ya resueltos para el tema claro o el oscuro.
 *
 * La pantalla esta dibujada a mano, asi que cada color sale de aqui en vez de estar fijado en
 * el codigo. Las definiciones viven en res/values/colors.xml; esta clase solo elige el juego.
 */
public final class Paleta {

    /** Si la paleta es la oscura. */
    public final boolean oscuro;
    /** Fondo de la pantalla y de las barras del sistema. */
    public final int fondo;
    /** Fondo de las tarjetas de cada seguimiento. */
    public final int tarjeta;
    /** Fondo de los botones y del circulo del menu. */
    public final int chip;
    /** Texto principal. */
    public final int texto;
    /** Texto secundario (fechas, etiquetas). */
    public final int apagado;
    /** Texto de tercera fila (total de horas, pie). */
    public final int tenue;
    /** Pista dentro de los campos de texto. */
    public final int pista;
    /** Verde para textos y acentos: contador, linea del aviso, boton Reiniciar. */
    public final int acento;
    /** Verde brillante del boton +, el mismo en los dos temas. */
    public final int acentoBoton;
    /** Texto oscuro que va encima del verde brillante. */
    public final int sobreAcento;
    /** Ripple de los botones y del menu. */
    public final int ripple;
    /** Ripple encima del verde brillante. */
    public final int rippleAcento;

    private Paleta(boolean oscuro, int fondo, int tarjeta, int chip, int texto, int apagado,
            int tenue, int pista, int acento, int acentoBoton, int sobreAcento, int ripple,
            int rippleAcento) {
        this.oscuro = oscuro;
        this.fondo = fondo;
        this.tarjeta = tarjeta;
        this.chip = chip;
        this.texto = texto;
        this.apagado = apagado;
        this.tenue = tenue;
        this.pista = pista;
        this.acento = acento;
        this.acentoBoton = acentoBoton;
        this.sobreAcento = sobreAcento;
        this.ripple = ripple;
        this.rippleAcento = rippleAcento;
    }

    /** La paleta que toca ahora mismo, segun el tema resuelto. */
    public static Paleta de(Context c) {
        Resources r = c.getResources();
        boolean oscuro = Tema.esOscuro(c);
        return new Paleta(oscuro,
                color(r, oscuro ? R.color.fondo_oscuro : R.color.fondo_claro),
                color(r, oscuro ? R.color.tarjeta_oscuro : R.color.tarjeta_claro),
                color(r, oscuro ? R.color.chip_oscuro : R.color.chip_claro),
                color(r, oscuro ? R.color.texto_oscuro : R.color.texto_claro),
                color(r, oscuro ? R.color.apagado_oscuro : R.color.apagado_claro),
                color(r, oscuro ? R.color.tenue_oscuro : R.color.tenue_claro),
                color(r, oscuro ? R.color.pista_oscuro : R.color.pista_claro),
                color(r, oscuro ? R.color.acento_oscuro : R.color.acento_claro),
                color(r, R.color.acento_boton),
                color(r, R.color.sobre_acento),
                color(r, oscuro ? R.color.ripple_oscuro : R.color.ripple_claro),
                color(r, R.color.ripple_acento));
    }

    private static int color(Resources r, int id) {
        return r.getColor(id, null);
    }
}
