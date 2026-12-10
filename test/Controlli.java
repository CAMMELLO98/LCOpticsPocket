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

    /** Polarizzatori paralleli senza campione: si vede la luce della sorgente. */
    static Fisica.Cella c0() {
        Fisica.Cella c = new Fisica.Cella();
        c.campione = false;
        c.analizzatoreDeg = 0;
        return c;
    }

    static void controllaSolido(String nome, double lamUm, double no, double ne, double tol) {
        Fisica.Solido s = null;
        for (Fisica.Solido x : Fisica.SOLIDI) if (x.nomeEn.contains(nome)) { s = x; break; }
        if (s == null) { vero("solido " + nome + " presente", false); return; }
        double[] n = s.indici(lamUm, 25);
        vicino(s.nomeEn + " n_o a " + lamUm * 1000 + " nm", n[0], no, tol);
        vicino(s.nomeEn + " n_e a " + lamUm * 1000 + " nm", n[1], ne, tol);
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

        // ================================================================ novità 1.4
        // --- polarizzatori circolari incrociati: lambda/4 a +45° sotto, a 135° sopra, analizzatore a 90°.
        //     A 550 nm le lamine sono esatte: T = sin^2(pi G/lambda), qualunque sia l'orientazione del campione.
        Fisica.Cella circ = new Fisica.Cella();
        circ.analizzatoreDeg = 90;
        circ.compensatoreSotto = new Fisica.Compensatore();
        circ.compensatoreSotto.tipo = Fisica.LAMINA_QUARTO;
        circ.compensatoreSotto.angoloDeg = 45;
        circ.compensatore = new Fisica.Compensatore();
        circ.compensatore.tipo = Fisica.LAMINA_QUARTO;
        circ.compensatore.angoloDeg = 135;
        circ.spessoreUm = 3;                                                // G = 300 nm
        double peggiore = 0;
        for (double az : new double[]{0, 10, 30, 45, 60, 90, 133}) {
            circ.rubbingDeg = az;
            peggiore = Math.max(peggiore, Math.abs(t1(circ, piatto(0.1), 550) - sin2(Math.PI * 300 / 550)));
        }
        vicino("circolari incrociati, 550 nm: T = sin^2(pi G/l) a ogni azimut", peggiore, 0, 1e-9);
        circ.campione = false;
        vicino("circolari incrociati senza campione, 550 nm: buio", t1(circ, piatto(0.1), 550), 0, 1e-9);
        Fisica.Spettro spB = new Fisica.Spettro(400, 700, 10);
        double fondo = spB.trasmissioneVisiva(Fisica.spettroCella(circ, piatto(0.1), 25, 1, spB));
        vero(String.format(java.util.Locale.ROOT, "circolari senza campione, luce bianca: quasi buio (T_tot = %.4f)", fondo),
                fondo < 0.01);
        circ.campione = true;
        Fisica.Materiale e7 = Fisica.MATERIALI[1];
        circ.spessoreUm = 4;
        circ.rubbingDeg = 0;
        int col0 = spB.colore(Fisica.spettroCella(circ, e7, 25, 4, spB));
        double dEmax = 0;
        for (double az : new double[]{15, 30, 45, 70}) {
            circ.rubbingDeg = az;
            dEmax = Math.max(dEmax, Fisica.deltaE(col0, spB.colore(Fisica.spettroCella(circ, e7, 25, 4, spB))));
        }
        //     in luce bianca le lamine di quarzo sono lambda/4 solo a 550 nm: resta una piccola dipendenza
        //     dall'azimut, molto minore che con i polarizzatori lineari (dove a 0° il campione è buio)
        Fisica.Cella lin = new Fisica.Cella();
        lin.spessoreUm = 4;
        double dElin = 0;
        lin.rubbingDeg = 45;
        int l45 = spB.colore(Fisica.spettroCella(lin, e7, 25, 4, spB));
        for (double az : new double[]{0, 15, 30, 70}) {
            lin.rubbingDeg = az;
            dElin = Math.max(dElin, Fisica.deltaE(l45, spB.colore(Fisica.spettroCella(lin, e7, 25, 4, spB))));
        }
        vero(String.format(java.util.Locale.ROOT, "circolari, E7 4 um, luce bianca: dE max con l'azimut %.2f << lineari %.2f",
                dEmax, dElin), dEmax < 8 && dEmax < dElin / 5);

        // --- lamina tra polarizzatore e campione: senza campione equivale alla stessa lamina sopra
        Fisica.Cella sotto = new Fisica.Cella(), sopra = new Fisica.Cella();
        sotto.campione = sopra.campione = false;
        sotto.compensatoreSotto = new Fisica.Compensatore();
        sotto.compensatoreSotto.tipo = Fisica.LAMINA_LAMBDA;
        sopra.compensatore = new Fisica.Compensatore();
        sopra.compensatore.tipo = Fisica.LAMINA_LAMBDA;
        double scarto = 0;
        for (double l = 400; l <= 700; l += 25) scarto = Math.max(scarto, Math.abs(t1(sotto, piatto(0.1), l) - t1(sopra, piatto(0.1), l)));
        vicino("lamina lambda sotto = lamina lambda sopra (senza campione)", scarto, 0, 1e-12);
        //     campione 300 nm a 45° + lamina lambda sotto con assi paralleli: i ritardi si sommano
        sotto.campione = true; sotto.spessoreUm = 3; sotto.rubbingDeg = 45;
        double gs = sotto.compensatoreSotto.ritardoNm(0.60);
        vicino("campione 300 nm + lamina lambda sotto, assi paralleli", t1(sotto, piatto(0.1), 600),
                sin2(Math.PI * (300 + gs) / 600), 1e-9);
        //     due lamine lambda/4 parallele (sotto e sopra) a 45° = una lamina lambda/2 a 550 nm: T = 1
        Fisica.Cella due = new Fisica.Cella();
        due.campione = false;
        due.compensatoreSotto = new Fisica.Compensatore();
        due.compensatoreSotto.tipo = Fisica.LAMINA_QUARTO;
        due.compensatore = new Fisica.Compensatore();
        due.compensatore.tipo = Fisica.LAMINA_QUARTO;
        vicino("lambda/4 sotto + lambda/4 sopra parallele = lambda/2: T(550) = 1", t1(due, piatto(0.1), 550), 1, 1e-9);

        // --- inclinazione uniforme del direttore: a 90° (omeotropico) la cella di cristallo liquido è buia
        Fisica.Cella omeo = new Fisica.Cella();
        omeo.spessoreUm = 5; omeo.rubbingDeg = 45; omeo.tiltDeg = 90;
        double tOmeo = spB.trasmissioneVisiva(Fisica.spettroCella(omeo, e7, 25, 5, spB));
        vicino("E7 omeotropico (tilt 90°), incrociati: buio", tOmeo, 0, 1e-6);
        omeo.tiltDeg = 30;
        double[] ef = Fisica.riassuntoEfficace(omeo, e7, 25, 550);
        double[] ni = e7.indici(0.55, 25);
        double neT = ni[0] * ni[1] / Math.sqrt(sin2(Math.toRadians(60)) * ni[0] * ni[0] + sin2(Math.toRadians(30)) * ni[1] * ni[1]);
        vicino("E7 tilt 30°: dn' = n_e(30°) - n_o", ef[3], neT - ni[0], 1e-6);

        // --- sorgenti nuove
        Fisica.Sorgente las = new Fisica.Sorgente();
        las.tipo = Fisica.LASER; las.laserNm = 632.8;
        double[] la = Fisica.lambdaAutomatica(las);
        vicino("laser He-Ne: lambda di calcolo", la[0], 632.8, 0.6);
        Fisica.Spettro spL = Fisica.Spettro.per(las, 81, 10);
        vero("laser: spettro stretto (" + spL.size() + " punti, " + spL.lamNm[0] + "-" + spL.lamNm[spL.size() - 1] + " nm)",
                spL.lamNm[spL.size() - 1] - spL.lamNm[0] < 6);
        int colL = spL.colore(Fisica.spettroCella(c0(), piatto(0.1), 25, 1, spL));
        vero(String.format("laser rosso senza campione, paralleli: colore rosso (#%06X)", colL & 0xFFFFFF),
                ((colL >> 16) & 255) > 3 * ((colL >> 8) & 255) && ((colL >> 16) & 255) > 3 * (colL & 255));
        Fisica.Sorgente d65 = new Fisica.Sorgente();
        d65.tipo = Fisica.D65;
        vicino("D65: luce larga, lambda di calcolo 550 nm", Fisica.lambdaAutomatica(d65)[0], 550, 0);
        Fisica.Spettro spD = Fisica.Spettro.per(d65, 31, 10);
        int colD = spD.colore(Fisica.spettroCella(c0(), piatto(0.1), 25, 1, spD));
        //     i colori sono riferiti al bianco equienergetico: D65 ha la tinta di un corpo nero a 6504 K
        Fisica.Sorgente cn = new Fisica.Sorgente();
        cn.tipo = Fisica.CORPO_NERO; cn.temperaturaK = 6504;
        Fisica.Spettro spN = Fisica.Spettro.per(cn, 31, 10);
        int colN = spN.colore(Fisica.spettroCella(c0(), piatto(0.1), 25, 1, spN));
        double dED = Fisica.deltaE(colD, colN);
        vero(String.format(java.util.Locale.ROOT, "D65 come un corpo nero a 6504 K (#%06X vs #%06X, dE %.2f)",
                colD & 0xFFFFFF, colN & 0xFFFFFF, dED), dED < 5);
        for (int tipo = 0; tipo < Fisica.NUMERO_SORGENTI; tipo++) {
            Fisica.Sorgente so = new Fisica.Sorgente();
            so.tipo = tipo;
            double mx = 0;
            for (double l = 400; l <= 700; l += 0.5) mx = Math.max(mx, so.emissione(l));
            vero("sorgente " + tipo + ": emette nel visibile", mx > 0 && !Double.isNaN(mx));
        }
        Fisica.Sorgente hg = new Fisica.Sorgente();
        hg.tipo = Fisica.MERCURIO;
        vero("mercurio: riga a 546,1 nm molto più forte del fondo", hg.emissione(546.1) > 20 * hg.emissione(520));

        // --- spettro personalizzato
        Fisica.SpettroUtente su = new Fisica.SpettroUtente("prova", new double[]{580, 600, 620}, new double[]{0, 1, 0});
        vero("spettro personalizzato valido", su.problema() == null);
        vicino("spettro personalizzato: interpolazione a 590 nm", su.valore(590), 0.5, 1e-12);
        vicino("spettro personalizzato: zero fuori dai dati", su.valore(650), 0, 0);
        Fisica.Sorgente pers = new Fisica.Sorgente();
        pers.tipo = Fisica.PERSONALIZZATA; pers.spettro = su;
        vicino("spettro personalizzato a triangolo: lambda di calcolo al centro", Fisica.lambdaAutomatica(pers)[0], 600, 0.1);
        vero("spettro con lambda non crescenti: rifiutato",
                "ordine".equals(new Fisica.SpettroUtente("x", new double[]{600, 500}, new double[]{1, 1}).problema()));
        vero("spettro con un solo punto: rifiutato",
                "punti".equals(new Fisica.SpettroUtente("x", new double[]{600}, new double[]{1}).problema()));
        vero("spettro senza nome: rifiutato",
                "nome".equals(new Fisica.SpettroUtente(" ", new double[]{500, 600}, new double[]{1, 1}).problema()));
        vero("spettro con intensità negativa: rifiutato",
                "intensita".equals(new Fisica.SpettroUtente("x", new double[]{500, 600}, new double[]{1, -1}).problema()));

        // --- solidi nuovi (valori di letteratura)
        controllaSolido("BBO", 1.0642, 1.6551, 1.5425, 2e-3);
        controllaSolido("BBO", 0.5321, 1.6749, 1.5555, 2e-3);
        controllaSolido("YVO", 1.0642, 1.9573, 2.1652, 3e-3);
        controllaSolido("YVO", 0.6328, 1.9929, 2.2154, 3e-3);
        controllaSolido("ADP", 0.5893, 1.5246, 1.4792, 2e-3);
        controllaSolido("TeO", 0.6328, 2.2597, 2.4119, 5e-3);
        vero("almeno 40 solidi", Fisica.SOLIDI.length >= 40);
        vero("cristalli liquidi aggiunti (8 in tutto)", Fisica.MATERIALI.length >= 8);
        for (Fisica.Materiale mlc : Fisica.MATERIALI) {
            double[] nlc = mlc.indici(0.589, 25);
            vero("LC " + mlc.nome + ": n_e > n_o a 25 °C", nlc[1] > nlc[0] + 0.01);
        }

        // --- 1 mm di quarzo: ordine alto, il passo adattivo (40000/G nm) dà il bianco di ordine superiore
        //     come uno spettro molto fitto; il passo fisso di 10 nm darebbe un colore falso
        Fisica.Solido qz = Fisica.SOLIDI[0];
        Fisica.Cella spessa = new Fisica.Cella();
        spessa.spessoreUm = 1000; spessa.rubbingDeg = 45;
        Fisica.Sorgente bianca = new Fisica.Sorgente();
        double[] nq = qz.indici(0.40, 25);
        double gMax = (nq[1] - nq[0]) * 1000 * 1000;
        double passo = 40000 / gMax;
        Fisica.Spettro adattivo = Fisica.Spettro.per(bianca, 3001, passo);
        Fisica.Spettro fitto = Fisica.Spettro.per(bianca, 3001, 0.1);
        int cA = adattivo.colore(Fisica.spettroCella(spessa, qz, 25, 1000, adattivo));
        int cF = fitto.colore(Fisica.spettroCella(spessa, qz, 25, 1000, fitto));
        double dEA = Fisica.deltaE(cA, cF);
        vero(String.format(java.util.Locale.ROOT, "quarzo 1 mm: passo adattivo %.2f nm, dE dallo spettro fitto = %.2f", passo, dEA), dEA < 2);
        int sat = Math.max(Math.max((cF >> 16) & 255, (cF >> 8) & 255), cF & 255)
                - Math.min(Math.min((cF >> 16) & 255, (cF >> 8) & 255), cF & 255);
        vero(String.format("quarzo 1 mm: bianco di ordine superiore (#%06X)", cF & 0xFFFFFF), sat < 20);

        // punti di fusione come LC Optics Studio 2.2 (5CB 22,5 °C, MBBA 21 °C, PCH5 30 °C; miscele senza)
        vicino("5CB: punto di fusione", Fisica.MATERIALI[0].tm, 22.5, 1e-9);
        vero("5CB a 20 °C: sotto la fusione", Fisica.MATERIALI[0].sottoFusione(20));
        vero("5CB a 25 °C: nematico, sopra la fusione", !Fisica.MATERIALI[0].sottoFusione(25) && Fisica.MATERIALI[0].nematico(25));
        vero("E7: nessun punto di fusione", Double.isNaN(Fisica.MATERIALI[1].tm));
        vicino("PCH5: punto di fusione", Fisica.MATERIALI[5].tm, 30.0, 1e-9);
        Fisica.Materiale fus = new Fisica.Materiale("x", 1.5, 1.7, 40, 0.006, 0.011, 0.589, 25, 0.2);
        fus.tm = 45;
        vero("fusione sopra T_NI: rifiutata (problema 7)", Integer.valueOf(7).equals(fus.problema()));
        System.out.println(fatti - falliti + "/" + fatti + " controlli superati");
        if (falliti > 0) System.exit(1);
    }
}
