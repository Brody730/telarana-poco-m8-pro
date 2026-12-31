package mx.jozet.telarana;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Picture;
import android.graphics.PixelFormat;
import android.graphics.RenderNode;
import android.hardware.biometrics.BiometricManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Al abrir el teléfono con la huella, una araña muerde el dedo e inyecta veneno. La animación propia de HyperOS no acepta otras
 * imágenes y el sistema abre en unos 90 ms, así que {@link Fondo3D} avisa en cuanto se reconoce el dedo y esta ventana sigue enseñando
 * el bloqueo mientras muerde; el inicio se descubre cuando el veneno ya se regó.
 */
final class Mordida extends View {
    private static final int SENSOR_X = (int) Huella.X, SENSOR_Y = (int) Huella.Y;
    static final int DESCUBRE = 330, TARDA = 140;               // ms: cuándo empieza a verse el inicio y cuánto tarda en aclararse
    private static final Handler HILO; static { HandlerThread h = new HandlerThread("mordida", Process.THREAD_PRIORITY_DISPLAY); h.start(); HILO = new Handler(h.getLooper()); }   // propio: al abrir, el principal tarda hasta 200 ms en atender
    private static volatile long cuando = -9999;                // cuándo empezó la última mordida; el bloqueo y esta ventana dibujan la misma
    private static volatile Picture escena; private static volatile float ex, ey;   // cómo se veía el bloqueo hace un momento y su inclinación
    private static Mordida puesta;                              // sólo se toca desde HILO
    private static Bitmap cabeza, ojos, colmillo;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix m = new Matrix(); private final RenderNode bloqueo = new RenderNode("bloqueo");
    private final WindowManager w; private boolean corre, tapa; private int cuadros; private long antes, hueco;

    static boolean prendida(Context c) { return c.getSharedPreferences("telarana", Context.MODE_PRIVATE).getBoolean("mordida", true); }

    static Picture escena() { return escena; }
    static void retrata(Picture q, float x, float y) { ex = x; ey = y; escena = q; }

    /** La deja puesta e invisible bajo el bloqueo: crearla al abrir tardaba 250 ms o más, cuando ya se veía el inicio. */
    static void alista(Context c) { if (prendida(c) && Settings.canDrawOverlays(c)) HILO.post(() -> { if (puesta == null) pon(c); }); }
    /** Se abrió sin huella o se apagó la pantalla. */
    static void guarda() { HILO.post(() -> { if (puesta != null && !puesta.corre) puesta.quita(); }); }

    /** Respaldo al terminar de abrir, sólo si fue con el dedo: con PIN o con la cara no sale. */
    static void siFueDedo(Context c) {
        long hace = Long.MAX_VALUE;
        try { long t = c.getSystemService(BiometricManager.class).getLastAuthenticationTime(BiometricManager.Authenticators.BIOMETRIC_STRONG); if (t != BiometricManager.BIOMETRIC_NO_AUTHENTICATION) hace = SystemClock.elapsedRealtime() - t; }
        catch (RuntimeException e) { Log.w("Mordida", "sin dato de la huella", e); }
        if (hace >= 0 && hace < 2500) muerde(c, false); else guarda();
    }

    /** Empieza la mordida, o no hace nada si la del bloqueo ya va corriendo. */
    static synchronized void muerde(Context c, boolean tapa) { if (prendida(c) && Settings.canDrawOverlays(c) && SystemClock.uptimeMillis() - cuando > 2500) muestra(c, tapa); else guarda(); }

    static void muestra(Context c, boolean tapa) { cuando = SystemClock.uptimeMillis(); HILO.post(() -> { if (puesta == null) pon(c); if (puesta != null) puesta.empieza(tapa && escena != null); }); }

