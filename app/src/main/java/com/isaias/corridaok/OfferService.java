package com.isaias.corridaok;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Lê o texto da tela do app Uber Motorista / 99 Motorista, identifica uma oferta de corrida
 * e mostra um cartão colorido por cima da tela com a avaliação.
 */
public class OfferService extends AccessibilityService {

    static OfferService instance;
    /** Último texto visto nos apps alvo (para diagnóstico). */
    public static volatile String lastDump = "";

    static final int GREEN = 0xFF2E9E4F, YELLOW = 0xFFE0A100, RED = 0xFFD64545;

    private WindowManager wm;
    private View overlay;
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private boolean ttsReady;
    private String lastKey;
    private long shownAt, lastScan, lastDumpAt;
    private Prefs prefs;

    private final Runnable hideRun = new Runnable() {
        @Override public void run() { hide(false); }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        prefs = new Prefs(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    tts.setLanguage(new Locale("pt", "BR"));
                    ttsReady = true;
                }
            }
        });
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        instance = null;
        hide(true);
        return super.onUnbind(intent);
    }

    @Override public void onInterrupt() { }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getPackageName() == null || prefs == null) return;
        String pkg = e.getPackageName().toString();
        String app = appFor(pkg);
        if (app == null) return;

        long now = System.currentTimeMillis();
        if (now - lastScan < 250) return;
        lastScan = now;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        StringBuilder sb = new StringBuilder();
        collect(root, sb, 0);
        root.recycle();
        String text = sb.toString();

        if (now - lastDumpAt > 500) {
            lastDump = app + "\n" + text.replace(" | ", "\n");
            lastDumpAt = now;
        }

        OfferParser.Offer o = OfferParser.parse(text);
        if (o == null) {
            if (overlay != null && now - shownAt > 2000) { hide(true); }
            return;
        }
        String key = o.key();
        if (key.equals(lastKey)) return; // mesma oferta, não repete
        lastKey = key;
        Evaluator.Result r = Evaluator.evaluate(o, prefs.config());
        prefs.addHistory(app, o, r);
        show(o, r);
    }

    private String appFor(String pkg) {
        if (pkg.equals("com.ubercab.driver") && prefs.getB("appUber", true)) return "Uber";
        if ((pkg.equals("com.app99.driver") || pkg.equals("com.taxis99.driver")
                || pkg.startsWith("com.app99")) && prefs.getB("app99", true)) return "99";
        return null;
    }

    private void collect(AccessibilityNodeInfo n, StringBuilder sb, int depth) {
        if (n == null || depth > 40) return;
        CharSequence t = n.getText();
        if (t == null || t.length() == 0) t = n.getContentDescription();
        if (t != null && t.length() > 0) sb.append(t).append(" | ");
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null) {
                collect(c, sb, depth + 1);
                c.recycle();
            }
        }
    }

    // ------------------------------------------------------------------ cartão

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private int col(int s) { return s == Evaluator.GREEN ? GREEN : (s == Evaluator.YELLOW ? YELLOW : RED); }

    private static String f2(double v) { return String.format(new Locale("pt", "BR"), "%.2f", v); }

    private static String dur(double min) {
        int m = (int) Math.round(min);
        return (m / 60) + "h" + String.format(Locale.US, "%02d", m % 60) + "m";
    }

    private View column(String label, String value, int color) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(11);
        l.setTextColor(0xFF555555);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(21);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(color);
        c.addView(l);
        c.addView(v);
        return c;
    }

    void show(OfferParser.Offer o, Evaluator.Result r) {
        hide(false);
        int vc = col(r.overall);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(5), vc);
        root.setBackground(bg);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(column("$/Km", f2(r.perKm), col(r.sKm)));
        row.addView(column("$/Hora", f2(r.perHour), col(r.sHour)));
        row.addView(column("$/Min", f2(r.perMin), col(r.sMin)));
        row.addView(column("Lucro", f2(r.profit), col(r.sProfit)));
        root.addView(row);

        StringBuilder info = new StringBuilder();
        info.append(dur(o.totalMin())).append(" · ")
                .append(String.format(new Locale("pt", "BR"), "%.1f", o.totalKm())).append("km");
        if (o.rating > 0) info.append(" · ★").append(f2(o.rating));
        TextView t1 = new TextView(this);
        t1.setText(info.toString());
        t1.setTextSize(14);
        t1.setTextColor(0xFF222222);
        root.addView(t1);

        TextView t2 = new TextView(this);
        String verdict = Evaluator.label(r.overall);
        if (!r.reason.isEmpty()) verdict += " — " + r.reason;
        t2.setText(verdict);
        t2.setTextSize(15);
        t2.setTypeface(Typeface.DEFAULT_BOLD);
        t2.setTextColor(vc);
        root.addView(t2);

        int pos = prefs.getI("position", 0); // 0 topo, 1 meio, 2 baixo
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = pos == 1 ? Gravity.CENTER_VERTICAL : (pos == 2 ? Gravity.BOTTOM : Gravity.TOP);
        lp.y = pos == 1 ? 0 : dp(pos == 2 ? 120 : 60);
        lp.horizontalMargin = 0.03f;

        try {
            wm.addView(root, lp);
            overlay = root;
            shownAt = System.currentTimeMillis();
            int secs = (int) prefs.getD("showSecs", 8);
            h.postDelayed(hideRun, Math.max(2, secs) * 1000L);
        } catch (Exception ex) {
            overlay = null;
        }

        if (prefs.getB("voice", false) && ttsReady) {
            String say = (r.overall == Evaluator.GREEN ? "Corrida boa. " : (r.overall == Evaluator.YELLOW ? "Corrida média. " : "Corrida ruim. "))
                    + f2(r.perKm).replace(".", ",") + " reais por quilômetro.";
            tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "offer");
        }
    }

    void hide(boolean resetKey) {
        h.removeCallbacks(hideRun);
        if (overlay != null) {
            try { wm.removeView(overlay); } catch (Exception ignored) { }
            overlay = null;
        }
        if (resetKey) lastKey = null;
    }

    /** Cartão de teste, chamado pela tela principal. */
    public void showTest() {
        OfferParser.Offer o = OfferParser.parse(
                "R$ 17,00 | 4,92 ★ | 8 min (3,2 km) | Viagem de 24 min (12 km) | Aceitar");
        Evaluator.Result r = Evaluator.evaluate(o, prefs.config());
        show(o, r);
    }

    @Override
    public void onDestroy() {
        instance = null;
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
