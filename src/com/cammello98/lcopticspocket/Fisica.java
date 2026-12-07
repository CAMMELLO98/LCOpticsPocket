package com.cammello98.lcopticspocket;

/**
 * Fisica di LC Optics Studio portata in Java puro (nessuna dipendenza da Android):
 * indici con dispersione di Cauchy e legge di Haller, calcolo di Jones a strati,
 * colore CIE 1931 -> sRGB, celle e gocce nematiche.
 */
public final class Fisica {
    private Fisica() {}

    static final double LAMBDA_REF_UM = 0.589, T_REF_C = 25.0, BETA = 0.2;

    // ------------------------------------------------------------------ materiali

    /**
     * Materiale: n_o e n_e alla lunghezza d'onda lamRefUm e alla temperatura tRefC (589 nm e 25 C per quelli
     * predefiniti), temperatura di transizione tni, coefficienti di Cauchy bo, be (um^2), esponente di Haller beta.
     */
    public static class Materiale {
        public final String nome;
        public final double no, ne, tni, bo, be, lamRefUm, tRefC, beta;

        Materiale(String nome, double no, double ne, double tni, double bo, double be) {
            this(nome, no, ne, tni, bo, be, LAMBDA_REF_UM, T_REF_C, BETA);
        }

        public Materiale(String nome, double no, double ne, double tni, double bo, double be,
                         double lamRefUm, double tRefC, double beta) {
            this.nome = nome; this.no = no; this.ne = ne; this.tni = tni; this.bo = bo; this.be = be;
            this.lamRefUm = lamRefUm; this.tRefC = tRefC; this.beta = beta;
        }

        double ordine(double tc) {
            double t = tc + 273.15, c = tni + 273.15;
            return t < c ? Math.pow(1 - t / c, beta) : 0.0;
        }

        /** {n_o, n_e} alla lunghezza d'onda (um) e temperatura (C). */
        public double[] indici(double lamUm, double tc) {
            double d = 1 / (lamUm * lamUm) - 1 / (lamRefUm * lamRefUm);
            double noR = no + bo * d, neR = ne + be * d;
            double media = (neR + 2 * noR) / 3;
            double ref = ordine(tRefC);
            double scala = ref > 0 ? ordine(tc) / ref : (tc < tni ? 1 : 0);
            double dn = (neR - noR) * scala;
            return new double[]{media - dn / 3, media + 2 * dn / 3};
        }

        public boolean nematico(double tc) { return tc < tni; }

        /** null se i valori hanno senso, altrimenti l'indice del messaggio di errore in PROBLEMI. */
        public Integer problema() {
            if (nome == null || nome.trim().isEmpty()) return 0;
            if (!(no > 1 && no < 3 && ne > 1 && ne < 3)) return 1;
            if (!(lamRefUm >= 0.3 && lamRefUm <= 2.0)) return 2;
            if (tRefC <= -273) return 3;
            if (tRefC >= tni) return 4;
            if (!(beta >= 0.05 && beta <= 1)) return 5;
            if (!(bo >= -0.05 && bo <= 0.1 && be >= -0.05 && be <= 0.1)) return 6;
            return null;
        }
    }

    public static final Materiale[] MATERIALI = {
        new Materiale("5CB", 1.531, 1.710, 35.3, 0.0060, 0.0110),
        new Materiale("E7", 1.521, 1.737, 58.0, 0.0060, 0.0125),
        new Materiale("MBBA", 1.549, 1.764, 47.0, 0.0060, 0.0130),
        new Materiale("ZLI-1132", 1.493, 1.633, 72.0, 0.0060, 0.0090),
        new Materiale("MLC-6608 (basso Δn)", 1.476, 1.558, 90.0, 0.0050, 0.0070),
    };

    // ------------------------------------------------------------------ materiali solidi

    /** Formule per gli indici dei solidi. */
    static final int SELLMEIER = 0, CAUCHY = 1;

    /**
     * Cristallo uniassico (o lamina che si comporta come tale): gli indici non dipendono dalla temperatura.
     * SELLMEIER: n^2 = A + sum B_i l^2/(l^2 - C_i) + D/(l^2 - E), coefficienti {A, D, E, B1, C1, B2, C2, ...}
     * con l in um. CAUCHY: n = n(lamRef) + B (1/l^2 - 1/lamRef^2), come i cristalli liquidi.
     * Il segno della birifrangenza è quello di n_e - n_o: positivo (quarzo) o negativo (calcite).
     */
    public static final class Solido extends Materiale {
        public final String nomeEn;
        public final double spessoreTipicoUm;
        final int formula;
        final double[] co, ce;

        Solido(String nome, String nomeEn, double spessoreTipicoUm, double[] co, double[] ce) {
            super(nome, sellmeier(co, LAMBDA_REF_UM), sellmeier(ce, LAMBDA_REF_UM), 1e9, 0, 0);
            this.nomeEn = nomeEn; this.spessoreTipicoUm = spessoreTipicoUm;
            formula = SELLMEIER; this.co = co; this.ce = ce;
        }

        /** Solido con indici a lamRefUm e dispersione di Cauchy (anche quelli aggiunti dall'utente). */
        public Solido(String nome, String nomeEn, double spessoreTipicoUm, double no, double ne, double bo, double be,
                      double lamRefUm) {
            super(nome, no, ne, 1e9, bo, be, lamRefUm, T_REF_C, BETA);
            this.nomeEn = nomeEn; this.spessoreTipicoUm = spessoreTipicoUm;
            formula = CAUCHY; co = null; ce = null;
        }

