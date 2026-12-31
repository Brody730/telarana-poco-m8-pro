package mx.jozet.telarana;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lo que se ve del cajón: buscador arriba y todas las apps en cromo. Lo usan la cortina de {@link Cajon} y la pantalla que la releva. */
final class Panel extends LinearLayout {
    interface Dueno { void sale(Intent i); void cierra(); }
    private static final class App { final String nombre, llano; final ComponentName cual; App(String n, ComponentName c) { nombre = n; cual = c; llano = llano(n); } @Override public boolean equals(Object o) { return o instanceof App && ((App) o).nombre.equals(nombre) && ((App) o).cual.equals(cual); } @Override public int hashCode() { return cual.hashCode(); } }
    private static final LruCache<String, Bitmap> ICONOS = new LruCache<String, Bitmap>(32 * 1024) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; } };
    private static final ExecutorService HILOS = Executors.newFixedThreadPool(3);
    private static List<App> todas = new ArrayList<>();
    private static Bitmap fondo;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final float d; private final int ico;
    private List<App> vistas = new ArrayList<>();
    final EditText busca; private final GridView rejilla; private final TextView nada; private float y0;

    static String llano(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT); }

    /** Primero las que empiezan así, luego las que tienen una palabra que empieza así, luego las que lo contienen. */
    static int orden(String nombre, String q) { if (nombre.startsWith(q)) return 0; if (!nombre.contains(q)) return -1; return nombre.contains(" " + q) ? 1 : 2; }

    Panel(Context c, Dueno yo) {
        super(c); setOrientation(VERTICAL); d = getResources().getDisplayMetrics().density; int m = Math.round(16 * d); ico = Math.round(58 * d);
        setBackground(new BitmapDrawable(getResources(), fondo(c)));
        busca = new EditText(c); busca.setHint("Buscar app"); busca.setSingleLine(); busca.setTextSize(18); busca.setTextColor(0xFFF2F3F5); busca.setHintTextColor(0xFF9A9CA5); busca.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); busca.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        GradientDrawable f = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xE62A2C33, 0xE6141519}); f.setCornerRadius(27 * d); f.setStroke(Math.max(1, Math.round(d)), 0x40FFFFFF); busca.setBackground(f); busca.setPadding(m + m / 2, 0, m, 0);
        LayoutParams p = new LayoutParams(-1, Math.round(54 * d)); p.setMargins(m, m, m, m); addView(busca, p);
        nada = new TextView(c); nada.setText("No tienes ninguna app con ese nombre."); nada.setTextColor(0xFF9A9CA5); nada.setTextSize(15); nada.setGravity(Gravity.CENTER); nada.setPadding(m, m, m, m); nada.setVisibility(GONE); addView(nada);
        rejilla = new GridView(c); rejilla.setNumColumns(4); rejilla.setVerticalSpacing(m); rejilla.setPadding(m / 2, 0, m / 2, m); rejilla.setClipToPadding(false); rejilla.setSelector(new ColorDrawable(Color.TRANSPARENT)); rejilla.setVerticalScrollBarEnabled(false); rejilla.setAdapter(tabla); addView(rejilla, new LayoutParams(-1, 0, 1));
        rejilla.setOnItemClickListener((a, v, i, x) -> yo.sale(abre(vistas.get(i))));
        rejilla.setOnItemLongClickListener((a, v, i, x) -> { yo.sale(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", vistas.get(i).cual.getPackageName(), null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; });
        rejilla.setOnTouchListener((v, e) -> {               // jalar hacia abajo desde arriba lo cierra
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) y0 = rejilla.canScrollVertically(-1) ? Float.MAX_VALUE : e.getRawY();
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && e.getRawY() - y0 > 90 * d) { y0 = Float.MAX_VALUE; yo.cierra(); }
            return false;
        });
        busca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int n, int k) { } public void onTextChanged(CharSequence s, int a, int n, int k) { }
            public void afterTextChanged(Editable s) { filtra(); rejilla.setSelection(0); }
        });
        busca.setOnEditorActionListener((v, a, e) -> { if (!vistas.isEmpty() && busca.length() > 0) yo.sale(abre(vistas.get(0))); return true; });
        setOnApplyWindowInsetsListener((v, z) -> { Insets i = z.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(i.left, i.top, i.right, i.bottom); return WindowInsets.CONSUMED; });
        filtra(); refresca();
    }

    /** Vuelve a leer las apps; sólo repinta si cambió algo o si aún no había nada. */
    void refresca() { Context app = getContext().getApplicationContext(); HILOS.execute(() -> { List<App> n = lee(app); h.post(() -> { if (n.equals(todas) && !vistas.isEmpty()) return; todas = n; filtra(); }); }); }


    Parcelable lugar() { return rejilla.onSaveInstanceState(); }
    void lugar(Parcelable p) { if (p != null) rejilla.onRestoreInstanceState(p); }

    private static Intent abre(App a) { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.cual).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); }

    private static List<App> lee(Context c) {
        PackageManager pm = c.getPackageManager(); List<App> r = new ArrayList<>();
        for (ResolveInfo i : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) r.add(new App(String.valueOf(i.loadLabel(pm)).trim(), new ComponentName(i.activityInfo.packageName, i.activityInfo.name)));
        Collator k = Collator.getInstance(new Locale("es", "MX")); Collections.sort(r, (x, y) -> k.compare(x.nombre, y.nombre)); return r;
    }

    private void filtra() {
        String q = llano(busca.getText().toString().trim()); List<App> r = new ArrayList<>();
        if (q.isEmpty()) r.addAll(todas); else for (int k = 0; k < 3; k++) for (App a : todas) if (orden(a.llano, q) == k) r.add(a);
        vistas = r; tabla.notifyDataSetChanged(); nada.setVisibility(r.isEmpty() && !todas.isEmpty() ? VISIBLE : GONE);
    }

    /** El fondo del inicio, oscurecido; opaco para que no se cuele nada de lo que hay atrás. */
    private static Bitmap fondo(Context c) {
        if (fondo != null) return fondo;
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2; o.inMutable = true; o.inScaled = false;
        Bitmap b = BitmapFactory.decodeFile(new File(c.getExternalFilesDir("fondos"), "inicio.png").getPath(), o);
        if (b == null) { b = Bitmap.createBitmap(8, 16, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF0B0B0C); }
        b.setHasAlpha(false); new Canvas(b).drawColor(0x80000000); return fondo = b;
    }

    private final BaseAdapter tabla = new BaseAdapter() {
        public int getCount() { return vistas.size(); } public Object getItem(int i) { return vistas.get(i); } public long getItemId(int i) { return i; }
        public View getView(int i, View v, ViewGroup p) {
            LinearLayout q = (LinearLayout) v; Context c = getContext();
            if (q == null) {
                q = new LinearLayout(c); q.setOrientation(VERTICAL); q.setGravity(Gravity.CENTER_HORIZONTAL); q.setLayoutParams(new GridView.LayoutParams(-1, Math.round(84 * d)));
                q.addView(new ImageView(c), new LayoutParams(ico, ico)); TextView t = new TextView(c); t.setTextColor(0xFFF2F3F5); t.setTextSize(12); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER); t.setPadding(Math.round(3 * d), Math.round(5 * d), Math.round(3 * d), 0); q.addView(t, new LayoutParams(-1, -2));
            }
            App a = vistas.get(i); ImageView im = (ImageView) q.getChildAt(0); String k = a.cual.getPackageName(); ((TextView) q.getChildAt(1)).setText(a.nombre); im.setTag(k);
            Bitmap b = ICONOS.get(k); im.setImageBitmap(b);
            if (b == null) HILOS.execute(() -> { Bitmap n = Apps.icono(c.getApplicationContext(), k, ico); ICONOS.put(k, n); h.post(() -> { if (k.equals(im.getTag())) im.setImageBitmap(n); }); });
            return q;
        }
    };
}
