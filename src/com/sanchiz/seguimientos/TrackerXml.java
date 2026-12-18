package com.sanchiz.seguimientos;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Serialización de la lista de seguimientos a XML y lectura de vuelta.
 * La lectura es tolerante: acepta el formato propio y tambien ficheros con
 * otros nombres de atributo (nombre/name, inicio/start/fecha/date...).
 */
public final class TrackerXml {

    public static final String ROOT = "seguimientos";
    public static final String ITEM = "seguimiento";

    /** El archivo no es un XML. */
    public static final int ERR_XML = 1;
    /** El XML no tiene elemento raiz. */
    public static final int ERR_VACIO = 2;
    /** El XML es correcto pero no trae ningun seguimiento. */
    public static final int ERR_SIN_ITEMS = 3;

    /**
     * Error de lectura con un codigo, no con un texto: el mensaje lo pone la app en el idioma
     * que toque (ver MainActivity.mensajeError), asi el mismo archivo se explica en los dos.
     */
    public static final class Error extends IOException {
        public final int codigo;

        Error(int codigo, Throwable causa) {
            super("xml-" + codigo, causa);
            this.codigo = codigo;
        }

        Error(int codigo) {
            super("xml-" + codigo);
            this.codigo = codigo;
        }
    }

    private static final String[] NAME_ATTRS = {
            "nombre", "name", "titulo", "title", "descripcion", "label", "elemento", "item"
    };
    private static final String[] TIME_ATTRS = {
            "inicio_ms", "startedat", "started_at", "startat", "inicio", "start", "startdate",
            "start_date", "fecha", "date", "desde", "since", "timestamp", "time", "creado"
    };
    private static final String[] AVISO_ATTRS = {
            "aviso_dias", "avisodias", "dias_aviso", "diasaviso", "aviso", "recordatorio_dias",
            "reminder_days"
    };
    private static final String[] HECHO_ATTRS = {
            "aviso_hecho_ms", "avisohechoms", "avisado_ms", "avisadoms", "aviso_hecho", "avisado",
            "reminder_done_ms"
    };
    private static final String[] TIME_PATTERNS = {
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd",
            "dd/MM/yyyy HH:mm",
            "dd/MM/yyyy"
    };

    private TrackerXml() {
    }

    public static String toXml(List<Tracker> items, long nowMs) {
        StringBuilder sb = new StringBuilder(256 + items.size() * 128);
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append('<').append(ROOT).append(" version=\"1\" generado=\"").append(iso(nowMs)).append("\">\n");
        for (int i = 0; i < items.size(); i++) {
            Tracker t = items.get(i);
            sb.append("  <").append(ITEM)
                    .append(" nombre=\"").append(escape(t.name)).append('"')
                    .append(" inicio=\"").append(iso(t.startedAtMs)).append('"')
                    .append(" inicio_ms=\"").append(t.startedAtMs).append('"');
            if (t.avisoDias > 0) {
                sb.append(" aviso_dias=\"").append(t.avisoDias).append('"');
                if (t.avisoHechoMs > 0L) {
                    sb.append(" aviso_hecho_ms=\"").append(t.avisoHechoMs).append('"');
                }
            }
            sb.append("/>\n");
        }
        sb.append("</").append(ROOT).append(">\n");
        return sb.toString();
    }