        @Override
        public double[] indici(double lamUm, double tc) {
            if (formula == SELLMEIER) return new double[]{sellmeier(co, lamUm), sellmeier(ce, lamUm)};
            double d = 1 / (lamUm * lamUm) - 1 / (lamRefUm * lamRefUm);
            return new double[]{no + bo * d, ne + be * d};
        }

        @Override
        public boolean nematico(double tc) { return true; }

        /** null se i valori hanno senso, altrimenti l'indice del messaggio di errore (stessi di Materiale). */
        @Override
        public Integer problema() {
            if (nome == null || nome.trim().isEmpty()) return 0;
            if (!(no > 1 && no < 4 && ne > 1 && ne < 4)) return 1;
            if (!(lamRefUm >= 0.3 && lamRefUm <= 2.0)) return 2;
            if (!(bo >= -0.05 && bo <= 0.1 && be >= -0.05 && be <= 0.1)) return 6;
            return null;
        }
    }

    static double sellmeier(double[] k, double lamUm) {
        double l2 = lamUm * lamUm, n2 = k[0];
        if (k[1] != 0) n2 += k[1] / (l2 - k[2]);
        for (int i = 3; i + 1 < k.length; i += 2) n2 += k[i] * l2 / (l2 - k[i + 1]);
        return Math.sqrt(n2);
    }

    private static double[] cauchy(double no, double ne, double bo, double be) { return new double[]{no, ne, bo, be}; }

    private static Solido solidoCauchy(String it, String en, double spessore, double[] c) {
        return new Solido(it, en, spessore, c[0], c[1], c[2], c[3], LAMBDA_REF_UM);
    }

    /**
     * Solidi predefiniti, a temperatura ambiente. Formule di Sellmeier: quarzo e calcite (Ghosh 1999), zaffiro
     * (Malitson e Dodge 1972), MgF2 (Dodge 1984), LiNbO3 congruente (Zelmon 1997), KDP (Zernike 1964), rutilo
     * (DeVore 1951). Gli altri sono valori tipici a 589 nm con una dispersione di Cauchy stimata; per miche,
     * gesso e film polimerici è la birifrangenza nel piano della lamina, molto variabile da campione a campione.
     */
    public static final Solido[] SOLIDI = {
        new Solido("Quarzo", "Quartz", 30,
                new double[]{1.28604141, 0, 0, 1.07044083, 1.00585997e-2, 1.10202242, 100},
                new double[]{1.28851804, 0, 0, 1.09509924, 1.02101864e-2, 1.15662475, 100}),
        new Solido("Calcite", "Calcite", 30,
                new double[]{1.73358749, 0, 0, 0.96464345, 1.94325203e-2, 1.82831454, 120},
                new double[]{1.35859695, 0, 0, 0.82427830, 1.06689543e-2, 0.14429128, 120}),
        new Solido("Zaffiro (corindone)", "Sapphire (corundum)", 30,
                new double[]{1, 0, 0, 1.4313493, 0.0726631 * 0.0726631, 0.65054713, 0.1193242 * 0.1193242,
                        5.3414021, 18.028251 * 18.028251},
                new double[]{1, 0, 0, 1.5039759, 0.0740288 * 0.0740288, 0.55069141, 0.1216529 * 0.1216529,
                        6.5927379, 20.072248 * 20.072248}),
        new Solido("Fluoruro di magnesio (MgF₂)", "Magnesium fluoride (MgF₂)", 30,
                new double[]{1, 0, 0, 0.48755108, 0.04338408 * 0.04338408, 0.39875031, 0.09461442 * 0.09461442,
                        2.3120353, 23.793604 * 23.793604},
                new double[]{1, 0, 0, 0.41344023, 0.03684262 * 0.03684262, 0.50497499, 0.09076162 * 0.09076162,
                        2.4904862, 23.771995 * 23.771995}),
        new Solido("Niobato di litio (LiNbO₃)", "Lithium niobate (LiNbO₃)", 30,
                new double[]{1, 0, 0, 2.6734, 0.01764, 1.2290, 0.05914, 12.614, 474.6},
                new double[]{1, 0, 0, 2.9804, 0.02047, 0.5981, 0.0666, 8.9543, 416.08}),
        new Solido("KDP (KH₂PO₄)", "KDP (KH₂PO₄)", 30,
                new double[]{2.259276, 0.01008956, 0.0129426, 13.00522, 400},
                new double[]{2.132668, 0.008637494, 0.0122810, 3.2279924, 400}),
        new Solido("Rutilo (TiO₂)", "Rutile (TiO₂)", 30,
                new double[]{5.913, 0.2441, 0.0803},
                new double[]{7.197, 0.3322, 0.0843}),
        solidoCauchy("Ghiaccio", "Ice", 30, cauchy(1.3090, 1.3104, 0.0030, 0.0030)),
        solidoCauchy("Apatite", "Apatite", 30, cauchy(1.6340, 1.6310, 0.0080, 0.0080)),
        solidoCauchy("Zircone", "Zircon", 30, cauchy(1.9250, 1.9840, 0.0120, 0.0125)),
        solidoCauchy("Tormalina", "Tourmaline", 30, cauchy(1.6400, 1.6200, 0.0080, 0.0078)),
        solidoCauchy("Mica muscovite (lamina di sfaldatura)", "Muscovite mica (cleavage sheet)", 30,
                cauchy(1.5940, 1.5985, 0.0080, 0.0081)),
        solidoCauchy("Gesso / selenite (lamina di sfaldatura)", "Gypsum / selenite (cleavage sheet)", 30,
                cauchy(1.5205, 1.5296, 0.0060, 0.0061)),
        solidoCauchy("Film di PET stirato (indicativo)", "Stretched PET film (indicative)", 50,
                cauchy(1.6400, 1.6700, 0.0120, 0.0140)),
        solidoCauchy("Cellofan (indicativo)", "Cellophane (indicative)", 25,
                cauchy(1.5000, 1.5080, 0.0060, 0.0062)),
        solidoCauchy("Nastro adesivo, BOPP (indicativo)", "Adhesive tape, BOPP (indicative)", 30,
                cauchy(1.4950, 1.5040, 0.0050, 0.0052)),
    };

