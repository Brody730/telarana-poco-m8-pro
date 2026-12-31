package mx.jozet.telarana;

import android.app.Activity;
import android.app.WallpaperManager;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/** Pone files/fondos/inicio.png como fondo del inicio, sin tocar el del bloqueo. Siempre pide un toque para confirmar. */
public final class FondoInicio extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        File f = new File(getExternalFilesDir("fondos"), "inicio.png");
        if (!f.exists()) { Toast.makeText(this, "No hay fondo guardado.", Toast.LENGTH_LONG).show(); finish(); return; }
        float d = getResources().getDisplayMetrics().density;
        FrameLayout raiz = new FrameLayout(this);
        ImageView im = new ImageView(this); im.setScaleType(ImageView.ScaleType.CENTER_CROP); im.setImageBitmap(BitmapFactory.decodeFile(f.getPath())); raiz.addView(im, new FrameLayout.LayoutParams(-1, -1));
        TextView t = new TextView(this); t.setText("Poner sólo en el inicio"); t.setTextSize(17); t.setTextColor(0xFF0B0B0C); t.setGravity(Gravity.CENTER); t.setBackgroundResource(R.drawable.boton);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, Math.round(54 * d), Gravity.BOTTOM); p.setMargins(Math.round(28 * d), 0, Math.round(28 * d), Math.round(72 * d)); raiz.addView(t, p);
        t.setOnClickListener(v -> {
            t.setEnabled(false); t.setText("Poniendo…");
            new Thread(() -> {
                String r;
                try (InputStream i = new FileInputStream(f)) { WallpaperManager.getInstance(this).setStream(i, null, true, WallpaperManager.FLAG_SYSTEM); r = "Listo, el bloqueo quedó igual."; }
                catch (Exception e) { r = "No se pudo: " + e.getMessage(); }
                String m = r; runOnUiThread(() -> { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); finish(); });
            }).start();
        });
        setContentView(raiz);
        getWindow().getInsetsController().hide(android.view.WindowInsets.Type.statusBars());   // vista previa a pantalla completa
    }
}
