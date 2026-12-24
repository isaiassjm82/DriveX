package com.isaias.corridaok;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lê o texto da tela de oferta (Uber / 99) e extrai preço, tempo, distância e nota. Java puro. */
public class OfferParser {

    public static class Offer {
        public double price;
        public double pickupMin, pickupKm; // até o passageiro
        public double tripMin, tripKm;     // da viagem
        public double rating = -1;         // -1 = não encontrada
        public boolean hasPickup;

        public double totalMin() { return pickupMin + tripMin; }
        public double totalKm() { return pickupKm + tripKm; }
        public String key() { return price + "|" + totalKm() + "|" + totalMin(); }
    }

    private static final Pattern PRICE = Pattern.compile("R\\$\\s*(\\d{1,4}(?:[.,]\\d{1,2})?)");
    private static final Pattern KM = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*km", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile("(?:(\\d+)\\s*h(?:oras?)?\\s*)?(\\d+)\\s*min", Pattern.CASE_INSENSITIVE);
    private static final Pattern RATING = Pattern.compile("^\\s*([1-5][.,]\\d{1,2})\\s*[★⭐*]?\\s*$");

    static double num(String s) {
        return Double.parseDouble(s.replace(',', '.'));
    }

    /** @param joined textos dos nós da tela separados por " | " */
    public static Offer parse(String joined) {
        if (joined == null) return null;
        String low = joined.toLowerCase();
        // Só considera tela de oferta se tiver botão de aceitar/selecionar
        if (!(low.contains("aceitar") || low.contains("selecionar") || low.contains("accept"))) return null;

        Matcher pm = PRICE.matcher(joined);
        if (!pm.find()) return null;
        double price = num(pm.group(1));
        if (price <= 0) return null;

        List<Double> kms = new ArrayList<>();
        Matcher km = KM.matcher(joined);
        while (km.find()) kms.add(num(km.group(1)));

        List<Double> mins = new ArrayList<>();
        Matcher tm = TIME.matcher(joined);
        while (tm.find()) {
            double h = tm.group(1) != null ? Double.parseDouble(tm.group(1)) : 0;
            mins.add(h * 60 + Double.parseDouble(tm.group(2)));
        }
        if (kms.isEmpty() || mins.isEmpty()) return null;

        Offer o = new Offer();
        o.price = price;
        if (kms.size() >= 2 && mins.size() >= 2) {
            o.hasPickup = true;
            o.pickupKm = kms.get(0);
            o.pickupMin = mins.get(0);
            o.tripKm = kms.get(1);
            o.tripMin = mins.get(1);
        } else {
            o.tripKm = kms.get(0);
            o.tripMin = mins.get(0);
        }
        if (o.totalKm() <= 0 || o.totalMin() <= 0) return null;

        for (String part : joined.split("\\|")) {
            Matcher rm = RATING.matcher(part);
            if (rm.matches()) {
                o.rating = num(rm.group(1));
                break;
            }
        }
        return o;
    }
}