    /** Indice straordinario efficace con l'asse ottico inclinato di inclDeg fuori dal piano del campione. */
    public static double neEfficace(double no, double ne, double inclDeg) {
        double s = Math.sin(Math.toRadians(90 - inclDeg)), s2 = s * s;
        return no * ne / Math.sqrt(ne * ne * (1 - s2) + no * no * s2);
    }

    // ------------------------------------------------------------------ colore

    /**
     * Lunghezze d'onda (nm) con pesi RGB lineari. Senza sorgente il bianco equienergetico dà (1,1,1); con una
     * sorgente i pesi includono la sua emissione e sono scalati in modo che la luce della sorgente da sola
     * (trasmissione 1 ovunque) abbia il canale più forte uguale a 1: si vede la sua tinta, calda, fredda o colorata.
     */
    public static final class Spettro {
        public final double[] lamNm, lamUm;
        final double[][] pesi;   // [L][3]
        final double[] lum;      // Y(lambda) * emissione, per la trasmissione pesata sull'occhio

        public Spettro(double da, double a, double passo) { this(da, a, passo, null); }

        public Spettro(double da, double a, double passo, Sorgente s) {
            int n = (int) Math.round((a - da) / passo) + 1;
            lamNm = new double[n]; lamUm = new double[n]; pesi = new double[n][3]; lum = new double[n];
            double[] somma = new double[3], v = new double[4];
            for (int i = 0; i < n; i++) {
                double l = da + i * passo;
                lamNm[i] = l; lamUm[i] = l / 1000;
                rgbLineare(l, v);
                double e = s == null ? 1 : s.emissione(l);
                for (int c = 0; c < 3; c++) { pesi[i][c] = v[c] * e; somma[c] += v[c]; }
                lum[i] = v[3] * e;
            }
            if (s != null) {
                // riferimento fisso: bianco equienergetico 400-700 nm campionato con lo stesso passo
                somma = new double[3];
                for (int k = 0; 400 + k * passo <= 700 + 1e-9; k++) {
                    rgbLineare(400 + k * passo, v);
                    for (int c = 0; c < 3; c++) somma[c] += v[c];
                }
            }
            for (double[] p : pesi) for (int c = 0; c < 3; c++) p[c] /= somma[c];
            if (s != null) {
                double max = 0;
                for (int c = 0; c < 3; c++) {
                    double t = 0;
                    for (double[] p : pesi) t += p[c];
                    max = Math.max(max, t);
                }
                if (max > 0 && Math.abs(max - 1) > 1e-9)
                    for (double[] p : pesi) for (int c = 0; c < 3; c++) p[c] /= max;
            }
        }

        /**
         * Spettro adatto alla sorgente: copre solo l'intervallo in cui emette, con al massimo puntiMax lunghezze
         * d'onda e passo non più largo di passoMax (nm). Per il bianco ideale 400-700 nm dà la griglia classica.
         */
        public static Spettro per(Sorgente s, int puntiMax, double passoMax) {
            double max = 0, lampada = 0;
            for (int k = 0; k <= 600; k++) {
                max = Math.max(max, s.emissione(400 + 0.5 * k));
                lampada = Math.max(lampada, s.lampada(400 + 0.5 * k));
            }
            double da = -1, a = -1;
            if (max > 1e-3 * lampada)          // altrimenti il filtro taglia praticamente tutta la luce
                for (int k = 0; k <= 600; k++) {
                    double l = 400 + 0.5 * k;
                    if (s.emissione(l) >= 1e-3 * max) { if (da < 0) da = l; a = l; }
                }
            if (da < 0) return new Spettro(550, 550, 1, s);          // niente luce: tutto nero
            if (a - da < 1) { da = Math.max(400, da - 0.5); a = Math.min(700, a + 0.5); }
            double passo = Math.min(passoMax, Math.max(0.1, (a - da) / (puntiMax - 1)));
            int n = (int) Math.ceil((a - da) / passo - 1e-9);
            return new Spettro(da, da + n * passo, passo, s);
        }

        public int size() { return lamNm.length; }

        /** Spettro di trasmissione -> colore ARGB (sRGB). */
        public int colore(double[] t) {
            int argb = 0xFF000000;
            for (int c = 0; c < 3; c++) {
                double v = 0;
                for (int i = 0; i < t.length; i++) v += t[i] * pesi[i][c];
                v = Math.min(1, Math.max(0, v));
                v = v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055;
                argb |= ((int) Math.round(v * 255)) << (16 - 8 * c);
            }
            return argb;
        }

