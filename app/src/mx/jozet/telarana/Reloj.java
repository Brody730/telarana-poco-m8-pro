package mx.jozet.telarana;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.Locale;

/**
 * Reloj de globo en escalera, con la hora por debajo de los minutos. Son cuatro dibujos acomodados, sin mandar imágenes.
 * Se repinta con una alarma por minuto que no despierta el teléfono: con la pantalla apagada no hace nada.
 */
public final class Reloj extends AppWidgetProvider {
    private static final String TIC = "mx.jozet.telarana.TIC";
    private static final int[] NUM = {R.drawable.n0, R.drawable.n1, R.drawable.n2, R.drawable.n3, R.drawable.n4, R.drawable.n5, R.drawable.n6, R.drawable.n7, R.drawable.n8, R.drawable.n9};
    private static final int[] TINTA = {153, 97, 153, 153, 157, 153, 153, 144, 153, 153};   // ancho de cada número, en unidades del dibujo
    private static final int[] VISTAS = {R.id.h1, R.id.h2, R.id.m1, R.id.m2};
    private static final int MARGEN = 8, ALTO_NUM = 220, ALTO = 410, ANCHO = 402, JUNTAS = -6, CORRE = 44, CAE = 20, MINUTOS_Y = 170;

    /** Posición x, y y ancho de los cuatro números; el origen es el centro del reloj y la orilla de arriba. */
    static int[][] acomodo(int[] d) {
        int[][] r = new int[4][];
        for (int f = 0; f < 2; f++) {
            int a = TINTA[d[f * 2]], b = TINTA[d[f * 2 + 1]], x = -(a + JUNTAS + b) / 2 + (f == 0 ? -CORRE : CORRE), y = f * MINUTOS_Y;
            r[f * 2] = new int[]{x - MARGEN, y, a + 2 * MARGEN};
            r[f * 2 + 1] = new int[]{x + a + JUNTAS - MARGEN, y + CAE, b + 2 * MARGEN};
        }
        return r;
    }

    static int[] cifras(Calendar c, boolean de24) {
        int h = c.get(Calendar.HOUR_OF_DAY), m = c.get(Calendar.MINUTE);
        if (!de24) h = h % 12 == 0 ? 12 : h % 12;
        return new int[]{h / 10, h % 10, m / 10, m % 10};
    }

    /** Repinta todos los relojes puestos y deja lista la alarma del siguiente minuto. */
    static void repinta(Context c) {
        AppWidgetManager am = AppWidgetManager.getInstance(c);
        int[] ids = am.getAppWidgetIds(new ComponentName(c, Reloj.class));
        Vacio.repinta(c);
        if (ids.length == 0) return;
        Calendar ya = Calendar.getInstance();
        float den = c.getResources().getDisplayMetrics().density;
        for (int id : ids) {
            Bundle o = am.getAppWidgetOptions(id);
            RemoteViews v = arma(c, ya, Math.max(110, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 360)) * den, Math.max(80, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 200)) * den);
            v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, 0, app(c), PendingIntent.FLAG_IMMUTABLE));
            am.updateAppWidget(id, v);
        }
        Calendar sig = (Calendar) ya.clone();
        sig.add(Calendar.MINUTE, 1); sig.set(Calendar.SECOND, 0); sig.set(Calendar.MILLISECOND, 0);
        c.getSystemService(AlarmManager.class).setExact(AlarmManager.RTC, sig.getTimeInMillis(), tic(c));
    }

    private static Intent app(Context c) { Intent i = Apps.abre(c, "com.android.deskclock"); return i != null ? i : new Intent(c, Principal.class); }

    /** El reloj dibujado para un espacio de w por h pixeles. */
    static RemoteViews arma(Context c, Calendar ya, float w, float h) {
        int[] d = cifras(ya, DateFormat.is24HourFormat(c));
        int[][] pos = acomodo(d);
        Locale es = new Locale("es", "MX");
        String fecha = String.format(es, "%ta\n%<te\n%<tb", ya).replace(".", "");
        float e = Math.min(h / ALTO, w / (ANCHO + 24)), x0 = w / 2, y0 = (h - ALTO * e) / 2;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.reloj);
        for (int k = 0; k < 4; k++) {
            v.setImageViewResource(VISTAS[k], NUM[d[k]]);
            pon(v, VISTAS[k], x0 + pos[k][0] * e, y0 + pos[k][1] * e, pos[k][2] * e, ALTO_NUM * e);
        }
        boolean cabe = w > (ANCHO + 110) * e;
        v.setViewVisibility(R.id.fecha, cabe ? View.VISIBLE : View.GONE);
        android.text.SpannableString t = new android.text.SpannableString(fecha);
        t.setSpan(new android.text.style.RelativeSizeSpan(2.3f), fecha.indexOf('\n') + 1, fecha.lastIndexOf('\n'), 0);
        v.setTextViewText(R.id.fecha, t);
        v.setTextViewTextSize(R.id.fecha, TypedValue.COMPLEX_UNIT_PX, 27 * e);
        v.setViewLayoutMargin(R.id.fecha, RemoteViews.MARGIN_LEFT, x0 + 128 * e, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutMargin(R.id.fecha, RemoteViews.MARGIN_TOP, y0 + 22 * e, TypedValue.COMPLEX_UNIT_PX);
        v.setContentDescription(R.id.raiz, DateFormat.getTimeFormat(c).format(ya.getTime()) + ", " + fecha.replace('\n', ' '));
        return v;
    }

    private static void pon(RemoteViews v, int id, float x, float y, float w, float h) {
        v.setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, x, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, y, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutWidth(id, w, TypedValue.COMPLEX_UNIT_PX);
        v.setViewLayoutHeight(id, h, TypedValue.COMPLEX_UNIT_PX);
    }

    private static PendingIntent tic(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Reloj.class).setAction(TIC), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (TIC.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a) || Intent.ACTION_LOCALE_CHANGED.equals(a)) repinta(c);
        else super.onReceive(c, i);
    }
    @Override public void onUpdate(Context c, AppWidgetManager am, int[] ids) { repinta(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager am, int id, Bundle o) { repinta(c); }
    @Override public void onDisabled(Context c) { c.getSystemService(AlarmManager.class).cancel(tic(c)); }
}
