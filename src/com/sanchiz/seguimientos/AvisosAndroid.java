package com.sanchiz.seguimientos;

import android.content.Context;

import java.io.IOException;
import java.util.List;

/**
 * Une la logica de Avisos con el disco y las notificaciones del movil.
 * La llaman la pantalla al abrirse, el receptor de la alarma y el del reinicio.
 */
public final class AvisosAndroid {

    private AvisosAndroid() {
    }

    /**
     * Mira si toca avisar, avisa, apunta el aviso en el XML y programa el siguiente.
     * Devuelve cuantos avisos se han mostrado.
     */
    public static int revisarYProgramar(Context c) {
        if (c == null) {
            return 0;
        }
        TrackerStore store = new TrackerStore(c.getFilesDir());
        List<Tracker> lista = store.load();
        long ahora = System.currentTimeMillis();
        Avisos.Plan plan = Avisos.plan(lista, ahora);
        int mostrados = 0;
        if (!plan.avisar.isEmpty() && Notificaciones.permitido(c)) {
            Notificaciones.canal(c);
            for (int i = 0; i < plan.avisar.size(); i++) {
                Tracker t = plan.avisar.get(i);
                Notificaciones.mostrar(c, t, ahora);
                Avisos.marcarAvisado(t, ahora);
                mostrados++;
            }
            try {
                store.save(lista);
            } catch (IOException e) {
                // Si no se puede guardar, el aviso volvera a salir al abrir la app: no se pierde.
            }
        }
        AvisoAlarma.programar(c, plan.siguienteMs);
        return mostrados;
    }
}
