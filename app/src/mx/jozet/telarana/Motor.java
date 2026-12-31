package mx.jozet.telarana;

/**
 * Dibuja cada ícono pixel por pixel: placa de vidrio, sombra, dibujo y borde con luz.
 * No usa nada de Android, así que se puede probar en cualquier compu. Los pixeles van en ARGB.
 */
final class Motor {
    private Motor() {}

    /** Un dibujo ya recortado y a su tamaño final. */
    static final class Dibujo {
        final int[] px; final int w, h;
        Dibujo(int[] px, int w, int h) { this.px = px; this.w = w; this.h = h; }
    }

    // ---------- medir ----------

    /** Recuadro {x0, y0, x1, y1} de lo visible, o null si no hay nada. */
    static int[] recuadro(int[] px, int w, int h) {
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((px[y * w + x] >>> 24) > 24) {
                    if (x < x0) x0 = x;
                    if (x > x1) x1 = x;
                    if (y < y0) y0 = y;
                    if (y > y1) y1 = y;
                }
            }
        }
        return x1 < 0 ? null : new int[] {x0, y0, x1 + 1, y1 + 1};
    }

    /** Qué parte del recuadro está pintada: 0 = nada, 1 = todo. */
    static float cobertura(int[] px, int w, int[] r) {
        long suma = 0;
        for (int y = r[1]; y < r[3]; y++) for (int x = r[0]; x < r[2]; x++) suma += px[y * w + x] >>> 24;
        return suma / (255f * (r[2] - r[0]) * (r[3] - r[1]));
    }

    private static int luz(int p) {
        return (((p >> 16) & 255) * 54 + ((p >> 8) & 255) * 183 + (p & 255) * 19) >> 8;
    }

    // ---------- tipos de dibujo ----------

    /** Dibujo propio: ya viene acomodado en su caja, sólo se ajusta el tamaño. */
    static Dibujo propio(int[] px, int w, int h, int caja) {
        return new Dibujo(degradado(escalar(px, w, h, new int[] {0, 0, w, h}, caja, caja), caja, caja), caja, caja);
    }

    /** Sólo importa la forma: sirve para la capa monocromática que traen las apps. */
    static Dibujo silueta(int[] px, int w, int h, float lado) {
        int[] r = recuadro(px, w, h);
        if (r == null) return null;
        int[] t = medidas(r, lado, lado * 1.30f);
        return new Dibujo(degradado(escalar(px, w, h, r, t[0], t[1]), t[0], t[1]), t[0], t[1]);
    }

    /** Logo a color: pasa a tonos claros para que se lea sobre negro. Si es de un solo tono queda como silueta. */
    static Dibujo logo(int[] px, int w, int h, float lado) {
        int[] r = recuadro(px, w, h);
        if (r == null) return null;
        int[] cuenta = new int[256];
        int total = 0;
        for (int i = 0; i < px.length; i++) {
            if ((px[i] >>> 24) > 128) { cuenta[luz(px[i])]++; total++; }
        }
        int bajo = percentil(cuenta, total, 0.04f), alto = percentil(cuenta, total, 0.96f);
        if (alto - bajo < 28) return silueta(px, w, h, lado);
        int[] claro = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            float t = limitar((luz(px[i]) - bajo) / (float) (alto - bajo));
            int v = Math.round(255 * (0.40f + 0.59f * t));
            claro[i] = (px[i] & 0xff000000) | (v << 16) | (v << 8) | Math.min(255, v + 3);
        }
        int[] t = medidas(r, lado, lado * 1.30f);
        return new Dibujo(escalar(claro, w, h, r, t[0], t[1]), t[0], t[1]);
    }

    /** Ícono que llena todo el cuadro: queda en gris, con las esquinas redondas. */
    static Dibujo foto(int[] px, int w, int h, int lado) {
        int[] r = recuadro(px, w, h);
        if (r == null) return null;
        int[] s = escalar(px, w, h, r, lado, lado);
        float c = (lado - 1) / 2f;
        for (int y = 0; y < lado; y++) {
            for (int x = 0; x < lado; x++) {
                double f = Math.pow(Math.pow(Math.abs(x - c) / c, 4.6) + Math.pow(Math.abs(y - c) / c, 4.6), 1 / 4.6);
                float dentro = limitar((float) ((1 - f) * c + 0.5));
                int i = y * lado + x, v = Math.round(luz(s[i]) * 0.90f), a = Math.round((s[i] >>> 24) * dentro);
                s[i] = (a << 24) | (v << 16) | (v << 8) | Math.min(255, v + 3);
            }
        }
        return new Dibujo(s, lado, lado);
    }

    /** Elige solo qué hacer con un ícono de los de antes (una imagen y ya). */
    static Dibujo automatico(int[] px, int w, int h, float lado, int ladoFoto) {
        int[] r = recuadro(px, w, h);
        if (r == null) return null;
        if (cobertura(px, w, r) < 0.74f) return logo(px, w, h, lado);
        int[] limpio = sinFondo(px, w, h, r);
        return limpio != null ? logo(limpio, w, h, lado) : foto(px, w, h, ladoFoto);
    }

    /** Quita un fondo liso (blanco, azul...). Devuelve null si el fondo no es liso o si no quedaría un logo. */
    static int[] sinFondo(int[] px, int w, int h, int[] r) {
        int rw = r[2] - r[0], rh = r[3] - r[1], n = 0;
        int[] muestra = new int[160];
        for (int k = 0; k < 40; k++) {
            float t = 0.12f + 0.76f * k / 39f;
            float[][] puntos = {{t, 0.10f}, {t, 0.90f}, {0.10f, t}, {0.90f, t}};
            for (float[] q : puntos) {
                int p = px[(r[1] + (int) (q[1] * (rh - 1))) * w + r[0] + (int) (q[0] * (rw - 1))];
                if ((p >>> 24) > 200) muestra[n++] = p;
            }
        }
        if (n < 40) return null;
        int fondo = 0, mejor = -1;
        for (int i = 0; i < n; i += 3) {
            int cerca = 0;
            for (int j = 0; j < n; j++) if (distancia(muestra[i], muestra[j]) < 26) cerca++;
            if (cerca > mejor) { mejor = cerca; fondo = muestra[i]; }
        }
        if (mejor < n * 0.86f) return null;
        int mx = Math.round(rw * 0.06f), my = Math.round(rh * 0.06f);
        int[] s = new int[px.length];
        for (int y = r[1] + my; y < r[3] - my; y++) {
            for (int x = r[0] + mx; x < r[2] - mx; x++) {
                int p = px[y * w + x];
                float t = limitar((distancia(p, fondo) - 26) / 52f);
                s[y * w + x] = (Math.round((p >>> 24) * t * t * (3 - 2 * t)) << 24) | (p & 0xffffff);
            }
        }
        int[] q = recuadro(s, w, h);
        if (q == null) return null;
        float queda = cobertura(s, w, r);
        return queda < 0.015f || queda > 0.72f ? null : s;
    }

    private static int distancia(int a, int b) {
        return Math.max(Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)),
                Math.max(Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)), Math.abs((a & 255) - (b & 255))));
    }

    private static int percentil(int[] cuenta, int total, float p) {
        int meta = Math.round(total * p), van = 0;
        for (int i = 0; i < 256; i++) { van += cuenta[i]; if (van > meta) return i; }
        return 255;
    }

    /** Mismo peso visual para todos: iguala el área, sin pasarse de "tope" en ningún lado. */
    private static int[] medidas(int[] r, float lado, float tope) {
        float rw = r[2] - r[0], rh = r[3] - r[1];
        float e = Math.min(lado / (float) Math.sqrt(rw * rh), tope / Math.max(rw, rh));
        return new int[] {Math.max(1, Math.round(rw * e)), Math.max(1, Math.round(rh * e))};
    }

    /** Blanco arriba, plata abajo. */
    private static int[] degradado(int[] px, int w, int h) {
        for (int y = 0; y < h; y++) {
            float t = h < 2 ? 0 : y / (float) (h - 1);
            int c = (Math.round(252 - 70 * t) << 16) | (Math.round(253 - 66 * t) << 8) | Math.round(255 - 55 * t);
            for (int x = 0; x < w; x++) px[y * w + x] = (px[y * w + x] & 0xff000000) | c;
        }
        return px;
    }

    /** Cambia de tamaño el recuadro r. Promedia varias muestras por pixel para que no salgan dientes. */
    static int[] escalar(int[] px, int w, int h, int[] r, int dw, int dh) {
        float ex = (r[2] - r[0]) / (float) dw, ey = (r[3] - r[1]) / (float) dh;
        int sx = Math.max(1, (int) Math.ceil(ex)), sy = Math.max(1, (int) Math.ceil(ey));
        int[] s = new int[dw * dh];
        for (int y = 0; y < dh; y++) {
            for (int x = 0; x < dw; x++) {
                float a = 0, rr = 0, g = 0, b = 0;
                for (int j = 0; j < sy; j++) {
                    float fy = r[1] + (y + (j + 0.5f) / sy) * ey - 0.5f;
                    int y0 = (int) Math.floor(fy); float ty = fy - y0;
                    for (int i = 0; i < sx; i++) {
                        float fx = r[0] + (x + (i + 0.5f) / sx) * ex - 0.5f;
                        int x0 = (int) Math.floor(fx); float tx = fx - x0;
                        for (int q = 0; q < 4; q++) {
                            int qx = x0 + (q & 1), qy = y0 + (q >> 1);
                            if (qx < 0 || qy < 0 || qx >= w || qy >= h) continue;
                            float peso = ((q & 1) == 0 ? 1 - tx : tx) * ((q >> 1) == 0 ? 1 - ty : ty);
                            int p = px[qy * w + qx]; float pa = (p >>> 24) * peso;
                            a += pa; rr += ((p >> 16) & 255) * pa; g += ((p >> 8) & 255) * pa; b += (p & 255) * pa;
                        }
                    }
                }
                if (a > 0) {
                    s[y * dw + x] = (Math.min(255, Math.round(a / (sx * sy))) << 24) | (Math.min(255, Math.round(rr / a)) << 16)
                            | (Math.min(255, Math.round(g / a)) << 8) | Math.min(255, Math.round(b / a));
                }
            }
        }
        return s;
    }

    // ---------- armar ----------

    /** Junta todo, con el dibujo al centro. "borde" puede ir en null. */
    static int[] armar(int[] placa, int[] borde, int n, Dibujo d) {
        int[] s = placa.clone();
        if (d != null) {
            int x0 = (n - d.w) / 2, y0 = (n - d.h) / 2;
            float[] sombra = new float[n * n];
            for (int y = 0; y < d.h; y++) {
                for (int x = 0; x < d.w; x++) {
                    int yy = y0 + y + 4, xx = x0 + x;
                    if (yy >= 0 && yy < n && xx >= 0 && xx < n) sombra[yy * n + xx] = (d.px[y * d.w + x] >>> 24) / 255f;
                }
            }
            for (int k = 0; k < 3; k++) sombra = desenfocar(desenfocar(sombra, n, true), n, false);
            for (int i = 0; i < s.length; i++) s[i] = encima(s[i], 0, sombra[i] * 0.75f * (placa[i] >>> 24) / 255f);
            for (int y = 0; y < d.h; y++) {
                for (int x = 0; x < d.w; x++) {
                    int i = (y0 + y) * n + x0 + x, p = d.px[y * d.w + x];
                    s[i] = encima(s[i], p, (p >>> 24) / 255f);
                }
            }
        }
        if (borde != null) for (int i = 0; i < s.length; i++) s[i] = encima(s[i], borde[i], (borde[i] >>> 24) / 255f);
        return s;
    }

    private static float[] desenfocar(float[] v, int n, boolean horizontal) {
        final int radio = 4;
        float[] s = new float[v.length];
        int paso = horizontal ? 1 : n, salto = horizontal ? n : 1;
        for (int k = 0; k < n; k++) {
            float suma = 0;
            for (int i = 0; i < Math.min(radio, n); i++) suma += v[k * salto + i * paso];
            for (int i = 0; i < n; i++) {
                if (i + radio < n) suma += v[k * salto + (i + radio) * paso];
                if (i - radio - 1 >= 0) suma -= v[k * salto + (i - radio - 1) * paso];
                s[k * salto + i * paso] = Math.max(0, suma) / (2 * radio + 1);
            }
        }
        return s;
    }

    private static int encima(int abajo, int arriba, float a) {
        if (a <= 0) return abajo;
        float b = (abajo >>> 24) / 255f * (1 - a), t = a + b;
        if (t <= 0) return 0;
        int r = Math.round((((arriba >> 16) & 255) * a + ((abajo >> 16) & 255) * b) / t);
        int g = Math.round((((arriba >> 8) & 255) * a + ((abajo >> 8) & 255) * b) / t);
        int z = Math.round(((arriba & 255) * a + (abajo & 255) * b) / t);
        return (Math.min(255, Math.round(t * 255)) << 24) | (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, z);
    }

    private static float limitar(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
}
