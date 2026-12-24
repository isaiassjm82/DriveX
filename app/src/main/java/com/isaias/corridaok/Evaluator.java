package com.isaias.corridaok;

/** Decide se a corrida é boa, média ou ruim. Java puro. */
public class Evaluator {
    public static final int RED = 0, YELLOW = 1, GREEN = 2;

    public static class Config {
        public double goalKm = 2.50;     // meta R$/km
        public double goalHour = 70;     // meta R$/hora
        public double minFare = 0;       // valor mínimo da corrida
        public double minRating = 4.90;  // nota mínima do passageiro
        public double costKm = 0.55;     // custo por km (combustível + desgaste)
    }

    public static class Result {
        public double perKm, perHour, perMin, profit, profitPct;
        public int sKm, sHour, sMin, sProfit, overall;
        public String reason = "";
    }

    static int st(double v, double goal) {
        if (goal <= 0) return GREEN;
        if (v >= goal) return GREEN;
        if (v >= goal * 0.85) return YELLOW;
        return RED;
    }

    public static Result evaluate(OfferParser.Offer o, Config c) {
        Result r = new Result();
        double km = o.totalKm(), min = o.totalMin();
        r.perKm = o.price / km;
        r.perHour = o.price / (min / 60.0);
        r.perMin = o.price / min;
        r.profit = o.price - km * c.costKm;
        r.profitPct = r.profit / o.price;

        r.sKm = st(r.perKm, c.goalKm);
        r.sHour = st(r.perHour, c.goalHour);
        r.sMin = st(r.perMin, c.goalHour / 60.0);
        r.sProfit = r.profitPct >= 0.55 ? GREEN : (r.profitPct >= 0.35 ? YELLOW : RED);

        int sum = r.sKm + r.sHour;
        r.overall = sum == 4 ? GREEN : (sum >= 2 ? YELLOW : RED);

        if (o.rating > 0 && c.minRating > 0 && o.rating < c.minRating) {
            r.overall = RED;
            r.reason = "Nota baixa";
        } else if (o.price < c.minFare) {
            r.overall = RED;
            r.reason = "Abaixo do mínimo";
        } else if (r.profit <= 0) {
            r.overall = RED;
            r.reason = "Sem lucro";
        }
        return r;
    }

    public static String label(int overall) {
        return overall == GREEN ? "BOA CORRIDA" : (overall == YELLOW ? "CORRIDA MÉDIA" : "CORRIDA RUIM");
    }
}
