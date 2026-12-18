package com.sanchiz.seguimientos;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.LocaleManager;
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
import android.os.LocaleList;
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

    /** Idioma de las fechas y los números: el que tenga la app puesta en ese momento. */
    private Locale loc = Locale.getDefault();

    /** Etiqueta del idioma con el que están montadas las vistas de esta pantalla. */
    private String idiomaPintado = "";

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

    /** Se lanza al cambiar de idioma: mira si los recursos ya están en el nuevo. */
    private final Runnable mirarIdioma = new Runnable() {
        public void run() {
            comprobarIdioma();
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
        loc = getResources().getConfiguration().getLocales().get(0);
        idiomaPintado = idiomaTag();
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
        comprobarIdioma();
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
        menu.setContentDescription(getString(R.string.cd_more));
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
        add.setContentDescription(getString(R.string.cd_add));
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
        subtitle.setText(getString(R.string.subtitle));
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
        emptyView.setText(getString(R.string.empty));
        emptyView.setTextColor(p.apagado);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        emptyView.setLineSpacing(dp(4), 1f);
        emptyView.setPadding(dp(4), dp(28), dp(4), dp(28));
        LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listContainer.addView(emptyView, emptyLp);

        TextView footer = new TextView(this);
        footer.setText(getString(R.string.footer));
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
        since.setText(getString(R.string.since_prefix, describeStart(t.startedAtMs, false)));
        since.setTextColor(p.apagado);
        since.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams sinceLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sinceLp.topMargin = dp(3);
        card.addView(since, sinceLp);

        TextView label = new TextView(this);
        label.setText(getString(R.string.label_elapsed));
        label.setTextColor(p.apagado);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(16);
        card.addView(label, labelLp);

        TextView elapsed = new TextView(this);
        elapsed.setText(Textos.elapsed(this, now - t.startedAtMs));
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

        TextView edit = flatButton(getString(R.string.btn_edit));
        edit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTrackerDialog(t);
            }
        });
        TextView reset = flatButton(getString(R.string.btn_reset));
        reset.setTextColor(p.acento);
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirmReset(t);
            }
        });
        TextView del = flatButton(getString(R.string.btn_delete));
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
            r.elapsed.setText(Textos.elapsed(this, d));
            r.total.setText(totalHoursLabel(d));
        }
    }

    private String totalHoursLabel(long ms) {
        long h = Elapsed.totalHours(ms);
        if (h < 1L) {
            return getString(R.string.total_less_1h);
        }
        return getString(R.string.total_h, String.format(loc, "%,d", Long.valueOf(h)));
    }

    // ------------------------------------------------------------------ textos

    private String describeStart(long ms, boolean relative) {
        Calendar now = Calendar.getInstance();
        Calendar d = Calendar.getInstance();
        d.setTimeInMillis(ms);
        boolean sameDay = d.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && d.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
        SimpleDateFormat hm = new SimpleDateFormat(getString(R.string.date_short), loc);
        SimpleDateFormat full = new SimpleDateFormat(getString(R.string.date_full_pattern), loc);
        if (relative && sameDay && Math.abs(System.currentTimeMillis() - ms) < 120000L) {
            return getString(R.string.time_now, hm.format(new Date(ms)));
        }
        if (sameDay) {
            return getString(R.string.time_today, hm.format(new Date(ms)));
        }
        Calendar y = Calendar.getInstance();
        y.add(Calendar.DAY_OF_YEAR, -1);
        if (d.get(Calendar.YEAR) == y.get(Calendar.YEAR) && d.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)) {
            return getString(R.string.time_yesterday, hm.format(new Date(ms)));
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
        nameIn.setHint(getString(R.string.dlg_name_hint));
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
        startLabel.setText(getString(R.string.dlg_start_label));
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

        TextView change = flatButton(getString(R.string.dlg_change_date));
        change.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickDateTime(start, startValue);
            }
        });
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chLp.topMargin = dp(12);
        content.addView(change, chLp);

        TextView avisoLabel = new TextView(this);
        avisoLabel.setText(getString(R.string.dlg_aviso_label));
        avisoLabel.setTextColor(p.apagado);
        avisoLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams alLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alLp.topMargin = dp(18);
        content.addView(avisoLabel, alLp);

        final EditText avisoIn = new EditText(this);
        avisoIn.setHint(getString(R.string.dlg_aviso_hint));
        avisoIn.setSingleLine(true);
        avisoIn.setInputType(InputType.TYPE_CLASS_NUMBER);
        avisoIn.setTextColor(p.texto);
        avisoIn.setHintTextColor(p.pista);
        if (existing != null && existing.avisoDias > 0) {
            avisoIn.setText(String.valueOf(existing.avisoDias));
        }
        content.addView(avisoIn);

        TextView avisoHelp = new TextView(this);
        avisoHelp.setText(getString(R.string.dlg_aviso_help));
        avisoHelp.setTextColor(p.pista);
        avisoHelp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        content.addView(avisoHelp);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(existing == null ? R.string.dlg_title_new : R.string.dlg_title_edit)
                .setView(content)
                .setPositiveButton(existing == null ? R.string.dlg_btn_start : R.string.dlg_btn_save, null)
                .setNegativeButton(R.string.btn_cancel, null)
                .create();

        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        String name = nameIn.getText().toString().trim();
                        if (name.length() == 0) {
                            nameIn.setError(getString(R.string.err_name));
                            return;
                        }
                        int dias = Avisos.parseDias(avisoIn.getText().toString());
                        if (dias < 0) {
                            avisoIn.setError(getString(R.string.err_dias));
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
                tp.setTitle(R.string.dlg_time_title);
                tp.show();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dp.setTitle(R.string.dlg_date_title);
        dp.getDatePicker().setMaxDate(System.currentTimeMillis() + 60000L);
        dp.show();
    }

    private void confirmReset(final Tracker t) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.reset_title, t.name))
                .setMessage(R.string.reset_msg)
                .setPositiveButton(R.string.btn_reset, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        t.startedAtMs = System.currentTimeMillis();
                        Avisos.reiniciarAviso(t);
                        Notificaciones.cancelar(MainActivity.this, t);
                        persist();
                        renderList();
                        revisarAvisos();
                        toast(getString(R.string.reset_toast, t.name));
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmDelete(final Tracker t) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete_title, t.name))
                .setMessage(R.string.delete_msg)
                .setPositiveButton(R.string.btn_delete, new DialogInterface.OnClickListener() {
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

    /**
     * Menú. Las opciones se montan como parejas etiqueta/acción para que el orden no dependa de
     * cuáles salgan: el idioma solo aparece de Android 13 en adelante y el permiso solo si falta.
     */
    private void showMenu() {
        final boolean pedirPermiso = !Notificaciones.permitido(this);
        final List<String> etiquetas = new ArrayList<String>();
        final List<Integer> acciones = new ArrayList<Integer>();

        etiquetas.add(getString(R.string.menu_export));
        acciones.add(Integer.valueOf(0));
        etiquetas.add(getString(R.string.menu_import));
        acciones.add(Integer.valueOf(1));
        etiquetas.add(getString(R.string.menu_theme, Tema.etiqueta(this, Tema.leer(this))));
        acciones.add(Integer.valueOf(2));
        if (idiomaDisponible()) {
            etiquetas.add(getString(R.string.menu_language, idiomaEtiqueta()));
            acciones.add(Integer.valueOf(3));
        }
        if (pedirPermiso) {
            etiquetas.add(getString(R.string.menu_notifications));
            acciones.add(Integer.valueOf(4));
        }
        etiquetas.add(getString(R.string.menu_about));
        acciones.add(Integer.valueOf(5));

        new AlertDialog.Builder(this)
                .setItems(etiquetas.toArray(new String[etiquetas.size()]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        int accion = acciones.get(which).intValue();
                        if (accion == 0) {
                            startExport();
                        } else if (accion == 1) {
                            startImport();
                        } else if (accion == 2) {
                            showThemeDialog();
                        } else if (accion == 3) {
                            showLanguageDialog();
                        } else if (accion == 4) {
                            pedirPermisoNotificaciones();
                        } else {
                            showAbout();
                        }
                    }
                })
                .show();
    }

    /** Etiqueta del idioma que la app tiene puesto ahora mismo, el de sus recursos. */
    private String idiomaTag() {
        return getResources().getConfiguration().getLocales().get(0).toLanguageTag();
    }

    /**
     * Si los recursos ya están en otro idioma que el que se usó para montar las vistas, se vuelven
     * a montar. Android 13 cambia el idioma de los recursos de la app al elegirlo, pero no siempre
     * vuelve a crear la pantalla: sin esto, los textos fijos se quedaban en el idioma anterior y
     * solo cambiaban los que se escriben al vuelo (el contador).
     */
    private void comprobarIdioma() {
        String actual = idiomaTag();
        if (actual.equals(idiomaPintado)) {
            return;
        }
        idiomaPintado = actual;
        loc = getResources().getConfiguration().getLocales().get(0);
        rows.clear();
        trackers.clear();
        trackers.addAll(store.load());
        setContentView(buildScreen());
        renderList();
    }

    /** El selector de idioma de la app existe a partir de Android 13. */
    private boolean idiomaDisponible() {
        return Build.VERSION.SDK_INT >= 33;
    }

    /** 0 sistema, 1 inglés, 2 español: lo que Android tenga guardado para esta app. */
    private int idiomaActual() {
        if (Build.VERSION.SDK_INT < 33) {
            return 0;
        }
        LocaleManager lm = getSystemService(LocaleManager.class);
        LocaleList lista = lm == null ? null : lm.getApplicationLocales();
        String etiqueta = lista == null || lista.isEmpty() ? "" : lista.toLanguageTags().toLowerCase(Locale.ROOT);
        if (etiqueta.startsWith("es")) {
            return 2;
        }
        if (etiqueta.startsWith("en")) {
            return 1;
        }
        return 0;
    }

    /** Nombre del idioma elegido, para el menú. */
    private String idiomaEtiqueta() {
        int actual = idiomaActual();
        if (actual == 1) {
            return getString(R.string.lang_english);
        }
        if (actual == 2) {
            return getString(R.string.lang_spanish);
        }
        return getString(R.string.lang_system);
    }

    /** Sistema, inglés o español. Lo guarda Android para la app y la pantalla se vuelve a crear. */
    private void showLanguageDialog() {
        final String[] opciones = new String[] {
                getString(R.string.lang_system), getString(R.string.lang_english), getString(R.string.lang_spanish)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.lang_title)
                .setSingleChoiceItems(opciones, idiomaActual(), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        d.dismiss();
                        if (which == idiomaActual()) {
                            return;
                        }
                        aplicarIdioma(which);
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void aplicarIdioma(int which) {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        LocaleManager lm = getSystemService(LocaleManager.class);
        if (lm == null) {
            return;
        }
        LocaleList lista = LocaleList.getEmptyLocaleList();
        if (which == 1) {
            lista = LocaleList.forLanguageTags("en");
        } else if (which == 2) {
            lista = LocaleList.forLanguageTags("es");
        }
        try {
            lm.setApplicationLocales(lista);
        } catch (RuntimeException e) {
            // Si Android no acepta el cambio, se queda como estaba y se dice, en vez de fingir.
            toast(getString(R.string.toast_lang_failed));
            return;
        }
        // Los recursos pueden cambiar un instante después: se mira ya y otra vez en seguida.
        // No se usa recreate(): si se adelanta al cambio, la pantalla se vuelve a montar con el
        // idioma viejo y se queda así.
        handler.post(mirarIdioma);
        handler.postDelayed(mirarIdioma, 300L);
    }

    /** Claro, oscuro o seguir al sistema. Se guarda y la pantalla se vuelve a crear. */
    private void showThemeDialog() {
        final int actual = Tema.leer(this);
        final String[] opciones = new String[] {
                getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.theme_title)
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
                .setMessage(R.string.about_msg)
                .setPositiveButton(R.string.btn_close, null)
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
            toast(getString(R.string.toast_save_failed));
        }
    }

    private void startExport() {
        if (trackers.isEmpty()) {
            toast(getString(R.string.toast_nothing_export));
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/xml");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        i.putExtra(Intent.EXTRA_TITLE, "since-when-" + f.format(new Date()) + ".xml");
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            toast(getString(R.string.toast_no_save_picker));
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
            toast(getString(R.string.toast_no_open_picker));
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
            toast(getResources().getQuantityString(R.plurals.exportados, trackers.size(), trackers.size()));
        } catch (Exception e) {
            toast(getString(R.string.toast_write_failed));
        }
    }

    private void doImport(Uri uri) {
        final List<Tracker> incoming;
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) {
                toast(getString(R.string.toast_open_failed));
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
        } catch (TrackerXml.Error e) {
            toast(getString(mensajeError(e.codigo)));
            return;
        } catch (Exception e) {
            toast(getString(R.string.toast_read_failed));
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(getResources().getQuantityString(R.plurals.encontrados, incoming.size(), incoming.size()))
                .setMessage(R.string.import_question)
                .setPositiveButton(R.string.import_replace, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        trackers.clear();
                        for (int i = 0; i < incoming.size(); i++) {
                            Tracker t = incoming.get(i);
                            trackers.add(new Tracker(UUID.randomUUID().toString(), t.name, t.startedAtMs, t.avisoDias, t.avisoHechoMs));
                        }
                        persist();
                        renderList();
                        revisarAvisos();
                        toast(getResources().getQuantityString(R.plurals.importados, incoming.size(), incoming.size()));
                    }
                })
                .setNeutralButton(R.string.import_add, new DialogInterface.OnClickListener() {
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
                        toast(getResources().getQuantityString(R.plurals.anadidos, added, added));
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
            toast(getString(R.string.toast_settings_path, getString(R.string.app_titulo)));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_NOTIF) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            toast(getString(R.string.toast_alerts_on));
            revisarAvisos();
        } else {
            toast(getString(R.string.toast_alerts_denied));
        }
        renderList();
    }

    /** Linea de aviso de la tarjeta, o null si el seguimiento no tiene aviso. */
    private String avisoLinea(Tracker t, long now) {
        return Textos.avisoLinea(this, t, now);
    }

    /** Recurso del error de lectura del XML, en el idioma de la app. */
    private int mensajeError(int codigo) {
        if (codigo == TrackerXml.ERR_XML) {
            return R.string.err_xml_invalido;
        }
        if (codigo == TrackerXml.ERR_VACIO) {
            return R.string.err_xml_vacio;
        }
        return R.string.err_xml_sin_items;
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
