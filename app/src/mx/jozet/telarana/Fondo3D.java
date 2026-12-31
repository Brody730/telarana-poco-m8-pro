package mx.jozet.telarana;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.biometrics.BiometricManager;
import android.service.wallpaper.WallpaperService;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.Choreographer;
import android.view.SurfaceHolder;

import java.util.Date;

/** Fondo animado: telarana atras, reloj de vidrio en medio y arana al frente. Se mueve al inclinar el celular. */
public class Fondo3D extends WallpaperService {
    static final int ANCHO = 1280, ALTO = 2772;       // medida del arte
    static final int COLS = 24, FILAS = 54;           // malla; f3d_prof tiene un pixel por vertice

    @Override public Engine onCreateEngine() { return new Motor3D(); }

    class Motor3D extends Engine implements SensorEventListener, Choreographer.FrameCallback {
        private Bitmap fondo, arana, brillo, sombra;
        private final float[] prof = new float[(COLS + 1) * (FILAS + 1)];
        private final float[] malla = new float[prof.length * 2], mallaBrillo = new float[prof.length * 2];
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Paint pBrillo = new Paint(p), pSombra = new Paint(p), pLente = new Paint(p), pVelo = new Paint(p), pFilo = new Paint(p), pHalo = new Paint(p), pFecha = new Paint(p);
        private final Path hora = new Path(); private Bitmap haloHora; private final RectF cajaHalo = new RectF();
        private final Matrix lente = new Matrix();
        private final RectF caja = new RectF();
        private SensorManager sensores;
        private volatile boolean visible; private volatile long vuelta; private boolean conReloj;
        private float gx, gy, bx, by, tx, ty;         // gravedad, reposo y giro ya suavizado
        private boolean listo;
        private long ultimo, retrato, minuto = -1;
        private String fecha = "";
        private Bitmap cabeza, ojos, colmillo;        // araña que cuida el sensor de huella
        private final Matrix giro = new Matrix();
        private final Paint pOjos = new Paint(p);
        private long desperto; private volatile long mordio;                // en nanosegundos de cuadro; 0 = no ha pasado
        private final BroadcastReceiver abrio = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { muerde(); } };