        /** Frazione della luce della sorgente che passa, pesata sulla sensibilità dell'occhio (0-1). */
        public double trasmissioneVisiva(double[] t) {
            double num = 0, den = 0;
            for (int i = 0; i < t.length; i++) { num += t[i] * lum[i]; den += lum[i]; }
            return den > 0 ? num / den : 0;
        }
    }

    /** RGB lineare (sRGB) e Y della funzione CIE 1931 a lunghezza d'onda l (nm), in v[0..3]. */
    static void rgbLineare(double l, double[] v) {
        double x = 1.056 * lobo(l, 599.8, 37.9, 31.0) + 0.362 * lobo(l, 442.0, 16.0, 26.7)
                - 0.065 * lobo(l, 501.1, 20.4, 26.2);
        double y = 0.821 * lobo(l, 568.8, 46.9, 40.5) + 0.286 * lobo(l, 530.9, 16.3, 31.1);
        double z = 1.217 * lobo(l, 437.0, 11.8, 36.0) + 0.681 * lobo(l, 459.0, 26.0, 13.8);
        v[0] = 3.2406 * x - 1.5372 * y - 0.4986 * z;
        v[1] = -0.9689 * x + 1.8758 * y + 0.0415 * z;
        v[2] = 0.0557 * x - 0.2040 * y + 1.0570 * z;
        v[3] = y;
    }

    // ------------------------------------------------------------------ sorgente

    /** Tipi di sorgente: l'ordine corrisponde ai nomi nell'interfaccia. */
    public static final int BIANCA = 0, ALOGENA = 1, CORPO_NERO = 2, LED_CALDO = 3, LED_FREDDO = 4,
            LED_BLU = 5, LED_VERDE = 6, LED_ROSSO = 7, SODIO = 8;

    /**
     * Lampada del microscopio: spettro di emissione (unità arbitrarie) del tipo scelto, moltiplicato per un
     * filtro passa-banda ideale da lamMinNm a lamMaxNm.
     */
    public static final class Sorgente {
        public int tipo = BIANCA;
        public double temperaturaK = 5500, lamMinNm = 400, lamMaxNm = 700;

        public double emissione(double l) {
            if (l < lamMinNm - 1e-9 || l > lamMaxNm + 1e-9) return 0;
            return lampada(l);
        }

        /** Emissione della lampada senza filtro. */
        double lampada(double l) {
            switch (tipo) {
                case ALOGENA: return planck(l, 3200);
                case CORPO_NERO: return planck(l, temperaturaK);
                case LED_CALDO: return 0.42 * gauss(l, 452, 9) + lobo(l, 595, 55, 65);       // LED blu + fosfori
                case LED_FREDDO: return gauss(l, 450, 9.5) + 0.5 * lobo(l, 555, 45, 60);
                case LED_BLU: return gauss(l, 460, 10);
                case LED_VERDE: return gauss(l, 525, 15);
                case LED_ROSSO: return gauss(l, 630, 8.5);
                case SODIO: return gauss(l, 589.3, 0.5);
                default: return 1;
            }
        }

        public Sorgente copia() {
            Sorgente s = new Sorgente();
            s.tipo = tipo; s.temperaturaK = temperaturaK; s.lamMinNm = lamMinNm; s.lamMaxNm = lamMaxNm;
            return s;
        }
    }

    /** Larghezza (nm) oltre la quale uno spettro conta come largo per la scelta automatica di lambda. */
    public static final double LARGHEZZA_SPETTRO_LARGO = 60;

    /**
     * Lunghezza d'onda a cui calcolare indici, ritardo, ordine e T, scelta in base alla luce che arriva al campione
     * (sorgente dopo il filtro). Restituisce {lambda in nm, 0 se è il riferimento 550 nm, 1 se viene dalla sorgente}.
     * Spettro largo (il 90% centrale della luce occupa più di 60 nm) che contiene 550 nm: 550 nm, il riferimento
     * di solito usato per la birifrangenza. Altrimenti (LED colorati, sodio, filtro stretto o che esclude 550 nm):
     * la lunghezza d'onda centrale della luce, cioè la media pesata con l'emissione.
     */
    public static double[] lambdaAutomatica(Sorgente s) {
        int n = 601;
        double[] e = new double[n];
        double tot = 0, mom = 0;
        for (int k = 0; k < n; k++) {
            double l = 400 + 0.5 * k;
            e[k] = s.emissione(l);
            tot += e[k]; mom += e[k] * l;
        }
        if (!(tot > 1e-12)) return new double[]{550, 0};
        double cum = 0, l5 = 400, l95 = 700;
        boolean trovato5 = false;
        for (int k = 0; k < n; k++) {
            cum += e[k];
            if (!trovato5 && cum >= 0.05 * tot) { l5 = 400 + 0.5 * k; trovato5 = true; }
            if (cum >= 0.95 * tot) { l95 = 400 + 0.5 * k; break; }
        }
        if (l95 - l5 > LARGHEZZA_SPETTRO_LARGO && l5 <= 550 && 550 <= l95) return new double[]{550, 0};
        return new double[]{Math.round(mom / tot * 10) / 10.0, 1};
    }

    // ------------------------------------------------------------------ lamine compensatrici

