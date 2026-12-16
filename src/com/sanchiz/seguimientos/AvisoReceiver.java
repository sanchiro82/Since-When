package com.sanchiz.seguimientos;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Salta a la hora del aviso: avisa de lo que toque y programa el siguiente. */
public final class AvisoReceiver extends BroadcastReceiver {

    public static final String ACTION_AVISO = "com.sanchiz.seguimientos.action.AVISO";

    @Override
    public void onReceive(Context context, Intent intent) {
        AvisosAndroid.revisarYProgramar(context);
    }
}
