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
    public static final class Materiale {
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
        double cp = Math.cos(pol), sp = Math.sin(pol), ca = Math.cos(an), sa = Math.sin(an);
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
            double tilt = Math.toRadians(c.tiltCampoDeg * Math.sin(Math.PI * z));
            double theta = Math.PI / 2 - tilt;
            cp[k] = Math.cos(phi); s[k] = Math.sin(phi);
            double st = Math.sin(theta); s2[k] = st * st;
        }
        double[] out = new double[sp.size()];
        trasmetti(nz, cp, s, s2, nz > 0 ? spessoreUm / nz : 0, n[0], n[1], sp.lamUm, 0.0,
                Math.toRadians(c.analizzatoreDeg), out);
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

    // ------------------------------------------------------------------ gocce

    public static final String[] CONFIGURAZIONI = {"Radiale", "Pre-radiale", "Bipolare", "Radiale con escape"};

    public static final class Goccia {
        public int configurazione = 0;
        public double diametroUm = 10, assaDeg = 45, rotazioneDeg = 0, offsetDifetto = 0.6;
        /** Angolo tra analizzatore e polarizzatore: 90 = incrociati, 0 = paralleli. */
        public double analizzatoreDeg = 90;
        /** false: nessuna goccia, si vede solo il fondo tra i polarizzatori. */
        public boolean campione = true;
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
                    trasmetti(0, cp, sp, s2, 0, ind[0], ind[1], spettro.lamUm, pol, an, out);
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
                trasmetti(strati, cp, sp, s2, dz, ind[0], ind[1], spettro.lamUm, pol, an, out);
                img[r * pixel + c] = spettro.colore(out);
            }
        }
        return img;
    }
}