    /** Tipi di lamina: l'ordine corrisponde ai nomi nell'interfaccia. */
    public static final int NESSUNA = 0, LAMINA_LAMBDA = 1, LAMINA_QUARTO = 2, CUNEO_QUARZO = 3;
    public static final double RITARDO_LAMBDA_NM = 550, RITARDO_QUARTO_NM = 137.5;

    /**
     * Lamina compensatrice inserita tra il campione e l'analizzatore, come nella fessura del tubo del microscopio.
     * Il ritardo è dato a 550 nm e segue la dispersione della birifrangenza del quarzo; l'asse lento è ad
     * angoloDeg dal polarizzatore (di solito 45°).
     */
    public static final class Compensatore {
        public int tipo = NESSUNA;
        public double ritardoCuneoNm = 550, angoloDeg = 45;

        public double ritardoNm() {
            switch (tipo) {
                case LAMINA_LAMBDA: return RITARDO_LAMBDA_NM;
                case LAMINA_QUARTO: return RITARDO_QUARTO_NM;
                case CUNEO_QUARZO: return ritardoCuneoNm;
                default: return 0;
            }
        }

        /** Ritardo (nm) alla lunghezza d'onda lamUm. */
        public double ritardoNm(double lamUm) {
            return ritardoNm() * dnQuarzo(lamUm) / dnQuarzo(0.55);
        }

        /** Sfasamento (radianti) per ogni lunghezza d'onda, null se non c'è lamina. */
        double[] fasi(double[] lamUm) {
            if (tipo == NESSUNA) return null;
            double[] f = new double[lamUm.length];
            for (int l = 0; l < f.length; l++) f[l] = 2 * Math.PI * ritardoNm(lamUm[l]) / 1000 / lamUm[l];
            return f;
        }

        public Compensatore copia() {
            Compensatore c = new Compensatore();
            c.tipo = tipo; c.ritardoCuneoNm = ritardoCuneoNm; c.angoloDeg = angoloDeg;
            return c;
        }
    }

    static double dnQuarzo(double lamUm) {
        double[] n = SOLIDI[0].indici(lamUm, 25);
        return n[1] - n[0];
    }

    /** Legge di Planck (unità relative), lunghezza d'onda in nm. */
    static double planck(double lNm, double tK) {
        double l = lNm * 1e-3;     // um
        return 1 / (Math.pow(l, 5) * (Math.exp(14387.77 / (l * tK)) - 1));
    }

    static double gauss(double x, double mu, double s) {
        double u = (x - mu) / s;
        return Math.exp(-0.5 * u * u);
    }

    static double lobo(double x, double mu, double s1, double s2) {
        double s = x < mu ? s1 : s2, u = (x - mu) / s;
        return Math.exp(-0.5 * u * u);
    }

    public static final Spettro VISIBILE = new Spettro(400, 700, 10);   // celle
    public static final Spettro GOCCE = new Spettro(400, 700, 25);      // gocce (più veloce)

    // ------------------------------------------------------------------ Jones

    /**
     * Intensità dopo l'analizzatore per una colonna di strati.
     * cosPhi/sinPhi/sin2Theta: per strato; dzUm: spessore di uno strato;
     * no/ne: indici per lunghezza d'onda; out: trasmissione per lunghezza d'onda.
     */
    static void trasmetti(int strati, double[] cosPhi, double[] sinPhi, double[] sin2Theta, double dzUm,
                          double[] no, double[] ne, double[] lamUm, double pol, double an, double[] out) {
        trasmetti(strati, cosPhi, sinPhi, sin2Theta, dzUm, no, ne, lamUm, pol, an, null, 0, out);
    }

    /**
     * Come sopra, con una lamina compensatrice dopo il campione: fasePiastra[l] è il suo sfasamento (null = nessuna
     * lamina) e angPiastra l'angolo dell'asse lento, nello stesso riferimento di pol e an.
     */
    static void trasmetti(int strati, double[] cosPhi, double[] sinPhi, double[] sin2Theta, double dzUm,
                          double[] no, double[] ne, double[] lamUm, double pol, double an,
                          double[] fasePiastra, double angPiastra, double[] out) {
        double cp = Math.cos(pol), sp = Math.sin(pol), ca = Math.cos(an), sa = Math.sin(an);
        double cpl = Math.cos(angPiastra), spl = Math.sin(angPiastra);
        for (int l = 0; l < lamUm.length; l++) {
            double exr = cp, exi = 0, eyr = sp, eyi = 0;
            double kdz = 2 * Math.PI * dzUm / lamUm[l], o = no[l], e = ne[l];
            for (int k = 0; k < strati; k++) {
                double s2 = sin2Theta[k];
                double neff = o * e / Math.sqrt(e * e * (1 - s2) + o * o * s2);
                double meta = 0.5 * kdz * (neff - o), cm = Math.cos(meta), sm = Math.sin(meta);
                double c = cosPhi[k], s = sinPhi[k];
                double ar = c * exr + s * eyr, ai = c * exi + s * eyi;          // straordinaria
                double br = -s * exr + c * eyr, bi = -s * exi + c * eyi;        // ordinaria
                double ar2 = ar * cm + ai * sm, ai2 = ai * cm - ar * sm;        // * exp(-i meta)
                double br2 = br * cm - bi * sm, bi2 = bi * cm + br * sm;        // * exp(+i meta)
                exr = c * ar2 - s * br2; exi = c * ai2 - s * bi2;
                eyr = s * ar2 + c * br2; eyi = s * ai2 + c * bi2;
            }
            if (fasePiastra != null) {                  // lamina: asse lento * exp(-i d/2), veloce * exp(+i d/2)
                double meta = 0.5 * fasePiastra[l], cm = Math.cos(meta), sm = Math.sin(meta);
                double ar = cpl * exr + spl * eyr, ai = cpl * exi + spl * eyi;
                double br = -spl * exr + cpl * eyr, bi = -spl * exi + cpl * eyi;
                double ar2 = ar * cm + ai * sm, ai2 = ai * cm - ar * sm;
                double br2 = br * cm - bi * sm, bi2 = bi * cm + br * sm;
                exr = cpl * ar2 - spl * br2; exi = cpl * ai2 - spl * bi2;
                eyr = spl * ar2 + cpl * br2; eyi = spl * ai2 + cpl * bi2;
            }
            double r = ca * exr + sa * eyr, i = ca * exi + sa * eyi;
            out[l] = r * r + i * i;
        }
    }

