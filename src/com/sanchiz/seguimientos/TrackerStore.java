package com.sanchiz.seguimientos;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Guarda los seguimientos en un XML privado de la app (filesDir). */
public final class TrackerStore {

    private final File file;
    private final File tmp;

    public TrackerStore(File dir) {
        this.file = new File(dir, "seguimientos.xml");
        this.tmp = new File(dir, "seguimientos.tmp");
    }

    public List<Tracker> load() {
        if (!file.exists()) {
            return new ArrayList<Tracker>();
        }
        InputStream in = null;
        try {
            in = new FileInputStream(file);
            return TrackerXml.fromXml(in);
        } catch (Exception e) {
            return new ArrayList<Tracker>();
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public void save(List<Tracker> items) throws IOException {
        String xml = TrackerXml.toXml(items, System.currentTimeMillis());
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            out.write(xml.getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
        } finally {
            out.close();
        }
        if (!tmp.renameTo(file)) {
            if (file.exists() && !file.delete()) {
                throw new IOException("No se pudo reemplazar el archivo");
            }
            if (!tmp.renameTo(file)) {
                throw new IOException("No se pudo guardar el archivo");
            }
        }
    }

    public File getFile() {
        return file;
    }
}
