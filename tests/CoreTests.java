import com.sanchiz.seguimientos.ChipFlow;
import com.sanchiz.seguimientos.Elapsed;
import com.sanchiz.seguimientos.ModoTema;
import com.sanchiz.seguimientos.Tracker;
import com.sanchiz.seguimientos.TrackerStore;
import com.sanchiz.seguimientos.TrackerXml;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Pruebas de la logica que no depende de Android (se ejecutan en la JVM). */
public class CoreTests {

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

    static long min(long m) { return m * 60000L; }

    public static void main(String[] args) throws Exception {
        System.out.println("== Elapsed ==");
        check("0 ms", "0 min", Elapsed.format(0));
        check("59 s", "0 min", Elapsed.format(59000));
        check("1 min", "1 min", Elapsed.format(min(1)));
        check("59 min", "59 min", Elapsed.format(min(59)));
        check("1 h", "1 h 0 min", Elapsed.format(min(60)));
        check("1 dia", "1 día, 0 h 0 min", Elapsed.format(min(60 * 24)));
        check("1 dia 1 min", "1 día, 0 h 1 min", Elapsed.format(min(60 * 24 + 1)));
        long d52 = min((52L * 24 + 4) * 60 + 12);
        check("52 dias 4 h 12 min", "52 días, 4 h 12 min", Elapsed.format(d52));
        check("negativo", "0 min", Elapsed.format(-5000));
        check("totalHours 52d", Long.valueOf(52 * 24 + 4), Long.valueOf(Elapsed.totalHours(d52)));
        long[] p = Elapsed.parts(d52);
        check("parts dias", Long.valueOf(52), Long.valueOf(p[0]));
        check("parts horas", Long.valueOf(4), Long.valueOf(p[1]));
        check("parts minutos", Long.valueOf(12), Long.valueOf(p[2]));

        System.out.println();
        System.out.println("== XML ida y vuelta ==");
        List<Tracker> list = new ArrayList<Tracker>();
        list.add(new Tracker("a", "Filtro del agua", 1761276000000L));
        list.add(new Tracker("b", "Filtro & agua <12> \"x\" 'y'", 1759000000000L));
        list.add(new Tracker("c", "Pilas del mando", 1765000000000L));
        String xml = TrackerXml.toXml(list, 1765000000000L);
        List<Tracker> back = TrackerXml.fromXml(new ByteArrayInputStream(xml.getBytes("UTF-8")));
        check("numero de elementos", Integer.valueOf(3), Integer.valueOf(back.size()));
        check("nombre 0", "Filtro del agua", back.get(0).name);
        check("inicio 0", Long.valueOf(1761276000000L), Long.valueOf(back.get(0).startedAtMs));
        check("nombre con caracteres especiales", "Filtro & agua <12> \"x\" 'y'", back.get(1).name);
        check("inicio 1", Long.valueOf(1759000000000L), Long.valueOf(back.get(1).startedAtMs));

        System.out.println();
        System.out.println("== XML de otro formato (tolerante) ==");
        String other = "<?xml version=\"1.0\" encoding=\"utf-8\"?><lista>"
                + "<elemento><nombre>Cabezal</nombre><fecha>2026-11-01</fecha></elemento>"
                + "<item name=\"Filtro\" start=\"1765000000\"/>"
                + "<item><name>Sabanas</name><date>2026-12-01T22:30:00+01:00</date></item>"
                + "</lista>";
        List<Tracker> o = TrackerXml.fromXml(new ByteArrayInputStream(other.getBytes("UTF-8")));
        check("elementos tolerantes", Integer.valueOf(3), Integer.valueOf(o.size()));
        check("nombre desde hijo <nombre>", "Cabezal", o.get(0).name);
        check("fecha yyyy-MM-dd", Long.valueOf(TrackerXml.parseTime("2026-11-01")), Long.valueOf(o.get(0).startedAtMs));
        check("epoch en segundos", Long.valueOf(1765000000000L), Long.valueOf(o.get(1).startedAtMs));
        check("ISO con zona", Long.valueOf(1796160600000L), Long.valueOf(o.get(2).startedAtMs));

        System.out.println();
        System.out.println("== Duplicados y errores ==");
        String dup = "<seguimientos><seguimiento nombre=\"A\" inicio_ms=\"1765000000000\"/>"
                + "<seguimiento nombre=\"a\" inicio_ms=\"1765000000000\"/>"
                + "<seguimiento nombre=\"A\" inicio_ms=\"1765000001000\"/></seguimientos>";
        check("dedup nombre+inicio", Integer.valueOf(2),
                Integer.valueOf(TrackerXml.fromXml(new ByteArrayInputStream(dup.getBytes("UTF-8"))).size()));
        try {
            TrackerXml.fromXml(new ByteArrayInputStream("esto no es xml".getBytes("UTF-8")));
            check("xml invalido lanza error", "excepcion", "sin excepcion");
        } catch (TrackerXml.Error e) {
            check("xml invalido lanza error", Integer.valueOf(TrackerXml.ERR_XML), Integer.valueOf(e.codigo));
        }
        try {
            TrackerXml.fromXml(new ByteArrayInputStream("<seguimientos><x/></seguimientos>".getBytes("UTF-8")));
            check("xml sin seguimientos lanza error", "excepcion", "sin excepcion");
        } catch (TrackerXml.Error e) {
            check("xml sin seguimientos lanza error", Integer.valueOf(TrackerXml.ERR_SIN_ITEMS), Integer.valueOf(e.codigo));
        }

        System.out.println();
        System.out.println("== XXE no expande entidades externas ==");
        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE r [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<seguimientos><seguimiento nombre=\"&e;\" inicio_ms=\"1765000000000\"/></seguimientos>";
        try {
            List<Tracker> x = TrackerXml.fromXml(new ByteArrayInputStream(xxe.getBytes("UTF-8")));
            checkTrue("no filtra /etc/passwd", x.isEmpty() || !x.get(0).name.contains("root"));
        } catch (IOException e) {
            checkTrue("rechaza el documento con entidad externa: " + e.getMessage(), true);
        }

        System.out.println();
        System.out.println("== Reparto de botones en filas (ChipFlow) ==");
        // Anchos de chip medidos con Noto Sans 13sp a densidad 2.625 (sustituta de Roboto):
        // 100% -> 64/80/67 dp; 130% -> 74/96/79 dp. Incluyen 14dp de relleno a cada lado.
        int gap = 12;
        int[] c100 = new int[] {64, 80, 67};
        int[] c130 = new int[] {74, 96, 79};
        int cardPortrait = 336;   // 412dp de pantalla - 40 de margen - 36 de relleno de la tarjeta
        int cardLandscape = 815;  // 891dp - 40 - 36
        check("vertical 100%: una fila", Integer.valueOf(1),
                Integer.valueOf(ChipFlow.rowCount(ChipFlow.assignRows(c100, gap, cardPortrait))));
        check("vertical 130%: una fila", Integer.valueOf(1),
                Integer.valueOf(ChipFlow.rowCount(ChipFlow.assignRows(c130, gap, cardPortrait))));
        check("apaisado 130%: una fila", Integer.valueOf(1),
                Integer.valueOf(ChipFlow.rowCount(ChipFlow.assignRows(c130, gap, cardLandscape))));
        int[] rowsNarrow = ChipFlow.assignRows(c130, gap, 260);
        check("estrecho: dos filas", Integer.valueOf(2), Integer.valueOf(ChipFlow.rowCount(rowsNarrow)));
        check("estrecho: Borrar baja solo", "0,0,1", rowsNarrow[0] + "," + rowsNarrow[1] + "," + rowsNarrow[2]);
        int[] rowsVeryNarrow = ChipFlow.assignRows(c130, gap, 170);
        check("muy estrecho: tres filas", Integer.valueOf(3), Integer.valueOf(ChipFlow.rowCount(rowsVeryNarrow)));
        check("muy estrecho: uno por fila", "0,1,2",
                rowsVeryNarrow[0] + "," + rowsVeryNarrow[1] + "," + rowsVeryNarrow[2]);
        check("nunca se pierde ningun boton", Integer.valueOf(3), Integer.valueOf(rowsVeryNarrow.length));
        check("justo cabe: una fila", Integer.valueOf(1),
                Integer.valueOf(ChipFlow.rowCount(ChipFlow.assignRows(new int[] {50, 50, 50}, 12, 174))));
        check("un dp menos: baja el tercero", Integer.valueOf(2),
                Integer.valueOf(ChipFlow.rowCount(ChipFlow.assignRows(new int[] {50, 50, 50}, 12, 173))));
        check("sin chips", Integer.valueOf(0),
                Integer.valueOf(ChipFlow.rowCount(ChipFlow.assignRows(new int[0], gap, cardPortrait))));

        System.out.println();
        System.out.println("== Guardado en disco (TrackerStore) ==");
        File dir = new File(System.getProperty("java.io.tmpdir"), "seguimientos-test-" + System.nanoTime());
        dir.mkdirs();
        TrackerStore store = new TrackerStore(dir);
        check("empieza vacio", Integer.valueOf(0), Integer.valueOf(store.load().size()));
        List<Tracker> toSave = new ArrayList<Tracker>();
        toSave.add(new Tracker("x", "Cabezal", 1761276000000L));
        store.save(toSave);
        List<Tracker> reloaded = store.load();
        check("recarga 1", Integer.valueOf(1), Integer.valueOf(reloaded.size()));
        check("recarga nombre", "Cabezal", reloaded.get(0).name);
        check("recarga inicio", Long.valueOf(1761276000000L), Long.valueOf(reloaded.get(0).startedAtMs));
        checkTrue("fichero en disco", store.getFile().exists() && store.getFile().length() > 0);
        store.save(new ArrayList<Tracker>());
        check("guardar vacio y recargar", Integer.valueOf(0), Integer.valueOf(store.load().size()));

        System.out.println();
        System.out.println("== Tema (claro / oscuro / sistema) ==");
        checkTrue("por defecto sigue al sistema y el sistema esta en oscuro", ModoTema.oscuro(ModoTema.SISTEMA, true));
        checkTrue("sistema en claro: claro", !ModoTema.oscuro(ModoTema.SISTEMA, false));
        checkTrue("claro elegido manda sobre un sistema oscuro", !ModoTema.oscuro(ModoTema.CLARO, true));
        checkTrue("oscuro elegido manda sobre un sistema claro", ModoTema.oscuro(ModoTema.OSCURO, false));
        String[] etiquetas = new String[] {"Seguir al sistema", "Claro", "Oscuro"};
        check("las tres etiquetas", "Seguir al sistema / Claro / Oscuro",
                ModoTema.etiqueta(ModoTema.SISTEMA, etiquetas) + " / " + ModoTema.etiqueta(ModoTema.CLARO, etiquetas)
                        + " / " + ModoTema.etiqueta(ModoTema.OSCURO, etiquetas));
        check("un modo guardado raro vuelve a sistema", Integer.valueOf(ModoTema.SISTEMA), Integer.valueOf(ModoTema.normaliza(7)));
        check("el modo claro es el 1 y el oscuro el 2 (orden del dialogo)", "1/2", ModoTema.CLARO + "/" + ModoTema.OSCURO);

        System.out.println();
        System.out.println("RESULTADO: " + pass + " OK, " + fail + " fallos");
        if (fail > 0) { System.exit(1); }
    }
}
