package com.cammello98.lcopticspocket;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.Html;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.text.method.LinkMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * LC Optics Pocket: celle e gocce di cristallo liquido, cristalli e film solidi al microscopio polarizzatore,
 * e calcolo inverso di spessore e birifrangenza dal colore osservato.
 */
public class MainActivity extends Activity {

    static final String VERSIONE = "1.3.1";
    static final String PRIVACY_URL = "https://cammello98.github.io/LCOpticsPocket/privacy.html";
    static final int SFONDO = Color.parseColor("#202020"), PANNELLO = Color.parseColor("#2b2b2b"),
            TESTO = Color.parseColor("#f0f0f0"), TENUE = Color.parseColor("#9a9a9a"),
            ACCENTO = Color.parseColor("#0067c0"), AVVISO = Color.parseColor("#ffb74d");
    static final double D_MAX_CUNEO = 20.0, D_MAX_SOLIDI = 100.0, T_MIN = -20, T_MAX = 150;
    static final int PIXEL_GOCCIA = 180, STRATI_GOCCIA = 32;
    static final int APRI_FILE = 1, SALVA_FILE = 2;
    static final int CELLA = 0, GOCCIA = 1, SOLIDI = 2, INVERSO = 3;
    /** Scala del calcolo inverso: ORDINI righe da COLONNE campioni, ognuna lunga una lambda di calcolo. */
    static final int ORDINI = 6, COLONNE = 200;
    static final String[] CONF_IT = {"Radiale", "Pre-radiale", "Bipolare", "Radiale con escape"},
            CONF_EN = {"Radial", "Pre-radial", "Bipolar", "Escaped radial"};
    // stesso ordine delle costanti Fisica.BIANCA ... Fisica.SODIO
    static final String[] SORGENTI_IT = {"Bianca ideale (spettro piatto)", "Alogena (calda, 3200 K)",
            "Corpo nero: temperatura di colore a scelta", "LED bianco caldo (~3000 K)", "LED bianco freddo (~6500 K)",
            "LED blu (460 nm)", "LED verde (525 nm)", "LED rosso (630 nm)", "Lampada al sodio (589 nm)"},
            SORGENTI_EN = {"Ideal white (flat spectrum)", "Halogen (warm, 3200 K)",
            "Black body: choose the colour temperature", "Warm white LED (~3000 K)", "Cool white LED (~6500 K)",
            "Blue LED (460 nm)", "Green LED (525 nm)", "Red LED (630 nm)", "Sodium lamp (589 nm)"};
    // stesso ordine delle costanti Fisica.NESSUNA ... Fisica.CUNEO_QUARZO
    static final String[] LAMINE_IT = {"Nessuna", "Lamina λ (rosso di 1° ordine, 550 nm)", "Lamina λ/4 (137 nm)",
            "Cuneo di quarzo (ritardo regolabile)"},
            LAMINE_EN = {"None", "Full-wave plate λ (first-order red, 550 nm)", "Quarter-wave plate λ/4 (137 nm)",
            "Quartz wedge (adjustable retardation)"};
    static final double T_COLORE_MIN = 1500, T_COLORE_MAX = 12000, LAMBDA_MIN = 400, LAMBDA_MAX = 700;

    private boolean en;                             // interfaccia in inglese
    private SharedPreferences prefs;
    private final List<Fisica.Materiale> utente = new ArrayList<>();   // cristalli liquidi aggiunti dall'utente
    private final List<Fisica.Solido> solidiUtente = new ArrayList<>();

    private Fisica.Materiale materiale = Fisica.MATERIALI[0];
    private int indiceMateriale = 0;
    private double temperatura = 25;
    private final Fisica.Cella cella = new Fisica.Cella();
    private final Fisica.Goccia goccia = new Fisica.Goccia();
    private final Fisica.Sorgente sorgente = new Fisica.Sorgente();
    private final Fisica.Compensatore lamina = new Fisica.Compensatore();
    private Fisica.Spettro spCella = Fisica.VISIBILE, spGoccia = Fisica.GOCCE;   // pesati con la sorgente
    private double analizzatoreDeg = 90;
    private boolean conCampione = true;
    /** Lambda di calcolo (nm) e da dove viene: 0 riferimento 550 nm, 1 sorgente, 2 scelta a mano. */
    private double lambdaNm = 550, lambdaManualeNm = 550;
    private int origineLambda = 0;
    private boolean lambdaAMano = false;

    private final Fisica.Cella solCella = new Fisica.Cella();
    private Fisica.Solido solido = Fisica.SOLIDI[0];
    private int indiceSolido = 0;

    private int indiceInverso = 0;                  // 0 = cristallo liquido scelto sopra, poi i solidi
    private double spessoreNotoUm = 5;
    private double gammaSceltoNm = -1;              // ritardo del colore scelto nella scala, -1 = nessuno
    private int[] scalaInversa;

    private int scheda = CELLA;
    private Spinner spinnerMateriali, spinnerSolidi, spinnerInverso;
    private LinearLayout bloccoLC, pannelloCella, pannelloGoccia, pannelloSolidi, pannelloInverso;
    private final Button[] tabs = new Button[4];
    private TextView etTemperatura, statoGoccia, infoSolido, etLambda, risultatoInverso;
    private View coloreSorgente, coloreInverso;
    private LinearLayout rigaTemperaturaColore, rigaLambdaManuale, rigaRitardoCuneo, rigaAngoloLamina;
    private Vista vistaCella, vistaSolido;
    private ImageView immagineGoccia;
    private SeekBar barraAsse, barraSpessoreSolido;
    private TavolaColori tavola;

    private final ExecutorService lavoro = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private AtomicBoolean annulla = new AtomicBoolean();
    private final Runnable calcolaGocciaRitardato = this::calcolaGoccia;

    @Override
    protected void onCreate(Bundle stato) {
        super.onCreate(stato);
        prefs = getSharedPreferences("lcopticspocket", MODE_PRIVATE);
        String lingua = prefs.getString("lingua", "");
        en = lingua.isEmpty() ? !"it".equals(Locale.getDefault().getLanguage()) : lingua.equals("en");
        caricaMateriali();
        caricaSolidi();
        cella.compensatore = lamina;
        solCella.compensatore = lamina;
        solCella.spessoreUm = 30;
        String nomeIniziale = null;
        int schedaIniziale = CELLA;
        if (stato != null) {
            nomeIniziale = stato.getString("materiale");
            temperatura = stato.getDouble("temperatura", 25);
            schedaIniziale = stato.getInt("scheda", CELLA);
        }

        LinearLayout radice = new LinearLayout(this);
        radice.setOrientation(LinearLayout.VERTICAL);
        radice.setBackgroundColor(SFONDO);
        radice.addView(intestazione());
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(SFONDO);
        radice.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        if (Build.VERSION.SDK_INT >= 35) {
            // da Android 15 l'app va sotto barra di stato e di navigazione: lascia lo spazio a mano
            radice.setOnApplyWindowInsetsListener((v, ins) -> {
                Insets b = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(6), dp(14), dp(24));
        sv.addView(col);

        // ---------------------------------------------------------- schede
        LinearLayout r1 = new LinearLayout(this), r2 = new LinearLayout(this);
        r1.setPadding(0, dp(6), 0, dp(4));
        r2.setPadding(0, dp(4), 0, dp(4));
        String[] nomi = {t("Cella", "Cell"), t("Goccia", "Droplet"), t("Solidi", "Solids"), t("Dal colore", "From colour")};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            tabs[i] = scheda(nomi[i]);
            tabs[i].setOnClickListener(v -> mostraScheda(k));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % 2 == 1) lp.leftMargin = dp(8);
            (i < 2 ? r1 : r2).addView(tabs[i], lp);
        }
        col.addView(r1);
        col.addView(r2);

        // ---------------------------------------------------------- cristallo liquido e temperatura
        bloccoLC = colonna();
        bloccoLC.addView(etichetta(t("Cristallo liquido", "Liquid crystal")));
        LinearLayout rigaMat = new LinearLayout(this);
        rigaMat.setGravity(Gravity.CENTER_VERTICAL);
        spinnerMateriali = spinner(new String[0]);
        rigaMat.addView(spinnerMateriali, new LinearLayout.LayoutParams(0, -2, 1));
        rigaMat.addView(bottoneModifica(v -> apriEditor(materiale, indiceMateriale >= Fisica.MATERIALI.length)),
                new LinearLayout.LayoutParams(dp(52), dp(52)));
        bloccoLC.addView(rigaMat);
        spinnerMateriali.setOnItemSelectedListener(selezione(this::sceltoMateriale));
        riempiMateriali(nomeIniziale);
        etTemperatura = etichetta("");
        bloccoLC.addView(etTemperatura);
        bloccoLC.addView(barra((int) ((T_MAX - T_MIN) * 2), (int) Math.round((temperatura - T_MIN) * 2),
                v -> { temperatura = v / 2.0 + T_MIN; aggiornaTutto(); }));
        col.addView(bloccoLC);

        pannelloCella = costruisciCella();
        pannelloGoccia = costruisciGoccia();
        pannelloSolidi = costruisciSolidi();
        pannelloInverso = costruisciInverso();
        col.addView(pannelloCella);
        col.addView(pannelloGoccia);
        col.addView(pannelloSolidi);
        col.addView(pannelloInverso);
        col.addView(costruisciMicroscopio());

        setContentView(radice);
        aggiornaLambda();
        mostraScheda(schedaIniziale);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("materiale", materiale.nome);
        out.putDouble("temperatura", temperatura);
        out.putInt("scheda", scheda);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        annulla.set(true);
        lavoro.shutdownNow();
    }

    private String t(String italiano, String inglese) {
        return en ? inglese : italiano;
    }

    private Locale loc() {
        return en ? Locale.US : Locale.ITALIAN;
    }

    // ------------------------------------------------------------------ vista comune a cella e solidi

    /** Quadrato del colore con i numeri, cuneo di spessori e spettro trasmesso. */
    private static final class Vista {
        View quadrato;
        TextView numeri;
        ImageView cuneo;
        Grafico grafico;
        double dMax;
    }

    private Vista costruisciVista(LinearLayout p, double dMax) {
        Vista v = new Vista();
        v.dMax = dMax;
        LinearLayout riga = new LinearLayout(this);
        riga.setGravity(Gravity.CENTER_VERTICAL);
        v.quadrato = new View(this);
        riga.addView(v.quadrato, new LinearLayout.LayoutParams(dp(96), dp(96)));
        v.numeri = new TextView(this);
        v.numeri.setTextColor(TESTO);
        v.numeri.setTextSize(14);
        v.numeri.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
        np.leftMargin = dp(12);
        riga.addView(v.numeri, np);
        p.addView(riga);

        p.addView(etichetta(t("Cuneo da 0 a " + (int) dMax + " µm (la linea bianca è lo spessore scelto)",
                "Wedge from 0 to " + (int) dMax + " µm (the white line is the chosen thickness)")));
        v.cuneo = new ImageView(this);
        v.cuneo.setScaleType(ImageView.ScaleType.FIT_XY);
        p.addView(v.cuneo, new LinearLayout.LayoutParams(-1, dp(44)));

        p.addView(etichetta(t("Spettro 400–700 nm: area = emissione della sorgente, linea = luce trasmessa",
                "Spectrum 400–700 nm: area = light source emission, line = transmitted light")));
        v.grafico = new Grafico(this);
        p.addView(v.grafico, new LinearLayout.LayoutParams(-1, dp(120)));
        return v;
    }

