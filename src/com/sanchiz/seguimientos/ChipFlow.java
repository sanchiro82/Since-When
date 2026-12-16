package com.sanchiz.seguimientos;

/**
 * Reparto de chips en filas. Logica pura, sin Android, para poder probarla en la JVM.
 * Cada chip cabe en la fila actual si la suma (ancho usado + separacion + ancho) no
 * supera el ancho disponible; si no cabe, empieza una fila nueva.
 */
public final class ChipFlow {

    private ChipFlow() {
    }

    public static int[] assignRows(int[] widths, int gap, int available) {
        int[] rows = new int[widths.length];
        int row = 0;
        int used = 0;
        for (int i = 0; i < widths.length; i++) {
            int w = widths[i];
            if (used == 0) {
                rows[i] = row;
                used = w;
            } else if (used + gap + w <= available) {
                rows[i] = row;
                used += gap + w;
            } else {
                row++;
                rows[i] = row;
                used = w;
            }
        }
        return rows;
    }

    public static int rowCount(int[] rows) {
        int max = -1;
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] > max) {
                max = rows[i];
            }
        }
        return max + 1;
    }
}
