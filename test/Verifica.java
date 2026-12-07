import com.cammello98.lcopticspocket.Fisica;

/** Stampa gli stessi casi di verifica.py, per confrontare Java e Python. */
public class Verifica {
    static String rgb(int c) {
        return ((c >> 16) & 255) + "," + ((c >> 8) & 255) + "," + (c & 255);
    }

    public static void main(String[] a) {
        Fisica.Materiale m5 = Fisica.MATERIALI[0], e7 = Fisica.MATERIALI[1];
        Fisica.Cella c = new Fisica.Cella();
        double[] r = Fisica.riassunto(c, m5, 25, 550);
        System.out.printf(java.util.Locale.ROOT, "riassunto %.6f %.6f %.6f %.4f %.6f %.6f %.6f%n", r[0], r[1], r[2], r[3], r[4], r[5], r[6]);
        r = Fisica.riassunto(c, m5, 33, 550);
        System.out.printf(java.util.Locale.ROOT, "riassunto33 %.6f %.6f %.6f %.4f %.6f %.6f %.6f%n", r[0], r[1], r[2], r[3], r[4], r[5], r[6]);
        StringBuilder s = new StringBuilder("cuneo");
        for (int x : Fisica.cuneo(c, m5, 25, 0.5, 8, 6)) s.append(' ').append(rgb(x));
        System.out.println(s);
        Fisica.Cella t = new Fisica.Cella();
        t.twistDeg = 90; t.tiltCampoDeg = 30; t.rubbingDeg = 0; t.analizzatoreDeg = 0;
        s = new StringBuilder("tn");
        for (int x : Fisica.cuneo(t, e7, 40, 2, 10, 5)) s.append(' ').append(rgb(x));
        System.out.println(s);
        // materiale personalizzato con riferimento a 633 nm e 20 C, beta e Cauchy propri
        Fisica.Materiale u = new Fisica.Materiale("Mio", 1.502, 1.781, 104.0, 0.0071, 0.0152, 0.633, 20.0, 0.24);
        for (double tt : new double[]{-10, 20, 60, 103}) {
            double[] n = u.indici(0.48, tt);
            System.out.printf(java.util.Locale.ROOT, "mio%.0f %.8f %.8f%n", tt, n[0], n[1]);
        }
        s = new StringBuilder("miocuneo");
        for (int x : Fisica.cuneo(c, u, 70, 0.5, 8, 6)) s.append(' ').append(rgb(x));
        System.out.println(s);
        for (int k = 0; k < 4; k++) {
            Fisica.Goccia g = new Fisica.Goccia();
            g.configurazione = k; g.diametroUm = 9; g.assaDeg = 30; g.rotazioneDeg = 10;
            int[] img = Fisica.goccia(g, e7, 25, 7, 20, 1.15, null);
            s = new StringBuilder("goccia" + k);
            for (int x : img) s.append(' ').append(rgb(x));
            System.out.println(s);
        }
    }
}
