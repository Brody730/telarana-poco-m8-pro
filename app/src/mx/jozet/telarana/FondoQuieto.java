package mx.jozet.telarana;

import android.animation.ValueAnimator;
import android.app.WallpaperColors;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.animation.DecelerateInterpolator;

import java.io.File;

/**
 * Fondo del inicio: la imagen de files/fondos/inicio.png, dibujada una sola vez. No se mueve.
 * Existe porque Android le avisa al instante cuando se asoma detrás de una app, y con eso {@link Fijo} entra sin retraso.
 */
public final class FondoQuieto extends WallpaperService {
    @Override public Engine onCreateEngine() { return new Quieto(); }

    private static volatile Quieto puesto;
    private static long visto = -1;
    /** Con dos fondos propios, HyperOS entrega los toques del inicio al del bloqueo: {@link Fondo3D} los pasa para acá. */
    static void toque(MotionEvent e) {
        if (puesto == null || !puesto.isVisible() || e.getEventTime() == visto && e.getActionMasked() == MotionEvent.ACTION_MOVE) return;
        visto = e.getEventTime(); puesto.mueve(e);
    }

    /** Mientras muerde la araña, este fondo también enseña el bloqueo: el inicio se asoma unos 20 ms antes de que la ventana lo tape. */
    static SurfaceHolder presta() { Quieto q = puesto; return q != null && q.isVisible() ? q.getSurfaceHolder() : null; }
    static void repon() { Quieto q = puesto; if (q != null) { q.dibujado = -1; q.pinta(q.getSurfaceHolder()); } }

    private final class Quieto extends Engine {
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        private Bitmap nitida, borrosa;
        private final Velo velo = new Velo(getApplicationContext());
        private ValueAnimator vuelve;
        private float x0, y0; private int deLado;     // 1 de lado con desenfoque, 3 de lado sin él, -1 de arriba abajo, 2 abrió el cajón, 0 sin saber
        private float cuanto, dibujado = -1;            // 0 nítido, 1 borroso

        @Override public void onCreate(SurfaceHolder h) { super.onCreate(h); if (!isPreview()) puesto = this; setOffsetNotificationsEnabled(false); setTouchEventsEnabled(true); }
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder h) { dibujado = -1; pinta(h); }
        @Override public void onSurfaceChanged(SurfaceHolder h, int f, int w, int a) { super.onSurfaceChanged(h, f, w, a); prepara(w, a); dibujado = -1; pinta(h); }
        @Override public void onDestroy() { if (puesto == this) puesto = null; velo.quita(); super.onDestroy(); }
        @Override public void onSurfaceDestroyed(SurfaceHolder h) { super.onSurfaceDestroyed(h); nitida = borrosa = null; }

        /** La imagen al tamaño de la pantalla y una copia chica ya desenfocada: cambiar de página sólo mezcla las dos. */
        private void prepara(int w, int a) {
            Bitmap b = BitmapFactory.decodeFile(new File(getExternalFilesDir("fondos"), "inicio.png").getPath());
            if (b == null) b = BitmapFactory.decodeResource(getResources(), R.drawable.f3d_fondo);
            nitida = cubre(b, w, a); borrosa = cubre(nitida, w / 4, a / 4);
            int n = borrosa.getWidth(), m = borrosa.getHeight(); int[] q = new int[n * m];
            borrosa.getPixels(q, 0, n, 0, 0, n, m);
            for (int k = 0; k < 3; k++) { caja(q, n, m, 1, n, 2); caja(q, m, n, n, 1, 2); }
            for (int k = 0; k < q.length; k++) {      // un poco más de luz: al repartirse, el brillo de los hilos se apaga
                int e = q[k]; q[k] = 0xFF000000 | Math.min(255, (e >> 16 & 255) * 3 / 2) << 16 | Math.min(255, (e >> 8 & 255) * 3 / 2) << 8 | Math.min(255, (e & 255) * 3 / 2);
            }
            borrosa.setPixels(q, 0, n, 0, 0, n, m);
            nitida = nitida.copy(Bitmap.Config.HARDWARE, false);
        }
        private Bitmap cubre(Bitmap b, int w, int a) {
            Bitmap r = Bitmap.createBitmap(w, a, Bitmap.Config.ARGB_8888);
            float e = Math.max(w / (float) b.getWidth(), a / (float) b.getHeight()); int x = Math.round(b.getWidth() * e), y = Math.round(b.getHeight() * e);
            new Canvas(r).drawBitmap(b, null, new Rect((w - x) / 2, (a - y) / 2, (w + x) / 2, (a + y) / 2), p);
            return r;
        }
        /** Promedio corrido de radio r sobre cada línea; repetido tres veces equivale a un desenfoque suave. */
        private void caja(int[] q, int largo, int lineas, int paso, int salto, int r) {
            int[] o = new int[largo];
            for (int l = 0; l < lineas; l++) {
                int i0 = l * salto, R = 0, G = 0, B = 0, d = 2 * r + 1;
                for (int i = -r; i <= r; i++) { int c = q[i0 + Math.min(largo - 1, Math.max(0, i)) * paso]; R += c >> 16 & 255; G += c >> 8 & 255; B += c & 255; }
                for (int i = 0; i < largo; i++) {
                    o[i] = 0xFF000000 | (R / d) << 16 | (G / d) << 8 | B / d;
                    int e = q[i0 + Math.min(largo - 1, i + r + 1) * paso], f = q[i0 + Math.max(0, i - r) * paso];
                    R += (e >> 16 & 255) - (f >> 16 & 255); G += (e >> 8 & 255) - (f >> 8 & 255); B += (e & 255) - (f & 255);
                }
                for (int i = 0; i < largo; i++) q[i0 + i * paso] = o[i];
            }
        }

