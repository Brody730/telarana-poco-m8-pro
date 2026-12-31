package mx.jozet.telarana;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.io.File;

/** Cuadro con un póster de la app o una foto. Tocarlo abre {@link Elegir} para cambiarla. */
public class Cuadro extends AppWidgetProvider {
    static final String[] MIOS = {"p_arana", "p_troca", "p_r34"};

    static SharedPreferences notas(Context c) { return c.getSharedPreferences("cuadros", Context.MODE_PRIVATE); }
    static File carpeta(Context c) { return c.getExternalFilesDir("cuadros"); }

    /** "res:nombre" para los pósters de la app, "foto:archivo" para los de la carpeta. Regresa null si ya no existe. */
    static Bitmap lee(Context c, String que, int lado) {
        if (que == null) return null;
        String n = que.substring(que.indexOf(':') + 1);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true; decodifica(c, que, n, o);
        o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.min(o.outWidth, o.outHeight) / Math.max(1, lado))));
        o.inJustDecodeBounds = false; o.inScaled = false;
        return decodifica(c, que, n, o);
    }
    private static Bitmap decodifica(Context c, String que, String n, BitmapFactory.Options o) {
        o.inScaled = false;
        if (que.startsWith("res:")) for (String m : MIOS) if (m.equals(n)) return BitmapFactory.decodeResource(c.getResources(), c.getResources().getIdentifier(n, "drawable", c.getPackageName()), o);
        return que.startsWith("foto:") ? BitmapFactory.decodeFile(new File(carpeta(c), new File(n).getName()).getPath(), o) : null;
    }

    /** Un póster con margen liso y proporción parecida entra completo; lo demás se recorta al centro. */
    static boolean entero(Bitmap b, float w, float h) {
        float r = (b.getWidth() / (float) b.getHeight()) / (w / h);
        if (r > 1.32f || r < .76f) return false;
        int m = Math.min(b.getWidth(), b.getHeight()) / 24, x = b.getWidth() - 1 - m, y = b.getHeight() - 1 - m, p = b.getPixel(m, m);   // un poco adentro: hay pósters con marco
        for (int q : new int[]{b.getPixel(x, m), b.getPixel(m, y), b.getPixel(x, y)})
            if (Math.abs(Color.red(p) - Color.red(q)) + Math.abs(Color.green(p) - Color.green(q)) + Math.abs(Color.blue(p) - Color.blue(q)) > 24) return false;
        return true;
    }

    static Bitmap arma(Bitmap b, int w, int h, float radio) {
        Bitmap r = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(r); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        boolean todo = entero(b, w, h); float a = w / (float) b.getWidth(), z = h / (float) b.getHeight(), e = todo ? Math.min(a, z) : Math.max(a, z);
        Bitmap f = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(f);
        int m0 = Math.min(b.getWidth(), b.getHeight()) / 24;
        g.drawColor(todo ? b.getPixel(m0, m0) | 0xFF000000 : 0xFF0B0B0C);
        Matrix m = new Matrix(); m.setScale(e, e); m.postTranslate((w - b.getWidth() * e) / 2, (h - b.getHeight() * e) / 2);
        g.drawBitmap(b, m, p);
        p.setShader(new BitmapShader(f, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        k.drawRoundRect(0, 0, w, h, radio, radio, p);
        return r;
    }

    /** Cuadro nuevo: toma el siguiente renglón de cuadros/orden.txt, si hay. Así un acomodo restaurado llega ya con sus imágenes. */
    private static synchronized String asigna(Context c, int id) {
        String q = notas(c).getString("c" + id, null);
        File f = new File(carpeta(c), "orden.txt");
        if (q != null || !f.exists()) return q;
        try {
            java.util.List<String> l = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(f.toPath()));
            l.removeIf(x -> x.trim().isEmpty());
            if (l.isEmpty()) return null;
            q = l.remove(0).trim();
            java.nio.file.Files.write(f.toPath(), l);
            notas(c).edit().putString("c" + id, q).commit();
        } catch (java.io.IOException e) { android.util.Log.w("Telarana", "orden.txt", e); }
        return q;
    }

    static void pinta(Context c, AppWidgetManager am, int id) {
        Bundle o = am.getAppWidgetOptions(id); float den = c.getResources().getDisplayMetrics().density;
        int w = Math.round(Math.max(40, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 170)) * den), h = Math.round(Math.max(40, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)) * den);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.cuadro);
        Bitmap b = lee(c, asigna(c, id), Math.max(w, h));
        if (b != null) v.setImageViewBitmap(R.id.foto, arma(b, w, h, 21 * den)); else v.setImageViewResource(R.id.foto, R.drawable.vacio);
        v.setViewVisibility(R.id.pista, b == null ? android.view.View.VISIBLE : android.view.View.GONE);
        Intent i = new Intent(c, Elegir.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        am.updateAppWidget(id, v);
    }

    static void repinta(Context c) {
        AppWidgetManager am = AppWidgetManager.getInstance(c);
        for (Class<?> k : new Class<?>[]{Cuadro.class, C42.class, C23.class, C21.class, C41.class}) for (int id : am.getAppWidgetIds(new android.content.ComponentName(c, k))) pinta(c, am, id);
        Apps.repinta(c);
        Vacio.pinta(c);
    }

    @Override public void onUpdate(Context c, AppWidgetManager am, int[] ids) { for (int id : ids) pinta(c, am, id); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager am, int id, Bundle o) { pinta(c, am, id); }
    @Override public void onDeleted(Context c, int[] ids) { SharedPreferences.Editor e = notas(c).edit(); for (int id : ids) e.remove("c" + id); e.apply(); }

    /** El mismo cuadro, ofrecido en otras medidas: HyperOS usa la medida del proveedor al ponerlo. */
    public static final class C42 extends Cuadro { }
    public static final class C23 extends Cuadro { }
    public static final class C21 extends Cuadro { }
    public static final class C41 extends Cuadro { }
}
