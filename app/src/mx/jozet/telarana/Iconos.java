package mx.jozet.telarana;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Saca el dibujo de cada app y se lo pasa al Motor para armar el ícono. */
final class Iconos {
    /** Marca para "usa el logo de la propia app aunque tengamos un dibujo". */
    static final String DE_LA_APP = "app";

    private static final int LIENZO = 432;   // 108dp a 4x: lo que mide un ícono adaptable completo
    private static final int VISIBLE = 288;  // 72dp a 4x: la parte que sí se ve
    private static final int PLACA = 260;

    /** Dibujos propios, en el orden en que salen para escoger. */
    static final Map<String, Integer> DIBUJOS = new LinkedHashMap<>();
    static {
        DIBUJOS.put("telefono", R.drawable.g_telefono);
        DIBUJOS.put("mensajes", R.drawable.g_mensajes);
        DIBUJOS.put("contactos", R.drawable.g_contactos);
        DIBUJOS.put("camara", R.drawable.g_camara);
        DIBUJOS.put("galeria", R.drawable.g_galeria);
        DIBUJOS.put("video", R.drawable.g_video);
        DIBUJOS.put("musica", R.drawable.g_musica);
        DIBUJOS.put("navegador", R.drawable.g_navegador);
        DIBUJOS.put("correo", R.drawable.g_correo);
        DIBUJOS.put("mapa", R.drawable.g_mapa);
        DIBUJOS.put("ajustes", R.drawable.g_ajustes);
        DIBUJOS.put("archivos", R.drawable.g_archivos);
        DIBUJOS.put("descargas", R.drawable.g_descargas);
        DIBUJOS.put("reloj", R.drawable.g_reloj);
        DIBUJOS.put("calendario", R.drawable.g_calendario);
        DIBUJOS.put("calculadora", R.drawable.g_calculadora);
        DIBUJOS.put("notas", R.drawable.g_notas);
        DIBUJOS.put("clima", R.drawable.g_clima);
        DIBUJOS.put("seguridad", R.drawable.g_seguridad);
        DIBUJOS.put("candado", R.drawable.g_candado);
        DIBUJOS.put("limpiador", R.drawable.g_limpiador);
        DIBUJOS.put("temas", R.drawable.g_temas);
        DIBUJOS.put("tienda", R.drawable.g_tienda);
        DIBUJOS.put("tarjeta", R.drawable.g_tarjeta);
        DIBUJOS.put("juegos", R.drawable.g_juegos);
        DIBUJOS.put("control", R.drawable.g_control);
        DIBUJOS.put("grabadora", R.drawable.g_grabadora);
        DIBUJOS.put("grabar", R.drawable.g_grabar);
        DIBUJOS.put("brujula", R.drawable.g_brujula);
        DIBUJOS.put("escaner", R.drawable.g_escaner);
        DIBUJOS.put("terminal", R.drawable.g_terminal);
        DIBUJOS.put("casa", R.drawable.g_casa);
        DIBUJOS.put("libro", R.drawable.g_libro);
        DIBUJOS.put("estrella", R.drawable.g_estrella);
        DIBUJOS.put("telarana", R.drawable.g_telarana);
        DIBUJOS.put("arana", R.drawable.g_arana);
    }

    private static final Map<String, String> SISTEMA = new HashMap<>();
    private static void son(String dibujo, String... paquetes) { for (String p : paquetes) SISTEMA.put(p, dibujo); }
    static {
        son("telefono", "com.google.android.dialer", "com.android.dialer", "com.android.phone");
        son("contactos", "com.google.android.contacts", "com.android.contacts");
        son("mensajes", "com.google.android.apps.messaging", "com.android.mms");
        son("camara", "com.android.camera");
        son("galeria", "com.miui.gallery");
        son("ajustes", "com.android.settings");
        son("archivos", "com.mi.android.globalFileexplorer", "com.android.fileexplorer", "com.google.android.documentsui");
        son("reloj", "com.android.deskclock");
        son("calendario", "com.xiaomi.calendar", "com.android.calendar");
        son("calculadora", "com.miui.calculator");
        son("notas", "com.miui.notes");
        son("clima", "com.miui.weather2");
        son("musica", "com.miui.player");
        son("video", "com.miui.videoplayer", "com.miui.video");
        son("navegador", "com.mi.globalbrowser", "com.android.browser");
        son("seguridad", "com.miui.securitycenter");
        son("limpiador", "com.miui.cleaner", "com.miui.cleanmaster");
        son("temas", "com.android.thememanager");
        son("tienda", "com.xiaomi.mipicks", "com.xiaomi.market");
        son("juegos", "com.xiaomi.glgm");
        son("grabadora", "com.android.soundrecorder");
        son("brujula", "com.miui.compass");
        son("descargas", "com.android.providers.downloads.ui");
        son("grabar", "com.miui.screenrecorder");
        son("escaner", "com.xiaomi.scanner");
        son("casa", "com.xiaomi.smarthome");
        son("control", "com.duokan.phone.remotecontroller");
        son("correo", "com.android.email");
    }

