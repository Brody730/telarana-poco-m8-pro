package mx.jozet.telarana;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * Desenfoque al cambiar de página en el inicio: agarra íconos, cuadros y fondo. No recibe toques y sólo existe mientras te mueves.
 *
 * Desenfoca el fondo de su propia ventana. FLAG_BLUR_BEHIND se ve igual, pero mete una capa del sistema que hace que Android
 * tire todos los toques mientras exista: dos deslizadas seguidas se quedaban congeladas.
 */
final class Velo {
    private static final int MAXIMO = 60;             // radio en pixeles
    private final Context c; private final Handler h = new Handler(Looper.getMainLooper());
    private Dialog d; private int radio;
    private final Runnable quita = this::quita;

    Velo(Context c) { this.c = c; }

    /** Apagado de fábrica: medido en el POCO M8 Pro, con desenfoque llegan tarde 48 de cada 100 cuadros y sin él 29. */
    static boolean prendido(Context c) { return c.getSharedPreferences("telarana", Context.MODE_PRIVATE).getBoolean("desenfoque", false); }

    private boolean puede() { return Settings.canDrawOverlays(c) && c.getSystemService(WindowManager.class).isCrossWindowBlurEnabled(); }

    /** Se crea al empezar a deslizar de lado; hacerlo con cada toque le estorbaba a las apps que se abrían. */
    private void alista() {
        h.removeCallbacks(quita); h.postDelayed(quita, 700);
        if (d != null || !puede()) return;
        Dialog n = new Dialog(c, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = n.getWindow(); w.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY); w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); w.setWindowAnimations(0); w.setLayout(-1, -1);
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS); w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams l = w.getAttributes(); l.alpha = .79f; l.setFitInsetsTypes(0); l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; l.setTitle("Velo"); w.setAttributes(l);   // más de .8 y Android tira los toques de abajo
        n.setContentView(new View(c));
        try { n.show(); d = n; radio = 0; } catch (RuntimeException e) { android.util.Log.w("Velo", "no se pudo poner", e); }
    }

    /** 0 en una página, 1 a la mitad entre dos. */
    boolean pon(float cuanto) {
        int r = Math.round(MAXIMO * cuanto);
        if (d == null && r > 0) alista();
        if (d == null) return puede();
        h.removeCallbacks(quita); h.postDelayed(quita, r == 0 ? 350 : 900);
        if (r != radio) d.getWindow().setBackgroundBlurRadius(radio = r);
        return true;
    }
    void quita() { h.removeCallbacks(quita); if (d != null) try { d.dismiss(); } catch (RuntimeException e) { /* ya no estaba */ } d = null; radio = 0; }
}
