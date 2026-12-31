package mx.jozet.telarana;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Íconos de cromo dentro de un widget: 2x2 apps sueltas, o 4x4 con todas las carpetas. Cada casilla abre lo suyo. */
public class Apps extends AppWidgetProvider {
    public static final class Carpetas extends Apps { }

    static final class Grupo { final String nombre; final List<String> apps = new ArrayList<>(); Grupo(String n) { nombre = n; } }
    private static final String[][] SUELTAS = {{"com.whatsapp", "com.instagram.android", "com.zhiliaoapp.musically", "com.spotify.music"}, {"com.google.android.apps.maps", "com.google.android.youtube", "com.anthropic.claude", "com.discord"}};
    private static final String[] FINAL = {"com.android.vending", "com.android.settings"};
    private static final int[] CASILLA = {R.id.a0, R.id.a1, R.id.a2, R.id.a3, R.id.a4, R.id.a5, R.id.a6, R.id.a7, R.id.a8, R.id.a9, R.id.a10, R.id.a11, R.id.a12, R.id.a13, R.id.a14, R.id.a15};
    private static final int[] DIBUJO = {R.id.i0, R.id.i1, R.id.i2, R.id.i3, R.id.i4, R.id.i5, R.id.i6, R.id.i7, R.id.i8, R.id.i9, R.id.i10, R.id.i11, R.id.i12, R.id.i13, R.id.i14, R.id.i15};
    private static final int[] LETRERO = {R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5, R.id.t6, R.id.t7, R.id.t8, R.id.t9, R.id.t10, R.id.t11, R.id.t12, R.id.t13, R.id.t14, R.id.t15};

    static List<Grupo> grupos(Context c) {
        List<Grupo> r = new ArrayList<>();
        try (BufferedReader b = new BufferedReader(new InputStreamReader(c.getAssets().open("carpetas.txt"), "UTF-8"))) {
            for (String l; (l = b.readLine()) != null; ) { int k = l.indexOf(':'); if (k < 0) continue; Grupo g = new Grupo(l.substring(0, k)); for (String p : l.substring(k + 1).trim().split(" +")) if (abre(c, p) != null) g.apps.add(p); r.add(g); }
        } catch (java.io.IOException e) { android.util.Log.w("Telarana", "carpetas.txt", e); }
        return r;
    }

