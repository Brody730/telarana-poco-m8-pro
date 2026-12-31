package mx.jozet.telarana;

import android.app.ActivityOptions;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Mantiene el tema en pantalla. Los gestos de HyperOS sólo funcionan con el inicio de POCO como principal, así que ése se queda;
 * cuando avisa que vas al inicio, se abre Lawnchair encima. No usa accesibilidad ni lee lo que hay en pantalla.
 *
 * Android entrega los avisos a una app en segundo plano con medio segundo de retraso. {@link FondoQuieto} sí se entera al momento de
 * que empezó un gesto; desde ahí la app se manda avisos urgentes a sí misma, y cada uno saca de la fila los que estaban esperando.
 */
public final class Fijo extends Application {
    private static final String ESTADO = "com.miui.fullscreen_state_change", EMPUJE = "mx.jozet.telarana.EMPUJE";
    private static final int CADA = 32, HASTA = 1600, GUARDIA = 120;   // ms: rápido durante el gesto, lento mientras el inicio esté a la vista

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable otra = () -> abre(this, false);
    private final Runnable entra = () -> abre(this, true);
    private long desde, vista;
    private boolean aLaVista;
    private static Fijo yo;
    private final Runnable empuja = new Runnable() {
        @Override public void run() {
            boolean gesto = SystemClock.uptimeMillis() - desde < HASTA;
            if (!gesto && !aLaVista) return;
            sendBroadcast(new Intent(EMPUJE).setPackage(getPackageName()).addFlags(Intent.FLAG_RECEIVER_FOREGROUND));
            reloj.postDelayed(this, gesto ? CADA : GUARDIA);
        }
    };

    static boolean prendido(Context c) { return c.getSharedPreferences("telarana", MODE_PRIVATE).getBoolean("fijo", false); }
    static void prende(Context c, boolean si) { c.getSharedPreferences("telarana", MODE_PRIVATE).edit().putBoolean("fijo", si).apply(); }

    @Override public void onCreate() {
        super.onCreate();
        Pila.acomoda(this);
        new Thread(() -> Cuadro.repinta(this)).start();   // tras actualizar la app o reiniciar, Android no siempre pide repintarlos
        // El proceso vive mientras la araña 3D esté en el bloqueo; si se cierra, la alarma del reloj lo levanta al minuto.
        yo = this;
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                String e = i.getStringExtra("state");
                if (Log.isLoggable("Fijo", Log.DEBUG)) Log.d("Fijo", String.valueOf(e));   // adb shell setprop log.tag.Fijo DEBUG
                if (e != null && prendido(c)) aviso(e);
            }
        }, new IntentFilter(ESTADO), Context.RECEIVER_EXPORTED);
        registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { } }, new IntentFilter(EMPUJE), Context.RECEIVER_NOT_EXPORTED);
        registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { Mordida.siFueDedo(c); } }, new IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED);
        // Recién encendido el teléfono no hay gesto que avise: entra con el primer desbloqueo.
        if (SystemClock.elapsedRealtime() < 5 * 60_000) registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { unregisterReceiver(this); if (prendido(c)) abre(c, true); }
        }, new IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED);
    }

    /** El fondo del inicio se asomó, o sea que empezó un gesto, o se tapó. */
    static void asoma(boolean si) {
        if (yo == null) return;
        yo.aLaVista = si;
        if (!si) { yo.reloj.removeCallbacks(yo.otra); yo.reloj.removeCallbacks(yo.entra); }   // ya abriste algo: no estorbar
        if (!si || !prendido(yo)) return;
        yo.vista = SystemClock.uptimeMillis();
        if (Log.isLoggable("Fijo", Log.DEBUG)) Log.d("Fijo", "gesto");
        yo.reloj.removeCallbacks(yo.empuja); { yo.reloj.removeCallbacks(yo.otra); yo.reloj.removeCallbacks(yo.entra); }
        yo.desde = SystemClock.uptimeMillis(); yo.empuja.run();
    }

    private void aviso(String e) {
        switch (e) {
            case "toHome":
                desde = 0; { reloj.removeCallbacks(otra); reloj.removeCallbacks(entra); }
                // HyperOS atrapa los toques hasta que acaba su animación (medio segundo); entrar antes se traga el primero.
                reloj.postDelayed(entra, 540);
                Vacio.reloj(this, false);
                // Saliendo del propio tema, el inicio de POCO aparece después del aviso y quedaría encima: se insiste.
                if (SystemClock.uptimeMillis() - vista > 1500) for (int ms : new int[]{900, 1300}) reloj.postDelayed(otra, ms);
                break;
            case "toRecents": case "toAnotherApp": case "recentTaskClick":
                desde = 0; { reloj.removeCallbacks(otra); reloj.removeCallbacks(entra); }
                Vacio.reloj(this, "toRecents".equals(e));
        }
    }

    static Intent tema() { return new Intent().setClassName("app.lawnchair", "app.lawnchair.LawnchairLauncher").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS); }

    /** Como inicio, Lawnchair vuelve a la primera página si ya estaba al frente; al insistir se queda donde está. */
    private static void abre(Context c, boolean inicio) {
        try {
            c.startActivity(tema().setAction(inicio ? Intent.ACTION_MAIN : null),
                    ActivityOptions.makeCustomAnimation(c, 0, 0).toBundle());
        } catch (android.content.ActivityNotFoundException e) { prende(c, false); }   // quitaron Lawnchair
    }
}
