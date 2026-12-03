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
        t.twistDeg = 90; t.tiltCampoDeg = 30; t.rubbingDeg = 0; t.incrociati = false;
        s = new StringBuilder("tn");
        for (int x : Fisica.cuneo(t, e7, 40, 2, 10, 5)) s.append(' ').append(rgb(x));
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
