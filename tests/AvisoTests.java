import com.sanchiz.seguimientos.Avisos;
import com.sanchiz.seguimientos.Elapsed;
import com.sanchiz.seguimientos.Tracker;
import com.sanchiz.seguimientos.TrackerStore;
import com.sanchiz.seguimientos.TrackerXml;
import com.sanchiz.seguimientos.legacy.TrackerLegacy;
import com.sanchiz.seguimientos.legacy.TrackerXmlLegacy;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * Pruebas de los avisos opcionales. Todo lo que se prueba aqui es codigo que tambien corre en
 * el movil (Avisos, TrackerXml, TrackerStore): la parte de Android (AlarmManager, notificacion)
 * no se puede ejecutar sin un telefono y se revisa aparte.
 */
public class AvisoTests {

    static int pass = 0;
    static int fail = 0;

    static void check(String what, Object expected, Object actual) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (ok) { pass++; System.out.println("OK   " + what + "  -> " + actual); }
        else { fail++; System.out.println("FAIL " + what + "  esperado=" + expected + "  obtenido=" + actual); }
    }

    static void checkTrue(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    static final long DIA = 86400000L;
    static final long T0 = 1761276600000L; // 23 oct 2026, 18:30 Madrid

    /**
     * Copia fiel, linea por linea, de lo que hace AvisosAndroid.revisarYProgramar en el movil,
     * pero sin las dos llamadas de Android (mostrar la notificacion y programar la alarma).
     */
    static int revisarYProgramar(File dir, long ahora, boolean permitido, List<String> mostradas, long[] alarma) {
        TrackerStore store = new TrackerStore(dir);
        List<Tracker> lista = store.load();
        Avisos.Plan plan = Avisos.plan(lista, ahora);
        int n = 0;
        if (!plan.avisar.isEmpty() && permitido) {
            for (int i = 0; i < plan.avisar.size(); i++) {
                Tracker t = plan.avisar.get(i);
                long vence = Avisos.venceMs(t.startedAtMs, t.avisoDias);
                mostradas.add(t.name + " | retraso " + Avisos.retrasoDias(ahora - vence));
                Avisos.marcarAvisado(t, ahora);
                n++;
            }
            try {
                store.save(lista);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        alarma[0] = plan.siguienteMs;
        return n;
    }

    static File dir(String nombre) {
        File d = new File(System.getProperty("java.io.tmpdir"), nombre + "-" + System.nanoTime());
        d.mkdirs();
        return d;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("== Cuando vence el aviso ==");
        check("90 dias", Long.valueOf(T0 + 90 * DIA), Long.valueOf(Avisos.venceMs(T0, 90)));
        check("1 dia", Long.valueOf(T0 + DIA), Long.valueOf(Avisos.venceMs(T0, 1)));
        check("sin aviso (0 dias)", Long.valueOf(-1L), Long.valueOf(Avisos.venceMs(T0, 0)));
        check("dias de mas", Long.valueOf(-1L), Long.valueOf(Avisos.venceMs(T0, 4000)));
        check("al vencer, el contador dice 90 dias", "90 días, 0 h 0 min",
                Elapsed.format(Avisos.venceMs(T0, 90) - T0));
        check("un minuto antes el contador dice 89 dias", "89 días, 23 h 59 min",
                Elapsed.format(Avisos.venceMs(T0, 90) - T0 - 60000L));

        System.out.println();
        System.out.println("== Vencido o no ==");
        Tracker t = new Tracker("a", "Filtro del agua", T0, 90, 0L);
        check("un minuto antes: no toca", Boolean.FALSE, Boolean.valueOf(Avisos.vencido(t, T0 + 90 * DIA - 60000L)));
        check("justo al llegar: toca", Boolean.TRUE, Boolean.valueOf(Avisos.vencido(t, T0 + 90 * DIA)));
        check("tres dias despues: sigue tocando", Boolean.TRUE, Boolean.valueOf(Avisos.vencido(t, T0 + 93 * DIA)));
        Tracker sin = new Tracker("b", "Cuchillas", T0);
        check("sin aviso: nunca toca", Boolean.FALSE, Boolean.valueOf(Avisos.vencido(sin, T0 + 400 * DIA)));
        check("sin aviso: no es pendiente", Boolean.FALSE, Boolean.valueOf(Avisos.pendiente(sin)));

        System.out.println();
        System.out.println("== Una sola vez ==");
        Avisos.marcarAvisado(t, T0 + 90 * DIA + 5000L);
        check("ya avisado: no toca otra vez", Boolean.FALSE, Boolean.valueOf(Avisos.vencido(t, T0 + 200 * DIA)));
        check("guarda cuando se aviso", Long.valueOf(T0 + 90 * DIA + 5000L), Long.valueOf(t.avisoHechoMs));

        System.out.println();
        System.out.println("== Reiniciar el contador ==");
        t.startedAtMs = T0 + 100 * DIA;   // reiniciado el 31 ene 2027
        Avisos.reiniciarAviso(t);
        check("tras reiniciar: pendiente", Boolean.TRUE, Boolean.valueOf(Avisos.pendiente(t)));
        check("tras reiniciar: nuevo vencimiento", Long.valueOf(T0 + 190 * DIA),
                Long.valueOf(Avisos.venceMs(t.startedAtMs, t.avisoDias)));
        check("tras reiniciar: no toca hasta el nuevo dia", Boolean.FALSE,
                Boolean.valueOf(Avisos.vencido(t, T0 + 189 * DIA)));

        System.out.println();
        System.out.println("== Cambiar los dias o la fecha ==");
        Tracker c = new Tracker("c", "Filtro", T0, 90, 0L);
        Avisos.marcarAvisado(c, T0 + 91 * DIA);
        c.avisoDias = 30;                 // ahora pide 30 dias: vuelve a estar pendiente
        Avisos.reiniciarAviso(c);
        check("30 dias desde el mismo inicio: ya toca", Boolean.TRUE, Boolean.valueOf(Avisos.vencido(c, T0 + 31 * DIA)));
        c.avisoDias = 200;                // 200 dias: aun no
        Avisos.reiniciarAviso(c);
        check("200 dias: aun no toca", Boolean.FALSE, Boolean.valueOf(Avisos.vencido(c, T0 + 100 * DIA)));
        check("200 dias: toca a los 200", Boolean.TRUE, Boolean.valueOf(Avisos.vencido(c, T0 + 200 * DIA)));
        c.avisoDias = 0;                  // quitado el aviso
        Avisos.reiniciarAviso(c);
        check("aviso quitado: no toca", Boolean.FALSE, Boolean.valueOf(Avisos.vencido(c, T0 + 400 * DIA)));
        check("aviso quitado: nada pendiente", Integer.valueOf(0),
                Integer.valueOf(Avisos.plan(lista(c), T0 + 400 * DIA).pendientes));

        System.out.println();
        System.out.println("== Cual es el siguiente ==");
        List<Tracker> varios = new ArrayList<Tracker>();
        varios.add(new Tracker("1", "Cepillo", T0, 90, 0L));
        varios.add(new Tracker("2", "Cuchillas", T0 + 10 * DIA, 30, 0L));   // vence antes
        varios.add(new Tracker("3", "Filtro", T0, 0, 0L));                  // sin aviso
        Avisos.Plan p = Avisos.plan(varios, T0 + DIA);
        check("siguiente: el mas proximo", Long.valueOf(T0 + 40 * DIA), Long.valueOf(p.siguienteMs));
        check("pendientes: dos", Integer.valueOf(2), Integer.valueOf(p.pendientes));
        check("todavia ninguno vencido", Integer.valueOf(0), Integer.valueOf(p.avisar.size()));
        Avisos.Plan p2 = Avisos.plan(varios, T0 + 41 * DIA);
        check("a los 41 dias avisa solo del que toca", Integer.valueOf(1), Integer.valueOf(p2.avisar.size()));
        check("y es el de 30 dias", "Cuchillas", p2.avisar.get(0).name);
        check("y el siguiente es el de 90", Long.valueOf(T0 + 90 * DIA), Long.valueOf(p2.siguienteMs));

        System.out.println();
        System.out.println("== Borrar un seguimiento ==");
        List<Tracker> conBorrado = new ArrayList<Tracker>();
        conBorrado.add(new Tracker("1", "Cepillo", T0, 90, 0L));
        conBorrado.add(new Tracker("2", "Cuchillas", T0, 90, 0L));
        conBorrado.remove(1);
        check("borrado: queda uno pendiente", Integer.valueOf(1),
                Integer.valueOf(Avisos.plan(conBorrado, T0 + DIA).pendientes));
        List<Tracker> vacio = new ArrayList<Tracker>();
        Avisos.Plan pv = Avisos.plan(vacio, T0);
        check("lista vacia: nada que avisar", Integer.valueOf(0), Integer.valueOf(pv.avisar.size()));
        check("lista vacia: sin alarma", Long.valueOf(-1L), Long.valueOf(pv.siguienteMs));

        System.out.println();
        System.out.println("== El campo de dias que escribe la persona ==");
        check("vacio = sin aviso", Integer.valueOf(0), Integer.valueOf(Avisos.parseDias("")));
        check("solo espacios = sin aviso", Integer.valueOf(0), Integer.valueOf(Avisos.parseDias("   ")));
        check("90", Integer.valueOf(90), Integer.valueOf(Avisos.parseDias("90")));
        check("con espacios", Integer.valueOf(90), Integer.valueOf(Avisos.parseDias(" 90 ")));
        check("con la palabra dias", Integer.valueOf(90), Integer.valueOf(Avisos.parseDias("90 días")));
        check("0 = sin aviso", Integer.valueOf(0), Integer.valueOf(Avisos.parseDias("0")));
        check("letras = error", Integer.valueOf(-1), Integer.valueOf(Avisos.parseDias("noventa")));
        check("negativo = error", Integer.valueOf(-1), Integer.valueOf(Avisos.parseDias("-5")));
        check("demasiado grande = error", Integer.valueOf(-1), Integer.valueOf(Avisos.parseDias("4000")));
        check("1 dia vale", Integer.valueOf(1), Integer.valueOf(Avisos.parseDias("1")));
        check("3650 vale", Integer.valueOf(3650), Integer.valueOf(Avisos.parseDias("3650")));

        System.out.println();
        System.out.println("== Cuentas del aviso (el texto lo pone la app en su idioma) ==");
        check("retraso 0 si es puntual", Long.valueOf(0L), Long.valueOf(Avisos.retrasoDias(0L)));
        check("unas horas de retraso no son un dia", Long.valueOf(0L), Long.valueOf(Avisos.retrasoDias(3600000L)));
        check("3 dias de retraso", Long.valueOf(3L), Long.valueOf(Avisos.retrasoDias(3 * DIA + 1000L)));
        check("retraso negativo no resta", Long.valueOf(0L), Long.valueOf(Avisos.retrasoDias(-5 * DIA)));
        check("faltan 12 dias", Long.valueOf(12L), Long.valueOf(Avisos.diasQueFaltan(T0, T0 + 12 * DIA)));
        check("falta 1 dia", Long.valueOf(1L), Long.valueOf(Avisos.diasQueFaltan(T0, T0 + DIA)));
        check("un minuto de mas ya cuenta como dos dias", Long.valueOf(2L),
                Long.valueOf(Avisos.diasQueFaltan(T0, T0 + DIA + 60000L)));
        check("ya ha llegado", Long.valueOf(-1L), Long.valueOf(Avisos.diasQueFaltan(T0 + DIA, T0)));
        check("sin vencimiento", Long.valueOf(-1L), Long.valueOf(Avisos.diasQueFaltan(T0, -1L)));

        System.out.println();
        System.out.println("== El cambio de hora no mueve el aviso ==");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        f.setTimeZone(TimeZone.getTimeZone("Europe/Madrid"));
        long inicioOct = f.parse("2026-10-20 12:00").getTime();
        long vence = Avisos.venceMs(inicioOct, 90);
        check("90 dias despues (mismo dia de la semana, una hora menos por el cambio de hora)",
                "2027-01-18 11:00", f.format(new java.util.Date(vence)));
        check("y el contador sigue diciendo 90 dias", "90 días, 0 h 0 min", Elapsed.format(vence - inicioOct));

        System.out.println();
        System.out.println("== Guardar y volver a leer (XML de la app) ==");
        List<Tracker> lista = new ArrayList<Tracker>();
        lista.add(new Tracker("a", "Filtro del agua", T0, 90, 0L));
        lista.add(new Tracker("b", "Cuchillas & agua <12>", T0 + 5000L, 30, T0 + 40 * DIA));
        lista.add(new Tracker("c", "Sin aviso", T0 + 9000L));
        String xml = TrackerXml.toXml(lista, T0);
        List<Tracker> back = TrackerXml.fromXml(new ByteArrayInputStream(xml.getBytes("UTF-8")));
        check("vuelven los tres", Integer.valueOf(3), Integer.valueOf(back.size()));
        check("aviso 90 se conserva", Integer.valueOf(90), Integer.valueOf(back.get(0).avisoDias));
        check("sin aviso sigue sin aviso", Integer.valueOf(0), Integer.valueOf(back.get(2).avisoDias));
        check("nombre con caracteres raros", "Cuchillas & agua <12>", back.get(1).name);
        check("dias del segundo", Integer.valueOf(30), Integer.valueOf(back.get(1).avisoDias));
        check("marca de avisado del segundo", Long.valueOf(T0 + 40 * DIA), Long.valueOf(back.get(1).avisoHechoMs));
        checkTrue("el XML lleva aviso_dias", xml.contains("aviso_dias=\"90\""));
        checkTrue("sin aviso no escribe el atributo", !xml.contains("aviso_dias=\"0\""));
        checkTrue("la etiqueta raiz no cambia", xml.contains("<seguimientos version=\"1\""));

        System.out.println();
        System.out.println("== XML de la 1.0 y de la 1.1 (sin avisos) ==");
        String xml11 = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<seguimientos version=\"1\" generado=\"2026-12-14T09:10:00+01:00\">\n"
                + "  <seguimiento nombre=\"Filtro del agua\" inicio=\"2026-10-23T18:30:00+02:00\" inicio_ms=\"1761276600000\"/>\n"
                + "  <seguimiento nombre=\"Filtro &amp; agua\" inicio=\"2026-12-14T08:40:00+01:00\" inicio_ms=\"1765698000000\"/>\n"
                + "</seguimientos>\n";
        List<Tracker> v11 = TrackerXml.fromXml(new ByteArrayInputStream(xml11.getBytes("UTF-8")));
        check("se importan los dos", Integer.valueOf(2), Integer.valueOf(v11.size()));
        check("sin aviso el primero", Integer.valueOf(0), Integer.valueOf(v11.get(0).avisoDias));
        check("sin marca de avisado", Long.valueOf(0L), Long.valueOf(v11.get(0).avisoHechoMs));
        check("no hay nada pendiente de avisar", Integer.valueOf(0),
                Integer.valueOf(Avisos.plan(v11, T0 + 500 * DIA).pendientes));
        check("nombre con & bien leido", "Filtro & agua", v11.get(1).name);

        System.out.println();
        System.out.println("== La 1.1 puede leer un XML exportado por la 1.2 ==");
        List<TrackerLegacy> viejos = TrackerXmlLegacy.fromXml(new ByteArrayInputStream(xml.getBytes("UTF-8")));
        check("el lector de la 1.1 lee los tres", Integer.valueOf(3), Integer.valueOf(viejos.size()));
        check("con el mismo nombre", "Filtro del agua", viejos.get(0).name);
        check("y la misma fecha", Long.valueOf(T0), Long.valueOf(viejos.get(0).startedAtMs));
        check("incluido el de caracteres raros", "Cuchillas & agua <12>", viejos.get(1).name);

        System.out.println();
        System.out.println("== Nombres de atributo de otros archivos ==");
        String otro = "<seguimientos><seguimiento nombre=\"A\" inicio_ms=\"1761276600000\" aviso=\"45\"/>"
                + "<seguimiento nombre=\"B\" inicio_ms=\"1761276600001\" recordatorio_dias=\"7\"/>"
                + "<seguimiento nombre=\"C\" inicio_ms=\"1761276600002\" aviso_dias=\"12\" avisado_ms=\"1765000000000\"/></seguimientos>";
        List<Tracker> o = TrackerXml.fromXml(new ByteArrayInputStream(otro.getBytes("UTF-8")));
        check("aviso=45", Integer.valueOf(45), Integer.valueOf(o.get(0).avisoDias));
        check("recordatorio_dias=7", Integer.valueOf(7), Integer.valueOf(o.get(1).avisoDias));
        check("avisado_ms", Long.valueOf(1765000000000L), Long.valueOf(o.get(2).avisoHechoMs));

        System.out.println();
        System.out.println("== El mismo seguimiento repetido ==");
        String dup = "<seguimientos><seguimiento nombre=\"A\" inicio_ms=\"1761276600000\"/>"
                + "<seguimiento nombre=\"A\" inicio_ms=\"1761276600000\" aviso_dias=\"60\"/></seguimientos>";
        List<Tracker> dd = TrackerXml.fromXml(new ByteArrayInputStream(dup.getBytes("UTF-8")));
        check("no se duplica", Integer.valueOf(1), Integer.valueOf(dd.size()));
        check("y se queda el aviso que traia el segundo", Integer.valueOf(60), Integer.valueOf(dd.get(0).avisoDias));

        System.out.println();
        System.out.println("== En el movil: guardar, avisar y reiniciar ==");
        File d1 = dir("avisos");
        TrackerStore st = new TrackerStore(d1);
        List<Tracker> guardar = new ArrayList<Tracker>();
        guardar.add(new Tracker("a", "Filtro del agua", T0, 90, 0L));
        st.save(guardar);

        List<String> mostradas = new ArrayList<String>();
        long[] alarma = new long[] {-1L};
        int n1 = revisarYProgramar(d1, T0 + 10 * DIA, true, mostradas, alarma);
        check("a los 10 dias no avisa", Integer.valueOf(0), Integer.valueOf(n1));
        check("y programa el aviso para el dia 90", Long.valueOf(T0 + 90 * DIA), Long.valueOf(alarma[0]));

        int n2 = revisarYProgramar(d1, T0 + 90 * DIA + 30000L, true, mostradas, alarma);
        check("al dia 90 avisa una vez", Integer.valueOf(1), Integer.valueOf(n2));
        check("con este retraso", "Filtro del agua | retraso 0", mostradas.get(0));
        check("y ya no queda alarma pendiente", Long.valueOf(-1L), Long.valueOf(alarma[0]));

        int n3 = revisarYProgramar(d1, T0 + 91 * DIA, true, mostradas, alarma);
        check("al dia siguiente no repite", Integer.valueOf(0), Integer.valueOf(n3));

        // Reinicio del movil: la alarma del sistema se pierde; el XML es la verdad.
        List<Tracker> trasReinicio = new TrackerStore(d1).load();
        check("tras reiniciar el movil, el aviso sigue apuntado como hecho", Integer.valueOf(90),
                Integer.valueOf(trasReinicio.get(0).avisoDias));
        checkTrue("y no se repite", trasReinicio.get(0).avisoHechoMs > 0L);
        long[] alarmaTrasReinicio = new long[] {-1L};
        check("sin nada pendiente, no se programa nada", Integer.valueOf(0),
                Integer.valueOf(revisarYProgramar(d1, T0 + 92 * DIA, true, mostradas, alarmaTrasReinicio)));
        check("alarma vacia", Long.valueOf(-1L), Long.valueOf(alarmaTrasReinicio[0]));

        System.out.println();
        System.out.println("== En el movil: se paso la fecha con el telefono apagado ==");
        File d2 = dir("apagado");
        TrackerStore st2 = new TrackerStore(d2);
        List<Tracker> g2 = new ArrayList<Tracker>();
        g2.add(new Tracker("a", "Filtro del agua", T0, 90, 0L));
        st2.save(g2);
        List<String> m2 = new ArrayList<String>();
        long[] a2 = new long[] {-1L};
        int n4 = revisarYProgramar(d2, T0 + 95 * DIA, true, m2, a2);
        check("avisa al volver a mirar", Integer.valueOf(1), Integer.valueOf(n4));
        check("y dice que llego hace 5 dias", "Filtro del agua | retraso 5", m2.get(0));

        System.out.println();
        System.out.println("== En el movil: sin permiso de notificaciones ==");
        File d3 = dir("sinpermiso");
        TrackerStore st3 = new TrackerStore(d3);
        List<Tracker> g3 = new ArrayList<Tracker>();
        g3.add(new Tracker("a", "Filtro del agua", T0, 90, 0L));
        st3.save(g3);
        List<String> m3 = new ArrayList<String>();
        long[] a3 = new long[] {-1L};
        int n5 = revisarYProgramar(d3, T0 + 91 * DIA, false, m3, a3);
        check("no se muestra nada", Integer.valueOf(0), Integer.valueOf(n5));
        check("no se apunta como avisado (no se pierde)", Long.valueOf(0L),
                Long.valueOf(new TrackerStore(d3).load().get(0).avisoHechoMs));
        check("y no se programa una alarma en el pasado", Long.valueOf(-1L), Long.valueOf(a3[0]));
        int n6 = revisarYProgramar(d3, T0 + 91 * DIA, true, m3, a3);
        check("al dar el permiso, avisa de lo que se paso", Integer.valueOf(1), Integer.valueOf(n6));

        System.out.println();
        System.out.println("== En el movil: reiniciar el contador y borrar ==");
        File d4 = dir("reinicio");
        TrackerStore st4 = new TrackerStore(d4);
        List<Tracker> g4 = new ArrayList<Tracker>();
        g4.add(new Tracker("a", "Cabezal", T0, 90, 0L));
        st4.save(g4);
        List<String> m4 = new ArrayList<String>();
        long[] a4 = new long[] {-1L};
        revisarYProgramar(d4, T0 + 90 * DIA, true, m4, a4);
        List<Tracker> cargados = new TrackerStore(d4).load();
        Tracker uno = cargados.get(0);
        uno.startedAtMs = T0 + 91 * DIA;
        Avisos.reiniciarAviso(uno);
        new TrackerStore(d4).save(cargados);
        check("tras reiniciar el contador vuelve a estar pendiente", Integer.valueOf(0),
                Integer.valueOf(revisarYProgramar(d4, T0 + 91 * DIA, true, m4, a4)));
        check("y se programa para 90 dias despues del reinicio", Long.valueOf(T0 + 181 * DIA), Long.valueOf(a4[0]));
        check("al llegar otra vez, avisa", Integer.valueOf(1),
                Integer.valueOf(revisarYProgramar(d4, T0 + 181 * DIA, true, m4, a4)));

        File d5 = dir("borrado");
        TrackerStore st5 = new TrackerStore(d5);
        List<Tracker> g5 = new ArrayList<Tracker>();
        g5.add(new Tracker("a", "Cabezal", T0, 90, 0L));
        g5.add(new Tracker("b", "Filtro", T0, 30, 0L));
        st5.save(g5);
        List<Tracker> quitado = new TrackerStore(d5).load();
        quitado.remove(1);   // se borra el del aviso a 30 dias
        new TrackerStore(d5).save(quitado);
        long[] a5 = new long[] {-1L};
        revisarYProgramar(d5, T0 + DIA, true, m4, a5);
        check("borrado el de 30 dias, la alarma pasa al de 90", Long.valueOf(T0 + 90 * DIA), Long.valueOf(a5[0]));

        System.out.println();
        System.out.println("== En el movil: editar solo los dias, sin tocar la fecha ==");
        File d6 = dir("solodias");
        TrackerStore st6 = new TrackerStore(d6);
        List<Tracker> g6 = new ArrayList<Tracker>();
        g6.add(new Tracker("a", "Cabezal", T0, 0, 0L));   // creado sin aviso
        st6.save(g6);
        // Se abre el dialogo de edicion: la fecha no se toca, solo se escriben 90 dias.
        List<Tracker> editados = new TrackerStore(d6).load();
        Tracker e = editados.get(0);
        long inicioAntes = e.startedAtMs;
        int diasNuevos = Avisos.parseDias("90");
        if (e.avisoDias != diasNuevos) {
            Avisos.reiniciarAviso(e);
        }
        e.avisoDias = diasNuevos;
        new TrackerStore(d6).save(editados);
        long ahoraEdicion = T0 + 100 * DIA;
        check("la fecha de inicio no cambia al editar solo los dias", Long.valueOf(inicioAntes),
                Long.valueOf(new TrackerStore(d6).load().get(0).startedAtMs));
        check("el vencimiento cuenta desde el inicio que ya tenia", Long.valueOf(T0 + 90 * DIA),
                Long.valueOf(Avisos.venceMs(e.startedAtMs, e.avisoDias)));
        checkTrue("y no desde el momento de editar",
                Avisos.venceMs(e.startedAtMs, e.avisoDias) != ahoraEdicion + 90 * DIA);
        List<String> m6 = new ArrayList<String>();
        long[] a6 = new long[] {-1L};
        check("con 100 dias ya pasados, avisa al momento", Integer.valueOf(1),
                Integer.valueOf(revisarYProgramar(d6, ahoraEdicion, true, m6, a6)));
        check("y dice cuanto hace", "Cabezal | retraso 10", m6.get(0));

        System.out.println();
        System.out.println("== No perder la marca si el receptor avisa con la pantalla abierta ==");
        List<Tracker> discoMarca = new ArrayList<Tracker>();
        discoMarca.add(new Tracker("a", "Cabezal", T0, 90, T0 + 90 * DIA));
        Tracker enMemoria = new Tracker("a", "Cabezal", T0, 90, 0L);
        checkTrue("recupera la marca del mismo ciclo", Avisos.recuperarMarca(enMemoria, discoMarca));
        check("y queda apuntada", Long.valueOf(T0 + 90 * DIA), Long.valueOf(enMemoria.avisoHechoMs));
        Tracker diasCambiados = new Tracker("a", "Cabezal", T0, 30, 0L);
        checkTrue("con otros dias no la recupera (el aviso vuelve a contar)",
                !Avisos.recuperarMarca(diasCambiados, discoMarca));
        check("y sigue pendiente", Long.valueOf(0L), Long.valueOf(diasCambiados.avisoHechoMs));
        Tracker fechaCambiada = new Tracker("a", "Cabezal", T0 + DIA, 90, 0L);
        checkTrue("con otra fecha tampoco", !Avisos.recuperarMarca(fechaCambiada, discoMarca));
        Tracker otroId = new Tracker("z", "Otro", T0, 90, 0L);
        checkTrue("otro identificador tampoco", !Avisos.recuperarMarca(otroId, discoMarca));
        Tracker yaMarcado = new Tracker("a", "Cabezal", T0, 90, T0 + 95 * DIA);
        checkTrue("no retrocede una marca mas nueva", !Avisos.recuperarMarca(yaMarcado, discoMarca));
        check("conserva la suya", Long.valueOf(T0 + 95 * DIA), Long.valueOf(yaMarcado.avisoHechoMs));

        System.out.println();
        System.out.println("== El nombre del fichero no importa al importar ==");
        File dirNombre = dir("nombres");
        List<Tracker> parNombre = new ArrayList<Tracker>();
        parNombre.add(new Tracker("a", "Cepillo", T0, 90, 0L));
        parNombre.add(new Tracker("b", "Filtro", T0 + 5000L));
        String contenido = TrackerXml.toXml(parNombre, T0);
        File viejo = new File(dirNombre, "desde cuando-2026-12-18.xml");
        FileOutputStream sale1 = new FileOutputStream(viejo);
        sale1.write(contenido.getBytes("UTF-8"));
        sale1.close();
        check("un XML exportado con el nombre de antes se importa igual", Integer.valueOf(2),
                Integer.valueOf(TrackerXml.fromXml(new FileInputStream(viejo)).size()));
        File nuevo = new File(dirNombre, "since-when-2026-12-18.xml");
        FileOutputStream sale2 = new FileOutputStream(nuevo);
        sale2.write(contenido.getBytes("UTF-8"));
        sale2.close();
        check("y con el nombre nuevo, tambien", Integer.valueOf(2),
                Integer.valueOf(TrackerXml.fromXml(new FileInputStream(nuevo)).size()));

        System.out.println();
        System.out.println("RESULTADO: " + pass + " OK, " + fail + " fallos");
        if (fail > 0) { System.exit(1); }
    }

    static List<Tracker> lista(Tracker t) {
        List<Tracker> l = new ArrayList<Tracker>();
        l.add(t);
        return l;
    }
}
