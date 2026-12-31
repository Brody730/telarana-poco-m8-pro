package mx.jozet.telarana;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Carpeta abierta: panel de vidrio oscuro sobre el inicio desenfocado. Tocar afuera la cierra. */
public final class Carpeta extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        List<Apps.Grupo> gs = Apps.grupos(this); int n = getIntent().getIntExtra("cual", -1);
        if (n < 0 || n >= gs.size()) { finish(); return; }
        Apps.Grupo g = gs.get(n); float d = getResources().getDisplayMetrics().density;
        getWindow().setBackgroundDrawable(new ColorDrawable(0x55000000));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); WindowManager.LayoutParams l = getWindow().getAttributes(); l.setBlurBehindRadius(Math.round(24 * d)); getWindow().setAttributes(l);
        FrameLayout raiz = new FrameLayout(this); raiz.setOnClickListener(v -> finish());
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL); panel.setClickable(true);
        GradientDrawable f = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xE62A2C33, 0xE6141519}); f.setCornerRadius(34 * d); f.setStroke(Math.max(1, Math.round(d)), 0x40FFFFFF); panel.setBackground(f);
        int m = Math.round(16 * d); panel.setPadding(m, m, m, m);
        TextView t = new TextView(this); t.setText(g.nombre); t.setTextColor(0xFFF2F3F5); t.setTextSize(21); t.setPadding(m / 2, 0, 0, m); panel.addView(t);
        GridView r = new GridView(this); r.setNumColumns(4); r.setVerticalSpacing(m); r.setSelector(new ColorDrawable(Color.TRANSPARENT)); r.setVerticalScrollBarEnabled(false);
        int ico = Math.round(56 * d), fila = Math.round(80 * d), filas = (g.apps.size() + 3) / 4; panel.addView(r, new LinearLayout.LayoutParams(-1, Math.min(filas, 6) * (fila + m)));
        r.setAdapter(new BaseAdapter() {
            public int getCount() { return g.apps.size(); } public Object getItem(int i) { return g.apps.get(i); } public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup p) {
                LinearLayout c = (LinearLayout) v;
                if (c == null) {
                    c = new LinearLayout(Carpeta.this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setLayoutParams(new GridView.LayoutParams(-1, fila));
                    c.addView(new ImageView(Carpeta.this), new LinearLayout.LayoutParams(ico, ico)); TextView e = new TextView(Carpeta.this); e.setTextColor(0xFFF2F3F5); e.setTextSize(12); e.setSingleLine(); e.setEllipsize(TextUtils.TruncateAt.END); e.setGravity(Gravity.CENTER); e.setPadding(0, m / 3, 0, 0); c.addView(e, new LinearLayout.LayoutParams(-1, -2));
                }
                ((ImageView) c.getChildAt(0)).setImageBitmap(Apps.icono(Carpeta.this, g.apps.get(i), ico)); ((TextView) c.getChildAt(1)).setText(Apps.nombre(Carpeta.this, g.apps.get(i))); return c;
            }
        });
        r.setOnItemClickListener((a, v, i, x) -> { android.content.Intent q = Apps.abre(this, g.apps.get(i)); if (q != null) startActivity(q); finish(); });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER); p.setMargins(m, 0, m, 0); raiz.addView(panel, p);
        setContentView(raiz);
        panel.setAlpha(0); panel.setScaleX(.86f); panel.setScaleY(.86f); panel.animate().alpha(1).scaleX(1).scaleY(1).setDuration(190).setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start();
    }
    @Override protected void onPause() { super.onPause(); if (!isFinishing()) finish(); }
    @Override public void finish() { super.finish(); overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out); }
}
