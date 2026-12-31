package mx.jozet.telarana;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Escoge qué imagen va en un cuadro del inicio. Las fotos llegan por el selector de Android, sin pedir permiso a la galería. */
public final class Elegir extends Activity {
    private final List<String> lista = new ArrayList<>();
    private int id;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        if (id == 0) { finish(); return; }
        float d = getResources().getDisplayMetrics().density; int m = Math.round(16 * d);
        LinearLayout raiz = new LinearLayout(this); raiz.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this); t.setText("¿Qué va en este cuadro?"); t.setTextSize(24); t.setTextColor(0xFFF2F3F5); t.setPadding(m, m, m, m); raiz.addView(t);
        TextView f = new TextView(this); f.setText("Escoger una foto de tu galería"); f.setTextSize(16); f.setTextColor(0xFF0B0B0C); f.setGravity(Gravity.CENTER); f.setBackgroundResource(R.drawable.boton);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.round(52 * d)); p.setMargins(m, 0, m, m); raiz.addView(f, p);
        f.setOnClickListener(x -> startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), 1));
        GridView g = new GridView(this); g.setNumColumns(2); g.setVerticalSpacing(m); g.setHorizontalSpacing(m); g.setPadding(m, 0, m, m); g.setClipToPadding(false); g.setSelector(new ColorDrawable(0x22FFFFFF)); raiz.addView(g, new LinearLayout.LayoutParams(-1, 0, 1));
        for (String n : Cuadro.MIOS) lista.add("res:" + n);
        File[] fs = Cuadro.carpeta(this).listFiles(); if (fs != null) { Arrays.sort(fs); for (File x : fs) if (!x.getName().endsWith(".txt")) lista.add("foto:" + x.getName()); }
        g.setAdapter(new BaseAdapter() {
            public int getCount() { return lista.size(); } public Object getItem(int i) { return lista.get(i); } public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup padre) {
                ImageView im = v != null ? (ImageView) v : new ImageView(Elegir.this);
                im.setLayoutParams(new GridView.LayoutParams(-1, Math.round(150 * d))); im.setScaleType(ImageView.ScaleType.CENTER_CROP); im.setBackgroundColor(0xFF16171B);
                im.setImageBitmap(Cuadro.lee(Elegir.this, lista.get(i), 320)); String n = lista.get(i); im.setContentDescription(n.substring(n.indexOf(':') + 1).replaceAll("^p_|\\.\\w+$", "")); return im;
            }
        });
        g.setOnItemClickListener((a, v, i, l) -> usa(lista.get(i)));
        raiz.setOnApplyWindowInsetsListener((v, w) -> { Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(i.left, i.top, i.right, i.bottom); return WindowInsets.CONSUMED; });
        setContentView(raiz);
    }

    private void usa(String que) {
        Cuadro.notas(this).edit().putString("c" + id, que).commit();
        Cuadro.pinta(this, AppWidgetManager.getInstance(this), id);
        finish();
    }

    @Override protected void onActivityResult(int r, int ok, Intent i) {
        Uri u = ok == RESULT_OK && i != null ? i.getData() : null;
        if (u == null) return;
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), u), (dec, info, src) -> {
                int l = Math.max(info.getSize().getWidth(), info.getSize().getHeight()); dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); if (l > 1800) dec.setTargetSize(Math.max(1, info.getSize().getWidth() * 1800 / l), Math.max(1, info.getSize().getHeight() * 1800 / l)); });
            String n = "foto-" + System.currentTimeMillis() + ".jpg";
            try (FileOutputStream o = new FileOutputStream(new File(Cuadro.carpeta(this), n))) { if (!b.compress(Bitmap.CompressFormat.JPEG, 92, o)) throw new java.io.IOException("no se guardó"); }
            usa("foto:" + n);
        } catch (Exception e) { Toast.makeText(this, "No pude abrir esa foto. Prueba con otra.", Toast.LENGTH_LONG).show(); }
    }
}
