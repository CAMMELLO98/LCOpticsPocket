package com.cammello98.lcopticspocket;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** LC Optics Pocket: celle e gocce di cristallo liquido al microscopio polarizzatore, in tasca. */
public class MainActivity extends Activity {

    static final int SFONDO = Color.parseColor("#202020"), PANNELLO = Color.parseColor("#2b2b2b"),
            TESTO = Color.parseColor("#f0f0f0"), TENUE = Color.parseColor("#9a9a9a"),
            ACCENTO = Color.parseColor("#0067c0");
    static final double D_MAX_CUNEO = 20.0;
    static final int PIXEL_GOCCIA = 180, STRATI_GOCCIA = 32;

    private Fisica.Materiale materiale = Fisica.MATERIALI[0];
    private double temperatura = 25;
    private final Fisica.Cella cella = new Fisica.Cella();
    private final Fisica.Goccia goccia = new Fisica.Goccia();

    private LinearLayout pannelloCella, pannelloGoccia;
    private Button tabCella, tabGoccia;
    private TextView etTemperatura, numeri, statoGoccia;
    private View campione;
    private ImageView cuneo, immagineGoccia;
    private Grafico grafico;
    private SeekBar barraAsse;

    private final ExecutorService lavoro = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private AtomicBoolean annulla = new AtomicBoolean();
    private final Runnable calcolaGocciaRitardato = this::calcolaGoccia;