    /** Colore, cuneo e spettro della cella c (anche un solido) con i numeri già pronti in testo. */
    private void disegnaVista(Vista v, Fisica.Cella c, Fisica.Materiale m, double tc, String testo) {
        double[] tr = Fisica.spettroCella(c, m, tc, c.spessoreUm, spCella);
        v.quadrato.setBackground(riquadro(spCella.colore(tr), 10));
        String tot = String.format(loc(), "T_tot = %.0f %%", spCella.trasmissioneVisiva(tr) * 100);
        v.numeri.setText(pedici(testo + tot));

        int w = 360, h = 8;
        int[] riga = Fisica.cuneo(c, m, tc, 0, v.dMax, w, spCella);
        int[] px = new int[w * h];
        int marca = (int) Math.round(c.spessoreUm / v.dMax * (w - 1));
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                px[y * w + x] = Math.abs(x - marca) <= 1 ? Color.WHITE : riga[x];
        v.cuneo.setImageBitmap(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888));

        Fisica.Spettro fine = new Fisica.Spettro(LAMBDA_MIN, LAMBDA_MAX, 0.5);
        double[] tf = Fisica.spettroCella(c, m, tc, c.spessoreUm, fine);
        double[] em = new double[fine.size()];
        double max = 0;
        for (int i = 0; i < em.length; i++) { em[i] = sorgente.emissione(fine.lamNm[i]); max = Math.max(max, em[i]); }
        for (int i = 0; i < em.length; i++) em[i] = max > 0 ? em[i] / max : 0;
        v.grafico.imposta(fine.lamNm, tf, em);
    }

    /** "λ = 550 nm (riferimento)" e simili. */
    private String rigaLambda() {
        String[] o = en ? new String[]{"reference", "source", "manual"} : new String[]{"riferimento", "sorgente", "manuale"};
        return String.format(loc(), "λ = %s nm (%s)\n", numeroLambda(), o[origineLambda]);
    }

    private String numeroLambda() {
        return Math.abs(lambdaNm - Math.round(lambdaNm)) < 0.05 ? String.valueOf(Math.round(lambdaNm))
                : String.format(loc(), "%.1f", lambdaNm);
    }

    // ------------------------------------------------------------------ cella

    private LinearLayout costruisciCella() {
        LinearLayout p = colonna();
        vistaCella = costruisciVista(p, D_MAX_CUNEO);
        p.addView(slider(t("Spessore", "Thickness"), 200, 50,
                v -> { cella.spessoreUm = v / 10.0; return String.format(loc(), "%.1f µm", cella.spessoreUm); }, this::aggiornaCella));
        p.addView(slider(t("Angolo direttore–polarizzatore", "Director–polarizer angle"), 90, 45,
                v -> { cella.rubbingDeg = v; return v + "°"; }, this::aggiornaCella));
        p.addView(slider("Twist", 180, 0, v -> { cella.twistDeg = v; return v + "°" + (v == 90 ? " (TN)" : ""); }, this::aggiornaCella));
        p.addView(slider(t("Inclinazione da campo elettrico", "Tilt from electric field"), 90, 0,
                v -> { cella.tiltCampoDeg = v; return v + "°"; }, this::aggiornaCella));
        return p;
    }

    private void aggiornaCella() {
        if (scheda != CELLA) return;
        cella.analizzatoreDeg = analizzatoreDeg;
        cella.campione = conCampione;
        double[] r = Fisica.riassunto(cella, materiale, temperatura, lambdaNm);
        String mezza = Double.isInfinite(r[5]) ? "—" : String.format(loc(), "%.2f µm", r[5]);
        String testo = conCampione
                ? rigaLambda() + String.format(loc(), "n_o = %.4f\nn_e = %.4f\nΔn = %.4f\nΓ = %.0f nm\n"
                        + t("ordine", "order") + " = %.2f\nT = %.0f %%\nd(λ/2) = %s\n",
                        r[0], r[1], r[2], r[3], r[4], r[6] * 100, mezza)
                : t("Senza campione", "No sample") + "\n" + rigaLambda() + String.format(loc(), "T = %.0f %%\n", r[6] * 100);
        disegnaVista(vistaCella, cella, materiale, temperatura, testo);
    }

    // ------------------------------------------------------------------ solidi

    private LinearLayout costruisciSolidi() {
        LinearLayout p = colonna();
        p.addView(etichetta(t("Cristallo o film solido", "Solid crystal or film")));
        LinearLayout riga = new LinearLayout(this);
        riga.setGravity(Gravity.CENTER_VERTICAL);
        spinnerSolidi = spinner(new String[0]);
        riga.addView(spinnerSolidi, new LinearLayout.LayoutParams(0, -2, 1));
        riga.addView(bottoneModifica(v -> apriEditorSolido(solido, indiceSolido >= Fisica.SOLIDI.length)),
                new LinearLayout.LayoutParams(dp(52), dp(52)));
        p.addView(riga);
        spinnerSolidi.setOnItemSelectedListener(selezione(this::sceltoSolido));
        infoSolido = etichetta("");
        p.addView(infoSolido);

        vistaSolido = costruisciVista(p, D_MAX_SOLIDI);
        LinearLayout sp = slider(t("Spessore", "Thickness"), (int) (D_MAX_SOLIDI * 10), (int) (solCella.spessoreUm * 10),
                v -> { solCella.spessoreUm = Math.max(0.1, v / 10.0); return String.format(loc(), "%.1f µm", solCella.spessoreUm); },
                this::aggiornaSolidi);
        barraSpessoreSolido = (SeekBar) sp.getChildAt(1);
        p.addView(sp);
        p.addView(slider(t("Angolo asse ottico–polarizzatore", "Optic axis–polarizer angle"), 90, 45,
                v -> { solCella.rubbingDeg = v; return v + "°"; }, this::aggiornaSolidi));
        p.addView(slider(t("Inclinazione dell'asse ottico fuori dal piano", "Tilt of the optic axis out of the plane"), 90, 0,
                v -> {
                    solCella.tiltDeg = v;
                    return v + "°" + (v == 0 ? t(" (nel piano: Δn massima)", " (in the plane: maximum Δn)")
                            : v == 90 ? t(" (lungo la luce: estinzione)", " (along the light: extinction)") : "");
                }, this::aggiornaSolidi));
        riempiSolidi(null);
        return p;
    }

    private String nomeSolido(Fisica.Solido s) {
        return en ? s.nomeEn : s.nome;
    }

    private Fisica.Solido solidoIn(int i) {
        return i < Fisica.SOLIDI.length ? Fisica.SOLIDI[i] : solidiUtente.get(i - Fisica.SOLIDI.length);
    }

    private String[] nomiSolidi() {
        String[] v = new String[Fisica.SOLIDI.length + solidiUtente.size()];
        for (int i = 0; i < v.length; i++) v[i] = nomeSolido(solidoIn(i));
        return v;
    }

    private void riempiSolidi(String daSelezionare) {
        List<String> voci = new ArrayList<>();
        for (String s : nomiSolidi()) voci.add(s);
        voci.add("＋ " + t("Nuovo materiale solido…", "New solid material…"));
        spinnerSolidi.setAdapter(adattatore(voci.toArray(new String[0])));
        int idx = 0;
        for (int i = 0; i < voci.size() - 1; i++)
            if (solidoIn(i).nome.equals(daSelezionare)) idx = i;
        indiceSolido = idx;
        solido = solidoIn(idx);
        spinnerSolidi.setSelection(idx);
        if (spinnerInverso != null) riempiInverso();
    }

    private void sceltoSolido(int pos) {
        if (pos == Fisica.SOLIDI.length + solidiUtente.size()) {       // "+ Nuovo materiale solido…"
            spinnerSolidi.setSelection(indiceSolido);
            apriEditorSolido(solido, false);
            return;
        }
        if (pos == indiceSolido && solidoIn(pos) == solido && infoSolido.getText().length() > 0) return;
        indiceSolido = pos;
        solido = solidoIn(pos);
        barraSpessoreSolido.setProgress((int) Math.round(Math.min(D_MAX_SOLIDI, solido.spessoreTipicoUm) * 10));
        aggiornaSolidi();
    }

    private void aggiornaSolidi() {
        if (infoSolido == null || scheda != SOLIDI) return;
        double[] n0 = solido.indici(lambdaNm / 1000, 25);
        boolean positivo = n0[1] > n0[0];
        infoSolido.setText(pedici(t("Uniassico ", "Uniaxial, ") + (positivo ? t("positivo (+): n_e > n_o", "positive (+): n_e > n_o")
                : t("negativo (−): n_e < n_o", "negative (−): n_e < n_o"))));
        solCella.analizzatoreDeg = analizzatoreDeg;
        solCella.campione = conCampione;
        double[] r = Fisica.riassuntoEfficace(solCella, solido, 25, lambdaNm);
        String testo;
        if (conCampione) {
            String mezza = Double.isInfinite(r[6]) ? "—" : String.format(loc(), "%.1f µm", r[6]);
            testo = rigaLambda() + String.format(loc(), "n_o = %.4f\nn_e = %.4f\nΔn = %+.4f\n", r[0], r[1], r[2])
                    + (solCella.tiltDeg > 0 ? String.format(loc(), "Δn' = %+.4f\n", r[3]) : "")
                    + String.format(loc(), "Γ = %.0f nm\n" + t("ordine", "order") + " = %.2f\nT = %.0f %%\nd(λ/2) = %s\n",
                            r[4], r[5], r[7] * 100, mezza);
        } else {
            testo = t("Senza campione", "No sample") + "\n" + rigaLambda() + String.format(loc(), "T = %.0f %%\n", r[7] * 100);
        }
        disegnaVista(vistaSolido, solCella, solido, 25, testo);
    }

    // ------------------------------------------------------------------ calcolo inverso dal colore

    private LinearLayout costruisciInverso() {
        LinearLayout p = colonna();
        p.addView(etichetta(t("Materiale del campione", "Sample material")));
        spinnerInverso = spinner(new String[0]);
        spinnerInverso.setOnItemSelectedListener(selezione(i -> {
            if (i == indiceInverso) return;
            indiceInverso = i;
            aggiornaInverso();
        }));
        p.addView(spinnerInverso);
        riempiInverso();

        TextView spiega = etichetta(t("Tutti i colori che può dare un campione birifrangente con il microscopio impostato "
                + "qui sotto (sorgente, filtro, analizzatore, lamina), con l'asse lento del campione a 45° dal "
                + "polarizzatore. Ogni riga è un ordine, lunga una λ. Tocca il colore che vedi al microscopio.",
                "All the colours a birefringent sample can give with the microscope set up below (source, filter, "
                + "analyzer, plate), with the slow axis of the sample at 45° from the polarizer. Each row is one order, "
                + "one λ long. Tap the colour you see in the microscope."));
        p.addView(spiega);
        tavola = new TavolaColori(this);
        tavola.setContentDescription(t("Scala dei colori: tocca un colore", "Colour chart: tap a colour"));
        tavola.ascolta = i -> { gammaSceltoNm = gammaDi(i); mostraRisultatoInverso(); };
        p.addView(tavola, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout riga = new LinearLayout(this);
        riga.setGravity(Gravity.CENTER_VERTICAL);
        riga.setPadding(0, dp(12), 0, 0);
        coloreInverso = new View(this);
        riga.addView(coloreInverso, new LinearLayout.LayoutParams(dp(64), dp(64)));
        risultatoInverso = new TextView(this);
        risultatoInverso.setTextColor(TESTO);
        risultatoInverso.setTextSize(14);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1);
        rp.leftMargin = dp(12);
        riga.addView(risultatoInverso, rp);
        p.addView(riga);

        p.addView(slider(t("Spessore noto (per ricavare Δn)", "Known thickness (to get Δn)"), 1000, (int) (spessoreNotoUm * 10),
                v -> { spessoreNotoUm = Math.max(0.1, v / 10.0); return String.format(loc(), "%.1f µm", spessoreNotoUm); },
                this::mostraRisultatoInverso));
        return p;
    }

    private void riempiInverso() {
        String[] s = nomiSolidi();
        String[] v = new String[s.length + 1];
        v[0] = t("Cristallo liquido scelto sopra", "Liquid crystal chosen above");
        System.arraycopy(s, 0, v, 1, s.length);
        if (indiceInverso >= v.length) indiceInverso = 0;
        spinnerInverso.setAdapter(adattatore(v));
        spinnerInverso.setSelection(indiceInverso);
    }

    private Fisica.Materiale materialeInverso() {
        return indiceInverso == 0 ? materiale : solidoIn(indiceInverso - 1);
    }

    private String nomeMaterialeInverso() {
        if (indiceInverso > 0) return nomeSolido(solidoIn(indiceInverso - 1));
        String nome = indiceMateriale < Fisica.MATERIALI.length ? nomePreset(indiceMateriale) : materiale.nome;
        return String.format(loc(), t("%s a %.1f °C", "%s at %.1f °C"), nome, temperatura);
    }

    /** Ritardo (nm) della posizione i della scala. */
    private double gammaDi(int i) {
        return i * lambdaNm / COLONNE;
    }

    private void aggiornaInverso() {
        if (tavola == null || scheda != INVERSO) return;
        int n = ORDINI * COLONNE;
        double[] g = new double[n];
        for (int i = 0; i < n; i++) g[i] = gammaDi(i);
        double[] disp = Fisica.dispersioneRitardo(materialeInverso(), temperatura, lambdaNm, spCella);
        scalaInversa = Fisica.coloriRitardo(g, disp, analizzatoreDeg, lamina, spCella);
        String[] et = new String[ORDINI];
        for (int k = 0; k < ORDINI; k++) et[k] = en ? (k + 1) + (k == 0 ? "st" : k == 1 ? "nd" : k == 2 ? "rd" : "th") : (k + 1) + "°";
        tavola.imposta(scalaInversa, ORDINI, COLONNE, et);
        mostraRisultatoInverso();
    }

    private void mostraRisultatoInverso() {
        if (risultatoInverso == null || scalaInversa == null) return;
        int sceltaInversa = gammaSceltoNm < 0 ? -1 : (int) Math.round(gammaSceltoNm * COLONNE / lambdaNm);
        if (sceltaInversa < 0 || sceltaInversa >= scalaInversa.length) {
            coloreInverso.setBackground(riquadro(Color.TRANSPARENT, 10));
            risultatoInverso.setText(t("Tocca un colore nella scala.", "Tap a colour in the chart."));
            tavola.segna(-1, new int[0]);
            return;
        }
        double gamma = gammaDi(sceltaInversa);
        int[] alt = Fisica.simili(scalaInversa, sceltaInversa, 10, COLONNE * 3 / 20, 4);
        tavola.segna(sceltaInversa, alt);
        coloreInverso.setBackground(riquadro(scalaInversa[sceltaInversa], 10));

        Fisica.Materiale m = materialeInverso();
        double[] nn = m.indici(lambdaNm / 1000, temperatura);
        double dn = Math.abs(nn[1] - nn[0]);
        StringBuilder s = new StringBuilder();
        s.append(String.format(loc(), "Γ = %.0f nm  (" + t("ordine", "order") + " %.2f, λ = %s nm)\n",
                gamma, gamma / lambdaNm, numeroLambda()));
        if (dn < 1e-6) {
            s.append(t("Il materiale è isotropo a questa temperatura: lo spessore non si può ricavare.",
                    "The material is isotropic at this temperature: the thickness cannot be found."));
        } else {
            s.append(String.format(loc(), t("Spessore con %s (Δn = %.4f): d = %s", "Thickness with %s (Δn = %.4f): d = %s"),
                    nomeMaterialeInverso(), dn, spessore(gamma / dn)));
        }
        s.append(String.format(loc(), t("\nBirifrangenza con lo spessore noto (%.1f µm): Δn = Γ/d = %.4f",
                "\nBirefringence with the known thickness (%.1f µm): Δn = Γ/d = %.4f"),
                spessoreNotoUm, gamma / 1000 / spessoreNotoUm));
        if (alt.length > 0) {
            s.append(t("\nColore simile anche a: ", "\nSimilar colour also at: "));
            for (int k = 0; k < alt.length; k++) {
                double ga = gammaDi(alt[k]);
                if (k > 0) s.append(", ");
                s.append(String.format(loc(), "Γ ≈ %.0f nm", ga));
                if (dn >= 1e-6) s.append(" (d ≈ ").append(spessore(ga / dn)).append(")");
            }
            s.append(t(" — per distinguerli conta le frange o usa una lamina.",
                    " — to tell them apart count the fringes or use a plate."));
        }
        risultatoInverso.setText(s.toString());
    }

    private String spessore(double gammaSuDnNm) {
        double um = gammaSuDnNm / 1000;
        return String.format(loc(), um < 10 ? "%.2f µm" : "%.1f µm", um);
    }

    // ------------------------------------------------------------------ microscopio (comune)

    private LinearLayout costruisciMicroscopio() {
        LinearLayout p = colonna();
        p.setPadding(0, dp(18), 0, 0);
        TextView titolo = etichetta(t("Microscopio", "Microscope"));
        titolo.setTextColor(TESTO);
        titolo.setTextSize(16);
        titolo.setTypeface(Typeface.DEFAULT_BOLD);
        p.addView(titolo);

        p.addView(etichetta(t("Sorgente luminosa", "Light source")));
        LinearLayout riga = new LinearLayout(this);
        riga.setGravity(Gravity.CENTER_VERTICAL);
        Spinner ss = spinner(en ? SORGENTI_EN : SORGENTI_IT);
        riga.addView(ss, new LinearLayout.LayoutParams(0, -2, 1));
        coloreSorgente = new View(this);
        coloreSorgente.setContentDescription(t("Colore della sorgente", "Colour of the light source"));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(40), dp(40));
        cp.leftMargin = dp(10);
        riga.addView(coloreSorgente, cp);
        p.addView(riga);
        ss.setOnItemSelectedListener(selezione(i -> {
            if (i == sorgente.tipo) return;
            sorgente.tipo = i;
            aggiornaSorgente();
        }));

        rigaTemperaturaColore = slider(t("Temperatura di colore", "Colour temperature"),
                (int) ((T_COLORE_MAX - T_COLORE_MIN) / 100), (int) ((sorgente.temperaturaK - T_COLORE_MIN) / 100),
                v -> {
                    sorgente.temperaturaK = T_COLORE_MIN + 100 * v;
                    return (int) sorgente.temperaturaK + " K" + (sorgente.temperaturaK < 4000 ? t(" (calda)", " (warm)")
                            : sorgente.temperaturaK > 6000 ? t(" (fredda)", " (cool)") : "");
                }, this::aggiornaSorgente);
        rigaTemperaturaColore.setVisibility(View.GONE);
        p.addView(rigaTemperaturaColore);

        // filtro passa-banda: intervallo di lunghezze d'onda emesse, a passi di 5 nm
        int passi = (int) ((LAMBDA_MAX - LAMBDA_MIN) / 5);
        TextView etFiltro = etichetta("");
        p.addView(etFiltro);
        SeekBar[] b = new SeekBar[2];
        Runnable testoFiltro = () -> etFiltro.setText(String.format(loc(),
                t("Banda emessa (filtro): da %.0f a %.0f nm", "Emitted band (filter): %.0f to %.0f nm"),
                sorgente.lamMinNm, sorgente.lamMaxNm));
        b[0] = barra(passi, 0, v -> {
            sorgente.lamMinNm = LAMBDA_MIN + 5 * v;
            if (b[1] != null && b[1].getProgress() < v + 1) b[1].setProgress(Math.min(passi, v + 1));
            testoFiltro.run();
            aggiornaSorgente();
        });
        b[1] = barra(passi, passi, v -> {
            sorgente.lamMaxNm = LAMBDA_MIN + 5 * v;
            if (b[0].getProgress() > v - 1) b[0].setProgress(Math.max(0, v - 1));
            testoFiltro.run();
            aggiornaSorgente();
        });
        b[0].setContentDescription(t("Inizio della banda", "Start of the band"));
        b[1].setContentDescription(t("Fine della banda", "End of the band"));
        testoFiltro.run();
        p.addView(b[0]);
        p.addView(b[1]);

        // lambda di calcolo: automatica o scelta a mano
        etLambda = etichetta("");
        p.addView(etLambda);
        p.addView(interruttore(t("Scegli λ a mano", "Set λ by hand"), false, v -> {
            lambdaAMano = v;
            rigaLambdaManuale.setVisibility(v ? View.VISIBLE : View.GONE);
            aggiornaLambda();
            aggiornaTutto();
        }));
        rigaLambdaManuale = slider(t("λ manuale", "Manual λ"), (int) (LAMBDA_MAX - LAMBDA_MIN), (int) (lambdaManualeNm - LAMBDA_MIN),
                v -> { lambdaManualeNm = LAMBDA_MIN + v; return (int) lambdaManualeNm + " nm"; },
                () -> { aggiornaLambda(); aggiornaTutto(); });
        rigaLambdaManuale.setVisibility(View.GONE);
        p.addView(rigaLambdaManuale);

        p.addView(slider(t("Angolo tra polarizzatore e analizzatore", "Angle between polarizer and analyzer"), 180, 90,
                v -> {
                    analizzatoreDeg = v;
                    return v + "°" + (v == 90 ? t(" (incrociati)", " (crossed)")
                            : v == 0 || v == 180 ? t(" (paralleli)", " (parallel)") : "");
                }, this::aggiornaTutto));

        // lamina compensatrice tra campione e analizzatore
        p.addView(etichetta(t("Lamina compensatrice (tra campione e analizzatore)", "Compensator plate (between sample and analyzer)")));
        Spinner sl = spinner(en ? LAMINE_EN : LAMINE_IT);
        p.addView(sl);
        rigaRitardoCuneo = slider(t("Ritardo del cuneo a 550 nm", "Wedge retardation at 550 nm"), 500, (int) (lamina.ritardoCuneoNm / 5),
                v -> { lamina.ritardoCuneoNm = 5 * v; return (int) lamina.ritardoCuneoNm + " nm"; }, this::aggiornaTutto);
        rigaAngoloLamina = slider(t("Asse lento della lamina rispetto al polarizzatore", "Slow axis of the plate from the polarizer"),
                180, (int) lamina.angoloDeg, v -> { lamina.angoloDeg = v; return v + "°"; }, this::aggiornaTutto);
        rigaRitardoCuneo.setVisibility(View.GONE);
        rigaAngoloLamina.setVisibility(View.GONE);
        p.addView(rigaRitardoCuneo);
        p.addView(rigaAngoloLamina);
        sl.setOnItemSelectedListener(selezione(i -> {
            if (i == lamina.tipo) return;
            lamina.tipo = i;
            rigaRitardoCuneo.setVisibility(i == Fisica.CUNEO_QUARZO ? View.VISIBLE : View.GONE);
            rigaAngoloLamina.setVisibility(i == Fisica.NESSUNA ? View.GONE : View.VISIBLE);
            aggiornaTutto();
        }));

        p.addView(interruttore(t("Senza campione (solo luce, polarizzatori e lamina)", "No sample (light, polarizers and plate only)"),
                false, v -> { conCampione = !v; aggiornaTutto(); }));
        return p;
    }

    /** Ricostruisce gli spettri pesati con la sorgente e ricalcola tutto. */
    private void aggiornaSorgente() {
        if (rigaTemperaturaColore != null)
            rigaTemperaturaColore.setVisibility(sorgente.tipo == Fisica.CORPO_NERO ? View.VISIBLE : View.GONE);
        spCella = Fisica.Spettro.per(sorgente, 31, 10);
        spGoccia = Fisica.Spettro.per(sorgente, 13, 25);
        aggiornaLambda();
        aggiornaTutto();
    }

    /** Sceglie la lambda di calcolo (automatica dalla sorgente o a mano) e aggiorna la sua etichetta. */
    private void aggiornaLambda() {
        if (lambdaAMano) {
            lambdaNm = lambdaManualeNm;
            origineLambda = 2;
        } else {
            double[] a = Fisica.lambdaAutomatica(sorgente);
            lambdaNm = a[0];
            origineLambda = (int) a[1];
        }
        if (etLambda == null) return;
        String perche = origineLambda == 2 ? t("scelta a mano", "set by hand")
                : origineLambda == 1 ? t("centro della luce (quasi monocromatica o filtrata)",
                        "centre of the light (nearly monochromatic or filtered)")
                : t("riferimento (spettro largo)", "reference (broad spectrum)");
        etLambda.setText(String.format(loc(), t("λ di calcolo: %s nm, %s", "Calculation λ: %s nm, %s"), numeroLambda(), perche));
    }

    // ------------------------------------------------------------------ goccia

    private LinearLayout costruisciGoccia() {
        LinearLayout p = colonna();
        immagineGoccia = new Quadrata(this);
        immagineGoccia.setScaleType(ImageView.ScaleType.FIT_CENTER);
        immagineGoccia.setBackgroundColor(Color.BLACK);
        p.addView(immagineGoccia, new LinearLayout.LayoutParams(-1, -2));
        statoGoccia = etichetta("");
        statoGoccia.setGravity(Gravity.CENTER_HORIZONTAL);
        p.addView(statoGoccia);

        p.addView(etichetta(t("Configurazione del direttore", "Director configuration")));
        Spinner sc = spinner(en ? CONF_EN : CONF_IT);
        sc.setOnItemSelectedListener(selezione(i -> {
            goccia.configurazione = i;
            barraAsse.setEnabled(i != 0);
            programmaGoccia();
        }));
        p.addView(sc);
        p.addView(slider(t("Diametro", "Diameter"), 40, 10,
                v -> { goccia.diametroUm = Math.max(1, v); return (int) goccia.diametroUm + " µm"; }, this::programmaGoccia));
        LinearLayout asse = slider(t("Asse / posizione del difetto", "Axis / defect position"), 180, 45,
                v -> { goccia.assaDeg = v; return v + "°"; }, this::programmaGoccia);
        barraAsse = (SeekBar) asse.getChildAt(1);
        barraAsse.setEnabled(false);
        p.addView(asse);
        p.addView(slider(t("Rotazione del tavolino", "Stage rotation"), 90, 0,
                v -> { goccia.rotazioneDeg = v; return v + "°"; }, this::programmaGoccia));
        return p;
    }

    /** Ricalcola la goccia poco dopo l'ultimo movimento dei cursori. */
    private void programmaGoccia() {
        if (statoGoccia == null || scheda != GOCCIA) return;
        ui.removeCallbacks(calcolaGocciaRitardato);
        ui.postDelayed(calcolaGocciaRitardato, 120);
    }

    private void calcolaGoccia() {
        annulla.set(true);
        final AtomicBoolean mio = new AtomicBoolean();
        annulla = mio;
        goccia.analizzatoreDeg = analizzatoreDeg;
        goccia.campione = conCampione;
        goccia.compensatore = lamina;
        final Fisica.Goccia g = copia(goccia);
        final Fisica.Spettro sp = spGoccia;
        final Fisica.Materiale m = materiale;
        final double tc = temperatura;
        statoGoccia.setText(t("Calcolo in corso…", "Computing…"));
        lavoro.execute(() -> {
            long t0 = System.currentTimeMillis();
            int[] px = Fisica.goccia(g, m, tc, PIXEL_GOCCIA, STRATI_GOCCIA, 1.15, mio, sp);
            if (px == null) return;
            Bitmap b = Bitmap.createBitmap(px, PIXEL_GOCCIA, PIXEL_GOCCIA, Bitmap.Config.ARGB_8888);
            long ms = System.currentTimeMillis() - t0;
            ui.post(() -> {
                if (mio.get()) return;
                immagineGoccia.setImageBitmap(b);
                int a = (int) Math.round(g.analizzatoreDeg);
                String pol = String.format(loc(), t("polarizzatori a %d°", "polarizers at %d°"), a)
                        + (a == 90 ? t(" (incrociati)", " (crossed)") : a == 0 || a == 180 ? t(" (paralleli)", " (parallel)") : "");
                if (g.compensatore != null && g.compensatore.tipo != Fisica.NESSUNA)
                    pol += String.format(loc(), t(", lamina %.0f nm a %.0f°", ", %.0f nm plate at %.0f°"),
                            g.compensatore.ritardoNm(), g.compensatore.angoloDeg);
                String cosa = g.campione ? String.format(loc(), "%s, %.0f µm", (en ? CONF_EN : CONF_IT)[g.configurazione], g.diametroUm)
                        : t("Senza goccia", "No droplet");
                statoGoccia.setText(String.format(loc(), t("%s, %s — calcolata in %.1f s", "%s, %s — computed in %.1f s"),
                        cosa, pol, ms / 1000.0));
            });
        });
    }

    private static Fisica.Goccia copia(Fisica.Goccia s) {
        Fisica.Goccia g = new Fisica.Goccia();
        g.configurazione = s.configurazione; g.diametroUm = s.diametroUm; g.assaDeg = s.assaDeg;
        g.rotazioneDeg = s.rotazioneDeg; g.offsetDifetto = s.offsetDifetto;
        g.analizzatoreDeg = s.analizzatoreDeg; g.campione = s.campione;
        g.compensatore = s.compensatore == null ? null : s.compensatore.copia();
        return g;
    }

    // ------------------------------------------------------------------ cristalli liquidi

    private String nomePreset(int i) {
        String n = Fisica.MATERIALI[i].nome;
        return en ? n.replace("basso Δn", "low Δn") : n;
    }

    private Fisica.Materiale materialeIn(int i) {
        return i < Fisica.MATERIALI.length ? Fisica.MATERIALI[i] : utente.get(i - Fisica.MATERIALI.length);
    }

    /** Ricostruisce l'elenco: predefiniti, quelli dell'utente, poi la voce per aggiungerne uno. */
    private void riempiMateriali(String daSelezionare) {
        List<String> voci = new ArrayList<>();
        for (int i = 0; i < Fisica.MATERIALI.length; i++) voci.add(nomePreset(i));
        for (Fisica.Materiale m : utente) voci.add(m.nome);
        voci.add("＋ " + t("Nuovo materiale…", "New material…"));
        spinnerMateriali.setAdapter(adattatore(voci.toArray(new String[0])));
        int idx = 0;
        for (int i = 0; i < voci.size() - 1; i++)
            if (materialeIn(i).nome.equals(daSelezionare)) idx = i;
        indiceMateriale = idx;
        materiale = materialeIn(idx);
        spinnerMateriali.setSelection(idx);
    }

    private void sceltoMateriale(int pos) {
        if (pos == Fisica.MATERIALI.length + utente.size()) {        // "+ Nuovo materiale…"
            spinnerMateriali.setSelection(indiceMateriale);
            apriEditor(materiale, false);
            return;
        }
        if (pos == indiceMateriale && materialeIn(pos) == materiale) return;
        indiceMateriale = pos;
        materiale = materialeIn(pos);
        aggiornaTutto();
    }

    private void caricaMateriali() {
        utente.clear();
        String s = prefs.getString("materiali", "");
        if (s.isEmpty()) return;
        try {
            utente.addAll(Libreria.leggi(s, new int[1]));
        } catch (JSONException | RuntimeException ignorata) {
            // dati salvati illeggibili: si riparte senza materiali personalizzati
        }
    }

    private void salvaMateriali() {
        try {
            prefs.edit().putString("materiali", Libreria.json(utente)).apply();
        } catch (JSONException e) {
            avviso(e.getMessage());
        }
    }

    private String[] problemi() {
        return en ? new String[]{"Enter a name", "n_o and n_e must be between 1 and 3",
                "The reference wavelength must be between 300 and 2000 nm", "Temperature below absolute zero",
                "The reference temperature must be below T_NI", "β must be between 0.05 and 1",
                "Cauchy coefficients must be between -0.05 and 0.1 µm²"}
            : new String[]{"Scrivi un nome", "n_o e n_e devono essere tra 1 e 3",
                "La λ di riferimento deve essere tra 300 e 2000 nm", "Temperatura sotto lo zero assoluto",
                "La temperatura di riferimento deve essere sotto T_NI", "β deve essere tra 0,05 e 1",
                "I coefficienti di Cauchy devono essere tra -0,05 e 0,1 µm²"};
    }

    /** true se il nome è già usato da un altro materiale (escluso quello che si sta modificando). */
    private boolean nomeOccupato(String nome, Fisica.Materiale escluso) {
        for (int i = 0; i < Fisica.MATERIALI.length; i++)
            if (Fisica.MATERIALI[i].nome.equalsIgnoreCase(nome) || nomePreset(i).equalsIgnoreCase(nome)) return true;
        for (Fisica.Materiale m : utente)
            if (m != escluso && m.nome.equalsIgnoreCase(nome)) return true;
        return false;
    }

    /**
     * Finestra per creare o modificare un materiale. Con esistente=false i campi partono dai valori di base
     * (il materiale scelto), così si può copiare un predefinito e cambiare solo ciò che serve.
     */
    private void apriEditor(Fisica.Materiale base, boolean esistente) {
        LinearLayout f = colonna();
        f.setPadding(dp(22), dp(4), dp(22), dp(8));
        EditText nome = campo(f, t("Nome", "Name"), esistente ? base.nome : "", false);
        nome.setHint(t("es. Miscela del laboratorio", "e.g. Lab mixture"));
        EditText no = campo(f, t("n_o (indice ordinario)", "n_o (ordinary index)"), testoNum(base.no), true);
        EditText ne = campo(f, t("n_e (indice straordinario)", "n_e (extraordinary index)"), testoNum(base.ne), true);
        EditText lam = campo(f, t("Lunghezza d'onda a cui valgono n_o e n_e (nm)", "Wavelength of n_o and n_e (nm)"),
                testoNum(base.lamRefUm * 1000), true);
        EditText tref = campo(f, t("Temperatura a cui valgono n_o e n_e (°C)", "Temperature of n_o and n_e (°C)"),
                testoNum(base.tRefC), true);
        EditText tni = campo(f, t("Temperatura di transizione T_NI (°C)", "Clearing point T_NI (°C)"), testoNum(base.tni), true);
        f.addView(titoletto(t("Avanzate: se non le conosci, lascia questi valori",
                "Advanced: if you don't know them, keep these values")));
        EditText bo = campo(f, t("Dispersione di Cauchy B_o (µm²)", "Cauchy dispersion B_o (µm²)"), testoNum(base.bo), true);
        EditText be = campo(f, t("Dispersione di Cauchy B_e (µm²)", "Cauchy dispersion B_e (µm²)"), testoNum(base.be), true);
        EditText beta = campo(f, t("Esponente di Haller β (variazione con la temperatura)",
                "Haller exponent β (temperature dependence)"), testoNum(base.beta), true);
        TextView esito = esito(f);
        EditText[] campi = {nome, no, ne, lam, tref, tni, bo, be, beta};

        Runnable anteprima = () -> {
            try {
                Fisica.Materiale m = leggiCampi(campi, true);
                double[] n = m.indici(0.55, m.tRefC);
                esito.setText(String.format(loc(), t("Δn = %.4f a 550 nm e %.1f °C", "Δn = %.4f at 550 nm and %.1f °C"),
                        n[1] - n[0], m.tRefC));
                esito.setTextColor(TENUE);
            } catch (IllegalArgumentException e) {
                esito.setText(pedici(e.getMessage()));
                esito.setTextColor(AVVISO);
            }
        };
        osserva(campi, anteprima);

        finestraEditor(f, esistente ? t("Modifica materiale", "Edit material") : t("Nuovo materiale", "New material"),
                esistente, esito, () -> {
                    Fisica.Materiale m = leggiCampi(campi, false);
                    if (nomeOccupato(m.nome, esistente ? base : null))
                        throw new IllegalArgumentException(t("Esiste già un materiale con questo nome", "A material with this name already exists"));
                    if (esistente) utente.set(utente.indexOf(base), m); else utente.add(m);
                    salvaMateriali();
                    riempiMateriali(m.nome);
                    aggiornaTutto();
                }, () -> {
                    utente.remove(base);
                    salvaMateriali();
                    riempiMateriali(null);
                    aggiornaTutto();
                }, base.nome);
    }

    private Fisica.Materiale leggiCampi(EditText[] c, boolean anteprima) {
        String nome = c[0].getText().toString().trim();
        Fisica.Materiale m = new Fisica.Materiale(anteprima && nome.isEmpty() ? "?" : nome,
                numero(c[1], "n_o"), numero(c[2], "n_e"), numero(c[5], "T_NI"), numero(c[6], "B_o"), numero(c[7], "B_e"),
                numero(c[3], "λ") / 1000, numero(c[4], "T"), numero(c[8], "β"));
        Integer p = m.problema();
        if (p != null) throw new IllegalArgumentException(problemi()[p]);
        return m;
    }

    // ------------------------------------------------------------------ solidi dell'utente

    private void caricaSolidi() {
        solidiUtente.clear();
        String s = prefs.getString("solidi", "");
        if (s.isEmpty()) return;
        try {
            solidiUtente.addAll(Libreria.leggiSolidi(s));
        } catch (JSONException | RuntimeException ignorata) {
            // dati salvati illeggibili: si riparte senza solidi personalizzati
        }
    }

    private void salvaSolidi() {
        try {
            prefs.edit().putString("solidi", Libreria.jsonSolidi(solidiUtente)).apply();
        } catch (JSONException e) {
            avviso(e.getMessage());
        }
    }

    private boolean nomeSolidoOccupato(String nome, Fisica.Solido escluso) {
        for (Fisica.Solido s : Fisica.SOLIDI)
            if (s.nome.equalsIgnoreCase(nome) || s.nomeEn.equalsIgnoreCase(nome)) return true;
        for (Fisica.Solido s : solidiUtente)
            if (s != escluso && s.nome.equalsIgnoreCase(nome)) return true;
        return false;
    }

    /** Come apriEditor, per un cristallo o film solido: indici a una lunghezza d'onda, dispersione, spessore tipico. */
    private void apriEditorSolido(Fisica.Solido base, boolean esistente) {
        LinearLayout f = colonna();
        f.setPadding(dp(22), dp(4), dp(22), dp(8));
        EditText nome = campo(f, t("Nome", "Name"), esistente ? base.nome : "", false);
        nome.setHint(t("es. Film del laboratorio", "e.g. Lab film"));
        double[] n = base.indici(0.5893, 25);
        double lamRef = esistente ? base.lamRefUm * 1000 : 589.3;
        if (esistente) n = new double[]{base.no, base.ne};
        EditText no = campo(f, t("n_o (indice ordinario)", "n_o (ordinary index)"), testoNum(Math.round(n[0] * 1e5) / 1e5), true);
        EditText ne = campo(f, t("n_e (indice straordinario)", "n_e (extraordinary index)"), testoNum(Math.round(n[1] * 1e5) / 1e5), true);
        EditText lam = campo(f, t("Lunghezza d'onda a cui valgono n_o e n_e (nm)", "Wavelength of n_o and n_e (nm)"),
                testoNum(lamRef), true);
        EditText sp = campo(f, t("Spessore tipico (µm)", "Typical thickness (µm)"), testoNum(base.spessoreTipicoUm), true);
        f.addView(titoletto(t("Avanzate: se non le conosci, lascia questi valori",
                "Advanced: if you don't know them, keep these values")));
        double bo = esistente || base.bo != 0 ? base.bo : 0.006, be = esistente || base.be != 0 ? base.be : 0.006;
        EditText cbo = campo(f, t("Dispersione di Cauchy B_o (µm²)", "Cauchy dispersion B_o (µm²)"), testoNum(bo), true);
        EditText cbe = campo(f, t("Dispersione di Cauchy B_e (µm²)", "Cauchy dispersion B_e (µm²)"), testoNum(be), true);
        TextView esito = esito(f);
        EditText[] campi = {nome, no, ne, lam, sp, cbo, cbe};

        Runnable anteprima = () -> {
            try {
                Fisica.Solido s = leggiSolido(campi, true);
                double[] k = s.indici(0.55, 25);
                esito.setText(String.format(loc(), t("Δn = %+.4f a 550 nm", "Δn = %+.4f at 550 nm"), k[1] - k[0]));
                esito.setTextColor(TENUE);
            } catch (IllegalArgumentException e) {
                esito.setText(pedici(e.getMessage()));
                esito.setTextColor(AVVISO);
            }
        };
        osserva(campi, anteprima);

        finestraEditor(f, esistente ? t("Modifica materiale solido", "Edit solid material")
                        : t("Nuovo materiale solido", "New solid material"), esistente, esito, () -> {
                    Fisica.Solido s = leggiSolido(campi, false);
                    if (nomeSolidoOccupato(s.nome, esistente ? base : null))
                        throw new IllegalArgumentException(t("Esiste già un materiale con questo nome", "A material with this name already exists"));
                    if (esistente) solidiUtente.set(solidiUtente.indexOf(base), s); else solidiUtente.add(s);
                    salvaSolidi();
                    riempiSolidi(s.nome);
                    sceltoSolido(indiceSolido);
                    aggiornaTutto();
                }, () -> {
                    solidiUtente.remove(base);
                    salvaSolidi();
                    riempiSolidi(null);
                    aggiornaTutto();
                }, base.nome);
    }

    private Fisica.Solido leggiSolido(EditText[] c, boolean anteprima) {
        String nome = c[0].getText().toString().trim();
        if (anteprima && nome.isEmpty()) nome = "?";
        double sp = numero(c[4], t("spessore", "thickness"));
        if (!(sp > 0 && sp <= 10000)) throw new IllegalArgumentException(t("Lo spessore deve essere tra 0 e 10000 µm",
                "The thickness must be between 0 and 10000 µm"));
        Fisica.Solido s = new Fisica.Solido(nome, nome, sp, numero(c[1], "n_o"), numero(c[2], "n_e"),
                numero(c[5], "B_o"), numero(c[6], "B_e"), numero(c[3], "λ") / 1000);
        Integer p = s.problema();
        if (p != null) {
            String[] msg = problemi();
            throw new IllegalArgumentException(p == 1 ? t("n_o e n_e devono essere tra 1 e 4", "n_o and n_e must be between 1 and 4") : msg[p]);
        }
        return s;
    }

    // ------------------------------------------------------------------ pezzi comuni degli editor

    interface Azione { void fai(); }

    private TextView titoletto(String s) {
        TextView av = etichetta(s);
        av.setTypeface(Typeface.DEFAULT_BOLD);
        av.setPadding(0, dp(16), 0, 0);
        return av;
    }

    private TextView esito(LinearLayout f) {
        TextView esito = new TextView(this);
        esito.setTextSize(14);
        esito.setPadding(0, dp(12), 0, 0);
        f.addView(esito);
        return esito;
    }

    private void osserva(EditText[] campi, Runnable anteprima) {
        for (EditText e : campi)
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) { anteprima.run(); }
            });
        anteprima.run();
    }

    /** Finestra con Salva / Annulla (e Elimina per un materiale esistente); salva può lanciare IllegalArgumentException. */
    private void finestraEditor(LinearLayout f, String titolo, boolean esistente, TextView esito, Azione salva,
                                Azione elimina, String nome) {
        ScrollView sv = new ScrollView(this);
        sv.addView(f);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(titolo)
                .setView(sv)
                .setPositiveButton(t("Salva", "Save"), null)
                .setNegativeButton(t("Annulla", "Cancel"), null);
        if (esistente) b.setNeutralButton(t("Elimina", "Delete"), null);
        AlertDialog d = b.create();
        d.setOnShowListener(x -> {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    salva.fai();
                    d.dismiss();
                } catch (IllegalArgumentException e) {
                    esito.setText(pedici(e.getMessage()));
                    esito.setTextColor(AVVISO);
                }
            });
            if (esistente)
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                    new AlertDialog.Builder(this)
                        .setMessage(String.format(t("Eliminare «%s»?", "Delete “%s”?"), nome))
                        .setPositiveButton(t("Elimina", "Delete"), (z, w) -> {
                            elimina.fai();
                            d.dismiss();
                        })
                        .setNegativeButton(t("Annulla", "Cancel"), null)
                        .show());
        });
        d.show();
    }

    private double numero(EditText e, String campo) {
        String s = e.getText().toString().trim().replace(',', '.');
        try {
            double v = Double.parseDouble(s);
            if (Double.isNaN(v) || Double.isInfinite(v)) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(t("Valore non valido: ", "Invalid value: ") + campo);
        }
    }

    /** Numero senza zeri inutili, con la virgola in italiano. */
    private String testoNum(double v) {
        String s = String.format(Locale.US, "%.6f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
        return en ? s : s.replace('.', ',');
    }

    private EditText campo(LinearLayout f, String titolo, String valore, boolean numerico) {
        f.addView(etichetta(pedici(titolo)));
        EditText e = new EditText(this);
        e.setText(valore);
        e.setSingleLine(true);
        if (numerico) {
            e.setKeyListener(DigitsKeyListener.getInstance("0123456789.,-"));
            e.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        }
        f.addView(e);
        return e;
    }

    // ------------------------------------------------------------------ import / export dei cristalli liquidi

    private void importa() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        avvia(i, APRI_FILE);
    }

    private void esporta() {
        if (utente.isEmpty()) {
            avviso(t("Non ci sono materiali personalizzati da esportare. Aggiungine uno con «＋ Nuovo materiale…».",
                    "There are no custom materials to export. Add one with “＋ New material…”."));
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "lcoptics_materials.json");
        avvia(i, SALVA_FILE);
    }

    private void apriPrivacy() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)));
        } catch (ActivityNotFoundException e) {
            avviso(t("Nessun browser su questo telefono. La privacy policy è su ", "No browser on this phone. The privacy policy is at ")
                + PRIVACY_URL);
        }
    }

    private void avvia(Intent i, int codice) {
        try {
            startActivityForResult(i, codice);
        } catch (ActivityNotFoundException e) {
            avviso(t("Nessuna app per scegliere i file su questo telefono.", "No app to pick files on this phone."));
        }
    }

    @Override
    protected void onActivityResult(int codice, int esito, Intent dati) {
        super.onActivityResult(codice, esito, dati);
        if (esito != RESULT_OK || dati == null || dati.getData() == null) return;
        Uri u = dati.getData();
        try {
            if (codice == SALVA_FILE) {
                try (OutputStream o = getContentResolver().openOutputStream(u)) {
                    o.write(Libreria.json(utente).getBytes(StandardCharsets.UTF_8));
                }
                avviso(String.format(loc(), t("Esportati %d materiali.", "Exported %d materials."), utente.size()));
            } else if (codice == APRI_FILE) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(u)) {
                    byte[] b = new byte[8192];
                    for (int n; (n = in.read(b)) > 0; ) {
                        buf.write(b, 0, n);
                        if (buf.size() > 1 << 20) throw new IllegalArgumentException("file > 1 MB");
                    }
                }
                int[] scartati = new int[1];
                List<Fisica.Materiale> nuovi = Libreria.leggi(buf.toString("UTF-8"), scartati);
                String ultimo = null;
                for (Fisica.Materiale m : nuovi) {
                    Fisica.Materiale vecchio = null;
                    for (Fisica.Materiale x : utente) if (x.nome.equalsIgnoreCase(m.nome)) vecchio = x;
                    if (vecchio != null) utente.set(utente.indexOf(vecchio), m);
                    else {
                        while (nomeOccupato(m.nome, null)) m = Libreria.conNome(m, m.nome + " *");
                        utente.add(m);
                    }
                    ultimo = m.nome;
                }
                salvaMateriali();
                riempiMateriali(ultimo != null ? ultimo : materiale.nome);
                aggiornaTutto();
                String s = String.format(loc(), t("Importati %d materiali.", "Imported %d materials."), nuovi.size());
                if (scartati[0] > 0)
                    s += String.format(loc(), t(" %d voci non valide ignorate.", " %d invalid entries skipped."), scartati[0]);
                avviso(s);
            }
        } catch (Exception e) {
            avviso(t("Operazione non riuscita: ", "Operation failed: ") + e.getMessage());
        }
    }

    private void avviso(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------ comune

    private void aggiornaTutto() {
        if (pannelloInverso == null) return;
        String s = String.format(loc(), t("Temperatura: %.1f °C", "Temperature: %.1f °C"), temperatura);
        if (!materiale.nematico(temperatura))
            s += String.format(loc(), t("  — isotropo (T_NI = %.1f °C)", "  — isotropic (T_NI = %.1f °C)"), materiale.tni);
        etTemperatura.setText(pedici(s));
        etTemperatura.setTextColor(materiale.nematico(temperatura) ? TENUE : AVVISO);
        if (coloreSorgente != null) coloreSorgente.setBackground(riquadro(spCella.colore(uni(spCella.size())), 6));
        aggiornaCella();
        programmaGoccia();
        aggiornaSolidi();
        aggiornaInverso();
    }

    private GradientDrawable riquadro(int colore, int raggio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore);
        g.setCornerRadius(dp(raggio));
        g.setStroke(dp(1), Color.parseColor("#4a4a4a"));
        return g;
    }

    private static double[] uni(int n) {
        double[] u = new double[n];
        java.util.Arrays.fill(u, 1);
        return u;
    }

    /** Testo semplice in cui n_o, n_e, T_NI, T_tot, B_o e B_e diventano con il pedice. */
    private static CharSequence pedici(String s) {
        return Html.fromHtml(sub(TextUtils.htmlEncode(s).replace("\n", "<br>")));
    }

    private static String sub(String html) {
        return html.replace("n_o", "n<sub><small>o</small></sub>").replace("n_e", "n<sub><small>e</small></sub>")
                .replace("T_NI", "T<sub><small>NI</small></sub>").replace("T_tot", "T<sub><small>tot</small></sub>")
                .replace("B_o", "B<sub><small>o</small></sub>").replace("B_e", "B<sub><small>e</small></sub>");
    }

    private void mostraScheda(int k) {
        scheda = k;
        LinearLayout[] pannelli = {pannelloCella, pannelloGoccia, pannelloSolidi, pannelloInverso};
        for (int i = 0; i < 4; i++) {
            pannelli[i].setVisibility(i == k ? View.VISIBLE : View.GONE);
            stileScheda(tabs[i], i == k);
        }
        bloccoLC.setVisibility(k == SOLIDI ? View.GONE : View.VISIBLE);
        aggiornaTutto();
    }

    private Button bottoneModifica(View.OnClickListener azione) {
        Button modifica = new Button(this, null, android.R.attr.borderlessButtonStyle);
        modifica.setText("✎");
        modifica.setTextSize(22);
        modifica.setTextColor(TESTO);
        modifica.setContentDescription(t("Modifica o copia il materiale", "Edit or copy the material"));
        modifica.setOnClickListener(azione);
        return modifica;
    }

    /** Barra del titolo disegnata dall'app, con il menu. */
    private LinearLayout intestazione() {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackgroundColor(Color.parseColor("#151515"));
        h.setPadding(dp(16), dp(6), dp(4), dp(6));
        TextView tv = new TextView(this);
        tv.setText("LC Optics Pocket");
        tv.setTextColor(TESTO);
        tv.setTextSize(20);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        h.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        Button menu = new Button(this, null, android.R.attr.borderlessButtonStyle);
        menu.setText("⋮");
        menu.setTextSize(24);
        menu.setTextColor(TESTO);
        menu.setContentDescription("Menu");
        menu.setOnClickListener(v -> {
            PopupMenu pm = new PopupMenu(this, v);
            pm.getMenu().add(0, 3, 0, t("Importa cristalli liquidi…", "Import liquid crystals…"));
            pm.getMenu().add(0, 4, 1, t("Esporta cristalli liquidi…", "Export liquid crystals…"));
            pm.getMenu().add(0, 5, 2, en ? "Lingua: italiano" : "Language: English");
            pm.getMenu().add(0, 1, 3, t("Guida", "Guide"));
            pm.getMenu().add(0, 2, 4, t("Informazioni", "About"));
            pm.getMenu().add(0, 6, 5, "Privacy policy");
            pm.setOnMenuItemClickListener(this::voceMenu);
            pm.show();
        });
        h.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return h;
    }

    private boolean voceMenu(MenuItem item) {
        switch (item.getItemId()) {
            case 1: dialogo(t("Guida", "Guide"), sub(guida())); break;
            case 2: dialogo(t("Informazioni", "About"), info()); break;
            case 3: importa(); break;
            case 4: esporta(); break;
            case 6: apriPrivacy(); break;
            case 5:
                prefs.edit().putString("lingua", en ? "it" : "en").apply();
                recreate();
                break;
            default: break;
        }
        return true;
    }

    private String guida() {
        if (en) return
            "<b>Cell</b><br>A liquid crystal layer between two glass plates, seen between two polarizers. "
            + "Choose material, temperature and thickness: the square shows the interference colour, the numbers give "
            + "indices, birefringence Δn, retardation Γ = Δn·d, order and transmission at the calculation wavelength λ "
            + "(see Microscope). The wedge shows the colours for thicknesses from 0 to 20 µm (Michel-Lévy chart), the "
            + "graph the transmitted spectrum.<br><br>"
            + "With crossed polarizers the contrast is highest with the director at 45°; at 0° or 90° "
            + "the cell looks black. Twist rotates the director across the thickness (90° = TN cell); "
            + "the field tilt simulates an applied voltage that lifts the director. T_tot is the fraction of the "
            + "source light that gets through, over the whole spectrum and weighted by the sensitivity of the eye.<br><br>"
            + "<b>Droplet</b><br>A nematic droplet in an isotropic liquid. The radial, pre-radial, bipolar and escaped "
            + "radial configurations give the typical patterns (Maltese cross, etc.). Rotate the stage to see how the "
            + "pattern changes. The image is computed with the Jones method on " + STRATI_GOCCIA + " layers per pixel. "
            + "With the λ plate the quadrants turn blue and yellow: their position tells radial from tangential.<br><br>"
            + "<b>Solids</b><br>Uniaxial crystals (quartz, calcite, sapphire, MgF₂, LiNbO₃, KDP, rutile, ice, apatite, "
            + "zircon, tourmaline) and sheets or films that behave like them (mica, gypsum, stretched PET, cellophane, "
            + "adhesive tape), with their dispersion; temperature does not matter here. Choosing a material sets its "
            + "typical thickness (30 µm = petrographic thin section). The optic axis can be turned in the plane and "
            + "tilted out of it: at 0° Δn is the largest, at 90° the axis is along the light and the crystal stays "
            + "dark. Δn has its sign (positive or negative crystal); Δn' is the effective value with the tilted axis. "
            + "«＋ New solid material…» adds your own, with n_o and n_e at one wavelength. The values of minerals, "
            + "sheets and films are indicative.<br><br>"
            + "<b>From colour</b><br>The inverse calculation. The chart shows every colour a birefringent sample "
            + "can give with the microscope as it is set (source, filter, analyzer angle, plate), with its slow axis "
            + "at 45°: each row is one order, one λ long. Tap the colour you see: you get the retardation Γ, the "
            + "thickness for the chosen material (d = Γ/Δn) and the birefringence for the known thickness you set "
            + "(Δn = Γ/d). The same colour comes back in other orders, especially the pale ones: the app lists the "
            + "other retardations with a similar colour (circles on the chart). To decide, count the fringes from "
            + "a black edge, or insert the λ plate and see whether the colour rises or falls.<br><br>"
            + "<b>Microscope</b><br>These settings apply to every tab. <i>Light source</i>: ideal white, "
            + "halogen (warm), a black body with the colour temperature you choose, warm or cool white LEDs, blue, green "
            + "or red LEDs, or a sodium lamp. The <i>emitted band</i> works like a band-pass filter: the two sliders set "
            + "the shortest and longest wavelength that reach the sample. The small square shows the colour of the light.<br>"
            + "<i>Calculation λ</i>: the wavelength of n_o, n_e, Δn, Γ, order, T and d(λ/2). Automatically it is 550 nm "
            + "(the usual reference) when the light is broad, and the centre of the light when it is nearly "
            + "monochromatic (coloured LEDs, sodium, narrow filter) or the filter excludes 550 nm. You can also set it "
            + "by hand, e.g. 633 nm to compare with a He-Ne laser measurement. Colours always use the whole spectrum.<br>"
            + "<i>Angle between polarizer and analyzer</i>: 90° = crossed, 0° = parallel, any value in between; the "
            + "director angle and the stage rotation are measured from the polarizer.<br>"
            + "<i>Compensator plate</i>, between sample and analyzer: the λ plate (first-order red, 550 nm, magenta "
            + "background), the λ/4 plate (137 nm) or a quartz wedge with adjustable retardation. With the slow axis "
            + "of the plate parallel to that of the sample the retardations add (colours go up the chart), crossed they "
            + "subtract: this is how the sign of the birefringence and the slow axis are found.<br>"
            + "<i>No sample</i> shows the light through the polarizers (and the plate) alone (Malus' law, T = cos²).<br><br>"
            + "Above the clearing point T_NI a liquid crystal becomes isotropic and the birefringence disappears. "
            + "The temperature goes from " + (int) T_MIN + " to " + (int) T_MAX + " °C.<br><br>"
            + "<b>Your own liquid crystals</b><br>Choose «＋ New material…» in the list, or tap ✎ to start from the "
            + "material you are using. Enter n_o and n_e with the wavelength and temperature at which they were measured "
            + "(data sheet or your measurements) and the clearing point T_NI. The advanced values are the Cauchy "
            + "dispersion coefficients and the Haller exponent β: keep them if you don't know them. "
            + "Materials are saved on the phone; ✎ on one of yours edits or deletes it.<br><br>"
            + "With ⋮ › Export / Import liquid crystals you can save them to a file and load them on another phone "
            + "or in LC Optics Studio for Windows (same format).";
        return
            "<b>Cella</b><br>Uno strato di cristallo liquido tra due vetri, visto tra due polarizzatori. "
            + "Scegli materiale, temperatura e spessore: il quadrato mostra il colore di interferenza, i numeri danno "
            + "indici, birifrangenza Δn, ritardo Γ = Δn·d, ordine e trasmissione alla lunghezza d'onda di calcolo λ "
            + "(vedi Microscopio). Il cuneo mostra i colori per spessori da 0 a 20 µm (scala di Michel-Lévy), il "
            + "grafico lo spettro trasmesso.<br><br>"
            + "Con i polarizzatori incrociati il massimo contrasto si ha con il direttore a 45°; a 0° o 90° "
            + "la cella appare nera. Il twist ruota il direttore attraverso lo spessore (90° = cella TN); "
            + "l'inclinazione da campo simula una tensione applicata che solleva il direttore. T_tot è la frazione "
            + "della luce della sorgente che passa, su tutto lo spettro e pesata sulla sensibilità dell'occhio.<br><br>"
            + "<b>Goccia</b><br>Una goccia di nematico in un liquido isotropo. Le configurazioni radiale, pre-radiale, "
            + "bipolare e radiale con escape danno le figure tipiche (croce di Malta, ecc.). Ruota il tavolino per "
            + "vedere come cambia la figura. L'immagine è calcolata con il metodo di Jones su " + STRATI_GOCCIA
            + " strati per pixel. Con la lamina λ i quadranti diventano blu e gialli: la loro posizione distingue "
            + "la configurazione radiale da quella tangenziale.<br><br>"
            + "<b>Solidi</b><br>Cristalli uniassici (quarzo, calcite, zaffiro, MgF₂, LiNbO₃, KDP, rutilo, ghiaccio, "
            + "apatite, zircone, tormalina) e lamine o film che si comportano come tali (mica, gesso, PET stirato, "
            + "cellofan, nastro adesivo), con la loro dispersione; qui la temperatura non conta. Scegliendo un "
            + "materiale lo spessore va al valore tipico (30 µm = sezione sottile da petrografia). L'asse ottico si "
            + "può ruotare nel piano e inclinare fuori dal piano: a 0° Δn è massima, a 90° l'asse è lungo la luce e "
            + "il cristallo resta scuro. Δn ha il segno (cristallo positivo o negativo); Δn' è il valore efficace con "
            + "l'asse inclinato. «＋ Nuovo materiale solido…» aggiunge i tuoi, con n_o e n_e a una lunghezza d'onda. "
            + "I valori di minerali, lamine e film sono indicativi.<br><br>"
            + "<b>Dal colore</b><br>Il calcolo inverso. La scala mostra tutti i colori che può dare un campione "
            + "birifrangente con il microscopio così come è impostato (sorgente, filtro, angolo dell'analizzatore, "
            + "lamina), con l'asse lento a 45°: ogni riga è un ordine, lunga una λ. Tocca il colore che vedi: ottieni "
            + "il ritardo Γ, lo spessore per il materiale scelto (d = Γ/Δn) e la birifrangenza per lo spessore noto "
            + "che imposti (Δn = Γ/d). Lo stesso colore ritorna in altri ordini, soprattutto quelli pallidi: l'app "
            + "elenca gli altri ritardi con un colore simile (cerchietti sulla scala). Per decidere conta le frange "
            + "da un bordo nero, oppure inserisci la lamina λ e guarda se il colore sale o scende.<br><br>"
            + "<b>Microscopio</b><br>Queste impostazioni valgono per tutte le schede. <i>Sorgente "
            + "luminosa</i>: bianca ideale, alogena (calda), corpo nero con la temperatura di colore che vuoi, LED bianco "
            + "caldo o freddo, LED blu, verde o rosso, lampada al sodio. La <i>banda emessa</i> funziona come un filtro "
            + "passa-banda: i due cursori fissano la lunghezza d'onda minima e massima che arrivano al campione. Il "
            + "quadratino mostra il colore della luce.<br>"
            + "<i>λ di calcolo</i>: la lunghezza d'onda di n_o, n_e, Δn, Γ, ordine, T e d(λ/2). In automatico è 550 nm "
            + "(il riferimento usuale) quando la luce ha uno spettro largo, e il centro della luce quando è quasi "
            + "monocromatica (LED colorati, sodio, filtro stretto) o il filtro esclude i 550 nm. Si può anche "
            + "scegliere a mano, per esempio 633 nm per confrontare con una misura al laser He-Ne. I colori usano "
            + "sempre tutto lo spettro.<br>"
            + "<i>Angolo tra polarizzatore e analizzatore</i>: 90° = incrociati, 0° = paralleli, e qualsiasi valore "
            + "intermedio; l'angolo del direttore e la rotazione del tavolino sono misurati rispetto al polarizzatore.<br>"
            + "<i>Lamina compensatrice</i>, tra campione e analizzatore: la lamina λ (rosso di primo ordine, 550 nm, "
            + "fondo magenta), la lamina λ/4 (137 nm) o un cuneo di quarzo con ritardo regolabile. Con l'asse lento "
            + "della lamina parallelo a quello del campione i ritardi si sommano (i colori salgono nella scala), "
            + "incrociati si sottraggono: così si trovano il segno della birifrangenza e l'asse lento.<br>"
            + "<i>Senza campione</i> mostra la luce che attraversa solo i polarizzatori (e la lamina): legge di Malus, "
            + "T = cos².<br><br>"
            + "Sopra la temperatura di transizione T_NI un cristallo liquido diventa isotropo e la birifrangenza "
            + "scompare. La temperatura va da " + (int) T_MIN + " a " + (int) T_MAX + " °C.<br><br>"
            + "<b>I tuoi cristalli liquidi</b><br>Scegli «＋ Nuovo materiale…» nell'elenco, oppure tocca ✎ per partire "
            + "dal materiale che stai usando. Inserisci n_o e n_e con la lunghezza d'onda e la temperatura a cui sono "
            + "stati misurati (scheda del fornitore o misure tue) e la temperatura di transizione T_NI. I valori "
            + "avanzati sono i coefficienti di dispersione di Cauchy e l'esponente di Haller β: se non li conosci, "
            + "lasciali così. I materiali restano salvati nel telefono; ✎ su uno dei tuoi lo modifica o lo elimina.<br><br>"
            + "Con ⋮ › Esporta / Importa cristalli liquidi li salvi in un file e li carichi su un altro telefono o in "
            + "LC Optics Studio per Windows (stesso formato).";
    }

    private String info() {
        return "<b>LC Optics Pocket " + VERSIONE + "</b><br>"
            + t("Versione tascabile di LC Optics Studio.", "Pocket version of LC Optics Studio.") + "<br>"
            + t("Sviluppata da Lorenzo Fiorentini, 2026.", "Developed by Lorenzo Fiorentini, 2026.") + "<br><br>"
            + t("Indici con dispersione di Cauchy e legge di Haller per i cristalli liquidi, formule di Sellmeier per "
                + "i cristalli solidi, propagazione con le matrici di Jones, colori con le funzioni CIE 1931. I valori "
                + "dei materiali predefiniti sono indicativi.",
                "Indices with Cauchy dispersion and Haller's law for liquid crystals, Sellmeier formulas for solid "
                + "crystals, propagation with Jones matrices, colours with the CIE 1931 functions. The preset material "
                + "values are indicative.") + "<br><br>"
            + t("Versione per PC: ", "PC version: ") + "github.com/CAMMELLO98/LCOpticsStudio<br><br>"
            + t("L'app non raccoglie dati e non usa internet. ", "The app collects no data and does not use the internet. ")
            + "<a href=\"" + PRIVACY_URL + "\">Privacy policy</a>";
    }

    private void dialogo(String titolo, String html) {
        TextView tv = new TextView(this);
        tv.setText(Html.fromHtml(html));
        tv.setTextSize(14);
        tv.setMovementMethod(LinkMovementMethod.getInstance());
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        ScrollView s = new ScrollView(this);
        s.addView(tv);
        new AlertDialog.Builder(this).setTitle(titolo).setView(s).setPositiveButton(t("Chiudi", "Close"), null).show();
    }

    // ------------------------------------------------------------------ mattoncini dell'interfaccia

    interface SuValore { void su(int v); }
    interface Formato { String testo(int v); }
    interface SuBool { void su(boolean b); }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private LinearLayout colonna() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }

    private TextView etichetta(CharSequence s) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextColor(TENUE);
        tv.setTextSize(13);
        tv.setPadding(0, dp(10), 0, dp(4));
        return tv;
    }

    private ArrayAdapter<String> adattatore(String[] voci) {
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, voci);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    private Spinner spinner(String[] voci) {
        Spinner s = new Spinner(this);
        s.setAdapter(adattatore(voci));
        GradientDrawable g = new GradientDrawable();
        g.setColor(PANNELLO);
        g.setCornerRadius(dp(8));
        s.setBackground(g);
        s.setPadding(dp(8), dp(6), dp(8), dp(6));
        return s;
    }

    private AdapterView.OnItemSelectedListener selezione(SuValore f) {
        return new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) { f.su(pos); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        };
    }

    private SeekBar barra(int max, int iniziale, SuValore f) {
        SeekBar b = new SeekBar(this);
        b.setMax(max);
        b.setProgress(iniziale);
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean daUtente) { f.su(v); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        return b;
    }

    /** Etichetta "Nome: valore" sopra un cursore; formato aggiorna il modello e restituisce il testo. */
    private LinearLayout slider(String nome, int max, int iniziale, Formato formato, Runnable dopo) {
        LinearLayout p = colonna();
        TextView tv = etichetta(nome + ": " + formato.testo(iniziale));
        p.addView(tv);
        p.addView(barra(max, iniziale, v -> { tv.setText(nome + ": " + formato.testo(v)); dopo.run(); }));
        return p;
    }

    private Switch interruttore(String testo, boolean iniziale, SuBool f) {
        Switch s = new Switch(this);
        s.setText(testo);
        s.setTextColor(TESTO);
        s.setTextSize(15);
        s.setChecked(iniziale);
        s.setPadding(0, dp(14), 0, dp(6));
        s.setOnCheckedChangeListener((b, v) -> f.su(v));
        return s;
    }

    private Button scheda(String testo) {
        Button b = new Button(this);
        b.setText(testo);
        b.setAllCaps(false);
        b.setTextSize(15);
        return b;
    }

    private void stileScheda(Button b, boolean attiva) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(attiva ? ACCENTO : PANNELLO);
        g.setCornerRadius(dp(8));
        b.setBackground(g);
        b.setTextColor(attiva ? Color.WHITE : TESTO);
    }

    /** ImageView sempre quadrata. */
    static class Quadrata extends ImageView {
        Quadrata(Context c) { super(c); }

        @Override
        protected void onMeasure(int w, int h) {
            super.onMeasure(w, w);
            int lato = getMeasuredWidth();
            setMeasuredDimension(lato, lato);
        }
    }

    /**
     * Scala dei colori del calcolo inverso: una riga per ordine, con l'etichetta a sinistra. Si tocca (o si
     * trascina il dito) per scegliere un colore; la scelta ha un riquadro bianco, i colori simili un cerchietto.
     */
    static class TavolaColori extends View {
        interface SuScelta { void scelto(int indice); }

        SuScelta ascolta;
        private Bitmap bmp;
        private int righe = 1, colonne = 1, scelto = -1;
        private int[] alternative = new int[0];
        private String[] etichette = new String[0];
        private final Paint pixel = new Paint(), testo = new Paint(Paint.ANTI_ALIAS_FLAG),
                segno = new Paint(Paint.ANTI_ALIAS_FLAG), ombra = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        TavolaColori(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            pixel.setFilterBitmap(false);
            testo.setColor(TENUE);
            testo.setTextSize(12 * d);
            segno.setColor(Color.WHITE);
            segno.setStyle(Paint.Style.STROKE);
            segno.setStrokeWidth(2.5f * d);
            ombra.setColor(Color.BLACK);
            ombra.setStyle(Paint.Style.STROKE);
            ombra.setStrokeWidth(4.5f * d);
        }

        void imposta(int[] colori, int righe, int colonne, String[] etichette) {
            this.righe = righe; this.colonne = colonne; this.etichette = etichette;
            bmp = Bitmap.createBitmap(colori, colonne, righe, Bitmap.Config.ARGB_8888);
            requestLayout();
            invalidate();
        }

        void segna(int scelto, int[] alternative) {
            this.scelto = scelto;
            this.alternative = alternative;
            invalidate();
        }

        private float altezzaRiga() { return 34 * d; }
        private float spazio() { return 6 * d; }
        private float x0() { return 34 * d; }
        private float x1() { return getWidth() - 4 * d; }

        @Override
        protected void onMeasure(int w, int h) {
            int larghezza = MeasureSpec.getSize(w);
            setMeasuredDimension(larghezza, (int) Math.ceil(righe * (altezzaRiga() + spazio())));
        }

        @Override
        protected void onDraw(Canvas c) {
            if (bmp == null) return;
            float h = altezzaRiga(), s = spazio(), x0 = x0(), x1 = x1();
            for (int r = 0; r < righe; r++) {
                float y = r * (h + s);
                c.drawBitmap(bmp, new Rect(0, r, colonne, r + 1), new RectF(x0, y, x1, y + h), pixel);
                if (r < etichette.length) c.drawText(etichette[r], 2 * d, y + h / 2 + 4 * d, testo);
            }
            for (int a : alternative) {
                float[] p = centro(a);
                c.drawCircle(p[0], p[1], 7 * d, ombra);
                c.drawCircle(p[0], p[1], 7 * d, segno);
            }
            if (scelto >= 0) {
                float[] p = centro(scelto);
                RectF q = new RectF(p[0] - 5 * d, p[1] - h / 2 - 2 * d, p[0] + 5 * d, p[1] + h / 2 + 2 * d);
                c.drawRect(q, ombra);
                c.drawRect(q, segno);
            }
        }

        private float[] centro(int i) {
            int r = i / colonne, k = i % colonne;
            float x = x0() + (x1() - x0()) * (k + 0.5f) / colonne;
            return new float[]{x, r * (altezzaRiga() + spazio()) + altezzaRiga() / 2};
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (bmp == null) return false;
            int a = e.getActionMasked();
            if (a != MotionEvent.ACTION_DOWN && a != MotionEvent.ACTION_MOVE && a != MotionEvent.ACTION_UP) return false;
            if (a == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            int r = (int) (e.getY() / (altezzaRiga() + spazio()));
            r = Math.max(0, Math.min(righe - 1, r));
            int k = (int) ((e.getX() - x0()) / (x1() - x0()) * colonne);
            k = Math.max(0, Math.min(colonne - 1, k));
            if (ascolta != null) ascolta.scelto(r * colonne + k);
            if (a == MotionEvent.ACTION_UP) performClick();
            return true;
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }

    /**
     * Grafico dello spettro, asse x 400-700 nm e asse y 0-1, sfondo con i colori dello spettro: area chiara =
     * emissione della sorgente (normalizzata), linea bianca = luce trasmessa (trasmissione x emissione).
     */
    static class Grafico extends View {
        private double[] lam, t, em;
        private final Paint linea = new Paint(Paint.ANTI_ALIAS_FLAG), assi = new Paint(Paint.ANTI_ALIAS_FLAG),
                testo = new Paint(Paint.ANTI_ALIAS_FLAG), banda = new Paint(), area = new Paint(Paint.ANTI_ALIAS_FLAG);

        Grafico(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            linea.setColor(Color.WHITE);
            linea.setStrokeWidth(2 * d);
            linea.setStyle(Paint.Style.STROKE);
            linea.setStrokeJoin(Paint.Join.ROUND);
            assi.setColor(Color.parseColor("#555555"));
            assi.setStrokeWidth(d);
            testo.setColor(TENUE);
            testo.setTextSize(10 * d);
            area.setColor(Color.argb(45, 255, 255, 255));
            area.setStyle(Paint.Style.FILL);
        }

        void imposta(double[] lamNm, double[] trasmissione, double[] emissione) {
            lam = lamNm;
            t = trasmissione;
            em = emissione;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (t == null) return;
            float d = getResources().getDisplayMetrics().density;
            float x0 = 28 * d, y0 = 6 * d, x1 = getWidth() - 6 * d, y1 = getHeight() - 16 * d;
            for (int i = 0; i < 60; i++) {                  // banda dei colori dello spettro, attenuata
                int col = coloreLambda(LAMBDA_MIN + (LAMBDA_MAX - LAMBDA_MIN) * (i + 0.5) / 60);
                banda.setColor(Color.argb(70, Color.red(col), Color.green(col), Color.blue(col)));
                c.drawRect(x0 + (x1 - x0) * i / 60f, y0, x0 + (x1 - x0) * (i + 1) / 60f, y1, banda);
            }
            Path a = new Path(), p = new Path();
            a.moveTo(x(lam[0], x0, x1), y1);
            for (int i = 0; i < t.length; i++) {
                float x = x(lam[i], x0, x1);
                a.lineTo(x, (float) (y1 - (y1 - y0) * em[i]));
                float y = (float) (y1 - (y1 - y0) * Math.max(0, Math.min(1, t[i] * em[i])));
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            a.lineTo(x(lam[lam.length - 1], x0, x1), y1);
            a.close();
            c.drawPath(a, area);
            c.drawLine(x0, y1, x1, y1, assi);
            c.drawLine(x0, y0, x0, y1, assi);
            c.drawText("1", x0 - 12 * d, y0 + 8 * d, testo);
            c.drawText("0", x0 - 12 * d, y1, testo);
            c.drawText("400", x0, y1 + 12 * d, testo);
            c.drawText("700 nm", x1 - 34 * d, y1 + 12 * d, testo);
            c.drawPath(p, linea);
        }

        private static float x(double l, float x0, float x1) {
            return (float) (x0 + (x1 - x0) * (l - LAMBDA_MIN) / (LAMBDA_MAX - LAMBDA_MIN));
        }

        /** Colore approssimato di una lunghezza d'onda (solo per lo sfondo del grafico). */
        static int coloreLambda(double l) {
            double r, g, b;
            if (l < 440) { r = (440 - l) / 40; g = 0; b = 1; }
            else if (l < 490) { r = 0; g = (l - 440) / 50; b = 1; }
            else if (l < 510) { r = 0; g = 1; b = (510 - l) / 20; }
            else if (l < 580) { r = (l - 510) / 70; g = 1; b = 0; }
            else if (l < 645) { r = 1; g = (645 - l) / 65; b = 0; }
            else { r = 1; g = 0; b = 0; }
            return Color.rgb((int) (255 * r), (int) (255 * g), (int) (255 * b));
        }
    }
}
