package com.isaias.corridaok;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    static final int BG = 0xFF070A12, CARD = 0xFF141824, ORANGE = 0xFFFF6A00;

    private Prefs prefs;
    private TextView status;
    private EditText eKm, eHour, eFare, eRating, eCost, eSecs;
    private Spinner spPos;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(32), dp(16), dp(32));
        sv.addView(root);

        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.logo);
        logo.setAdjustViewBounds(true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(220), dp(220));
        llp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        root.addView(logo, llp);

        TextView sub = new TextView(this);
        sub.setText("Lê a oferta do Uber e da 99 e diz se vale a pena.");
        sub.setTextColor(0xFF9AA0B4);
        sub.setGravity(android.view.Gravity.CENTER);
        root.addView(sub);

        // ---- status / ativação
        LinearLayout c1 = card(root);
        status = new TextView(this);
        status.setTextSize(16);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        c1.addView(status);
        c1.addView(button("Abrir configurações de acessibilidade", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        }));
        TextView help = small("Procure por “DriveX” em Apps instalados / Serviços baixados e ative. "
                + "Se aparecer “configuração restrita” (Android 13+): Configurações > Apps > DriveX > ⋮ > "
                + "Permitir configurações restritas, e tente de novo.");
        c1.addView(help);

        // ---- apps
        LinearLayout c2 = card(root);
        c2.addView(heading("Apps monitorados"));
        c2.addView(sw("Uber Motorista", "appUber", true));
        c2.addView(sw("99 Motorista", "app99", true));
        c2.addView(sw("Resumo por voz (fala se é boa ou ruim)", "voice", false));

        // ---- metas
        LinearLayout c3 = card(root);
        c3.addView(heading("Filtros e semáforo"));
        eKm = field(c3, "Meta ganho por km (R$)", prefs.getD("goalKm", 2.50), false);
        eHour = field(c3, "Meta ganho por hora (R$)", prefs.getD("goalHour", 70), false);
        eFare = field(c3, "Valor mínimo da corrida (R$)", prefs.getD("minFare", 0), false);
        eRating = field(c3, "Nota mínima do passageiro", prefs.getD("minRating", 4.90), false);
        eCost = field(c3, "Custo por km do carro (R$) — para calcular o lucro", prefs.getD("costKm", 0.55), false);
        c3.addView(small("Verde = atingiu a meta. Amarelo = até 15% abaixo. Vermelho = abaixo disso. "
                + "Corrida boa = verde em R$/km e R$/hora."));

        // ---- aparência
        LinearLayout c4 = card(root);
        c4.addView(heading("Cartão na tela"));
        eSecs = field(c4, "Tempo de exibição (segundos)", prefs.getD("showSecs", 8), true);
        TextView lp = small("Posição do cartão");
        c4.addView(lp);
        spPos = new Spinner(this);
        spPos.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Topo", "Meio", "Baixo"}));
        spPos.setSelection(prefs.getI("position", 0));
        c4.addView(spPos);

        // ---- ações
        LinearLayout c5 = card(root);
        c5.addView(button("Salvar configurações", new View.OnClickListener() {
            @Override public void onClick(View v) { save(); Toast.makeText(MainActivity.this, "Salvo", Toast.LENGTH_SHORT).show(); }
        }));
        c5.addView(button("Testar cartão", new View.OnClickListener() {
            @Override public void onClick(View v) {
                save();
                if (OfferService.instance != null) {
                    OfferService.instance.showTest();
                } else {
                    Toast.makeText(MainActivity.this, "Ative o serviço de acessibilidade primeiro", Toast.LENGTH_LONG).show();
                }
            }
        }));
        c5.addView(button("Histórico de corridas analisadas", new View.OnClickListener() {
            @Override public void onClick(View v) { showHistory(); }
        }));
        c5.addView(button("Diagnóstico (texto que o app está lendo)", new View.OnClickListener() {
            @Override public void onClick(View v) { showDump(); }
        }));

        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = OfferService.instance != null || serviceEnabled();
        status.setText(on ? "● Serviço de leitura ATIVO" : "● Serviço de leitura DESATIVADO");
        status.setTextColor(on ? 0xFF2E9E4F : 0xFFD64545);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    private boolean serviceEnabled() {
        try {
            String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return s != null && s.contains(getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    private double val(EditText e, double def) {
        try {
            return Double.parseDouble(e.getText().toString().trim().replace(',', '.'));
        } catch (Exception ex) {
            return def;
        }
    }

    private void save() {
        prefs.putD("goalKm", val(eKm, 2.5));
        prefs.putD("goalHour", val(eHour, 70));
        prefs.putD("minFare", val(eFare, 0));
        prefs.putD("minRating", val(eRating, 4.9));
        prefs.putD("costKm", val(eCost, 0.55));
        prefs.putD("showSecs", val(eSecs, 8));
        prefs.putI("position", spPos.getSelectedItemPosition());
    }

    // ------------------------------------------------------------- diálogos

    private void showHistory() {
        JSONArray a = prefs.history();
        StringBuilder sb = new StringBuilder();
        SimpleDateFormat df = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        int good = 0;
        try {
            for (int i = 0; i < a.length() && i < 60; i++) {
                JSONObject j = a.getJSONObject(i);
                int v = j.getInt("v");
                if (v == Evaluator.GREEN) good++;
                sb.append(v == 2 ? "🟢 " : (v == 1 ? "🟡 " : "🔴 "))
                        .append(df.format(new Date(j.getLong("t")))).append("  ")
                        .append(j.getString("app")).append("  R$")
                        .append(String.format(Locale.US, "%.2f", j.getDouble("price"))).append("  ")
                        .append(String.format(Locale.US, "%.1f", j.getDouble("km"))).append("km  ")
                        .append(String.format(Locale.US, "%.0f", j.getDouble("min"))).append("min  ")
                        .append(String.format(Locale.US, "%.2f/km  %.0f/h", j.getDouble("perKm"), j.getDouble("perHour")))
                        .append("\n");
            }
        } catch (Exception ignored) { }
        String head = a.length() == 0 ? "Nenhuma corrida analisada ainda."
                : a.length() + " ofertas analisadas, " + good + " boas (últimas 60 abaixo)\n\n";
        new AlertDialog.Builder(this).setTitle("Histórico")
                .setMessage(head + sb)
                .setPositiveButton("Fechar", null)
                .setNegativeButton("Limpar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { prefs.clearHistory(); }
                }).show();
    }

    private void showDump() {
        final String d = OfferService.lastDump.isEmpty()
                ? "Nada lido ainda. Abra o app do Uber/99 motorista com uma oferta na tela e volte aqui."
                : OfferService.lastDump;
        new AlertDialog.Builder(this).setTitle("Último texto lido")
                .setMessage(d)
                .setPositiveButton("Fechar", null)
                .setNeutralButton("Copiar", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface x, int w) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText("diagnostico", d));
                        Toast.makeText(MainActivity.this, "Copiado", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    // ------------------------------------------------------------- helpers de UI

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(CARD);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        parent.addView(c, lp);
        return c;
    }

    private TextView heading(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(0xFF9AA0B4);
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    private TextView small(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(0xFF9AA0B4);
        t.setPadding(0, dp(8), 0, 0);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(ORANGE);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private Switch sw(String label, final String key, boolean def) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(Color.WHITE);
        s.setChecked(prefs.getB(key, def));
        s.setPadding(0, dp(6), 0, dp(6));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean on) { prefs.putB(key, on); }
        });
        return s;
    }

    private EditText field(LinearLayout parent, String label, double value, boolean integer) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Color.WHITE);
        l.setTextSize(14);
        l.setPadding(0, dp(8), 0, 0);
        parent.addView(l);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | (integer ? 0 : InputType.TYPE_NUMBER_FLAG_DECIMAL));
        e.setTextColor(0xFFFF8A33);
        e.setText(integer ? String.valueOf((int) value) : String.valueOf(value).replace('.', ','));
        parent.addView(e);
        return e;
    }
}