    @Override
    protected void onCreate(Bundle stato) {
        super.onCreate(stato);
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
        col.setPadding(dp(14), dp(10), dp(14), dp(24));
        sv.addView(col);

        // ---------------------------------------------------------- materiale e temperatura (comuni)
        col.addView(etichetta("Cristallo liquido"));
        Spinner sm = spinner(nomiMateriali());
        sm.setOnItemSelectedListener(selezione(i -> { materiale = Fisica.MATERIALI[i]; aggiornaTutto(); }));
        col.addView(sm);
        etTemperatura = etichetta("");
        col.addView(etTemperatura);
        col.addView(barra(200, 50, v -> { temperatura = v / 2.0; aggiornaTutto(); }));

        // ---------------------------------------------------------- schede
        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(0, dp(12), 0, dp(8));
        tabCella = scheda("Cella");
        tabGoccia = scheda("Goccia");
        tabs.addView(tabCella, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = dp(8);
        tabs.addView(tabGoccia, lp);
        tabCella.setOnClickListener(v -> mostraScheda(true));
        tabGoccia.setOnClickListener(v -> mostraScheda(false));
        col.addView(tabs);

        pannelloCella = costruisciCella();
        pannelloGoccia = costruisciGoccia();
        col.addView(pannelloCella);
        col.addView(pannelloGoccia);

        setContentView(radice);
        mostraScheda(true);
        aggiornaTutto();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        annulla.set(true);
        lavoro.shutdownNow();
    }

    // ------------------------------------------------------------------ cella

    private LinearLayout costruisciCella() {
        LinearLayout p = colonna();

        LinearLayout riga = new LinearLayout(this);
        riga.setGravity(Gravity.CENTER_VERTICAL);
        campione = new View(this);
        riga.addView(campione, new LinearLayout.LayoutParams(dp(96), dp(96)));
        numeri = new TextView(this);
        numeri.setTextColor(TESTO);
        numeri.setTextSize(14);
        numeri.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
        np.leftMargin = dp(12);
        riga.addView(numeri, np);
        p.addView(riga);

        p.addView(etichetta("Cuneo da 0 a " + (int) D_MAX_CUNEO + " µm (la linea bianca è lo spessore scelto)"));
        cuneo = new ImageView(this);
        cuneo.setScaleType(ImageView.ScaleType.FIT_XY);
        p.addView(cuneo, new LinearLayout.LayoutParams(-1, dp(44)));

        p.addView(etichetta("Spettro trasmesso (400–700 nm)"));
        grafico = new Grafico(this);
        p.addView(grafico, new LinearLayout.LayoutParams(-1, dp(120)));

        p.addView(slider("Spessore", 200, 50, v -> { cella.spessoreUm = v / 10.0; return String.format(Locale.ITALIAN, "%.1f µm", cella.spessoreUm); }, this::aggiornaCella));
        p.addView(slider("Angolo direttore–polarizzatore", 90, 45, v -> { cella.rubbingDeg = v; return v + "°"; }, this::aggiornaCella));
        p.addView(slider("Twist", 180, 0, v -> { cella.twistDeg = v; return v + "°" + (v == 90 ? " (TN)" : ""); }, this::aggiornaCella));
        p.addView(slider("Inclinazione da campo elettrico", 90, 0, v -> { cella.tiltCampoDeg = v; return v + "°"; }, this::aggiornaCella));
        p.addView(interruttore(true, b -> { cella.incrociati = b; aggiornaCella(); }));
        return p;
    }

    private void aggiornaCella() {
        double[] r = Fisica.riassunto(cella, materiale, temperatura, 550);
        int col = Fisica.VISIBILE.colore(Fisica.spettroCella(cella, materiale, temperatura, cella.spessoreUm, Fisica.VISIBILE));
        GradientDrawable g = new GradientDrawable();
        g.setColor(col);
        g.setCornerRadius(dp(10));
        g.setStroke(dp(1), Color.parseColor("#4a4a4a"));
        campione.setBackground(g);
        String mezza = Double.isInfinite(r[5]) ? "—" : String.format(Locale.ITALIAN, "%.2f µm", r[5]);
        numeri.setText(String.format(Locale.ITALIAN,
                "a 550 nm\nn_o  %.4f\nn_e  %.4f\nΔn   %.4f\nΓ    %.0f nm\nordine %.2f\nT    %.0f %%\nd(λ/2) %s",
                r[0], r[1], r[2], r[3], r[4], r[6] * 100, mezza));

        int w = 360;
        int[] riga = Fisica.cuneo(cella, materiale, temperatura, 0, D_MAX_CUNEO, w);
        int h = 8;
        int[] px = new int[w * h];
        int marca = (int) Math.round(cella.spessoreUm / D_MAX_CUNEO * (w - 1));
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                px[y * w + x] = Math.abs(x - marca) <= 1 ? Color.WHITE : riga[x];
        cuneo.setImageBitmap(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888));

        Fisica.Spettro fine = new Fisica.Spettro(400, 700, 5);
        grafico.imposta(fine, Fisica.spettroCella(cella, materiale, temperatura, cella.spessoreUm, fine));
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

        p.addView(etichetta("Configurazione del direttore"));
        Spinner sc = spinner(Fisica.CONFIGURAZIONI);
        sc.setOnItemSelectedListener(selezione(i -> {
            goccia.configurazione = i;
            barraAsse.setEnabled(i != 0);
            programmaGoccia();
        }));
        p.addView(sc);
        p.addView(slider("Diametro", 40, 10, v -> { goccia.diametroUm = Math.max(1, v); return (int) goccia.diametroUm + " µm"; }, this::programmaGoccia));
        LinearLayout asse = slider("Asse / posizione del difetto", 180, 45, v -> { goccia.assaDeg = v; return v + "°"; }, this::programmaGoccia);
        barraAsse = (SeekBar) asse.getChildAt(1);
        barraAsse.setEnabled(false);
        p.addView(asse);
        p.addView(slider("Rotazione del tavolino", 90, 0, v -> { goccia.rotazioneDeg = v; return v + "°"; }, this::programmaGoccia));
        p.addView(interruttore(true, b -> { goccia.incrociati = b; programmaGoccia(); }));
        return p;
    }

    /** Ricalcola la goccia poco dopo l'ultimo movimento dei cursori. */
    private void programmaGoccia() {
        if (statoGoccia == null) return;
        ui.removeCallbacks(calcolaGocciaRitardato);
        ui.postDelayed(calcolaGocciaRitardato, 120);
    }

    private void calcolaGoccia() {
        annulla.set(true);
        final AtomicBoolean mio = new AtomicBoolean();
        annulla = mio;
        final Fisica.Goccia g = copia(goccia);
        final Fisica.Materiale m = materiale;
        final double t = temperatura;
        statoGoccia.setText("Calcolo in corso…");
        lavoro.execute(() -> {
            long t0 = System.currentTimeMillis();
            int[] px = Fisica.goccia(g, m, t, PIXEL_GOCCIA, STRATI_GOCCIA, 1.15, mio);
            if (px == null) return;
            Bitmap b = Bitmap.createBitmap(px, PIXEL_GOCCIA, PIXEL_GOCCIA, Bitmap.Config.ARGB_8888);
            long ms = System.currentTimeMillis() - t0;
            ui.post(() -> {
                if (mio.get()) return;
                immagineGoccia.setImageBitmap(b);
                statoGoccia.setText(String.format(Locale.ITALIAN, "%s, %.0f µm, %s — calcolata in %.1f s",
                        Fisica.CONFIGURAZIONI[g.configurazione], g.diametroUm,
                        g.incrociati ? "polarizzatori incrociati" : "polarizzatori paralleli", ms / 1000.0));
            });
        });
    }