    static double[][] indiciSpettro(Materiale m, double tc, Spettro sp) {
        double[] no = new double[sp.size()], ne = new double[sp.size()];
        for (int l = 0; l < sp.size(); l++) {
            double[] n = m.indici(sp.lamUm[l], tc);
            no[l] = n[0]; ne[l] = n[1];
        }
        return new double[][]{no, ne};
    }

    // ------------------------------------------------------------------ celle

    public static final class Cella {
        public double spessoreUm = 5, rubbingDeg = 45, twistDeg = 0, tiltCampoDeg = 0;
        /** Angolo tra analizzatore e polarizzatore: 90 = incrociati, 0 = paralleli. */
        public double analizzatoreDeg = 90;
        /** false: nessun campione, la luce attraversa solo i polarizzatori. */
        public boolean campione = true;
        /** Inclinazione uniforme dell'asse fuori dal piano (per i solidi: 0 = asse ottico nel piano). */
        public double tiltDeg = 0;
        /** Lamina compensatrice tra campione e analizzatore, null = nessuna. */
        public Compensatore compensatore;

        boolean uniforme() { return twistDeg == 0 && tiltCampoDeg == 0; }
    }

    /** Trasmissione per ogni lunghezza d'onda dello spettro, per uno spessore. */
    public static double[] spettroCella(Cella c, Materiale m, double tc, double spessoreUm, Spettro sp) {
        double[][] n = indiciSpettro(m, tc, sp);
        return spettroCella(c, n, spessoreUm, sp);
    }

    static double[] spettroCella(Cella c, double[][] n, double spessoreUm, Spettro sp) {
        int nz = !c.campione ? 0 : c.uniforme() ? 1 : 60;
        double[] cp = new double[nz], s = new double[nz], s2 = new double[nz];
        for (int k = 0; k < nz; k++) {
            double z = (k + 0.5) / nz;
            double phi = Math.toRadians(c.rubbingDeg + c.twistDeg * z);
            double tilt = Math.toRadians(c.tiltDeg + c.tiltCampoDeg * Math.sin(Math.PI * z));
            double theta = Math.PI / 2 - tilt;
            cp[k] = Math.cos(phi); s[k] = Math.sin(phi);
            double st = Math.sin(theta); s2[k] = st * st;
        }
        double[] out = new double[sp.size()];
        Compensatore comp = c.compensatore;
        trasmetti(nz, cp, s, s2, nz > 0 ? spessoreUm / nz : 0, n[0], n[1], sp.lamUm, 0.0,
                Math.toRadians(c.analizzatoreDeg), comp == null ? null : comp.fasi(sp.lamUm),
                comp == null ? 0 : Math.toRadians(comp.angoloDeg), out);
        return out;
    }

    /** Colori di un cuneo con spessore da dMin a dMax (larghezza pixel). */
    public static int[] cuneo(Cella c, Materiale m, double tc, double dMin, double dMax, int larghezza) {
        return cuneo(c, m, tc, dMin, dMax, larghezza, VISIBILE);
    }

    public static int[] cuneo(Cella c, Materiale m, double tc, double dMin, double dMax, int larghezza, Spettro sp) {
        double[][] n = indiciSpettro(m, tc, sp);
        int[] riga = new int[larghezza];
        for (int x = 0; x < larghezza; x++) {
            double d = larghezza > 1 ? dMin + (dMax - dMin) * x / (larghezza - 1) : dMin;
            riga[x] = sp.colore(spettroCella(c, n, d, sp));
        }
        return riga;
    }

    /** Numeri principali a una lunghezza d'onda (nm): n_o, n_e, dn, ritardo (nm), ordine, d lambda/2 (um), T. */
    public static double[] riassunto(Cella c, Materiale m, double tc, double lamNm) {
        double lamUm = lamNm / 1000;
        double[] n = m.indici(lamUm, tc);
        double dn = n[1] - n[0];
        double rit = dn * c.spessoreUm * 1000;
        double mezza = dn > 0 ? lamUm / (2 * dn) : Double.POSITIVE_INFINITY;
        Spettro uno = new Spettro(lamNm, lamNm, 1);
        double t = spettroCella(c, m, tc, c.spessoreUm, uno)[0];
        return new double[]{n[0], n[1], dn, rit, rit / lamNm, mezza, t};
    }