    public static List<Tracker> fromXml(InputStream in) throws IOException {
        Document doc;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setExpandEntityReferences(false);
            f.setNamespaceAware(false);
            DocumentBuilder b = f.newDocumentBuilder();
            b.setEntityResolver(new org.xml.sax.EntityResolver() {
                public org.xml.sax.InputSource resolveEntity(String publicId, String systemId) {
                    return new org.xml.sax.InputSource(new StringReader(""));
                }
            });
            b.setErrorHandler(new org.xml.sax.ErrorHandler() {
                public void warning(org.xml.sax.SAXParseException e) {
                }

                public void error(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException {
                    throw e;
                }

                public void fatalError(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException {
                    throw e;
                }
            });
            doc = b.parse(in);
        } catch (Exception e) {
            throw new Error(ERR_XML, e);
        }
        Element root = doc.getDocumentElement();
        if (root == null) {
            throw new Error(ERR_VACIO);
        }
        List<Tracker> out = new ArrayList<Tracker>();
        walk(root, out, 0);
        if (out.isEmpty()) {
            throw new Error(ERR_SIN_ITEMS);
        }
        return out;
    }

    private static void walk(Element el, List<Tracker> out, int depth) {
        if (depth > 12) {
            return;
        }
        String name = attr(el, NAME_ATTRS);
        if (name == null) {
            name = childText(el, NAME_ATTRS);
        }
        String time = attr(el, TIME_ATTRS);
        if (time == null) {
            time = childText(el, TIME_ATTRS);
        }
        long ms = parseTime(time);
        if (name != null && name.trim().length() > 0 && ms > 0L) {
            int dias = Avisos.parseDias(attr(el, AVISO_ATTRS));
            long hecho = parseTime(attr(el, HECHO_ATTRS));
            addUnique(out, name.trim(), ms, dias < 0 ? 0 : dias, hecho > 0L ? hecho : 0L);
            return;
        }
        NodeList nl = el.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                walk((Element) n, out, depth + 1);
            }
        }
    }

    private static void addUnique(List<Tracker> out, String name, long ms, int avisoDias, long avisoHechoMs) {
        for (int i = 0; i < out.size(); i++) {
            Tracker t = out.get(i);
            if (t.name.equalsIgnoreCase(name) && t.startedAtMs == ms) {
                // El mismo seguimiento repetido: si el primero no traia aviso y este si, se queda el aviso.
                if (t.avisoDias <= 0 && avisoDias > 0) {
                    t.avisoDias = avisoDias;
                    t.avisoHechoMs = avisoHechoMs;
                }
                return;
            }
        }
        out.add(new Tracker(UUID.randomUUID().toString(), name, ms, avisoDias, avisoHechoMs));
    }

    private static String attr(Element el, String[] names) {
        NamedNodeMap map = el.getAttributes();
        if (map == null) {
            return null;
        }
        for (int i = 0; i < map.getLength(); i++) {
            Node a = map.item(i);
            String key = a.getNodeName() == null ? "" : a.getNodeName().toLowerCase(Locale.US);
            for (int j = 0; j < names.length; j++) {
                if (key.equals(names[j])) {
                    String v = a.getNodeValue();
                    if (v != null && v.trim().length() > 0) {
                        return v.trim();
                    }
                }
            }
        }
        return null;
    }

    private static String childText(Element el, String[] names) {
        NodeList nl = el.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            String tag = n.getNodeName() == null ? "" : n.getNodeName().toLowerCase(Locale.US);
            for (int j = 0; j < names.length; j++) {
                if (tag.equals(names[j])) {
                    String v = n.getTextContent();
                    if (v != null && v.trim().length() > 0) {
                        return v.trim();
                    }
                }
            }
        }
        return null;
    }

    /** Acepta milisegundos, segundos o fecha ISO / local. Devuelve -1 si no se entiende. */
    public static long parseTime(String raw) {
        if (raw == null) {
            return -1L;
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return -1L;
        }
        try {
            long v = Long.parseLong(s);
            if (v > 100000000000L) {
                return v;
            }
            if (v > 1000000000L) {
                return v * 1000L;
            }
        } catch (NumberFormatException ignored) {
            // no es un número: se intenta como fecha
        }
        for (int i = 0; i < TIME_PATTERNS.length; i++) {
            SimpleDateFormat f = new SimpleDateFormat(TIME_PATTERNS[i], Locale.US);
            f.setLenient(true);
            ParsePosition pos = new ParsePosition(0);
            Date d = f.parse(s, pos);
            if (d != null && pos.getIndex() == s.length()) {
                return d.getTime();
            }
        }
        return -1L;
    }

    public static String iso(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
        return f.format(new Date(ms));
    }

    public static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&apos;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }
}
