package mx.jozet.telarana;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RuntimeShader;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * El veneno de la mordida: baja por los colmillos y se riega en venas desde el dedo. En medidas del arte, con el sensor en (639, 2518).
 * Las venas van en una textura que guarda a qué distancia del piquete está cada punto, y la tarjeta gráfica las va descubriendo:
 * línea por línea era muy pesado para el momento en que el sistema está abriendo.
 */
final class Veneno {
    static final int ENTRA = 40, DURA = 560;          // en ms desde que empieza la mordida
    private static final int ARRIBA = 1450, ANCHO = 640, ALTO = 661;   // la textura cubre de ARRIBA hasta abajo, a la mitad de tamaño
    private static final float LARGO = 1000;
    private static final float[] GRUESO = {9, 6, 3.5f};
    private static final Paint venas = new Paint(), halo = new Paint(Paint.ANTI_ALIAS_FLAG), gota = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RuntimeShader corre = new RuntimeShader(
            "uniform shader mapa; uniform float llega; uniform float va; uniform float s;"
            + "half4 main(float2 p) { half4 q = mapa.eval(p); if (q.a < .01) return half4(0);"
            + " float d = q.r / q.a * 1000.; float n = q.g / q.a; float a = q.a * va * (1. - smoothstep(llega - 12., llega + 12., d)) * mix(.9, 1., n);"
            + " half3 verde = mix(half3(.22, .79, .2), half3(.85, 1., .77), smoothstep(llega - 170., llega, d) * (1. - s));"   // el frente va más claro: se ve correr
            + " return half4(mix(half3(.02, .03, .03), verde, n) * a, a); }");

    static {
        List<float[]> t = new ArrayList<>(); Random r = new Random(1991);
        for (int l = -1; l <= 1; l += 2) for (int i = 0; i < 8; i++) crece(t, r, 639 + l * 52, 2600, Math.toRadians(-90 + l * (-24 + i * 21 + r.nextInt(10))), 0, LARGO * (.55f + .45f * r.nextFloat()));
        t.sort((a, b) -> Float.compare(b[4], a[4]));  // lo cercano al final: donde se cruzan, manda la vena que llega primero
        Bitmap b = Bitmap.createBitmap(ANCHO, ALTO, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.scale(.5f, .5f); c.translate(0, -ARRIBA);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStrokeCap(Paint.Cap.ROUND);
        for (int nucleo = 0; nucleo < 2; nucleo++) for (float[] s : t) { p.setColor(Color.rgb(Math.round(s[4] / LARGO * 255), 255 * nucleo, 0)); p.setStrokeWidth(GRUESO[(int) s[5]] + 8 - 8 * nucleo); c.drawLine(s[0], s[1], s[2], s[3], p); }
        BitmapShader m = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); m.setFilterMode(BitmapShader.FILTER_MODE_LINEAR); corre.setInputBuffer("mapa", m); venas.setShader(corre);
        halo.setShader(new RadialGradient(639, 2518, 330, new int[]{0xB34DFF3A, 0x5522B81E, 0}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        gota.setShader(new RadialGradient(0, 0, 1, new int[]{0xFFD8FFC4, 0xE6B6FF9E, 0x0039C932}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP));
    }

    /** Una vena que serpentea y se va partiendo; más delgada entre más lejos del piquete. */
    private static void crece(List<float[]> t, Random r, float x, float y, double rumbo, float d, float fin) {
        double a = rumbo;
        while (d < fin) {
            a += r.nextGaussian() * .3 + (rumbo - a) * .12;
            float x2 = x + 17 * (float) Math.cos(a), y2 = y + 17 * (float) Math.sin(a);
            t.add(new float[]{x, y, x2, y2, d, d < 230 ? 0 : d < 520 ? 1 : 2}); x = x2; y = y2; d += 17;
            if (d > 90 && r.nextFloat() < .085f) crece(t, r, x, y, a + (r.nextBoolean() ? .7 : -.7), d, d + (fin - d) * .6f);
        }
    }

    /** t: ms desde que empezó a morder. La llaman dos hilos, el del bloqueo y el de la ventana. */
    static synchronized void pinta(Canvas c, float t) {
        if (t < ENTRA || t > DURA) return;
        float s = Math.min(1, (t - ENTRA) / 260), va = Math.min(1, (DURA - t) / 170);
        halo.setAlpha(Math.round(255 * va * Math.min(1, (t - ENTRA) / 90) * (.75f + .25f * (float) Math.sin(t / 45)))); c.drawCircle(639, 2518, 330, halo);
        corre.setFloatUniform("llega", (LARGO + 12) * (1 - (1 - s) * (1 - s))); corre.setFloatUniform("va", va); corre.setFloatUniform("s", s);
        c.save(); c.translate(0, ARRIBA); c.scale(2, 2); c.drawRect(0, 0, ANCHO, ALTO, venas); c.restore();
    }

    /** Gotas que bajan por los dos colmillos hacia el dedo; va encima de ellos. */
    static synchronized void gotas(Canvas c, float t) {
        if (t < 20 || t > 360) return;
        for (int l = -1; l <= 1; l += 2) for (int i = 0; i < 3; i++) {
            float f = ((t - 20) / 170 + i / 3f) % 1; gota.setAlpha(Math.round(255 * Math.min(1, (360 - t) / 100) * (float) Math.sin(Math.PI * f)));
            c.save(); c.translate(639 + l * (132 - 80 * f * f), 2440 + 170 * f); c.scale(22 - 6 * f, 22 - 6 * f); c.drawCircle(0, 0, 1, gota); c.restore();
        }
    }
}
