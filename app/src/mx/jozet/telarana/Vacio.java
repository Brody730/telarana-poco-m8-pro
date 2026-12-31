package mx.jozet.telarana;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.util.Calendar;

/**
 * Página del inicio de POCO: transparente, para que no se vea detrás del tema. HyperOS no avisa cuando se sale de Recientes hacia
 * el inicio, así que mientras Recientes está abierto enseña el reloj; tocar donde sea abre el tema.
 */
public final class Vacio extends AppWidgetProvider {
    private static boolean conReloj;

    static void reloj(Context c, boolean si) { if (si != conReloj) { conReloj = si; pinta(c); } }
    static void repinta(Context c) { if (conReloj) pinta(c); }

    static void pinta(Context c) {
        AppWidgetManager am = AppWidgetManager.getInstance(c);
        float den = c.getResources().getDisplayMetrics().density;
        for (int id : am.getAppWidgetIds(new ComponentName(c, Vacio.class))) {
            Bundle o = am.getAppWidgetOptions(id);
            float w = Math.max(110, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 360)) * den, h = Math.max(240, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 620)) * den;
            RemoteViews v = conReloj ? Reloj.arma(c, Calendar.getInstance(), w, h / 3) : new RemoteViews(c.getPackageName(), R.layout.nada);
            v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, 1, Fijo.tema(), PendingIntent.FLAG_IMMUTABLE));
            am.updateAppWidget(id, v);
        }
    }
    @Override public void onUpdate(Context c, AppWidgetManager am, int[] ids) { pinta(c); }
}
