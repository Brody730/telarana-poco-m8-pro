package mx.jozet.telarana;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lista las apps con su ícono de vidrio negro. Tocar una la pone en el inicio como acceso directo;
 * dejarla presionada permite cambiarle el dibujo.
 */
public final class Principal extends Activity {
    private static final String PUESTO = "mx.jozet.telarana.PUESTO";
    private static final int CLARO = 0xFFF2F3F5, GRIS = 0xFF9A9CA5, PANEL = 0xFF16171B, LINEA = 0xFF2A2B30;

    private static final class App {
        final ActivityInfo ai; final String nombre, id;
        App(ActivityInfo ai, String nombre) { this.ai = ai; this.nombre = nombre; this.id = Iconos.id(ai); }
    }

    private final ExecutorService hilos = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<App> todas = new ArrayList<>();
    private final List<App> vistas = new ArrayList<>();
    private final Map<String, App> porId = new HashMap<>();
    private final Set<String> puestos = new HashSet<>();
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(36 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
    };

    private SharedPreferences pref;
    private ShortcutManager accesos;
    private volatile Iconos iconos;
    private volatile boolean recortado;
    private String buscado = "";
    private int pedidos;

    private final Adaptador adaptador = new Adaptador();
    private TextView estilo, vacio;
    private View aviso;