    private final Context ctx;
    private final SharedPreferences pref;
    private final int[] placa, borde, llena;

    Iconos(Context ctx, SharedPreferences pref) {
        this.ctx = ctx;
        this.pref = pref;
        placa = leer(R.drawable.placa, PLACA);
        borde = leer(R.drawable.borde, PLACA);
        llena = leer(R.drawable.placa_llena, LIENZO);
    }

    static String id(ActivityInfo ai) { return new ComponentName(ai.packageName, ai.name).flattenToShortString(); }

    static String clave(ActivityInfo ai) { return "dibujo:" + id(ai); }

    /** recortado = false: placa de vidrio con su forma. true: cuadro completo, y el launcher le da la forma. */
    Bitmap crear(ActivityInfo ai, boolean recortado) {
        Motor.Dibujo d = null;
        try {
            d = dibujo(ai, recortado ? 1.14f : 1f);
        } catch (RuntimeException | OutOfMemoryError e) {
            android.util.Log.w("Telarana", "No pude leer el ícono de " + ai.packageName, e);
        }
        int n = recortado ? LIENZO : PLACA;
        int[] px = Motor.armar(recortado ? llena : placa, recortado ? null : borde, n, d);
        return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
    }

    /** Un dibujo propio sobre la placa, para la ventana de escoger. */
    Bitmap muestra(String dibujo) {
        int[] px = Motor.armar(placa, borde, PLACA, Motor.propio(leer(DIBUJOS.get(dibujo), VISIBLE), VISIBLE, VISIBLE, 144));
        return Bitmap.createBitmap(px, PLACA, PLACA, Bitmap.Config.ARGB_8888);
    }

    private Motor.Dibujo dibujo(ActivityInfo ai, float e) {
        String cual = pref.getString(clave(ai), null);
        if (cual == null) cual = delSistema(ai);
        if (cual != null && DIBUJOS.containsKey(cual)) {
            return Motor.propio(leer(DIBUJOS.get(cual), VISIBLE), VISIBLE, VISIBLE, Math.round(144 * e));
        }
        float lado = 98 * e;
        int ladoFoto = Math.round(150 * e);
        Drawable o = original(ai);
        if (!(o instanceof AdaptiveIconDrawable)) return Motor.automatico(pintar(o), LIENZO, LIENZO, lado, ladoFoto);

        AdaptiveIconDrawable a = (AdaptiveIconDrawable) o;
        if (a.getMonochrome() != null) {
            int[] m = pintar(a.getMonochrome());
            int[] r = Motor.recuadro(m, LIENZO, LIENZO);
            boolean manchon = r != null && r[2] - r[0] > LIENZO * 0.64f && Motor.cobertura(m, LIENZO, r) > 0.93f;
            if (r != null && !manchon) return Motor.silueta(m, LIENZO, LIENZO, lado);
        }
        int m = (LIENZO - VISIBLE) / 2;
        int[] centro = {m, m, m + VISIBLE, m + VISIBLE};
        if (a.getForeground() != null) {
            int[] f = pintar(a.getForeground());
            if (Motor.recuadro(f, LIENZO, LIENZO) != null && Motor.cobertura(f, LIENZO, centro) < 0.90f) {
                return Motor.logo(f, LIENZO, LIENZO, lado);
            }
        }
        int[] todo = pintar(a.getBackground(), a.getForeground());
        return Motor.automatico(Motor.escalar(todo, LIENZO, LIENZO, centro, VISIBLE, VISIBLE), VISIBLE, VISIBLE, lado, ladoFoto);
    }

    private static String delSistema(ActivityInfo ai) {
        if (ai.packageName.equals("com.android.contacts") && ai.name.matches("(?i).*(dial|twelvekey).*")) return "telefono";
        return SISTEMA.get(ai.packageName);
    }

    /** El ícono tal como lo trae la app, sin que el tema del sistema lo cambie. */
    private Drawable original(ActivityInfo ai) {
        PackageManager pm = ctx.getPackageManager();
        try {
            int id = ai.getIconResource();
            if (id != 0) {
                Drawable d = pm.getResourcesForApplication(ai.applicationInfo).getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null);
                if (d != null) return d;
            }
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            // Se usa el normal
        }
        return ai.loadIcon(pm);
    }

    private static int[] pintar(Drawable... capas) {
        Bitmap b = Bitmap.createBitmap(LIENZO, LIENZO, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        for (Drawable d : capas) {
            if (d == null) continue;
            d = d.mutate();
            d.setBounds(0, 0, LIENZO, LIENZO);
            d.draw(c);
        }
        int[] px = new int[LIENZO * LIENZO];
        b.getPixels(px, 0, LIENZO, 0, 0, LIENZO, LIENZO);
        b.recycle();
        return px;
    }

    private int[] leer(int id, int lado) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        Bitmap b = BitmapFactory.decodeResource(ctx.getResources(), id, o);
        int[] px = new int[lado * lado];
        b.getPixels(px, 0, lado, 0, 0, lado, lado);
        b.recycle();
        return px;
    }
}
