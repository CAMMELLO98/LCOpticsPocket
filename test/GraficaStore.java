import com.cammello98.lcopticspocket.Fisica;

import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Immagini per l'immagine in evidenza del Play Store, calcolate con lo stesso codice dell'app: gocce con
 * polarizzatori incrociati, circolari e lamina λ, la scala dei colori di "Dal colore" e il cuneo di Michel-Lévy.
 * Scrive file PPM nella cartella data come argomento; grafica_store.py li compone.
 */
public class GraficaStore {
    static void ppm(String file, int[] argb, int w, int h) throws IOException {
        try (FileOutputStream o = new FileOutputStream(file)) {
            o.write(("P6\n" + w + " " + h + "\n255\n").getBytes("US-ASCII"));
            byte[] b = new byte[w * h * 3];
            for (int i = 0; i < w * h; i++) {
                b[3 * i] = (byte) (argb[i] >> 16); b[3 * i + 1] = (byte) (argb[i] >> 8); b[3 * i + 2] = (byte) argb[i];
            }
            o.write(b);
        }
    }

    static Fisica.Compensatore lamina(int tipo, double angolo) {
        Fisica.Compensatore c = new Fisica.Compensatore();
        c.tipo = tipo; c.angoloDeg = angolo;
        return c;
    }

    public static void main(String[] a) throws IOException {
        String dir = a[0];
        Fisica.Materiale e7 = Fisica.MATERIALI[1], cb = Fisica.MATERIALI[0];
        int px = 300;

        Fisica.Goccia g = new Fisica.Goccia();                       // radiale, polarizzatori incrociati
        g.configurazione = 0; g.diametroUm = 10;
        ppm(dir + "/goccia_incrociati.ppm", Fisica.goccia(g, e7, 25, px, 48, 1.08, null, Fisica.VISIBILE), px, px);

        g.compensatoreSotto = lamina(Fisica.LAMINA_QUARTO, 45);     // polarizzatori circolari: la croce sparisce
        g.compensatore = lamina(Fisica.LAMINA_QUARTO, 135);
        ppm(dir + "/goccia_circolari.ppm", Fisica.goccia(g, e7, 25, px, 48, 1.08, null, Fisica.VISIBILE), px, px);

        Fisica.Goccia b = new Fisica.Goccia();                       // bipolare con la lamina λ
        b.configurazione = 2; b.diametroUm = 10; b.assaDeg = 35;
        b.compensatore = lamina(Fisica.LAMINA_LAMBDA, 45);
        ppm(dir + "/goccia_lambda.ppm", Fisica.goccia(b, e7, 25, px, 48, 1.08, null, Fisica.VISIBILE), px, px);

        int ordini = 6, colonne = 300;                               // scala di "Dal colore", luce bianca
        double[] gam = new double[ordini * colonne];
        for (int i = 0; i < gam.length; i++) gam[i] = i * 550.0 / colonne;
        double[] disp = Fisica.dispersioneRitardo(e7, 25, 550, Fisica.VISIBILE);
        ppm(dir + "/scala.ppm", Fisica.coloriRitardo(gam, disp, 90, null, null, Fisica.VISIBILE), colonne, ordini);

        int w = 1024;                                                // cuneo di Michel-Lévy (5CB, 0-6 µm)
        ppm(dir + "/cuneo.ppm", Fisica.cuneo(new Fisica.Cella(), cb, 25, 0, 6, w, Fisica.VISIBILE), w, 1);
        System.out.println("immagini pronte in " + dir);
    }
}
