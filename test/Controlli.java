import com.cammello98.lcopticspocket.Fisica;

/**
 * Controlli delle funzioni senza equivalente in LC Optics Studio (lamine compensatrici, solidi, lambda automatica,
 * calcolo inverso) contro formule esatte e valori di letteratura. Esce con codice 1 se un controllo fallisce.
 */
public class Controlli {
    static int falliti = 0, fatti = 0;

    static void vicino(String cosa, double v, double atteso, double tol) {
        fatti++;
        boolean ok = Math.abs(v - atteso) <= tol;
        if (!ok) falliti++;
        System.out.printf(java.util.Locale.ROOT, "%s %-58s %.6f (atteso %.6f)%n", ok ? "ok  " : "NO  ", cosa, v, atteso);
    }

    static void vero(String cosa, boolean b) {
        fatti++;
        if (!b) falliti++;
        System.out.println((b ? "ok   " : "NO   ") + cosa);
    }

    static double sin2(double x) { double s = Math.sin(x); return s * s; }

    /** Materiale non dispersivo con n_o = 1.5 e n_e = 1.5 + dn, per avere ritardi esatti. */
    static Fisica.Solido piatto(double dn) {
        return new Fisica.Solido("prova", "test", 1, 1.5, 1.5 + dn, 0, 0, 0.55);
    }

    static double t1(Fisica.Cella c, Fisica.Materiale m, double lamNm) {
        return Fisica.spettroCella(c, m, 25, c.spessoreUm, new Fisica.Spettro(lamNm, lamNm, 1))[0];
    }

