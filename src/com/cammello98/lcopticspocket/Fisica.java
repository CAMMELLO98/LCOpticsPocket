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

    /** Lunghezze d'onda (nm) con pesi RGB lineari normalizzati: bianco equienergetico -> (1,1,1). */
    public static final class Spettro {
        public final double[] lamNm, lamUm;
        final double[][] pesi;   // [L][3]

        public Spettro(double da, double a, double passo) {
            int n = (int) Math.round((a - da) / passo) + 1;
            lamNm = new double[n]; lamUm = new double[n]; pesi = new double[n][3];
            double[] somma = new double[3];
            for (int i = 0; i < n; i++) {
                double l = da + i * passo;
                lamNm[i] = l; lamUm[i] = l / 1000;
                double x = 1.056 * lobo(l, 599.8, 37.9, 31.0) + 0.362 * lobo(l, 442.0, 16.0, 26.7)
                        - 0.065 * lobo(l, 501.1, 20.4, 26.2);
                double y = 0.821 * lobo(l, 568.8, 46.9, 40.5) + 0.286 * lobo(l, 530.9, 16.3, 31.1);
                double z = 1.217 * lobo(l, 437.0, 11.8, 36.0) + 0.681 * lobo(l, 459.0, 26.0, 13.8);
                pesi[i][0] = 3.2406 * x - 1.5372 * y - 0.4986 * z;
                pesi[i][1] = -0.9689 * x + 1.8758 * y + 0.0415 * z;
                pesi[i][2] = 0.0557 * x - 0.2040 * y + 1.0570 * z;
                for (int c = 0; c < 3; c++) somma[c] += pesi[i][c];
            }
            for (double[] p : pesi) for (int c = 0; c < 3; c++) p[c] /= somma[c];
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
        public boolean incrociati = true;

        boolean uniforme() { return twistDeg == 0 && tiltCampoDeg == 0; }
    }

    /** Trasmissione per ogni lunghezza d'onda dello spettro, per uno spessore. */
    public static double[] spettroCella(Cella c, Materiale m, double tc, double spessoreUm, Spettro sp) {
        double[][] n = indiciSpettro(m, tc, sp);
        return spettroCella(c, n, spessoreUm, sp);
    }

    static double[] spettroCella(Cella c, double[][] n, double spessoreUm, Spettro sp) {
        int nz = c.uniforme() ? 1 : 60;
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
        trasmetti(nz, cp, s, s2, spessoreUm / nz, n[0], n[1], sp.lamUm, 0.0, c.incrociati ? Math.PI / 2 : 0.0, out);
        return out;
    }

    /** Colori di un cuneo con spessore da dMin a dMax (larghezza pixel). */
    public static int[] cuneo(Cella c, Materiale m, double tc, double dMin, double dMax, int larghezza) {
        double[][] n = indiciSpettro(m, tc, VISIBILE);
        int[] riga = new int[larghezza];
        for (int x = 0; x < larghezza; x++) {
            double d = larghezza > 1 ? dMin + (dMax - dMin) * x / (larghezza - 1) : dMin;
            riga[x] = VISIBILE.colore(spettroCella(c, n, d, VISIBILE));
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
        public boolean incrociati = true;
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
        double[][] ind = indiciSpettro(m, tc, GOCCE);
        double rot = Math.toRadians(g.rotazioneDeg);
        double pol = -rot, an = -rot + (g.incrociati ? Math.PI / 2 : 0.0);
        double[] cp = new double[strati], sp = new double[strati], s2 = new double[strati], out = new double[GOCCE.size()];
        double[] n = new double[3];
        int[] img = new int[pixel * pixel];
        for (int r = 0; r < pixel; r++) {
            if (annulla != null && annulla.get()) return null;
            double y = -(-margine + 2 * margine * r / (pixel - 1));
            for (int c = 0; c < pixel; c++) {
                double x = -margine + 2 * margine * c / (pixel - 1);
                double h = Math.sqrt(Math.max(0, 1 - x * x - y * y));
                for (int k = 0; k < strati; k++) {
                    double z = -h + 2 * h * (k + 0.5) / strati;
                    direttore(g, x, y, z, n);
                    double phi = Math.atan2(n[1], n[0]);
                    double st = Math.min(1, Math.sqrt(n[0] * n[0] + n[1] * n[1]));
                    cp[k] = Math.cos(phi); sp[k] = Math.sin(phi); s2[k] = st * st;
                }
                double dz = 2 * h * (g.diametroUm / 2) / strati;
                trasmetti(strati, cp, sp, s2, dz, ind[0], ind[1], GOCCE.lamUm, pol, an, out);
                img[r * pixel + c] = GOCCE.colore(out);
            }
        }
        return img;
    }
}