    /**
     * Come riassunto, ma con l'inclinazione uniforme dell'asse (solidi tagliati non parallelamente all'asse ottico):
     * n_o, n_e, dn = n_e - n_o (con il segno), dn' efficace, |ritardo| (nm), ordine, d lambda/2 efficace (um), T.
     */
    public static double[] riassuntoEfficace(Cella c, Materiale m, double tc, double lamNm) {
        double lamUm = lamNm / 1000;
        double[] n = m.indici(lamUm, tc);
        double dn = n[1] - n[0];
        double dnEff = neEfficace(n[0], n[1], c.tiltDeg) - n[0];
        double rit = Math.abs(dnEff) * c.spessoreUm * 1000;
        double mezza = Math.abs(dnEff) > 1e-9 ? lamUm / (2 * Math.abs(dnEff)) : Double.POSITIVE_INFINITY;
        double t = spettroCella(c, m, tc, c.spessoreUm, new Spettro(lamNm, lamNm, 1))[0];
        return new double[]{n[0], n[1], dn, dnEff, rit, rit / lamNm, mezza, t};
    }

    // ------------------------------------------------------------------ calcolo inverso dal colore

    /**
     * Rapporto dn(lambda)/dn(lamC) del materiale per ogni lunghezza d'onda dello spettro: il ritardo di uno stesso
     * campione cambia con la lunghezza d'onda come la sua birifrangenza. Tutti 1 se a lamC il materiale è isotropo.
     */
    public static double[] dispersioneRitardo(Materiale m, double tc, double lamCnm, Spettro sp) {
        double[] r = new double[sp.size()];
        double[] nc = m.indici(lamCnm / 1000, tc);
        double dc = nc[1] - nc[0];
        for (int l = 0; l < r.length; l++) {
            if (Math.abs(dc) < 1e-9) { r[l] = 1; continue; }
            double[] n = m.indici(sp.lamUm[l], tc);
            r[l] = (n[1] - n[0]) / dc;
        }
        return r;
    }

    /**
     * Colori di un campione uniforme con ritardo gamma[i] (nm, alla lunghezza d'onda di calcolo) e asse lento a 45°
     * dal polarizzatore, con l'analizzatore e la lamina compensatrice del microscopio. È la scala di Michel-Lévy
     * per la configurazione scelta: il calcolo inverso cerca qui il colore osservato.
     */
    public static int[] coloriRitardo(double[] gamma, double[] dispersione, double analizzatoreDeg,
                                      Compensatore comp, Spettro sp) {
        int nl = sp.size();
        double[] no = new double[nl], ne = new double[nl], out = new double[nl];
        java.util.Arrays.fill(no, 1);
        double r2 = Math.sqrt(0.5);
        double[] cp = {r2}, s = {r2}, s2 = {1};
        double[] fasi = comp == null ? null : comp.fasi(sp.lamUm);
        double angP = comp == null ? 0 : Math.toRadians(comp.angoloDeg), an = Math.toRadians(analizzatoreDeg);
        int[] colori = new int[gamma.length];
        for (int i = 0; i < gamma.length; i++) {
            // uno strato da 1 um con n_e - n_o pari al ritardo in um a ogni lunghezza d'onda
            for (int l = 0; l < nl; l++) ne[l] = 1 + gamma[i] / 1000 * dispersione[l];
            trasmetti(1, cp, s, s2, 1.0, no, ne, sp.lamUm, 0.0, an, fasi, angP, out);
            colori[i] = sp.colore(out);
        }
        return colori;
    }