    private static Fisica.Goccia copia(Fisica.Goccia s) {
        Fisica.Goccia g = new Fisica.Goccia();
        g.configurazione = s.configurazione; g.diametroUm = s.diametroUm; g.assaDeg = s.assaDeg;
        g.rotazioneDeg = s.rotazioneDeg; g.offsetDifetto = s.offsetDifetto; g.incrociati = s.incrociati;
        return g;
    }

    // ------------------------------------------------------------------ comune

    private void aggiornaTutto() {
        if (pannelloCella == null) return;
        String s = String.format(Locale.ITALIAN, "Temperatura: %.1f °C", temperatura);
        if (!materiale.nematico(temperatura))
            s += String.format(Locale.ITALIAN, "  — isotropo (T_NI = %.1f °C)", materiale.tni);
        etTemperatura.setText(s);
        etTemperatura.setTextColor(materiale.nematico(temperatura) ? TENUE : Color.parseColor("#ffb74d"));
        aggiornaCella();
        programmaGoccia();
    }

    private void mostraScheda(boolean celle) {
        pannelloCella.setVisibility(celle ? View.VISIBLE : View.GONE);
        pannelloGoccia.setVisibility(celle ? View.GONE : View.VISIBLE);
        stileScheda(tabCella, celle);
        stileScheda(tabGoccia, !celle);
    }

    /** Barra del titolo disegnata dall'app, con il menu Guida / Informazioni. */
    private LinearLayout intestazione() {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackgroundColor(Color.parseColor("#151515"));
        h.setPadding(dp(16), dp(6), dp(4), dp(6));
        TextView t = new TextView(this);
        t.setText("LC Optics Pocket");
        t.setTextColor(TESTO);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        h.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Button menu = new Button(this, null, android.R.attr.borderlessButtonStyle);
        menu.setText("⋮");
        menu.setTextSize(24);
        menu.setTextColor(TESTO);
        menu.setContentDescription("Menu");
        menu.setOnClickListener(v -> {
            PopupMenu pm = new PopupMenu(this, v);
            pm.getMenu().add(0, 1, 0, "Guida");
            pm.getMenu().add(0, 2, 1, "Informazioni");
            pm.setOnMenuItemClickListener(this::voceMenu);
            pm.show();
        });
        h.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return h;
    }

    private boolean voceMenu(MenuItem item) {
        if (item.getItemId() == 1) dialogo("Guida", GUIDA);
        else if (item.getItemId() == 2) dialogo("Informazioni", INFO);
        return true;
    }

    static final String GUIDA =
        "<b>Cella</b><br>Uno strato di cristallo liquido tra due vetri, visto tra due polarizzatori. "
        + "Scegli materiale, temperatura e spessore: il quadrato mostra il colore di interferenza, i numeri danno "
        + "indici, birifrangenza Δn, ritardo Γ = Δn·d e trasmissione a 550 nm. Il cuneo mostra i colori "
        + "per spessori da 0 a 20 µm (scala di Michel-Lévy), il grafico lo spettro trasmesso.<br><br>"
        + "Con i polarizzatori incrociati il massimo contrasto si ha con il direttore a 45°; a 0° o 90° "
        + "la cella appare nera. Il twist ruota il direttore attraverso lo spessore (90° = cella TN); "
        + "l'inclinazione da campo simula una tensione applicata che solleva il direttore.<br><br>"
        + "<b>Goccia</b><br>Una goccia di nematico in un liquido isotropo. Le configurazioni radiale, pre-radiale, "
        + "bipolare e radiale con escape danno le figure tipiche (croce di Malta, ecc.). Ruota il tavolino per "
        + "vedere come cambia la figura. L'immagine è calcolata con il metodo di Jones su " + STRATI_GOCCIA
        + " strati per pixel.<br><br>"
        + "Sopra la temperatura di transizione T_NI il materiale diventa isotropo e la birifrangenza scompare.";

