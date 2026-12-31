package mx.jozet.telarana;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;

/**
 * Arañita que cuelga de la pila en la barra de estado. Cambia de color y de postura: cargando trepa con un rayo,
 * en ahorro duerme hecha bolita, con pila baja tiembla en un hilo largo. No recibe toques y sólo se mueve por ratitos.
 */
final class Pila extends View {
    static final int NORMAL = 0, CARGA = 1, AHORRO = 2, BAJA = 3, BAJA_AHORRO = 4;
    private static final int[] COLOR = {0xFFE4E6EB, 0xFF6FE39A, 0xFFFFC24B, 0xFFFF5A52, 0xFFFF5A52};
    private static final float[] HILO = {11, 9, 9, 25, 25};
    private static final int ANCHO = 40, ALTO = 64, DESDE_DERECHA = 21, DESDE_ARRIBA = 33;   // en dp; la pila de HyperOS está fija en esa esquina
    private static Pila puesta;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path patas = new Path(), rayo = new Path();
    private final float den = getResources().getDisplayMetrics().density;
    private int estado = -1, nivel = -1;
    private boolean cargando, baja;
    private long inicio, fin;
    private float hilo = HILO[0];
    private final Runnable otra = this::mueve;

    private final BroadcastReceiver oye = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
                nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                cargando = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
                baja = nivel <= 20;
            }
            cambia(estado(cargando, baja, c.getSystemService(PowerManager.class).isPowerSaveMode()));
        }
    };

    static int estado(boolean cargando, boolean baja, boolean ahorro) { return cargando ? CARGA : baja ? (ahorro ? BAJA_AHORRO : BAJA) : ahorro ? AHORRO : NORMAL; }

    static boolean prendida(Context c) { return c.getSharedPreferences("telarana", Context.MODE_PRIVATE).getBoolean("pila", false); }
    static void prende(Context c, boolean si) { c.getSharedPreferences("telarana", Context.MODE_PRIVATE).edit().putBoolean("pila", si).apply(); acomoda(c); }

    /** La pone o la quita según la preferencia. */
    static void acomoda(Context c) {
        Context a = c.getApplicationContext();
        WindowManager w = a.getSystemService(WindowManager.class);
        boolean va = prendida(a) && Settings.canDrawOverlays(a);
        if (!va && puesta != null) { w.removeView(puesta); puesta = null; }
        if (!va || puesta != null) return;
        Pila v = new Pila(a);
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(Math.round(ANCHO * v.den), Math.round(ALTO * v.den), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.RIGHT; l.x = Math.round(DESDE_DERECHA * v.den); l.y = Math.round(DESDE_ARRIBA * v.den);
        l.alpha = .8f;                               // Android bloquea los toques debajo de una ventana ajena más opaca que esto
        l.setFitInsetsTypes(0); l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; l.setTitle("Pila");
        try { w.addView(v, l); puesta = v; } catch (RuntimeException e) { android.util.Log.w("Pila", "no se pudo poner", e); }
    }

    private Pila(Context c) {
        super(c);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        rayo.moveTo(1.1f, -3.4f); rayo.lineTo(-1.9f, .5f); rayo.lineTo(-.2f, .5f); rayo.lineTo(-1.1f, 3.4f); rayo.lineTo(1.9f, -.6f); rayo.lineTo(.2f, -.6f); rayo.close();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED); f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        getContext().registerReceiver(oye, f, Context.RECEIVER_NOT_EXPORTED);
    }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); getContext().unregisterReceiver(oye); removeCallbacks(otra); }

    /** Se esconde con la barra de estado (videos, juegos) y con la pantalla acostada. */
    @Override public WindowInsets onApplyWindowInsets(WindowInsets w) { ve(w.isVisible(WindowInsets.Type.statusBars())); return w; }
    @Override protected void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); WindowInsets w = getRootWindowInsets(); ve(w == null || w.isVisible(WindowInsets.Type.statusBars())); }
    private void ve(boolean barra) { setAlpha(barra && getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT ? 1 : 0); }

    @Override public void onScreenStateChanged(int s) { super.onScreenStateChanged(s); removeCallbacks(otra); if (s == SCREEN_STATE_ON) mueve(); else fin = 0; }

    private void cambia(int e) {
        if (e == estado) return;
        estado = e;
        WindowManager.LayoutParams l = (WindowManager.LayoutParams) getLayoutParams();
        l.x = Math.round((DESDE_DERECHA + (e == CARGA ? 8.6f : 0)) * den);      // cargando, HyperOS recorre la pila para poner su rayo
        getContext().getSystemService(WindowManager.class).updateViewLayout(this, l);
        mueve();
    }

    /** Un ratito de movimiento; cargando o con pila baja lo repite cada tanto. */
    private void mueve() {
        removeCallbacks(otra);
        inicio = SystemClock.uptimeMillis(); fin = inicio + 2600; invalidate();
        if (estado == CARGA) postDelayed(otra, 15000); else if (estado >= BAJA) postDelayed(otra, 20000);
    }

    @Override protected void onDraw(Canvas c) {
        if (estado < 0) return;
        long ya = SystemClock.uptimeMillis(); boolean vivo = ya < fin;
        float s = vivo ? (ya - inicio) / 1000f : 2.6f, calma = vivo ? Math.min(1, (2.6f - s) / .8f) : 0;       // termina suave en la postura quieta
        float meta = HILO[estado], giro = 0, paso = 0;
        boolean bolita = estado == AHORRO || estado == BAJA_AHORRO;
        if (estado == CARGA) { meta += 7 * (float) Math.sin(s * 2.4f) * calma; paso = (float) Math.sin(s * 16) * calma; }
        else if (estado == BAJA) giro = 7 * (float) Math.sin(s * 42) * calma;
        else giro = 9 * (float) Math.sin(s * 3.2f) * calma;
        hilo += (meta - hilo) * (vivo ? .4f : 1);
        c.scale(den, den); c.scale(.86f, .86f, 20, 0); c.rotate(giro * .35f, 20, 0);
        int k = COLOR[estado];
        raya(c, 20, 0, 20, hilo, k);
        c.save(); c.translate(20, hilo); c.rotate(giro);
        patas(bolita, paso, estado == BAJA);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xB0000000); p.setStrokeWidth(3.1f); c.drawPath(patas, p);
        p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(1.6f); c.drawOval(-4.6f, 0, 4.6f, 11.4f, p); c.drawCircle(0, 14, 3.5f, p);
        p.setStyle(Paint.Style.STROKE); p.setColor(k); p.setStrokeWidth(1.55f); c.drawPath(patas, p);
        p.setStyle(Paint.Style.FILL); c.drawOval(-4.6f, 0, 4.6f, 11.4f, p); c.drawCircle(0, 14, 3.5f, p);
        if (estado == CARGA) { p.setColor(0xFF0B0B0C); c.save(); c.translate(0, 5.6f); c.scale(1.25f, 1.25f); c.drawPath(rayo, p); c.restore(); }
        c.restore();
        if (bolita) for (int n = 0; n < 2; n++) z(c, 29.5f + n * 4, hilo + 4 - n * 6, 2.6f + n * 1.1f, k);
        if (vivo) postInvalidateDelayed(33);          // 30 cuadros: a 120 gastaba 20 % de procesador
    }

    private void raya(Canvas c, float x, float y, float x1, float y1, int k) {
        p.setStyle(Paint.Style.STROKE); p.setColor(0x90000000); p.setStrokeWidth(1.7f); c.drawLine(x, y, x1, y1, p);
        p.setColor(k); p.setStrokeWidth(.75f); c.drawLine(x, y, x1, y1, p);
    }
    private void z(Canvas c, float x, float y, float t, int k) {
        Path q = new Path(); q.moveTo(x, y); q.lineTo(x + t, y); q.lineTo(x, y + t * 1.2f); q.lineTo(x + t, y + t * 1.2f);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xB0000000); p.setStrokeWidth(2.1f); c.drawPath(q, p); p.setColor(k); p.setStrokeWidth(1); c.drawPath(q, p);
    }

    /** Ocho patas de dos tramos. Cuelga de cabeza: las primeras van hacia el hilo. */
    private void patas(boolean bolita, float paso, boolean caidas) {
        float[] a = {-68, -28, 14, 54};
        patas.reset();
        if (bolita) {                                 // dormida: las patas abrazan el cuerpo
            for (int l = -1; l <= 1; l += 2) for (int n = 0; n < 3; n++) { patas.moveTo(l * 2, 15.5f - n); patas.quadTo(l * (11.5f - n * 1.6f), 15 - n * 3.6f, l * (4.2f - n * .5f), 8.2f - n * 2.9f); }
            return;
        }
        for (int l = -1; l <= 1; l += 2) for (int n = 0; n < 4; n++) {
            double r = Math.toRadians(a[n] + paso * 11 * (n % 2 == 0 ? l : -l) + (caidas ? 24 : 0)), q = r + Math.toRadians(n < 2 ? -38 : 38);
            float u = 7.4f, d = 6.2f, x = l * 2.2f, y = 11.6f + n * 1.2f;
            float kx = x + l * u * (float) Math.cos(r), ky = y + u * (float) Math.sin(r);
            patas.moveTo(x, y); patas.lineTo(kx, ky); patas.lineTo(kx + l * d * (float) Math.cos(q), ky + d * (float) Math.sin(q));
        }
    }
}
