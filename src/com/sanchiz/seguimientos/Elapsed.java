package com.sanchiz.seguimientos;

/** Formato del tiempo transcurrido: días, horas y minutos. */
public final class Elapsed {

    private Elapsed() {
    }

    /** {días, horas, minutos} de un intervalo en milisegundos. Nunca negativo. */
    public static long[] parts(long elapsedMs) {
        long ms = elapsedMs < 0L ? 0L : elapsedMs;
        long totalMinutes = ms / 60000L;
        long days = totalMinutes / (60L * 24L);
        long hours = (totalMinutes / 60L) % 24L;
        long minutes = totalMinutes % 60L;
        return new long[] {days, hours, minutes};
    }

    /** "52 días, 4 h 12 min" / "4 h 12 min" / "12 min". */
    public static String format(long elapsedMs) {
        long[] p = parts(elapsedMs);
        StringBuilder sb = new StringBuilder();
        if (p[0] > 0L) {
            sb.append(p[0]).append(p[0] == 1L ? " día" : " días");
            sb.append(", ").append(p[1]).append(" h ").append(p[2]).append(" min");
        } else if (p[1] > 0L) {
            sb.append(p[1]).append(" h ").append(p[2]).append(" min");
        } else {
            sb.append(p[2]).append(" min");
        }
        return sb.toString();
    }

    /** Horas totales con decimal, para una linea secundaria: "1.252 h". */
    public static long totalHours(long elapsedMs) {
        long ms = elapsedMs < 0L ? 0L : elapsedMs;
        return ms / 3600000L;
    }
}