    static final String INFO =
        "<b>LC Optics Pocket 1.0</b><br>Versione tascabile di LC Optics Studio.<br>"
        + "Sviluppata da Lorenzo Fiorentini, 2026.<br><br>"
        + "Indici con dispersione di Cauchy e legge di Haller, propagazione con le matrici di Jones, colori "
        + "con le funzioni CIE 1931. I valori dei materiali sono indicativi.<br><br>"
        + "Versione per PC: github.com/CAMMELLO98/LCOpticsStudio";

    private void dialogo(String titolo, String html) {
        TextView tv = new TextView(this);
        tv.setText(Html.fromHtml(html));
        tv.setTextSize(14);
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        ScrollView s = new ScrollView(this);
        s.addView(tv);
        new AlertDialog.Builder(this).setTitle(titolo).setView(s).setPositiveButton("Chiudi", null).show();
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

    private TextView etichetta(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(TENUE);
        t.setTextSize(13);
        t.setPadding(0, dp(10), 0, dp(4));
        return t;
    }

    private String[] nomiMateriali() {
        String[] n = new String[Fisica.MATERIALI.length];
        for (int i = 0; i < n.length; i++) n[i] = Fisica.MATERIALI[i].nome;
        return n;
    }

    private Spinner spinner(String[] voci) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, voci);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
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
        TextView t = etichetta(nome + ": " + formato.testo(iniziale));
        p.addView(t);
        p.addView(barra(max, iniziale, v -> { t.setText(nome + ": " + formato.testo(v)); dopo.run(); }));
        return p;
    }

    private Switch interruttore(boolean iniziale, SuBool f) {
        Switch s = new Switch(this);
        s.setText("Polarizzatori incrociati");
        s.setTextColor(TESTO);
        s.setTextSize(15);
        s.setChecked(iniziale);
        s.setPadding(0, dp(14), 0, dp(6));
        s.setOnCheckedChangeListener((b, v) -> {
            s.setText(v ? "Polarizzatori incrociati" : "Polarizzatori paralleli");
            f.su(v);
        });
        return s;
    }

    private Button scheda(String testo) {
        Button b = new Button(this);
        b.setText(testo);
        b.setAllCaps(false);
        b.setTextSize(16);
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

    /** Grafico dello spettro trasmesso: asse x 400-700 nm, asse y 0-1, sfondo con i colori dello spettro. */
    static class Grafico extends View {
        private double[] lam, t;
        private final Paint linea = new Paint(Paint.ANTI_ALIAS_FLAG), assi = new Paint(Paint.ANTI_ALIAS_FLAG),
                testo = new Paint(Paint.ANTI_ALIAS_FLAG), banda = new Paint();

        Grafico(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            linea.setColor(Color.WHITE);
            linea.setStrokeWidth(2 * d);
            linea.setStyle(Paint.Style.STROKE);
            assi.setColor(Color.parseColor("#555555"));
            assi.setStrokeWidth(d);
            testo.setColor(TENUE);
            testo.setTextSize(10 * d);
        }

        void imposta(Fisica.Spettro sp, double[] valori) {
            lam = sp.lamNm;
            t = valori;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (t == null) return;
            float d = getResources().getDisplayMetrics().density;
            float x0 = 28 * d, y0 = 6 * d, x1 = getWidth() - 6 * d, y1 = getHeight() - 16 * d;
            for (int i = 0; i < lam.length; i++) {          // banda dei colori dello spettro, attenuata
                int col = coloreLambda(lam[i]);
                banda.setColor(Color.argb(70, Color.red(col), Color.green(col), Color.blue(col)));
                float xa = x0 + (x1 - x0) * i / lam.length, xb = x0 + (x1 - x0) * (i + 1) / lam.length;
                c.drawRect(xa, y0, xb, y1, banda);
            }
            c.drawLine(x0, y1, x1, y1, assi);
            c.drawLine(x0, y0, x0, y1, assi);
            c.drawText("1", x0 - 12 * d, y0 + 8 * d, testo);
            c.drawText("0", x0 - 12 * d, y1, testo);
            c.drawText("400", x0, y1 + 12 * d, testo);
            c.drawText("700 nm", x1 - 34 * d, y1 + 12 * d, testo);
            Path p = new Path();
            for (int i = 0; i < t.length; i++) {
                float x = x0 + (x1 - x0) * i / (t.length - 1);
                float y = (float) (y1 - (y1 - y0) * Math.max(0, Math.min(1, t[i])));
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            c.drawPath(p, linea);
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