    public static void main(String[] a) {
        // --- indici dei solidi (valori tabulati): a 589.3 nm, LiNbO3 congruente a 632.8 nm
        double[][] attesi = {{1.5443, 1.5534}, {1.6584, 1.4864}, {1.7681, 1.7600}, {1.3777, 1.3895},
                             {2.2864, 2.2028}, {1.5095, 1.4684}, {2.6124, 2.9030}};
        double[] tolN = {3e-4, 3e-4, 3e-4, 3e-4, 1e-3, 3e-4, 8e-3};
        for (int i = 0; i < attesi.length; i++) {
            double[] n = Fisica.SOLIDI[i].indici(i == 4 ? 0.6328 : 0.5893, 25);
            vicino(Fisica.SOLIDI[i].nomeEn + " n_o", n[0], attesi[i][0], tolN[i]);
            vicino(Fisica.SOLIDI[i].nomeEn + " n_e", n[1], attesi[i][1], tolN[i]);
        }
        for (Fisica.Solido s : Fisica.SOLIDI) vero("preset valido: " + s.nomeEn, s.problema() == null);

        // --- lamina da sola, polarizzatori incrociati, asse lento a 45°: T = sin^2(pi G/lambda)
        Fisica.Cella c = new Fisica.Cella();
        c.campione = false;
        c.compensatore = new Fisica.Compensatore();
        c.compensatore.tipo = Fisica.LAMINA_LAMBDA;
        vicino("lamina lambda a 550 nm, incrociati", t1(c, piatto(0.1), 550), 0, 1e-9);
        double g = c.compensatore.ritardoNm(0.45);
        vicino("lamina lambda a 450 nm, incrociati", t1(c, piatto(0.1), 450), sin2(Math.PI * g / 450), 1e-9);
        vero("dispersione del quarzo: G(450) > 550 nm", g > 550);

        // --- campione + lamina: somma con assi paralleli, differenza con assi incrociati
        Fisica.Materiale m = piatto(0.1);
        c.campione = true; c.spessoreUm = 3; c.rubbingDeg = 45;            // G campione = 300 nm
        double gp = c.compensatore.ritardoNm(0.60);
        vicino("campione 300 nm + lamina, assi paralleli (600 nm)", t1(c, m, 600), sin2(Math.PI * (300 + gp) / 600), 1e-9);
        c.compensatore.angoloDeg = 135;
        vicino("campione 300 nm - lamina, assi incrociati (600 nm)", t1(c, m, 600), sin2(Math.PI * (300 - gp) / 600), 1e-9);

        // --- lamina lambda/4 a 45°: luce circolare, T = 1/2 per qualsiasi analizzatore (alla sua lambda)
        c.campione = false;
        c.compensatore.tipo = Fisica.LAMINA_QUARTO; c.compensatore.angoloDeg = 45;
        for (double an : new double[]{0, 30, 90}) {
            c.analizzatoreDeg = an;
            vicino("lambda/4: T con analizzatore a " + (int) an + "°", t1(c, m, 550), 0.5, 1e-9);
        }

        // --- cuneo di quarzo a 1100 nm: secondo ordine, nero a 550 nm con polarizzatori incrociati
        c.analizzatoreDeg = 90;
        c.compensatore.tipo = Fisica.CUNEO_QUARZO; c.compensatore.ritardoCuneoNm = 1100;
        vicino("cuneo 1100 nm a 550 nm, incrociati", t1(c, m, 550), 0, 1e-9);

        // --- legge di Malus senza campione e senza lamina
        c.compensatore = null;
        c.analizzatoreDeg = 30;
        vicino("Malus, 30°", t1(c, m, 550), Math.pow(Math.cos(Math.toRadians(30)), 2), 1e-12);

        // --- solido con asse inclinato: ritardo efficace, estinzione con l'asse lungo la luce
        Fisica.Solido q = Fisica.SOLIDI[0];
        Fisica.Cella s = new Fisica.Cella();
        s.spessoreUm = 30; s.rubbingDeg = 45; s.tiltDeg = 40;
        double[] n = q.indici(0.55, 25);
        double dnEff = Fisica.neEfficace(n[0], n[1], 40) - n[0];
        double[] r = Fisica.riassuntoEfficace(s, q, 25, 550);
        vicino("quarzo inclinato 40°: G efficace (nm)", r[4], dnEff * 30000, 1e-6);
        vicino("quarzo inclinato 40°: T", r[7], sin2(Math.PI * dnEff * 30000 / 550), 1e-9);
        s.tiltDeg = 90;
        vicino("quarzo con asse lungo la luce: T", Fisica.riassuntoEfficace(s, q, 25, 550)[7], 0, 1e-12);
        Fisica.Solido cal = Fisica.SOLIDI[1];
        s.tiltDeg = 0; s.spessoreUm = 1;
        double[] nc = cal.indici(0.55, 25);
        vicino("calcite (negativa) 1 um: T", Fisica.riassuntoEfficace(s, cal, 25, 550)[7],
                sin2(Math.PI * (nc[1] - nc[0]) * 1000 / 550), 1e-9);

        // --- lambda automatica
        Fisica.Sorgente src = new Fisica.Sorgente();
        vicino("lambda auto, bianca", Fisica.lambdaAutomatica(src)[0], 550, 0);
        src.tipo = Fisica.ALOGENA;
        vicino("lambda auto, alogena", Fisica.lambdaAutomatica(src)[0], 550, 0);
        src.tipo = Fisica.LED_CALDO;
        vicino("lambda auto, LED bianco caldo", Fisica.lambdaAutomatica(src)[0], 550, 0);
        src.tipo = Fisica.LED_FREDDO;
        vicino("lambda auto, LED bianco freddo", Fisica.lambdaAutomatica(src)[0], 550, 0);
        src.tipo = Fisica.LED_ROSSO;
        vicino("lambda auto, LED rosso", Fisica.lambdaAutomatica(src)[0], 630, 0.5);
        src.tipo = Fisica.LED_VERDE;
        vicino("lambda auto, LED verde", Fisica.lambdaAutomatica(src)[0], 525, 0.5);
        src.tipo = Fisica.LED_BLU;
        vicino("lambda auto, LED blu", Fisica.lambdaAutomatica(src)[0], 460, 0.5);
        src.tipo = Fisica.SODIO;
        vicino("lambda auto, sodio", Fisica.lambdaAutomatica(src)[0], 589.3, 0.2);
        vero("sodio: lambda dalla sorgente", Fisica.lambdaAutomatica(src)[1] == 1);
        src.tipo = Fisica.BIANCA; src.lamMinNm = 600; src.lamMaxNm = 700;
        vicino("lambda auto, bianca filtrata 600-700", Fisica.lambdaAutomatica(src)[0], 650, 0.5);
        src.lamMinNm = 530; src.lamMaxNm = 560;
        vicino("lambda auto, bianca filtrata 530-560", Fisica.lambdaAutomatica(src)[0], 545, 0.5);
        src.tipo = Fisica.SODIO; src.lamMinNm = 400; src.lamMaxNm = 500;
        vicino("lambda auto, nessuna luce", Fisica.lambdaAutomatica(src)[0], 550, 0);

        // --- calcolo inverso: la scala dei ritardi coincide con la cella dello spessore d = G / dn
        Fisica.Materiale lc = Fisica.MATERIALI[0];
        Fisica.Spettro sp = Fisica.VISIBILE;
        double[] disp = Fisica.dispersioneRitardo(lc, 25, 550, sp);
        double[] nl = lc.indici(0.55, 25);
        Fisica.Cella cc = new Fisica.Cella();
        cc.compensatore = new Fisica.Compensatore();
        cc.compensatore.tipo = Fisica.LAMINA_LAMBDA;
        double[] gam = {0, 250, 800, 1500, 2600};
        int[] scala = Fisica.coloriRitardo(gam, disp, 90, cc.compensatore, sp);
        int diversi = 0;
        for (int i = 0; i < gam.length; i++) {
            int col = sp.colore(Fisica.spettroCella(cc, lc, 25, gam[i] / 1000 / (nl[1] - nl[0]), sp));
            if (col != scala[i]) diversi++;
        }
        vero("scala inversa = colori della cella con d = G/dn (5 casi, con lamina lambda)", diversi == 0);
        vicino("lamina lambda senza campione: rosso di 1° ordine, poco verde", (scala[0] >> 8) & 255, 0, 90);
        vero("Delta E di un colore con se stesso = 0", Fisica.deltaE(0xFF336699, 0xFF336699) == 0);
        vicino("Delta E bianco-nero", Fisica.deltaE(0xFFFFFFFF, 0xFF000000), 100, 0.01);
        double[] fila = new double[2001];
        for (int i = 0; i < fila.length; i++) fila[i] = i * 2;
        int[] tutti = Fisica.coloriRitardo(fila, Fisica.dispersioneRitardo(lc, 25, 550, sp), 90, null, sp);
        int sc = 1350 / 2;                                              // 1350 nm
        int[] sim = Fisica.simili(tutti, sc, 8, 40, 4);
        vero("ritardi alternativi trovati per 1350 nm: " + java.util.Arrays.toString(sim), sim.length >= 1);
        boolean tuttiSimili = true;
        for (int i : sim) tuttiSimili &= Fisica.deltaE(tutti[i], tutti[sc]) < 8 && Math.abs(i - sc) >= 40;
        vero("alternative davvero simili e lontane dalla scelta", tuttiSimili);

        System.out.println(fatti - falliti + "/" + fatti + " controlli superati");
        if (falliti > 0) System.exit(1);
    }
}