        @Override public void onCreate(SurfaceHolder h) {
            super.onCreate(h);
            setTouchEventsEnabled(true);
            conReloj = getSharedPreferences("fondo3d", MODE_PRIVATE).getBoolean("reloj", true);
            sensores = getSystemService(SensorManager.class);
            fondo = leer(R.drawable.f3d_fondo, true);
            arana = leer(R.drawable.f3d_arana, true);
            brillo = leer(R.drawable.f3d_brillo, true);
            sombra = leer(R.drawable.f3d_sombra, true);
            cabeza = leer(R.drawable.m_cabeza, true); ojos = leer(R.drawable.m_ojos, true); colmillo = leer(R.drawable.m_colmillo, true);
            registerReceiver(abrio, new IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED);
            Bitmap d = leer(R.drawable.f3d_prof, false);
            for (int j = 0, k = 0; j <= FILAS; j++) for (int i = 0; i <= COLS; i++, k++) prof[k] = (d.getPixel(i, j) & 255) / 255f * 1.3f;
            d.recycle();

            BitmapShader s = new BitmapShader(leer(R.drawable.f3d_fondo, false), Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
            pLente.setShader(s);
            pLente.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(new float[]{2.6f, 0, 0, 0, 26, 0, 2.6f, 0, 0, 28, 0, 0, 2.7f, 0, 34, 0, 0, 0, 1, 0})));
            pFilo.setStyle(Paint.Style.STROKE);
            pFilo.setStrokeWidth(3.5f);
            pHalo.setColor(0x99000000);
            pHalo.setMaskFilter(new android.graphics.BlurMaskFilter(26, android.graphics.BlurMaskFilter.Blur.NORMAL));
            pFecha.setTextAlign(Paint.Align.CENTER);
            pFecha.setTextSize(58);
            pFecha.setColor(0xE6F2F3F5);
            pFecha.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        private Bitmap leer(int id, boolean enGpu) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = enGpu ? Bitmap.Config.HARDWARE : Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeResource(getResources(), id, o);
        }

        @Override public void onTouchEvent(android.view.MotionEvent e) { FondoQuieto.toque(e); }
        @Override public void onDestroy() { unregisterReceiver(abrio); super.onDestroy(); }

        /** El bloqueo avisa cuando se abre; el toque del dedo no llega hasta acá. */
        @Override public Bundle onCommand(String o, int x, int y, int z, Bundle b, boolean r) {
            if (Log.isLoggable("Fondo3D", Log.DEBUG)) Log.d("Fondo3D", "orden " + o);   // adb shell setprop log.tag.Fondo3D DEBUG
            if (o != null && o.contains("goingaway")) muerde();
            return super.onCommand(o, x, y, z, b, r);
        }
        private void muerde() { if (Log.isLoggable("Fondo3D", Log.DEBUG)) Log.d("Fondo3D", "muerde visible=" + visible); if (mordio != 0) return; mordio = System.nanoTime(); }
        /** Android no avisa del dedo a las apps, pero sí dice cuándo reconoció uno por última vez. Preguntando seguido se sabe con el dedo aún puesto. */
        private void inyecta() {
            long t0 = System.nanoTime(); boolean prestado = false;
            try {
                for (long t = 0; t < 290_000_000L; t = System.nanoTime() - t0) {
                    if (visible) cuadro(getSurfaceHolder());
                    SurfaceHolder o = FondoQuieto.presta(); if (o != null) { prestado = true; cuadro(o); }
                    android.os.SystemClock.sleep(12);
                }
            } finally { if (prestado) { FondoQuieto.repon(); new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(FondoQuieto::repon, 500); } }   // dos veces por si el inicio se encimó con la primera
        }
        private void cuadro(SurfaceHolder h) {
            android.graphics.Picture q = Mordida.escena(); if (q == null) return; Canvas c = null;
            try { c = h.lockHardwareCanvas(); if (c != null) { c.save(); c.drawPicture(q); c.restore(); alArte(c); cuidador(c, System.nanoTime() / 1e9f % 6283f); } }
            catch (IllegalStateException | IllegalArgumentException e) { Log.w("Fondo3D", "cuadro perdido", e); }
            finally { if (c != null) try { h.unlockCanvasAndPost(c); } catch (IllegalStateException | IllegalArgumentException e) { Log.w("Fondo3D", "ya no estaba el fondo", e); } }
        }
        private void alArte(Canvas c) { float e = Math.max(c.getWidth() / (float) ANCHO, c.getHeight() / (float) ALTO); c.translate((c.getWidth() - ANCHO * e) / 2, (c.getHeight() - ALTO * e) / 2); c.scale(e, e); }
        private void vigila() {
            long vez = ++vuelta;
            new Thread(() -> {
                BiometricManager b = getSystemService(BiometricManager.class); KeyguardManager k = getSystemService(KeyguardManager.class);
                try {
                    if (k.isKeyguardLocked()) Mordida.alista(getApplicationContext());
                    while (visible && vez == vuelta && k.isKeyguardLocked()) {
                        long x = b.getLastAuthenticationTime(BiometricManager.Authenticators.BIOMETRIC_STRONG);
                        if (x != BiometricManager.BIOMETRIC_NO_AUTHENTICATION && android.os.SystemClock.elapsedRealtime() - x < 700) { muerde(); Mordida.muerde(getApplicationContext(), true); inyecta(); return; }   // sin pasar por el hilo principal, que al abrir está ocupado
                        android.os.SystemClock.sleep(6);
                    }
                    if (vez == vuelta) Mordida.guarda();
                } catch (RuntimeException e) { Log.w("Fondo3D", "sin dato de la huella", e); }   // queda la mordida al abrir
            }, "vigila").start();
        }


        /** Cabeza y colmillos alrededor del sensor. Medidas del arte, con el sensor en (639, 2518). */
        private void cuidador(Canvas c, float t) {
            long ya = System.nanoTime();
            float d = Math.min(1, (ya - desperto) / 5e8f), m = mordio == 0 ? -1 : (ya - mordio) / 1e6f;
            float k = mordio == 0 ? -.13f * d + .05f * (float) Math.sin(t * 2.2f) : Mordida.cierre(m);
            boolean veneno = m >= 0 && Mordida.prendida(Fondo3D.this);
            c.save();
            float e = Math.max(c.getWidth() / (float) ANCHO, c.getHeight() / (float) ALTO); float[] h = Huella.donde(Fondo3D.this, c.getWidth(), c.getHeight());
            c.translate((h[0] - (c.getWidth() - ANCHO * e) / 2) / e - Huella.X, (h[1] - (c.getHeight() - ALTO * e) / 2) / e - Huella.Y);   // al sensor de este teléfono
            c.translate(5 * tx, 4 * ty);
            if (veneno) Veneno.pinta(c, m);
            for (int l = -1; l <= 1; l += 2) {
                giro.setTranslate(-colmillo.getWidth() / 2f, -colmillo.getHeight() / 2f);
                if (l > 0) giro.postScale(-1, 1);
                giro.postRotate(-(20 - 27 * k) * l);
                giro.postTranslate(639 + l * (122 - 22 * k), 2482 + 26 * k);
                c.drawBitmap(colmillo, giro, p);
            }
            if (veneno) Veneno.gotas(c, m);
            float x = 639 - cabeza.getWidth() / 2f, y = 2322 + 12 * k - cabeza.getHeight() / 2f;
            c.drawBitmap(cabeza, x, y, p);
            pOjos.setAlpha(Math.round(255 * Math.min(1, .35f + .65f * d - (mordio == 0 && (t % 5.3f) < .12f ? .8f : 0))) & 255);   // parpadea de vez en cuando
            c.drawBitmap(ojos, x, y, pOjos);
            c.restore();
        }

        @Override public void onVisibilityChanged(boolean v) {
            visible = v;
            Choreographer.getInstance().removeFrameCallback(this);
            sensores.unregisterListener(this);
            if (!v) return;                           // apagado: ni sensor ni cuadros, no gasta bateria
            Reloj.repinta(getApplicationContext());   // al encender la pantalla, el reloj del inicio ya va al dia
            listo = false;
            minuto = -1;
            mordio = 0; desperto = System.nanoTime();
            if (!isPreview() && Mordida.prendida(Fondo3D.this)) vigila();
            Sensor g = sensores.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (g != null) sensores.registerListener(this, g, SensorManager.SENSOR_DELAY_GAME);
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder h) {
            visible = false;
            Choreographer.getInstance().removeFrameCallback(this);
            sensores.unregisterListener(this);
            super.onSurfaceDestroyed(h);
        }

        @Override public void onSensorChanged(SensorEvent e) {
            gx = -e.values[0] / 9.81f;
            gy = (e.values[1] - e.values[2]) / 9.81f * .7f;
            if (!listo) { bx = gx; by = gy; listo = true; }
        }

        @Override public void onAccuracyChanged(Sensor s, int a) { }

        @Override public void doFrame(long ns) {
            if (!visible) return;
            Choreographer.getInstance().postFrameCallback(this);
            if (mordio != 0 && ns - mordio < 600_000_000L) return;   // la mordida la dibuja "vigila"
            if (ns - ultimo < 15_000_000L) return;    // 60 cuadros bastan aunque la pantalla vaya a 120
            float dt = Math.min(.05f, (ns - ultimo) / 1e9f), t = ns / 1e9f % 6283f;
            ultimo = ns;
            bx += (gx - bx) * dt * .35f;              // el reposo te sigue: cualquier postura acaba al centro
            by += (gy - by) * dt * .35f;
            float qx = limite((gx - bx) * 2.6f + .22f * (float) Math.sin(t * .55f)), qy = limite((gy - by) * 2.6f + .16f * (float) Math.cos(t * .42f));
            tx += (qx - tx) * Math.min(1, dt * 9);
            ty += (qy - ty) * Math.min(1, dt * 9);
            SurfaceHolder h = getSurfaceHolder();
            Canvas c = null;
            try {
                c = h.lockHardwareCanvas();
                if (c != null) { escena(c, t); cuidador(c, t); }
                if (c != null && !isPreview() && mordio == 0 && ns - retrato > 60_000_000L) {   // lo que se queda viendo mientras muerde
                    retrato = ns; android.graphics.Picture q = new android.graphics.Picture(); escena(q.beginRecording(c.getWidth(), c.getHeight()), t); q.endRecording(); Mordida.retrata(q, 5 * tx, 4 * ty);
                }
            } catch (IllegalStateException | IllegalArgumentException e) {
                Log.w("Fondo3D", "cuadro perdido", e);
            } finally {
                if (c != null) h.unlockCanvasAndPost(c);
            }
        }

        private float limite(float v) { return Math.max(-1, Math.min(1, v)); }

        private void escena(Canvas c, float t) {
            alArte(c);
            caja.set(-40, -86, ANCHO + 40, ALTO + 86);
            caja.offset(-14 * tx, -14 * ty);
            c.drawBitmap(fondo, null, caja, p);
            if (conReloj) reloj(c);
            caja.set(0, 0, ANCHO, ALTO);
            caja.offset(18 - 40 * tx, 34 - 40 * ty);
            c.drawBitmap(sombra, null, caja, pSombra);
            for (int j = 0, k = 0; j <= FILAS; j++) for (int i = 0; i <= COLS; i++, k++) {
                float x = ANCHO * i / (float) COLS, y = ALTO * j / (float) FILAS;
                float vida = (float) Math.sin(t * 1.3f + prof[k] * 6 + i * .35f) * 1.6f * (1.3f - prof[k]);   // patas apenas inquietas
                float d = prof[k] * 34;
                malla[2 * k] = x + d * tx + vida;
                malla[2 * k + 1] = y + d * ty + vida * .5f;
                mallaBrillo[2 * k] = malla[2 * k] + 13 * tx;
                mallaBrillo[2 * k + 1] = malla[2 * k + 1] + 13 * ty;
            }
            c.drawBitmapMesh(arana, COLS, FILAS, malla, 0, null, 0, p);
            pBrillo.setAlpha((int) (185 + 70 * limite(.5f * tx - .5f * ty + .35f * (float) Math.sin(t * .8f))));
            c.drawBitmapMesh(brillo, COLS, FILAS, mallaBrillo, 0, null, 0, pBrillo);
        }

        /** Numeros de vidrio: amplian y aclaran la telarana de atras, con filo de luz. Van detras de la arana. */
        private void reloj(Canvas c) {
            long m = System.currentTimeMillis() / 60000;
            if (m != minuto) {
                minuto = m;
                Date ya = new Date();
                String f = DateFormat.is24HourFormat(Fondo3D.this) ? "HH:mm" : "h:mm";
                Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
                q.setTypeface(Typeface.create(Typeface.SANS_SERIF, 700, false));
                q.setTextSize(430);
                q.setTextAlign(Paint.Align.CENTER);
                String s = DateFormat.format(f, ya).toString();
                q.setTextSize(430 * Math.min(1, 1090 / q.measureText(s)));
                hora.reset();
                q.getTextPath(s, 0, s.length(), ANCHO / 2f, 790, hora);
                hora.op(new Path(), Path.Op.UNION);   // une los trazos encimados de la letra
                hora.computeBounds(cajaHalo, true); cajaHalo.inset(-80, -80);   // desenfocar el trazo en cada cuadro era pesado; así es una vez por minuto
                haloHora = Bitmap.createBitmap(Math.round(cajaHalo.width() / 2), Math.round(cajaHalo.height() / 2), Bitmap.Config.ARGB_8888);
                Canvas b = new Canvas(haloHora); b.scale(.5f, .5f); b.translate(4 - cajaHalo.left, 14 - cajaHalo.top); b.drawPath(hora, pHalo);
                fecha = DateFormat.format(DateFormat.getBestDateTimePattern(getResources().getConfiguration().getLocales().get(0), "EEEEdMMMM"), ya).toString();
                pVelo.setShader(new LinearGradient(0, 470, 0, 800, 0x66FFFFFF, 0x1FFFFFFF, Shader.TileMode.CLAMP));
                pFilo.setShader(new LinearGradient(150, 470, 1130, 800, new int[]{0xF2FFFFFF, 0x40FFFFFF, 0xB3FFFFFF}, null, Shader.TileMode.CLAMP));
            }
            c.save();
            c.translate(5 * tx, 5 * ty);
            c.drawText(fecha, ANCHO / 2f, 345, pFecha);
            c.drawBitmap(haloHora, null, cajaHalo, p);
            lente.setScale(1.45f, 1.45f, ANCHO / 2f, 640);
            lente.postTranslate(-34 * tx, -34 * ty);
            pLente.getShader().setLocalMatrix(lente);
            c.drawPath(hora, pLente);
            c.drawPath(hora, pVelo);
            c.drawPath(hora, pFilo);
            c.restore();
        }
    }
}
