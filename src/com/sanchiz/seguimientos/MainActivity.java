package com.sanchiz.seguimientos;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Pantalla única: lista de seguimientos, alta con fecha de hoy o anterior,
 * reinicio, edición, borrado y exportar/importar todo en XML.
 */
public class MainActivity extends Activity {

    private static final int REQ_EXPORT = 1001;
    private static final int REQ_IMPORT = 1002;
    private static final int REQ_NOTIF = 1003;

    /** Colores del tema que toca (claro u oscuro). Se resuelve en onCreate. */
    private Paleta p;

    private final Locale es = new Locale("es", "ES");

    private TrackerStore store;
    private final List<Tracker> trackers = new ArrayList<Tracker>();
    private final List<Row> rows = new ArrayList<Row>();
    private LinearLayout listContainer;
    private TextView emptyView;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        public void run() {
            refreshElapsed();
            handler.postDelayed(this, 1000L);
        }
    };

    private static final class Row {
        final Tracker tracker;
        final TextView elapsed;
        final TextView total;

        Row(Tracker tracker, TextView elapsed, TextView total) {
            this.tracker = tracker;
            this.elapsed = elapsed;
            this.total = total;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // El tema se resuelve antes de crear la pantalla: claro, oscuro o el del sistema.
        Tema.aplicar(this);
        super.onCreate(savedInstanceState);
        p = Paleta.de(this);
        aplicarBarras();
        store = new TrackerStore(getFilesDir());
        trackers.addAll(store.load());
        Notificaciones.canal(this);
        setContentView(buildScreen());
        renderList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(ticker);
        revisarAvisos();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    // ---------------------------------------------------------------- interfaz

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private View buildScreen() {
        final ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(p.fondo);
        scroll.setFillViewport(true);
        // Android 15+ dibuja de borde a borde: se respetan barra de estado y de navegacion.
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets wi) {
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = wi.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    v.setPadding(i.left, i.top, i.right, i.bottom);
                } else {
                    v.setPadding(wi.getSystemWindowInsetLeft(), wi.getSystemWindowInsetTop(),
                            wi.getSystemWindowInsetRight(), wi.getSystemWindowInsetBottom());
                }
                return wi;
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(getString(R.string.app_titulo));
        title.setTextColor(p.texto);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView menu = new ImageView(this);
        GradientDrawable menuBg = new GradientDrawable();
        menuBg.setShape(GradientDrawable.OVAL);
        menuBg.setColor(p.chip);
        menu.setBackground(new RippleDrawable(ColorStateList.valueOf(p.ripple), menuBg, null));
        menu.setImageResource(R.drawable.ic_more);
        menu.setImageTintList(ColorStateList.valueOf(p.texto));
        menu.setScaleType(ImageView.ScaleType.CENTER);
        menu.setContentDescription("Más opciones");
        menu.setClickable(true);
        menu.setFocusable(true);
        menu.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showMenu();
            }
        });
        LinearLayout.LayoutParams menuLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        menuLp.rightMargin = dp(10);
        header.addView(menu, menuLp);

        TextView add = circleButton("+");
        add.setContentDescription("Nuevo seguimiento");
        add.setTextColor(p.sobreAcento);
        add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        GradientDrawable addBg = new GradientDrawable();
        addBg.setShape(GradientDrawable.OVAL);
        addBg.setColor(p.acentoBoton);
        add.setBackground(new RippleDrawable(ColorStateList.valueOf(p.rippleAcento), addBg, null));
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTrackerDialog(null);
            }
        });
        header.addView(add, new LinearLayout.LayoutParams(dp(48), dp(48)));

        root.addView(header);

        TextView subtitle = new TextView(this);
        subtitle.setText("Cuánto tiempo lleva cada cosa desde que la cambiaste");
        subtitle.setTextColor(p.apagado);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(6);
        root.addView(subtitle, subLp);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = dp(20);
        root.addView(listContainer, listLp);

        emptyView = new TextView(this);
        emptyView.setText("Todavía no hay seguimientos.\n\nPulsa + para añadir el primero: ponle un nombre y elige si empieza ahora o en una fecha anterior.");
        emptyView.setTextColor(p.apagado);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        emptyView.setLineSpacing(dp(4), 1f);
        emptyView.setPadding(dp(4), dp(28), dp(4), dp(28));
        LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listContainer.addView(emptyView, emptyLp);

        TextView footer = new TextView(this);
        footer.setText("Los datos se guardan solo en este móvil. Exporta a XML para pasarlos a otro teléfono.");
        footer.setTextColor(p.tenue);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        footer.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(18);
        root.addView(footer, footLp);

        return scroll;
    }

    private TextView circleButton(String glyph) {
        TextView v = new TextView(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(p.chip);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(p.ripple), bg, null));
        v.setText(glyph);
        v.setTextColor(p.texto);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        v.setGravity(Gravity.CENTER);
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private TextView flatButton(String text) {
        TextView v = new TextView(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(p.chip);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(p.ripple), bg, null));
        v.setText(text);
        v.setTextColor(p.texto);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        v.setPadding(dp(14), dp(10), dp(14), dp(10));
        v.setGravity(Gravity.CENTER);
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private void renderList() {
        listContainer.removeAllViews();
        rows.clear();
        if (trackers.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            listContainer.addView(emptyView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        emptyView.setVisibility(View.GONE);
        long now = System.currentTimeMillis();
        for (int i = 0; i < trackers.size(); i++) {
            View card = buildCard(trackers.get(i), now);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(12);
            listContainer.addView(card, lp);
        }
        refreshElapsed();
    }

    private View buildCard(final Tracker t, long now) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setColor(p.tarjeta);
        card.setBackground(bg);
        card.setPadding(dp(18), dp(16), dp(18), dp(10));

        TextView name = new TextView(this);
        name.setText(t.name);
        name.setTextColor(p.texto);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(name);

        TextView since = new TextView(this);
        since.setText("Desde " + describeStart(t.startedAtMs, false));
        since.setTextColor(p.apagado);
        since.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams sinceLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sinceLp.topMargin = dp(3);
        card.addView(since, sinceLp);

        TextView label = new TextView(this);
        label.setText("Lleva");
        label.setTextColor(p.apagado);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(16);
        card.addView(label, labelLp);

        TextView elapsed = new TextView(this);
        elapsed.setText(Elapsed.format(now - t.startedAtMs));
        elapsed.setTextColor(p.acento);
        elapsed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        elapsed.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        elapsed.setPadding(0, dp(2), 0, 0);
        card.addView(elapsed);

        TextView total = new TextView(this);
        total.setText(totalHoursLabel(now - t.startedAtMs));
        total.setTextColor(p.tenue);
        total.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(total);

        String aviso = avisoLinea(t, now);
        if (aviso != null) {
            TextView avisoView = new TextView(this);
            avisoView.setText(aviso);
            avisoView.setTextColor(p.acento);
            avisoView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            avLp.topMargin = dp(6);
            card.addView(avisoView, avLp);
        }

        ChipBar bar = new ChipBar(this, dp(12), dp(8));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = dp(8);

        TextView edit = flatButton("Editar");
        edit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTrackerDialog(t);
            }
        });
        TextView reset = flatButton("Reiniciar");
        reset.setTextColor(p.acento);
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirmReset(t);
            }
        });
        TextView del = flatButton("Borrar");
        del.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirmDelete(t);
            }
        });

        bar.addView(edit);
        bar.addView(reset);
        bar.addView(del);

        card.addView(bar, barLp);

        rows.add(new Row(t, elapsed, total));
        return card;
    }

    private void refreshElapsed() {
        long now = System.currentTimeMillis();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            long d = now - r.tracker.startedAtMs;
            r.elapsed.setText(Elapsed.format(d));
            r.total.setText(totalHoursLabel(d));
        }
    }

    private String totalHoursLabel(long ms) {
        long h = Elapsed.totalHours(ms);
        if (h < 1L) {
            return "menos de 1 h en total";
        }
        return String.format(es, "%,d h en total", Long.valueOf(h));
    }

    // ------------------------------------------------------------------ textos

    private String describeStart(long ms, boolean relative) {
        Calendar now = Calendar.getInstance();
        Calendar d = Calendar.getInstance();
        d.setTimeInMillis(ms);
        boolean sameDay = d.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && d.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", es);
        SimpleDateFormat full = new SimpleDateFormat("d MMM yyyy, HH:mm", es);
        if (relative && sameDay && Math.abs(System.currentTimeMillis() - ms) < 120000L) {
            return "ahora (" + hm.format(new Date(ms)) + ")";
        }
        if (sameDay) {
            return "hoy, " + hm.format(new Date(ms));
        }
        Calendar y = Calendar.getInstance();
        y.add(Calendar.DAY_OF_YEAR, -1);
        if (d.get(Calendar.YEAR) == y.get(Calendar.YEAR) && d.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)) {
            return "ayer, " + hm.format(new Date(ms));
        }
        return full.format(new Date(ms));
    }

    // ------------------------------------------------------------------ diálogos

    private void showTrackerDialog(final Tracker existing) {
        final long[] start = new long[] {existing != null ? existing.startedAtMs : System.currentTimeMillis()};

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(8), dp(24), 0);

        final EditText nameIn = new EditText(this);
        nameIn.setHint("Nombre (por ejemplo, cabezal del cepillo)");
        nameIn.setSingleLine(true);
        nameIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        nameIn.setTextColor(p.texto);
        nameIn.setHintTextColor(p.pista);
        if (existing != null) {
            nameIn.setText(existing.name);
            nameIn.setSelection(existing.name.length());
        }
        content.addView(nameIn);

        TextView startLabel = new TextView(this);
        startLabel.setText("Inicio");
        startLabel.setTextColor(p.apagado);
        startLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slLp.topMargin = dp(18);
        content.addView(startLabel, slLp);

        final TextView startValue = new TextView(this);
        startValue.setTextColor(p.texto);
        startValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        startValue.setText(describeStart(start[0], true));
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svLp.topMargin = dp(4);
        content.addView(startValue, svLp);

        TextView change = flatButton("Cambiar fecha");
        change.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickDateTime(start, startValue);
            }
        });
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chLp.topMargin = dp(12);
        content.addView(change, chLp);

        TextView avisoLabel = new TextView(this);
        avisoLabel.setText("Aviso (opcional)");
        avisoLabel.setTextColor(p.apagado);
        avisoLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams alLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alLp.topMargin = dp(18);
        content.addView(avisoLabel, alLp);

        final EditText avisoIn = new EditText(this);
        avisoIn.setHint("Sin aviso");
        avisoIn.setSingleLine(true);
        avisoIn.setInputType(InputType.TYPE_CLASS_NUMBER);
        avisoIn.setTextColor(p.texto);
        avisoIn.setHintTextColor(p.pista);
        if (existing != null && existing.avisoDias > 0) {
            avisoIn.setText(String.valueOf(existing.avisoDias));
        }
        content.addView(avisoIn);

        TextView avisoHelp = new TextView(this);
        avisoHelp.setText("Días desde el inicio para que te avise. Déjalo vacío para no avisar.");
        avisoHelp.setTextColor(p.pista);
        avisoHelp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        content.addView(avisoHelp);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Nuevo seguimiento" : "Editar seguimiento")
                .setView(content)
                .setPositiveButton(existing == null ? "Empezar" : "Guardar", null)
                .setNegativeButton("Cancelar", null)
                .create();

        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        String name = nameIn.getText().toString().trim();
                        if (name.length() == 0) {
                            nameIn.setError("Pon un nombre");
                            return;
                        }
                        int dias = Avisos.parseDias(avisoIn.getText().toString());
                        if (dias < 0) {
                            avisoIn.setError("Pon un número de días entre 1 y 3650, o déjalo vacío");
                            return;
                        }
                        if (existing == null) {
                            trackers.add(0, new Tracker(UUID.randomUUID().toString(), name, start[0], dias, 0L));
                        } else {
                            if (existing.startedAtMs != start[0] || existing.avisoDias != dias) {
                                Avisos.reiniciarAviso(existing);
                            }
                            existing.name = name;
                            existing.startedAtMs = start[0];
                            existing.avisoDias = dias;
                        }
                        persist();
                        renderList();
                        dlg.dismiss();
                        revisarAvisos();
                        if (dias > 0 && !Notificaciones.permitido(MainActivity.this)) {
                            pedirPermisoNotificaciones();
                        }
                    }
                });
            }
        });
        dlg.show();
    }

    private void pickDateTime(final long[] start, final TextView label) {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(start[0]);
        DatePickerDialog dp = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            public void onDateSet(DatePicker view, final int year, final int month, final int day) {
                Calendar base = Calendar.getInstance();
                base.setTimeInMillis(start[0]);
                TimePickerDialog tp = new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker view, int hour, int minute) {
                        Calendar out = Calendar.getInstance();
                        out.set(year, month, day, hour, minute, 0);
                        out.set(Calendar.MILLISECOND, 0);
                        long now = System.currentTimeMillis();
                        start[0] = out.getTimeInMillis() > now ? now : out.getTimeInMillis();
                        label.setText(describeStart(start[0], true));
                    }
                }, base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), true);
                tp.setTitle("Hora de inicio");
                tp.show();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dp.setTitle("Fecha de inicio");
        dp.getDatePicker().setMaxDate(System.currentTimeMillis() + 60000L);
        dp.show();
    }

    private void confirmReset(final Tracker t) {
        new AlertDialog.Builder(this)
                .setTitle("Reiniciar «" + t.name + "»")
                .setMessage("El contador vuelve a empezar ahora. La fecha de inicio anterior se pierde. El aviso, si lo tiene, también cuenta de nuevo desde ahora.")
                .setPositiveButton("Reiniciar", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        t.startedAtMs = System.currentTimeMillis();
                        Avisos.reiniciarAviso(t);
                        Notificaciones.cancelar(MainActivity.this, t);
                        persist();
                        renderList();
                        revisarAvisos();
                        toast("«" + t.name + "» reiniciado");
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmDelete(final Tracker t) {
        new AlertDialog.Builder(this)
                .setTitle("Borrar «" + t.name + "»")
                .setMessage("Se quita de la lista. No se puede deshacer.")
                .setPositiveButton("Borrar", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        trackers.remove(t);
                        Notificaciones.cancelar(MainActivity.this, t);
                        persist();
                        renderList();
                        revisarAvisos();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void showMenu() {
        final boolean pedirPermiso = !Notificaciones.permitido(this);
        String[] opciones = pedirPermiso
                ? new String[] {"Exportar a XML", "Importar desde XML",
                        "Tema: " + Tema.etiqueta(Tema.leer(this)), "Permitir notificaciones", "Acerca de"}
                : new String[] {"Exportar a XML", "Importar desde XML",
                        "Tema: " + Tema.etiqueta(Tema.leer(this)), "Acerca de"};
        new AlertDialog.Builder(this)
                .setItems(opciones, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            startExport();
                        } else if (which == 1) {
                            startImport();
                        } else if (which == 2) {
                            showThemeDialog();
                        } else if (pedirPermiso && which == 3) {
                            pedirPermisoNotificaciones();
                        } else {
                            showAbout();
                        }
                    }
                })
                .show();
    }

    /** Claro, oscuro o seguir al sistema. Se guarda y la pantalla se vuelve a crear. */
    private void showThemeDialog() {
        final int actual = Tema.leer(this);
        final String[] opciones = new String[] {"Seguir al sistema", "Claro", "Oscuro"};
        new AlertDialog.Builder(this)
                .setTitle("Tema")
                .setSingleChoiceItems(opciones, actual, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        d.dismiss();
                        if (which == actual) {
                            return;
                        }
                        Tema.guardar(MainActivity.this, which);
                        recreate();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.app_titulo) + " " + versionName())
                .setMessage("Apunta la fecha en que cambiaste algo y cuenta el tiempo que lleva en días, horas y minutos.\n\n"
                        + "Cada seguimiento puede avisarte cuando llegue a los días que elijas. El aviso sale en este móvil, sin internet.\n\n"
                        + "El XML sirve para llevarte todos los seguimientos a otro móvil.\n\n"
                        + "Los datos no salen de este teléfono.")
                .setPositiveButton("Cerrar", null)
                .show();
    }

    /**
     * Barra de botones que reparte los chips en varias filas si no caben, alineados a la derecha.
     * Con fuente grande o pantalla estrecha, el ultimo boton baja a una segunda fila en vez de
     * pisar al anterior.
     */
    private static final class ChipBar extends ViewGroup {
        private final int gapX;
        private final int gapY;

        ChipBar(android.content.Context c, int gapX, int gapY) {
            super(c);
            this.gapX = gapX;
            this.gapY = gapY;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            boolean unbounded = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED;
            int available = unbounded ? Integer.MAX_VALUE / 4 : MeasureSpec.getSize(widthMeasureSpec);
            int count = getChildCount();
            int[] widths = new int[count];
            int[] heights = new int[count];
            for (int i = 0; i < count; i++) {
                View ch = getChildAt(i);
                if (ch.getVisibility() == GONE) {
                    continue;
                }
                ch.measure(MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                widths[i] = ch.getMeasuredWidth();
                heights[i] = ch.getMeasuredHeight();
            }
            int[] rows = ChipFlow.assignRows(widths, gapX, available);
            int rowCount = ChipFlow.rowCount(rows);
            int total = 0;
            for (int row = 0; row < rowCount; row++) {
                int rowH = 0;
                for (int i = 0; i < count; i++) {
                    if (rows[i] == row) {
                        rowH = Math.max(rowH, heights[i]);
                    }
                }
                total += rowH + (row > 0 ? gapY : 0);
            }
            int width = available;
            if (unbounded) {
                width = 0;
                for (int row = 0; row < rowCount; row++) {
                    int rowW = 0;
                    int n = 0;
                    for (int i = 0; i < count; i++) {
                        if (rows[i] == row) {
                            rowW += widths[i];
                            n++;
                        }
                    }
                    width = Math.max(width, rowW + gapX * Math.max(0, n - 1));
                }
            }
            setMeasuredDimension(width, total);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int count = getChildCount();
            int available = r - l;
            int[] widths = new int[count];
            for (int i = 0; i < count; i++) {
                widths[i] = getChildAt(i).getMeasuredWidth();
            }
            int[] rows = ChipFlow.assignRows(widths, gapX, available);
            int rowCount = ChipFlow.rowCount(rows);
            int y = 0;
            for (int row = 0; row < rowCount; row++) {
                int rowH = 0;
                int rowW = 0;
                int n = 0;
                for (int i = 0; i < count; i++) {
                    if (rows[i] != row) {
                        continue;
                    }
                    rowH = Math.max(rowH, getChildAt(i).getMeasuredHeight());
                    rowW += widths[i];
                    n++;
                }
                rowW += gapX * Math.max(0, n - 1);
                int x = available - rowW;
                for (int i = 0; i < count; i++) {
                    if (rows[i] != row) {
                        continue;
                    }
                    View ch = getChildAt(i);
                    ch.layout(x, y, x + widths[i], y + ch.getMeasuredHeight());
                    x += widths[i] + gapX;
                }
                y += rowH + gapY;
            }
        }
    }

    // ------------------------------------------------------------ xml de disco

    private void persist() {
        try {
            // El receptor del aviso puede haber escrito en el mismo archivo mientras la pantalla
            // estaba abierta. Antes de guardar se recupera esa marca, pero solo si el seguimiento
            // sigue con el mismo inicio y los mismos dias: si se han cambiado, el aviso se reinicia.
            List<Tracker> disco = store.load();
            for (int i = 0; i < trackers.size(); i++) {
                Avisos.recuperarMarca(trackers.get(i), disco);
            }
            store.save(trackers);
        } catch (IOException e) {
            toast("No se han podido guardar los cambios");
        }
    }

    private void startExport() {
        if (trackers.isEmpty()) {
            toast("No hay nada que exportar");
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/xml");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        i.putExtra(Intent.EXTRA_TITLE, "desde cuando-" + f.format(new Date()) + ".xml");
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            toast("Este móvil no tiene un selector para guardar archivos");
        }
    }

    private void startImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"text/xml", "application/xml", "text/plain"});
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            toast("Este móvil no tiene un selector de archivos");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        if (requestCode == REQ_EXPORT) {
            doExport(uri);
        } else if (requestCode == REQ_IMPORT) {
            doImport(uri);
        }
    }

    private void doExport(Uri uri) {
        try {
            String xml = TrackerXml.toXml(trackers, System.currentTimeMillis());
            OutputStream os = getContentResolver().openOutputStream(uri, "wt");
            if (os == null) {
                throw new IOException("sin salida");
            }
            os.write(xml.getBytes("UTF-8"));
            os.flush();
            os.close();
            toast("Exportados " + trackers.size() + (trackers.size() == 1 ? " seguimiento" : " seguimientos"));
        } catch (Exception e) {
            toast("No se ha podido escribir el archivo");
        }
    }

    private void doImport(Uri uri) {
        final List<Tracker> incoming;
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) {
                toast("No se ha podido abrir el archivo");
                return;
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            is.close();
            incoming = TrackerXml.fromXml(new ByteArrayInputStream(bo.toByteArray()));
        } catch (Exception e) {
            String msg = e.getMessage() == null ? "No se ha podido leer el archivo" : e.getMessage();
            toast(msg);
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(incoming.size() == 1 ? "1 seguimiento encontrado" : incoming.size() + " seguimientos encontrados")
                .setMessage("¿Cómo quieres importarlos?")
                .setPositiveButton("Reemplazar todo", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        trackers.clear();
                        for (int i = 0; i < incoming.size(); i++) {
                            Tracker t = incoming.get(i);
                            trackers.add(new Tracker(UUID.randomUUID().toString(), t.name, t.startedAtMs, t.avisoDias, t.avisoHechoMs));
                        }
                        persist();
                        renderList();
                        revisarAvisos();
                        toast("Importados " + incoming.size() + (incoming.size() == 1 ? " seguimiento" : " seguimientos"));
                    }
                })
                .setNeutralButton("Añadir", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        int added = 0;
                        for (int i = 0; i < incoming.size(); i++) {
                            Tracker in = incoming.get(i);
                            boolean dup = false;
                            for (int j = 0; j < trackers.size(); j++) {
                                Tracker t = trackers.get(j);
                                if (t.name.equalsIgnoreCase(in.name) && t.startedAtMs == in.startedAtMs) {
                                    dup = true;
                                    break;
                                }
                            }
                            if (!dup) {
                                trackers.add(new Tracker(UUID.randomUUID().toString(), in.name, in.startedAtMs, in.avisoDias, in.avisoHechoMs));
                                added++;
                            }
                        }
                        persist();
                        renderList();
                        revisarAvisos();
                        toast("Añadidos " + added + (added == 1 ? " seguimiento" : " seguimientos"));
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ------------------------------------------------------------------ avisos

    private void revisarAvisos() {
        try {
            int mostrados = AvisosAndroid.revisarYProgramar(this);
            if (mostrados > 0) {
                // El aviso se ha apuntado en el archivo: la lista en memoria se relee para que la
                // tarjeta muestre «avisado el …» y no vuelva a guardar la marca en blanco.
                trackers.clear();
                trackers.addAll(store.load());
                renderList();
            }
        } catch (RuntimeException e) {
            // Un fallo al programar el aviso no debe tumbar la pantalla.
        }
    }

    private void pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            }
            return;
        }
        abrirAjustesNotificaciones();
    }

    private void abrirAjustesNotificaciones() {
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            toast("Abre Ajustes > Aplicaciones > " + getString(R.string.app_titulo) + " > Notificaciones");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_NOTIF) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            toast("Avisos activados");
            revisarAvisos();
        } else {
            toast("Sin permiso de notificaciones el aviso no puede aparecer. Puedes activarlo en Ajustes.");
        }
        renderList();
    }

    /** Linea de aviso de la tarjeta, o null si el seguimiento no tiene aviso. */
    private String avisoLinea(Tracker t, long now) {
        if (!Avisos.tieneAviso(t)) {
            return null;
        }
        String base = "Aviso a los " + Avisos.etiquetaDias(t.avisoDias);
        if (t.avisoHechoMs > 0L) {
            SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy", es);
            return base + " · avisado el " + f.format(new Date(t.avisoHechoMs));
        }
        long vence = Avisos.venceMs(t.startedAtMs, t.avisoDias);
        String cola = Avisos.faltanTexto(now, vence);
        if (!Notificaciones.permitido(this)) {
            cola = cola + " · falta el permiso de notificaciones";
        }
        return base + " · " + cola;
    }

    /**
     * Pinta las barras del sistema con el fondo del tema y pone sus iconos en claro u oscuro.
     * La pantalla va de borde a borde (targetSdk 35), asi que lo que se ve detras es este color.
     */
    private void aplicarBarras() {
        Window w = getWindow();
        w.setStatusBarColor(p.fondo);
        w.setNavigationBarColor(p.fondo);
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController ic = w.getInsetsController();
            if (ic != null) {
                int claras = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ic.setSystemBarsAppearance(p.oscuro ? 0 : claras, claras);
            }
        }
        View d = w.getDecorView();
        int flags = d.getSystemUiVisibility();
        if (p.oscuro) {
            flags = flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                flags = flags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
        } else {
            flags = flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                flags = flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
        }
        d.setSystemUiVisibility(flags);
    }

    /** Version de la app tal como la ve el sistema, para el dialogo «Acerca de». */
    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