    private final BroadcastReceiver listo = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            pedidos++;
            aviso.setVisibility(View.GONE);
            String nombre = i.getStringExtra("nombre");
            Toast.makeText(Principal.this, nombre + " ya está en tu inicio", Toast.LENGTH_SHORT).show();
            verPuestos();
        }
    };

    // ---------- arranque ----------

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        pref = getSharedPreferences("telarana", MODE_PRIVATE);
        accesos = getSystemService(ShortcutManager.class);
        recortado = pref.getBoolean("recortado", false);
        setContentView(pantalla());
        pieza(getIntent());
        if (Huella.guarda(this, getIntent())) Mordida.muestra(getApplicationContext(), false);   // se ve de una vez si quedó en su lugar
        registerReceiver(listo, new IntentFilter(PUESTO), Context.RECEIVER_NOT_EXPORTED);
        hilos.execute(new Runnable() {
            @Override public void run() { cargar(); }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        verPuestos();
    }

    @Override protected void onDestroy() {
        unregisterReceiver(listo);
        ui.removeCallbacksAndMessages(null);
        hilos.shutdownNow();
        super.onDestroy();
    }

    /** El tema en el inicio de fábrica, pieza por pieza y en orden: HyperOS las va acomodando en el primer hueco. */
    private static final Class<?>[] PIEZAS = {Reloj.class, Cuadro.class, Apps.class, Cuadro.C42.class, Cuadro.C42.class, Cuadro.C23.class, Apps.class, Cuadro.C21.class, Cuadro.C41.class, Cuadro.C42.class, Apps.Carpetas.class};
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); pieza(i); }
    /** Un ícono de cromo suelto, para la barra de abajo: adb shell am start -f 0x10008000 -n mx.jozet.telarana/.Principal --es suelta com.android.chrome */
    private void suelta(String p) {
        Intent i = p == null ? null : Apps.abre(this, p); if (i == null) return;
        // HyperOS pone una placa blanca detrás de lo transparente: va sobre negro y a sangre, que él lo recorte.
        Bitmap lleno = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888); lleno.eraseColor(0xFF0E0F11); new android.graphics.Canvas(lleno).drawBitmap(Apps.icono(this, p, 288), 0, 0, null);
        ShortcutInfo s = new ShortcutInfo.Builder(this, "cromo-" + p).setShortLabel(Apps.nombre(this, p)).setIcon(Icon.createWithBitmap(lleno)).setIntent(i.setAction(Intent.ACTION_MAIN)).build();
        getWindow().getDecorView().postDelayed(() -> { if (!accesos.updateShortcuts(java.util.Collections.singletonList(s)) || accesos.getPinnedShortcuts().stream().noneMatch(x -> x.getId().equals(s.getId()))) accesos.requestPinShortcut(s, null); }, 400);
    }
    private void pieza(Intent i) {   // adb shell am start -n mx.jozet.telarana/.Principal --ei pieza 0
        suelta(i.getStringExtra("suelta"));
        int k = i.getIntExtra("pieza", -1);
        if (k >= 0 && k < PIEZAS.length) getWindow().getDecorView().postDelayed(() -> getSystemService(android.appwidget.AppWidgetManager.class).requestPinAppWidget(new android.content.ComponentName(this, PIEZAS[k]), null, null), 400);
    }

    private void cargar() {
        iconos = new Iconos(getApplicationContext(), pref);
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final List<App> l = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(0))) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            CharSequence n = r.loadLabel(pm);
            l.add(new App(r.activityInfo, TextUtils.isEmpty(n) ? r.activityInfo.packageName : n.toString().trim()));
        }
        final Collator orden = Collator.getInstance();
        Collections.sort(l, new Comparator<App>() {
            @Override public int compare(App a, App b) { return orden.compare(a.nombre, b.nombre); }
        });
        ui.post(new Runnable() {
            @Override public void run() {
                todas.clear(); todas.addAll(l);
                porId.clear(); for (App a : l) porId.put(a.id, a);
                filtrar();
            }
        });
    }

    private void verPuestos() {
        puestos.clear();
        try {
            for (ShortcutInfo s : accesos.getPinnedShortcuts()) puestos.add(s.getId());
        } catch (IllegalStateException e) {
            // Celular bloqueado: se revisa otra vez al volver
        }
        adaptador.notifyDataSetChanged();
    }

    private void filtrar() {
        String q = llano(buscado);
        vistas.clear();
        for (App a : todas) if (q.isEmpty() || llano(a.nombre).contains(q)) vistas.add(a);
        vacio.setText(todas.isEmpty() ? "Leyendo tus apps…" : "No encontré ninguna app con ese nombre.");
        vacio.setVisibility(vistas.isEmpty() ? View.VISIBLE : View.GONE);
        adaptador.notifyDataSetChanged();
    }

    private static String llano(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    // ---------- poner en el inicio ----------

    private void poner(final App a) {
        if (iconos == null) return;
        if (!accesos.isRequestPinShortcutSupported()) {
            Toast.makeText(this, "Tu pantalla de inicio no acepta accesos directos", Toast.LENGTH_LONG).show();
            return;
        }
        final int turno = ++pedidos;
        hilos.execute(new Runnable() {
            @Override public void run() {
                final ShortcutInfo s = acceso(a);
                ui.post(new Runnable() {
                    @Override public void run() { pedir(a, s, turno); }
                });
            }
        });
    }

    private void pedir(App a, ShortcutInfo s, final int turno) {
        Intent r = new Intent(PUESTO).setPackage(getPackageName()).putExtra("nombre", a.nombre);
        PendingIntent p = PendingIntent.getBroadcast(this, a.id.hashCode(), r,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (!accesos.requestPinShortcut(s, p.getIntentSender())) { aviso.setVisibility(View.VISIBLE); return; }
        } catch (IllegalStateException | IllegalArgumentException e) {
            android.util.Log.w("Telarana", "requestPinShortcut", e);
            aviso.setVisibility(View.VISIBLE);
            return;
        }
        ui.postDelayed(new Runnable() {
            @Override public void run() { if (turno == pedidos) aviso.setVisibility(View.VISIBLE); }
        }, 4000);
    }

    private ShortcutInfo acceso(App a) {
        Bitmap b = iconos.crear(a.ai, recortado);
        Intent abrir = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(a.ai.packageName, a.ai.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return new ShortcutInfo.Builder(this, a.id).setShortLabel(a.nombre).setLongLabel(a.nombre)
                .setIcon(recortado ? Icon.createWithAdaptiveBitmap(b) : Icon.createWithBitmap(b)).setIntent(abrir).build();
    }

    /** Vuelve a dibujar los que ya están en el inicio. Con id = null, todos. */
    private void redibujar(final String id) {
        cache.evictAll();
        adaptador.notifyDataSetChanged();
        final List<App> l = new ArrayList<>();
        for (String p : puestos) if ((id == null || id.equals(p)) && porId.containsKey(p)) l.add(porId.get(p));
        hilos.execute(new Runnable() {
            @Override public void run() {
                for (App a : l) {
                    try {
                        accesos.updateShortcuts(Collections.singletonList(acceso(a)));
                    } catch (IllegalStateException | IllegalArgumentException e) {
                        android.util.Log.w("Telarana", "updateShortcuts", e);
                    }
                }
            }
        });
    }

    private void abrirPermiso() {
        aviso.setVisibility(View.GONE);
        Intent mi = new Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", getPackageName());
        Intent normal = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null));
        for (Intent i : new Intent[] {mi, normal}) {
            try {
                startActivity(i);
                return;
            } catch (RuntimeException e) {
                // Esa pantalla no existe en este sistema: se prueba la otra
            }
        }
    }

    // ---------- escoger dibujo ----------

    private void escoger(final App a) {
        if (iconos == null) return;
        final List<String> nombres = new ArrayList<>(Iconos.DIBUJOS.keySet());
        final GridView g = new GridView(this);
        g.setColumnWidth(dp(60)); g.setNumColumns(GridView.AUTO_FIT); g.setStretchMode(GridView.STRETCH_SPACING_UNIFORM);
        g.setVerticalSpacing(dp(10)); g.setPadding(dp(16), dp(14), dp(16), dp(6)); g.setClipToPadding(false);
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return nombres.size(); }
            @Override public Object getItem(int i) { return nombres.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup padre) {
                final ImageView img = v == null ? new ImageView(Principal.this) : (ImageView) v;
                img.setLayoutParams(new GridView.LayoutParams(dp(56), dp(56)));
                final String n = nombres.get(i), k = "muestra:" + n;
                img.setContentDescription(n); img.setTag(k); img.setImageBitmap(cache.get(k));
                if (cache.get(k) == null) {
                    hilos.execute(new Runnable() {
                        @Override public void run() {
                            final Bitmap b = Bitmap.createScaledBitmap(iconos.muestra(n), 192, 192, true);
                            cache.put(k, b);
                            ui.post(new Runnable() {
                                @Override public void run() { if (k.equals(img.getTag())) img.setImageBitmap(b); }
                            });
                        }
                    });
                }
                return img;
            }
        });
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(a.nombre).setView(g)
                .setNeutralButton("Automático", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface x, int y) { guardar(a, null); }
                })
                .setNegativeButton("Su propio logo", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface x, int y) { guardar(a, Iconos.DE_LA_APP); }
                })
                .setPositiveButton("Cerrar", null).create();
        g.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int i, long l) { guardar(a, nombres.get(i)); d.dismiss(); }
        });
        d.show();
        if (d.getWindow() != null) {
            GradientDrawable f = caja(PANEL, LINEA, 26);
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(f, dp(18)));
        }
    }

    private void guardar(App a, String dibujo) {
        SharedPreferences.Editor e = pref.edit();
        if (dibujo == null) e.remove(Iconos.clave(a.ai)); else e.putString(Iconos.clave(a.ai), dibujo);
        e.apply();
        redibujar(a.id);
    }

    // ---------- pantalla ----------

    private View pantalla() {
        final LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(0xFF08080A);

        TextView titulo = texto("Telaraña", 28, CLARO);
        titulo.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titulo.setPadding(dp(22), dp(18), dp(22), 0);
        col.addView(titulo);
        TextView sub = texto("Toca una app para poner su ícono en tu inicio. Déjala presionada para cambiarle el dibujo.", 14, GRIS);
        sub.setPadding(dp(22), dp(4), dp(22), dp(14));
        col.addView(sub);

        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(dp(18), 0, dp(18), dp(10));
        EditText buscar = new EditText(this);
        buscar.setHint("Buscar app"); buscar.setSingleLine(true); buscar.setTextSize(15);
        buscar.setTextColor(CLARO); buscar.setHintTextColor(GRIS);
        buscar.setBackground(caja(PANEL, LINEA, 22)); buscar.setPadding(dp(18), 0, dp(18), 0);
        buscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { buscado = s.toString(); filtrar(); }
        });
        fila.addView(buscar, new LinearLayout.LayoutParams(0, dp(46), 1));
        estilo = boton("");
        ponerEstilo();
        estilo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                recortado = !recortado;
                pref.edit().putBoolean("recortado", recortado).apply();
                ponerEstilo();
                redibujar(null);
            }
        });
        LinearLayout.LayoutParams pe = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
        pe.setMarginStart(dp(10));
        fila.addView(estilo, pe);
        col.addView(fila);

        final TextView fijo = boton(Fijo.prendido(this) ? "Tema fijo: sí" : "Tema fijo: no");
        LinearLayout.LayoutParams pf = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)); pf.topMargin = dp(10);
        fijo.setOnClickListener(v -> {
            boolean si = !Fijo.prendido(this);
            if (si && !Settings.canDrawOverlays(this)) { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); return; }
            Fijo.prende(this, si);
            fijo.setText(si ? "Tema fijo: sí" : "Tema fijo: no");
        });
        col.addView(fijo, pf);

        final TextView pila = boton(Pila.prendida(this) ? "Araña en la pila: sí" : "Araña en la pila: no");
        pila.setOnClickListener(v -> {
            boolean si = !Pila.prendida(this);
            if (si && !Settings.canDrawOverlays(this)) { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); return; }
            Pila.prende(this, si);
            pila.setText(si ? "Araña en la pila: sí" : "Araña en la pila: no");
        });
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)); pp.topMargin = dp(10);
        col.addView(pila, pp);

        final TextView muerde = boton(Mordida.prendida(this) ? "Mordida en la huella: sí" : "Mordida en la huella: no");
        muerde.setOnClickListener(v -> {
            boolean si = !Mordida.prendida(this); pref.edit().putBoolean("mordida", si).apply();
            muerde.setText(si ? "Mordida en la huella: sí" : "Mordida en la huella: no");
            if (si) Mordida.muestra(getApplicationContext(), true);            // de una vez se ve cómo queda
        });
        LinearLayout.LayoutParams pm = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)); pm.topMargin = dp(10);
        col.addView(muerde, pm);

        final TextView velo = boton(Velo.prendido(this) ? "Desenfoque al cambiar de página: sí" : "Desenfoque al cambiar de página: no");
        velo.setOnClickListener(v -> {
            boolean si = !Velo.prendido(this); pref.edit().putBoolean("desenfoque", si).apply();
            velo.setText(si ? "Desenfoque al cambiar de página: sí" : "Desenfoque al cambiar de página: no");
            if (si) android.widget.Toast.makeText(this, "Se ve bonito, pero el cambio de página se siente más lento.", android.widget.Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams pq = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)); pq.topMargin = dp(10);
        col.addView(velo, pq);

        final android.appwidget.AppWidgetManager am = getSystemService(android.appwidget.AppWidgetManager.class);
        final android.content.ComponentName nada = new android.content.ComponentName(this, Vacio.class);
        TextView pagina = boton("Poner página vacía en el inicio de POCO");
        pagina.setOnClickListener(v -> am.requestPinAppWidget(nada, null, null));
        LinearLayout.LayoutParams pv = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)); pv.topMargin = dp(10);
        col.addView(pagina, pv);

        vacio = texto("Leyendo tus apps…", 15, GRIS);
        vacio.setPadding(dp(22), dp(24), dp(22), 0);
        col.addView(vacio);

        GridView rejilla = new GridView(this);
        rejilla.setColumnWidth(dp(78)); rejilla.setNumColumns(GridView.AUTO_FIT);
        rejilla.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        rejilla.setVerticalSpacing(dp(12)); rejilla.setPadding(dp(12), dp(8), dp(12), dp(24)); rejilla.setClipToPadding(false);
        rejilla.setAdapter(adaptador);
        rejilla.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int i, long l) { poner(vistas.get(i)); }
        });
        rejilla.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int i, long l) { escoger(vistas.get(i)); return true; }
        });
        col.addView(rejilla, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout av = new LinearLayout(this);
        av.setOrientation(LinearLayout.VERTICAL);
        av.setBackground(caja(PANEL, LINEA, 22)); av.setPadding(dp(18), dp(14), dp(18), dp(14));
        av.addView(texto("¿No salió en tu inicio? HyperOS pide que le permitas a Telaraña \"Accesos directos en la pantalla de inicio\".", 14, CLARO));
        TextView dar = boton("Abrir permisos");
        dar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { abrirPermiso(); }
        });
        LinearLayout.LayoutParams pd = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        pd.topMargin = dp(10);
        av.addView(dar, pd);
        av.setVisibility(View.GONE);
        aviso = av;
        LinearLayout.LayoutParams pa = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pa.setMargins(dp(16), 0, dp(16), dp(14));
        col.addView(av, pa);

        col.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets w) {
                Insets b = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return WindowInsets.CONSUMED;
            }
        });
        getWindow().setDecorFitsSystemWindows(false);
        return col;
    }

    private void ponerEstilo() { estilo.setText(recortado ? "Estilo: del sistema" : "Estilo: vidrio"); }

    private TextView texto(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    private TextView boton(String s) {
        TextView t = texto(s, 14, CLARO);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(16), 0, dp(16), 0);
        t.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33FFFFFF), caja(PANEL, LINEA, 22), caja(Color.WHITE, 0, 22)));
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private GradientDrawable caja(int fondo, int linea, int radio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fondo); g.setCornerRadius(dp(radio));
        if (linea != 0) g.setStroke(Math.max(1, dp(1)), linea);
        return g;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private final class Celda {
        final LinearLayout raiz; final ImageView img; final TextView nombre; String clave;
        Celda() {
            raiz = new LinearLayout(Principal.this);
            raiz.setOrientation(LinearLayout.VERTICAL); raiz.setGravity(Gravity.CENTER_HORIZONTAL);
            raiz.setPadding(dp(2), dp(6), dp(2), dp(6));
            img = new ImageView(Principal.this);
            raiz.addView(img, new LinearLayout.LayoutParams(dp(62), dp(62)));
            nombre = texto("", 12, CLARO);
            nombre.setMaxLines(1); nombre.setEllipsize(TextUtils.TruncateAt.END); nombre.setGravity(Gravity.CENTER);
            nombre.setPadding(0, dp(6), 0, 0);
            raiz.addView(nombre, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private final class Adaptador extends BaseAdapter {
        @Override public int getCount() { return vistas.size(); }
        @Override public Object getItem(int i) { return vistas.get(i); }
        @Override public long getItemId(int i) { return vistas.get(i).id.hashCode(); }

        @Override public View getView(int i, View v, ViewGroup padre) {
            final Celda c = v == null ? new Celda() : (Celda) v.getTag();
            if (v == null) c.raiz.setTag(c);
            final App a = vistas.get(i);
            final boolean r = recortado, puesta = puestos.contains(a.id);
            final String k = (r ? "r:" : "v:") + a.id;
            c.clave = k;
            c.nombre.setText(puesta ? "✓ " + a.nombre : a.nombre);
            c.nombre.setTextColor(puesta ? CLARO : GRIS);
            c.raiz.setContentDescription(puesta ? a.nombre + ", ya está en tu inicio" : "Poner " + a.nombre + " en el inicio");
            Bitmap b = cache.get(k);
            mostrar(c, b, r);
            if (b == null && iconos != null) {
                hilos.execute(new Runnable() {
                    @Override public void run() {
                        if (!k.equals(c.clave)) return;   // ya se deslizó: no gastar en algo que no se ve
                        int lado = r ? 288 : 208;
                        final Bitmap n = Bitmap.createScaledBitmap(iconos.crear(a.ai, r), lado, lado, true);
                        cache.put(k, n);
                        ui.post(new Runnable() {
                            @Override public void run() { if (k.equals(c.clave)) mostrar(c, n, r); }
                        });
                    }
                });
            }
            return c.raiz;
        }

        private void mostrar(Celda c, Bitmap b, boolean r) {
            if (b == null) c.img.setImageDrawable(null);
            else if (r) c.img.setImageDrawable(new AdaptiveIconDrawable(new BitmapDrawable(getResources(), b), null));
            else c.img.setImageBitmap(b);
        }
    }
}
