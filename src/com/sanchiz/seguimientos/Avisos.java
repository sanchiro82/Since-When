package com.sanchiz.seguimientos;

import java.util.ArrayList;
import java.util.List;

/**
 * Avisos opcionales: logica pura, sin Android, para poder probarla en la JVM.
 *
 * Un aviso vence cuando el contador del seguimiento llega a los dias indicados, es decir,
 * inicio + dias * 24 h. Es el mismo instante en que la app ya muestra «N dias», asi que el
 * aviso y el contador nunca dicen cosas distintas (el cambio de hora no lo mueve).
 *
 * Se avisa una sola vez: al avisar se apunta avisoHechoMs. Si el vencimiento paso mientras
 * el movil estaba apagado o la app cerrada, se avisa en cuanto se vuelve a mirar (al abrir
 * la app, al reiniciar el movil o cuando salta la alarma programada).
 */
public final class Avisos {

    /** Dias minimos y maximos que se aceptan en el campo de aviso. */
    public static final int DIAS_MIN = 1;
    public static final int DIAS_MAX = 3650;

    /** Un dia de contador: 24 h, igual que cuenta Elapsed. */
    public static final long DIA_MS = 86400000L;

    private Avisos() {
    }

    /** Instante en que vence el aviso (inicio + dias * 24 h). -1 si no hay aviso valido. */
    public static long venceMs(long inicioMs, int dias) {
        if (dias < DIAS_MIN || dias > DIAS_MAX) {
            return -1L;
        }
        return inicioMs + (long) dias * DIA_MS;
    }

    /** El seguimiento tiene un aviso configurado. */
    public static boolean tieneAviso(Tracker t) {
        return t != null && t.avisoDias >= DIAS_MIN && t.avisoDias <= DIAS_MAX;
    }

    /** Tiene aviso y todavia no se ha avisado de este ciclo. */
    public static boolean pendiente(Tracker t) {
        return tieneAviso(t) && t.avisoHechoMs <= 0L;
    }

    /** Tiene aviso, no se ha avisado y ya ha llegado el dia. */
    public static boolean vencido(Tracker t, long ahoraMs) {
        if (!pendiente(t)) {
            return false;
        }
        long v = venceMs(t.startedAtMs, t.avisoDias);
        return v > 0L && ahoraMs >= v;
    }

    /** Deja constancia de que ya se aviso (para no repetirlo). */
    public static void marcarAvisado(Tracker t, long ahoraMs) {
        t.avisoHechoMs = ahoraMs > 0L ? ahoraMs : 1L;
    }

    /** Vuelve a dejar el aviso pendiente: al reiniciar el contador o al cambiar dias o fecha. */
    public static void reiniciarAviso(Tracker t) {
        t.avisoHechoMs = 0L;
    }

    /** Resultado de mirar la lista: a quien hay que avisar y cuando toca el siguiente. */
    public static final class Plan {
        /** Seguimientos vencidos y sin avisar, en el orden de la lista. */
        public final List<Tracker> avisar = new ArrayList<Tracker>();
        /** Vencimiento pendiente mas proximo que aun no ha llegado. -1 si no hay ninguno. */
        public long siguienteMs = -1L;
        /** Cuantos seguimientos tienen un aviso pendiente (vencidos o no). */
        public int pendientes;
    }

    /** Mira la lista entera sin modificar nada. */
    public static Plan plan(List<Tracker> lista, long ahoraMs) {
        Plan p = new Plan();
        if (lista == null) {
            return p;
        }
        for (int i = 0; i < lista.size(); i++) {
            Tracker t = lista.get(i);
            if (!pendiente(t)) {
                continue;
            }
            p.pendientes++;
            long v = venceMs(t.startedAtMs, t.avisoDias);
            if (v <= 0L) {
                continue;
            }
            if (ahoraMs >= v) {
                p.avisar.add(t);
            } else if (p.siguienteMs < 0L || v < p.siguienteMs) {
                p.siguienteMs = v;
            }
        }
        return p;
    }

    /**
     * Recupera de la copia en disco la marca de avisado, pero solo si es del mismo ciclo: mismo
     * identificador, mismo inicio y mismos dias. Asi el receptor puede apuntar el aviso en el
     * archivo mientras la pantalla esta abierta sin que la pantalla lo borre al guardar despues,
     * y al cambiar la fecha o los dias el aviso vuelve a quedar pendiente de verdad.
     * Devuelve true si ha recuperado la marca.
     */
    public static boolean recuperarMarca(Tracker t, List<Tracker> disco) {
        if (t == null || disco == null || t.id == null) {
            return false;
        }
        for (int i = 0; i < disco.size(); i++) {
            Tracker d = disco.get(i);
            if (d != null && t.id.equals(d.id)
                    && d.startedAtMs == t.startedAtMs
                    && d.avisoDias == t.avisoDias
                    && d.avisoHechoMs > t.avisoHechoMs) {
                t.avisoHechoMs = d.avisoHechoMs;
                return true;
            }
        }
        return false;
    }

    /**
     * Lee el campo de dias tal como lo escribe la persona. Vacio es «sin aviso» (0).
     * Devuelve -1 si lo escrito no es un numero de dias aceptable.
     */
    public static int parseDias(String raw) {
        if (raw == null) {
            return 0;
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return 0;
        }
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) {
            i++;
        }
        if (i == 0) {
            return -1;
        }
        String digits = s.substring(0, i);
        if (digits.length() > 5) {
            return -1;
        }
        int v;
        try {
            v = Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
        if (v == 0) {
            return 0;
        }
        if (v < DIAS_MIN || v > DIAS_MAX) {
            return -1;
        }
        return v;
    }

    /** «1 dia» / «90 dias». */
    public static String etiquetaDias(long dias) {
        return dias == 1L ? "1 día" : dias + " días";
    }

    /** Texto de la notificacion. retrasoMs es cuanto ha pasado desde el vencimiento. */
    public static String cuerpoAviso(int dias, long retrasoMs) {
        String cuando = dias == 1 ? "al día" : "a los " + etiquetaDias(dias);
        if (retrasoMs >= DIA_MS) {
            long tarde = retrasoMs / DIA_MS;
            return "Llegó " + cuando + " que pusiste hace " + etiquetaDias(tarde) + ".";
        }
        return "Ha llegado " + cuando + " que pusiste.";
    }

    /** Linea de la tarjeta: «faltan 12 días» / «falta 1 día» / «ya ha llegado». */
    public static String faltanTexto(long ahoraMs, long venceMs) {
        long diff = venceMs - ahoraMs;
        if (diff <= 0L) {
            return "ya ha llegado";
        }
        long dias = (diff + DIA_MS - 1L) / DIA_MS;
        return (dias == 1L ? "falta " : "faltan ") + etiquetaDias(dias);
    }
}
