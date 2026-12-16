package com.sanchiz.seguimientos;

/** Un seguimiento: un nombre y el instante en que se inicio (o se reinicio). */
public final class Tracker {

    public String id;
    public String name;
    public long startedAtMs;

    /** Dias para el aviso opcional. 0 = sin aviso. */
    public int avisoDias;
    /** Cuando se aviso de este ciclo. 0 = pendiente. */
    public long avisoHechoMs;

    public Tracker() {
    }

    public Tracker(String id, String name, long startedAtMs) {
        this.id = id;
        this.name = name;
        this.startedAtMs = startedAtMs;
    }

    public Tracker(String id, String name, long startedAtMs, int avisoDias, long avisoHechoMs) {
        this.id = id;
        this.name = name;
        this.startedAtMs = startedAtMs;
        this.avisoDias = avisoDias;
        this.avisoHechoMs = avisoHechoMs;
    }
}
