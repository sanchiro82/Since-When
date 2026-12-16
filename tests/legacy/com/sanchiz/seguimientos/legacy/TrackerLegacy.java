package com.sanchiz.seguimientos.legacy;

/** Copia del modelo de la 1.1, solo para probar que el lector de la 1.1 entiende un XML de la 1.2. */
public final class TrackerLegacy {
    public String id;
    public String name;
    public long startedAtMs;

    public TrackerLegacy(String id, String name, long startedAtMs) {
        this.id = id;
        this.name = name;
        this.startedAtMs = startedAtMs;
    }
}