    private static void pon(Context c) {
        WindowManager w = c.getSystemService(WindowManager.class); android.graphics.Rect r = w.getMaximumWindowMetrics().getBounds();
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(r.width(), r.height(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT; l.windowAnimations = 0;
        l.setFitInsetsTypes(0); l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; l.setTitle("Mordida");
        Mordida v = new Mordida(c, w); try { w.addView(v, l); puesta = v; } catch (RuntimeException x) { Log.w("Mordida", "no se pudo poner", x); }
    }

    private Mordida(Context c, WindowManager w) {
        super(c); this.w = w;
        if (cabeza == null) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; cabeza = BitmapFactory.decodeResource(getResources(), R.drawable.m_cabeza, o); ojos = BitmapFactory.decodeResource(getResources(), R.drawable.m_ojos, o); colmillo = BitmapFactory.decodeResource(getResources(), R.drawable.m_colmillo, o); }
    }

    private void empieza(boolean conBloqueo) {
        corre = true; tapa = conBloqueo;
        if (tapa) { bloqueo.setPosition(0, 0, getWidth(), getHeight()); bloqueo.setUseCompositingLayer(true, null); bloqueo.beginRecording().drawPicture(escena); bloqueo.endRecording(); }   // en su propia capa: se dibuja una vez y luego sólo se aclara
        invalidate(); HILO.postDelayed(this::quita, Veneno.DURA + 40);
    }
    /** Es opaca, y Android obliga a que una ventana opaca reciba los toques. Seguro: el primer toque que le llegue sin estar tapando la quita. */
    @Override public boolean onTouchEvent(MotionEvent e) { if (!corre || SystemClock.uptimeMillis() - cuando > DESCUBRE) quita(); return true; }
    private void quita() {
        if (puesta != this) return; puesta = null; if (corre && Log.isLoggable("Mordida", Log.DEBUG)) Log.d("Mordida", "cuadros=" + cuadros + " hueco mayor=" + hueco + " ms, con bloqueo=" + tapa);
        try { w.removeViewImmediate(this); } catch (RuntimeException x) { /* ya no estaba */ }
    }

    /** Cierre de los colmillos, 0 abiertos y 1 mordiendo: cierra de golpe, se encaja mientras inyecta y suelta. */
    static float cierre(float t) {
        if (t < 70) return -.13f + 1.25f * (t / 70) * (t / 70);
        if (t < 150) return 1.12f - .12f * (t - 70) / 80;
        return t < 380 ? 1 + .05f * (float) Math.sin(t / 26) : 1 - .7f * Math.min(1, (t - 380) / 160);
    }

    @Override protected void onDraw(Canvas c) {
        if (!corre) { c.scale(getWidth() / 1280f, getWidth() / 1280f); Veneno.pinta(c, Veneno.DURA - .3f); return; }   // casi transparente: deja cargados textura y sombreador antes del dedo
        float t = SystemClock.uptimeMillis() - cuando, k = cierre(t), e = getWidth() / 1280f; int x = SENSOR_X, y = SENSOR_Y;
        long ya = SystemClock.uptimeMillis(); if (cuadros++ == 0) hueco = ya - cuando; else hueco = Math.max(hueco, ya - antes); antes = ya;
        int queda = tapa ? Math.round(255 * Math.max(0, Math.min(1, 1 - (t - DESCUBRE) / TARDA))) : 0;
        if (queda > 0) { bloqueo.setAlpha(queda / 255f); c.drawRenderNode(bloqueo); }
        float[] h = Huella.donde(getContext(), getWidth(), getHeight()); c.translate(h[0] - Huella.X * e, h[1] - Huella.Y * e);
        c.scale(e, e); if (tapa) c.translate(ex, ey); p.setAlpha(Math.round(255 * Math.max(0, Math.min(1, (Veneno.DURA - t) / 160))));
        Veneno.pinta(c, t);
        for (int l = -1; l <= 1; l += 2) {
            m.setTranslate(-colmillo.getWidth() / 2f, -colmillo.getHeight() / 2f); if (l > 0) m.postScale(-1, 1);
            m.postRotate(-(20 - 27 * k) * l); m.postTranslate(x + l * (122 - 22 * k), y - 36 + 26 * k); c.drawBitmap(colmillo, m, p);
        }
        Veneno.gotas(c, t);
        float cy = y - 196 + 12 * k; c.drawBitmap(cabeza, x - cabeza.getWidth() / 2f, cy - cabeza.getHeight() / 2f, p); c.drawBitmap(ojos, x - ojos.getWidth() / 2f, cy - ojos.getHeight() / 2f, p);
        if (t < Veneno.DURA) postInvalidateOnAnimation();
    }
}
