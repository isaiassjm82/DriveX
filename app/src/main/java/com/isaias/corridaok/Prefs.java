package com.isaias.corridaok;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** Configurações e histórico (tudo salvo só no celular). */
public class Prefs {
    private final SharedPreferences p;

    public Prefs(Context c) {
        p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    public double getD(String k, double def) {
        try {
            return Double.parseDouble(p.getString(k, String.valueOf(def)));
        } catch (Exception e) {
            return def;
        }
    }

    public void putD(String k, double v) {
        p.edit().putString(k, String.valueOf(v)).apply();
    }

    public boolean getB(String k, boolean def) { return p.getBoolean(k, def); }
    public void putB(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    public int getI(String k, int def) { return p.getInt(k, def); }
    public void putI(String k, int v) { p.edit().putInt(k, v).apply(); }

    public Evaluator.Config config() {
        Evaluator.Config c = new Evaluator.Config();
        c.goalKm = getD("goalKm", 2.50);
        c.goalHour = getD("goalHour", 70);
        c.minFare = getD("minFare", 0);
        c.minRating = getD("minRating", 4.90);
        c.costKm = getD("costKm", 0.55);
        return c;
    }

    // ---- histórico ----
    public void addHistory(String app, OfferParser.Offer o, Evaluator.Result r) {
        try {
            JSONArray arr = new JSONArray(p.getString("history", "[]"));
            JSONObject j = new JSONObject();
            j.put("t", System.currentTimeMillis());
            j.put("app", app);
            j.put("price", o.price);
            j.put("km", o.totalKm());
            j.put("min", o.totalMin());
            j.put("perKm", r.perKm);
            j.put("perHour", r.perHour);
            j.put("v", r.overall);
            JSONArray out = new JSONArray();
            out.put(j);
            for (int i = 0; i < arr.length() && i < 199; i++) out.put(arr.get(i));
            p.edit().putString("history", out.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public JSONArray history() {
        try {
            return new JSONArray(p.getString("history", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public void clearHistory() { p.edit().remove("history").apply(); }
}
