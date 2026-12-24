import com.isaias.corridaok.*;

public class ParserTest {
    static int fails = 0;
    static void check(boolean ok, String name) {
        System.out.println((ok ? "OK   " : "FALHA ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] a) {
        // Exemplo parecido com o cartão do GigU: R$17, 32 min, 15,2 km
        String uber = "UberX | 4,92 ★ | R$ 17,00 | 8 minutos (3,2 km) de distância | Viagem de 24 minutos (12 km) | Rua X | Aceitar";
        OfferParser.Offer o = OfferParser.parse(uber);
        check(o != null, "Uber detectada");
        check(o.price == 17.0 && o.pickupKm == 3.2 && o.tripKm == 12.0, "valores/km");
        check(o.totalMin() == 32 && o.hasPickup, "tempo total 32 min");
        check(o.rating == 4.92, "nota 4,92");
        Evaluator.Result r = Evaluator.evaluate(o, new Evaluator.Config());
        System.out.printf("  R$/km %.2f  R$/h %.2f  R$/min %.2f  lucro %.2f -> %s (%s)%n",
                r.perKm, r.perHour, r.perMin, r.profit, Evaluator.label(r.overall), r.reason);
        check(Math.abs(r.perKm - 17 / 15.2) < 1e-9, "R$/km = 1,12");
        check(r.overall == Evaluator.RED, "R$17 por 15,2km/32min é ruim com metas 2,50 e 70");

        String bom = "R$ 38,00 | 4 min (1,0 km) | 20 min (9 km) | 4,95 | Aceitar";
        o = OfferParser.parse(bom);
        r = Evaluator.evaluate(o, new Evaluator.Config());
        check(r.overall == Evaluator.GREEN, "R$38 por 10km/24min é boa: " + r.perKm + " / " + r.perHour);

        String n99 = "R$ 12,50 | 3 min (1,1 km) | Viagem: 1 h 5 min (30,5 km) | Aceitar corrida";
        o = OfferParser.parse(n99);
        check(o != null && o.tripMin == 65 && o.pickupMin == 3, "99 com hora");

        check(OfferParser.parse("R$ 17,00 | 3 min (1 km) | Início") == null, "sem botão Aceitar = ignora");
        check(OfferParser.parse("Ganhos R$ 100 | Aceitar") == null, "sem km/min = ignora");
        o = OfferParser.parse("R$ 9,00 | 12 min (5,5 km) | 4,70 ★ | Selecionar");
        r = Evaluator.evaluate(o, new Evaluator.Config());
        check(!o.hasPickup && r.overall == Evaluator.RED && r.reason.equals("Nota baixa"), "nota baixa = vermelho");

        System.out.println(fails == 0 ? "TUDO CERTO" : fails + " FALHAS");
        System.exit(fails == 0 ? 0 : 1);
    }
}
