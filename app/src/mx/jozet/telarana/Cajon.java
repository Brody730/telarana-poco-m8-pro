package mx.jozet.telarana;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.provider.Settings;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;

/**
 * Cajón propio al deslizar hacia arriba en el inicio, sin internet ni anuncios.
 *
 * Ese gesto también abre el cajón de fábrica y no se puede apagar. Por eso primero sale una cortina que tapa todo; mientras, el inicio
 * recoge el suyo, y luego entra una pantalla normal, idéntica, con la que ya funcionan todos los gestos.
 */
final class Cajon implements Panel.Dueno {
    private static Cajon puesta, lista;
    private static Parcelable lugar;
    private static boolean enInicio;
    private static final int CALMA = 1800;           // ms quieto en el inicio antes de ponerla: armarla mientras abres y cierras apps trababa las animaciones
    private static final Handler RELOJ = new Handler(Looper.getMainLooper());

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Context c; private final Dialog d; private final Panel panel; private boolean solto;

    /** Lo llama el fondo del inicio cuando el dedo sube. */
    static void abre(Context c) { if (puesta == null && Settings.canDrawOverlays(c)) try { alista(c); puesta = lista; lista = null; puesta.muestra(); } catch (RuntimeException e) { puesta = null; Log.w("Cajon", "no se pudo abrir", e); } }
    /** Deja la cortina puesta pero invisible: crear la ventana con el dedo ya subiendo daba tiempo de que se asomara el cajón de fábrica. */
    private static void alista(Context c) { if (lista == null) lista = new Cajon(c.getApplicationContext()); lista.d.show(); }
    /** Sólo está puesta mientras se ve el inicio; encima de otras apps no queda nada. */
    static void inicio(Context c, boolean v) { enInicio = v; if (v) luego(c, CALMA); else { RELOJ.removeCallbacksAndMessages(null); if (lista != null) lista.d.hide(); } }
    /** Tocaste algo: si apenas iba a ponerse, que espere otra vez. */
    static void espera(Context c) { if (enInicio && puesta == null && (lista == null || !lista.d.isShowing())) luego(c, CALMA); }
    private static void luego(Context c, int ms) { RELOJ.removeCallbacksAndMessages(null); RELOJ.postDelayed(() -> { if (enInicio && puesta == null && Settings.canDrawOverlays(c)) alista(c); }, ms); }
    /** Se levantó el dedo: es cuando el inicio abre su cajón. */
    static void solto() { if (puesta != null) puesta.releva(); }

    private Cajon(Context app) {
        c = app; Context t = new ContextThemeWrapper(app, R.style.Cajon);
        d = new Dialog(t, R.style.Cajon); Window w = d.getWindow();
        w.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY); w.setLayout(-1, -1); w.setWindowAnimations(0); w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);   // el inicio sólo recoge su cajón si conserva el foco
        WindowManager.LayoutParams l = w.getAttributes(); l.setFitInsetsTypes(0); l.alpha = 0; l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; l.setTitle("Cajon"); w.setAttributes(l);
        panel = new Panel(t, this); d.setContentView(panel);w.setDecorFitsSystemWindows(false);
        for (int i = 0; i < panel.getChildCount(); i++) panel.getChildAt(i).setAlpha(0);
    }

    private void muestra() {
        lugar = null; WindowManager.LayoutParams l = d.getWindow().getAttributes(); l.alpha = 1; l.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; d.getWindow().setAttributes(l);
        panel.refresca(); float den = c.getResources().getDisplayMetrics().density;
        for (int i = 0; i < panel.getChildCount(); i++) { View v = panel.getChildAt(i); v.setTranslationY(50 * den); v.animate().alpha(1).translationY(0).setDuration(220).setInterpolator(new DecelerateInterpolator(1.8f)).start(); }
        h.postDelayed(this::releva, 1500);           // por si no llega el aviso de que el dedo se levantó
    }

    private void releva() {
        if (solto) return; solto = true;
        h.postDelayed(this::recoge, 300);
        h.postDelayed(() -> { lugar = panel.lugar(); inicia(new Intent(c, Pantalla.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION)); }, 420);
        h.postDelayed(this::quita, 2500);            // la quita la pantalla en cuanto está lista; esto es por si no llega
    }
    /** El inicio de fábrica cierra su cajón sólo si la petición dice venir del botón de inicio. */
    private void recoge() { inicia(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED).putExtra("android.intent.extra.FROM_HOME_KEY", true)); }
    private void inicia(Intent i) { try { c.startActivity(i); } catch (RuntimeException e) { Log.w("Cajon", "no abrió", e); } }

    @Override public void sale(Intent i) { h.removeCallbacksAndMessages(null); recoge(); h.postDelayed(() -> inicia(i), 120); h.postDelayed(this::quita, 520); }
    @Override public void cierra() { h.removeCallbacksAndMessages(null); recoge(); h.postDelayed(this::quita, 380); }
    private void quita() { if (puesta != this) return; puesta = null; h.removeCallbacksAndMessages(null); try { d.dismiss(); } catch (RuntimeException e) { /* ya no estaba */ } luego(c, 1000); }

    /** La pantalla que releva a la cortina. */
    public static final class Pantalla extends Activity implements Panel.Dueno {
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            Panel p = new Panel(this, this); setContentView(p); getWindow().setDecorFitsSystemWindows(false); p.lugar(lugar); p.busca.requestFocus();
            p.postDelayed(() -> { if (hasWindowFocus()) getWindow().getInsetsController().show(WindowInsets.Type.ime()); }, 120);
            p.postDelayed(() -> { if (puesta != null) puesta.quita(); }, 420);   // ya terminó la animación de entrada del sistema
        }
        @Override public void sale(Intent i) { try { startActivity(i); finish(); } catch (RuntimeException e) { android.widget.Toast.makeText(this, "No pude abrir esa app.", android.widget.Toast.LENGTH_SHORT).show(); } }
        @Override public void cierra() { finish(); }
        @Override protected void onStop() { super.onStop(); if (!isFinishing()) finish(); }
    }
}