    static Intent abre(Context c, String p) { Intent i = c.getPackageManager().getLaunchIntentForPackage(p); return i == null ? null : i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); }
    static CharSequence nombre(Context c, String p) { try { PackageManager m = c.getPackageManager(); Intent i = m.getLaunchIntentForPackage(p); return i != null ? m.getActivityInfo(i.getComponent(), 0).loadLabel(m) : m.getApplicationLabel(m.getApplicationInfo(p, 0)); } catch (PackageManager.NameNotFoundException e) { return p; } }
    static int dibujo(Context c, String p) { return c.getResources().getIdentifier("c_" + p.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), "drawable", c.getPackageName()); }
    /** El ícono de cromo; una app nueva, que no tiene, sale con el suyo sobre la misma placa. */
    static Bitmap icono(Context c, String p, int lado) {
        int id = dibujo(c, p); BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false;
        Bitmap b = BitmapFactory.decodeResource(c.getResources(), id != 0 ? id : R.drawable.c_placa, o), r = Bitmap.createScaledBitmap(b, lado, lado, true);
        if (id != 0) return r;
        r = r.copy(Bitmap.Config.ARGB_8888, true);
        try { android.graphics.drawable.Drawable d = c.getPackageManager().getApplicationIcon(p); int m = lado / 5; d.setBounds(m, m, lado - m, lado - m); d.draw(new Canvas(r)); } catch (PackageManager.NameNotFoundException e) { return r; }
        return r;
    }

    /** Carpeta cerrada: fondo de esquinas suaves y sus primeras cuatro apps. */
    static Bitmap carpeta(Context c, Grupo g, int lado) {
        Bitmap r = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(r); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(0xA83A3C44); k.drawRoundRect(new RectF(0, 0, lado, lado), lado * .34f, lado * .34f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(lado * .008f); p.setColor(0x33FFFFFF); k.drawRoundRect(new RectF(1, 1, lado - 1, lado - 1), lado * .34f, lado * .34f, p);
        int t = Math.round(lado * .35f), h = Math.round(lado * .10f), m = (lado - 2 * t - h) / 2;
        for (int i = 0; i < Math.min(4, g.apps.size()); i++) k.drawBitmap(icono(c, g.apps.get(i), t), m + i % 2 * (t + h), m + i / 2 * (t + h), null);
        return r;
    }

    static void repinta(Context c) {
        AppWidgetManager am = AppWidgetManager.getInstance(c);
        for (Class<?> k : new Class<?>[]{Apps.class, Carpetas.class}) for (int id : am.getAppWidgetIds(new ComponentName(c, k))) pinta(c, am, id, k == Carpetas.class);
    }

    private static void pinta(Context c, AppWidgetManager am, int id, boolean carpetas) {
        Bundle o = am.getAppWidgetOptions(id); float den = c.getResources().getDisplayMetrics().density; int lado = carpetas ? 4 : 2;
        float alto = Math.max(60, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 100 * lado)) * den / lado, ancho = Math.max(50, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 90 * lado)) * den / lado;
        int ico = Math.round(Math.min(ancho * .66f, alto * .60f)), car = Math.round(ico * 1.10f);
        RemoteViews v = new RemoteViews(c.getPackageName(), carpetas ? R.layout.apps16 : R.layout.apps4);
        List<Grupo> gs = carpetas ? grupos(c) : null; String[] ps = carpetas ? null : SUELTAS[cual(c, am, id) % SUELTAS.length];
        for (int n = 0; n < lado * lado; n++) {
            boolean es = carpetas && n < gs.size(); String p = carpetas ? (n - gs.size() < FINAL.length && !es ? FINAL[n - gs.size()] : null) : ps[n];
            v.setViewVisibility(CASILLA[n], es || p != null ? View.VISIBLE : View.INVISIBLE);
            if (!es && p == null) continue;
            v.setImageViewBitmap(DIBUJO[n], es ? carpeta(c, gs.get(n), car) : icono(c, p, ico));
            v.setViewLayoutHeight(DIBUJO[n], car, TypedValue.COMPLEX_UNIT_PX);
            v.setTextViewText(LETRERO[n], es ? gs.get(n).nombre : nombre(c, p));
            Intent i = es ? new Intent(c, Carpeta.class).putExtra("cual", n).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK) : abre(c, p);
            if (i != null) v.setOnClickPendingIntent(CASILLA[n], PendingIntent.getActivity(c, 1000 + n + (es ? 0 : 100), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        am.updateAppWidget(id, v);
    }

    /** Los grupos de cuatro se reparten por orden: cada widget nuevo toma el primero que nadie tenga. */
    private static int cual(Context c, AppWidgetManager am, int id) {
        android.content.SharedPreferences p = Cuadro.notas(c); int k = p.getInt("a" + id, -1);
        if (k >= 0) return k;
        java.util.Set<Integer> usados = new java.util.HashSet<>();
        for (int o : am.getAppWidgetIds(new ComponentName(c, Apps.class))) usados.add(p.getInt("a" + o, -1));
        for (k = 0; usados.contains(k); ) k++;
        p.edit().putInt("a" + id, k).commit();
        return k;
    }
    @Override public void onDeleted(Context c, int[] ids) { android.content.SharedPreferences.Editor e = Cuadro.notas(c).edit(); for (int id : ids) e.remove("a" + id); e.apply(); }

    @Override public void onUpdate(Context c, AppWidgetManager am, int[] ids) { for (int id : ids) pinta(c, am, id, this instanceof Carpetas); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager am, int id, Bundle o) { pinta(c, am, id, this instanceof Carpetas); }
}
