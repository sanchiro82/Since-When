package com.sanchiz.seguimientos;

/**
 * La decision del tema, sin nada de Android: el modo elegido manda; en «seguir al sistema»
 * decide el sistema, y si el sistema no dice nada, se queda en claro.
 *
 * Vive aparte de {@link Tema} para poder probarla en la JVM, sin movil.
 */
public final class ModoTema {

    public static final int SISTEMA = 0;
    public static final int CLARO = 1;
    public static final int OSCURO = 2;

    private ModoTema() {
    }

    /** Un valor guardado que no se entiende se trata como «seguir al sistema». */
    public static int normaliza(int modo) {
        return modo == CLARO || modo == OSCURO ? modo : SISTEMA;
    }

    /** Si con este modo, y con el sistema en oscuro o no, toca pintar oscuro. */
    public static boolean oscuro(int modo, boolean sistemaOscuro) {
        int m = normaliza(modo);
        if (m == OSCURO) {
            return true;
        }
        if (m == CLARO) {
            return false;
        }
        return sistemaOscuro;
    }

    /**
     * Etiqueta del modo, en el idioma que se pase: etiquetas[0] es «seguir al sistema»,
     * [1] el claro y [2] el oscuro. Los textos viven en los recursos de la app.
     */
    public static String etiqueta(int modo, String[] etiquetas) {
        int m = normaliza(modo);
        if (m == CLARO) {
            return etiquetas[1];
        }
        if (m == OSCURO) {
            return etiquetas[2];
        }
        return etiquetas[0];
    }
}
