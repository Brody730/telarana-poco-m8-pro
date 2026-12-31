package mx.jozet.telarana;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Dónde está el sensor de huella, en pixeles reales. De fábrica usa la proporción del POCO M8 Pro 5G; en otro Xiaomi se ajusta con
 * adb shell am start -n mx.jozet.telarana/.Principal --ei huella_x X --ei huella_y Y   (el README dice cómo sacar X y Y)
 */
final class Huella {
    static final float X = 639, Y = 2518;             // en el arte, que mide 1280 x 2772
    static float[] donde(Context c, int ancho, int alto) {
        SharedPreferences p = c.getSharedPreferences("telarana", Context.MODE_PRIVATE); int x = p.getInt("huella_x", -1), y = p.getInt("huella_y", -1);
        return new float[]{x > 0 && x < ancho ? x : ancho * X / 1280, y > 0 && y < alto ? y : alto * Y / 2772};
    }
    /** Devuelve si el intent traía una posición nueva. */
    static boolean guarda(Context c, android.content.Intent i) {
        int x = i.getIntExtra("huella_x", -1), y = i.getIntExtra("huella_y", -1); if (x <= 0 || y <= 0) return false;
        c.getSharedPreferences("telarana", Context.MODE_PRIVATE).edit().putInt("huella_x", x).putInt("huella_y", y).apply(); return true;
    }
}