    /** Colore sRGB -> CIELAB (D65). */
    public static double[] lab(int argb) {
        double[] c = new double[3];
        for (int k = 0; k < 3; k++) {
            double v = ((argb >> (16 - 8 * k)) & 255) / 255.0;
            c[k] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        double x = (0.4124 * c[0] + 0.3576 * c[1] + 0.1805 * c[2]) / 0.95047;
        double y = 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
        double z = (0.0193 * c[0] + 0.1192 * c[1] + 0.9505 * c[2]) / 1.08883;
        double fx = fLab(x), fy = fLab(y), fz = fLab(z);
        return new double[]{116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    private static double fLab(double t) {
        return t > 216.0 / 24389 ? Math.cbrt(t) : (24389.0 / 27 * t + 16) / 116;
    }

    /** Differenza di colore CIE76 (Delta E) tra due colori sRGB: sotto 2-3 l'occhio non li distingue. */
    public static double deltaE(int a, int b) {
        double[] p = lab(a), q = lab(b);
        double dl = p[0] - q[0], da = p[1] - q[1], db = p[2] - q[2];
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    /**
     * Posizioni della scala con un colore simile a colori[scelto] (Delta E sotto soglia), una per ogni tratto:
     * il minimo locale della differenza, lontano almeno distanza campioni dalla scelta. Al massimo max risultati,
     * dal più simile.
     */
    public static int[] simili(int[] colori, int scelto, double soglia, int distanza, int max) {
        int n = colori.length;
        double[] d = new double[n];
        for (int i = 0; i < n; i++) d[i] = deltaE(colori[i], colori[scelto]);
        java.util.List<Integer> trovati = new java.util.ArrayList<>();
        int i = 0;
        while (i < n) {
            if (d[i] >= soglia || Math.abs(i - scelto) < distanza) { i++; continue; }
            int migliore = i;                       // tratto contiguo sotto soglia: tieni il minimo
            while (i < n && d[i] < soglia && Math.abs(i - scelto) >= distanza) {
                if (d[i] < d[migliore]) migliore = i;
                i++;
            }
            trovati.add(migliore);
        }
        trovati.sort((a, b) -> Double.compare(d[a], d[b]));
        int k = Math.min(max, trovati.size());
        int[] r = new int[k];
        for (int j = 0; j < k; j++) r[j] = trovati.get(j);
        java.util.Arrays.sort(r);
        return r;
    }

    // ------------------------------------------------------------------ gocce

    public static final String[] CONFIGURAZIONI = {"Radiale", "Pre-radiale", "Bipolare", "Radiale con escape"};

    public static final class Goccia {
        public int configurazione = 0;
        public double diametroUm = 10, assaDeg = 45, rotazioneDeg = 0, offsetDifetto = 0.6;
        /** Angolo tra analizzatore e polarizzatore: 90 = incrociati, 0 = paralleli. */
        public double analizzatoreDeg = 90;
        /** false: nessuna goccia, si vede solo il fondo tra i polarizzatori. */
        public boolean campione = true;
        /** Lamina compensatrice tra campione e analizzatore, null = nessuna. */
        public Compensatore compensatore;
    }

    /** Direttore nel punto (x, y, z) del disco unitario; scrive in n[0..2]. */
    static void direttore(Goccia g, double x, double y, double z, double[] n) {
        double az = Math.toRadians(g.assaDeg), ax = Math.cos(az), ay = Math.sin(az);
        double vx, vy, vz;
        switch (g.configurazione) {
            case 1: {  // pre-radiale: difetto puntiforme spostato dal centro
                vx = x - g.offsetDifetto * ax; vy = y - g.offsetDifetto * ay; vz = z;
                break;
            }
            case 2: {  // bipolare: n ~ (1 - x^2 + rho^2) a - 2 x rho
                double xa = x * ax + y * ay;
                double rx = x - xa * ax, ry = y - xa * ay, rz = z;
                double f = 1 - xa * xa + rx * rx + ry * ry + rz * rz;
                vx = f * ax - 2 * xa * rx; vy = f * ay - 2 * xa * ry; vz = -2 * xa * rz;
                break;
            }
            case 3: {  // radiale con escape lungo l'asse
                double sR = Math.sqrt(x * x + y * y + z * z), k = 1.5 * (1 - sR);
                vx = x + k * ax; vy = y + k * ay; vz = z;
                break;
            }
            default: { vx = x; vy = y; vz = z; }
        }
        double nn = Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-12;
        n[0] = vx / nn; n[1] = vy / nn; n[2] = vz / nn;
    }

    /** Immagine ARGB (pixel x pixel) della goccia vista al microscopio. */
    public static int[] goccia(Goccia g, Materiale m, double tc, int pixel, int strati, double margine,
                               java.util.concurrent.atomic.AtomicBoolean annulla) {
        return goccia(g, m, tc, pixel, strati, margine, annulla, GOCCE);
    }

    public static int[] goccia(Goccia g, Materiale m, double tc, int pixel, int strati, double margine,
                               java.util.concurrent.atomic.AtomicBoolean annulla, Spettro spettro) {
        double[][] ind = indiciSpettro(m, tc, spettro);
        double rot = Math.toRadians(g.rotazioneDeg);
        double pol = -rot, an = -rot + Math.toRadians(g.analizzatoreDeg);
        // la lamina è fissa nel microscopio, come i polarizzatori: ruota con loro rispetto alla goccia
        double[] fasi = g.compensatore == null ? null : g.compensatore.fasi(spettro.lamUm);
        double angP = g.compensatore == null ? 0 : -rot + Math.toRadians(g.compensatore.angoloDeg);
        double[] cp = new double[strati], sp = new double[strati], s2 = new double[strati], out = new double[spettro.size()];
        double[] n = new double[3];
        int[] img = new int[pixel * pixel];
        for (int r = 0; r < pixel; r++) {
            if (annulla != null && annulla.get()) return null;
            double y = -(-margine + 2 * margine * r / (pixel - 1));
            for (int c = 0; c < pixel; c++) {
                double x = -margine + 2 * margine * c / (pixel - 1);
                double h = g.campione ? Math.sqrt(Math.max(0, 1 - x * x - y * y)) : 0;
                if (h == 0) {                       // fuori dalla goccia: solo i polarizzatori
                    trasmetti(0, cp, sp, s2, 0, ind[0], ind[1], spettro.lamUm, pol, an, fasi, angP, out);
                    img[r * pixel + c] = spettro.colore(out);
                    continue;
                }
                for (int k = 0; k < strati; k++) {
                    double z = -h + 2 * h * (k + 0.5) / strati;
                    direttore(g, x, y, z, n);
                    double phi = Math.atan2(n[1], n[0]);
                    double st = Math.min(1, Math.sqrt(n[0] * n[0] + n[1] * n[1]));
                    cp[k] = Math.cos(phi); sp[k] = Math.sin(phi); s2[k] = st * st;
                }
                double dz = 2 * h * (g.diametroUm / 2) / strati;
                trasmetti(strati, cp, sp, s2, dz, ind[0], ind[1], spettro.lamUm, pol, an, fasi, angP, out);
                img[r * pixel + c] = spettro.colore(out);
            }
        }
        return img;
    }
}