        private synchronized void pinta(SurfaceHolder h) {
            if (nitida == null || Math.abs(cuanto - dibujado) < .004f) return;
            Canvas c = null;
            try {
                c = h.lockHardwareCanvas();
                if (c == null) return;
                p.setAlpha(255); c.drawBitmap(nitida, null, new Rect(0, 0, c.getWidth(), c.getHeight()), p);
                if (cuanto > 0) { p.setAlpha(Math.round(255 * cuanto)); c.drawBitmap(borrosa, null, new Rect(0, 0, c.getWidth(), c.getHeight()), p); }
                dibujado = cuanto;
            } catch (IllegalStateException | IllegalArgumentException e) { android.util.Log.w("FondoQuieto", "cuadro perdido", e); }
            finally { if (c != null) h.unlockCanvasAndPost(c); }
        }

        /** El inicio de fábrica no avisa por qué página va, pero el fondo siente el dedo: de lado desenfoca y al soltar se aclara. */
        @Override public void onTouchEvent(MotionEvent e) { toque(e); }
        private void mueve(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getRawX(); y0 = e.getRawY(); deLado = 0; if (vuelve != null) vuelve.cancel(); Cajon.espera(getApplicationContext()); break;
                case MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(e.getRawX() - x0), dy = Math.abs(e.getRawY() - y0);
                    if (deLado == 0 && Math.max(dx, dy) > 28) deLado = dx <= dy * 1.4f ? -1 : Velo.prendido(getApplicationContext()) ? 1 : 3;
                    // Hacia arriba: el cajón propio. Si el dedo ya llevaba rato quieto es que está acomodando algo; y la orilla de abajo es del gesto de Inicio.
                    if (deLado == -1 && y0 - e.getRawY() > 50 && dy > dx && y0 < dibujadoAlto() * .955f && e.getEventTime() - e.getDownTime() < 450) { deLado = 2; velo.quita(); Cajon.abre(getApplicationContext()); }
                    if (deLado == 1) desenfoca(Math.min(1, dx / 260f));
                    break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    if (deLado == 2) Cajon.solto();
                    if (deLado != 1) break;
                    vuelve = ValueAnimator.ofFloat(1, 0); vuelve.setDuration(330); vuelve.setInterpolator(new DecelerateInterpolator(1.3f));   // un toque rápido también se nota
                    vuelve.addUpdateListener(a -> desenfoca((float) a.getAnimatedValue())); vuelve.start();
            }
        }
        /** Con el velo del sistema basta; mezclar además la imagen borrosa sólo quita fluidez. */
        private int dibujadoAlto() { return getSurfaceHolder().getSurfaceFrame().height(); }
        private void desenfoca(float f) {
            f = f < .01f ? 0 : f;
            if (isVisible() && !isPreview() && velo.pon(f)) f = 0;
            cuanto = f; pinta(getSurfaceHolder());
        }
        @Override public void onVisibilityChanged(boolean v) { if (!v) velo.quita(); if (!isPreview()) { Fijo.asoma(v); Cajon.inicio(getApplicationContext(), v); } }
        @Override public WallpaperColors onComputeColors() { return nitida == null ? null : WallpaperColors.fromBitmap(borrosa); }
    }
}
