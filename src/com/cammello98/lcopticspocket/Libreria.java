package com.cammello98.lcopticspocket;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.List;

/**
 * Materiali personalizzati in JSON. Stesso formato di LC Optics Studio per Windows, così un file
 * esportato dal PC si importa sul telefono e viceversa.
 */
final class Libreria {
    private Libreria() {}

    static final String FORMATO = "lcoptics-materials";

    static String json(List<Fisica.Materiale> materiali) throws JSONException {
        JSONArray a = new JSONArray();
        for (Fisica.Materiale m : materiali) {
            JSONObject o = new JSONObject();
            o.put("name", m.nome);
            o.put("n_o", m.no);
            o.put("n_e", m.ne);
            o.put("lambda_ref_nm", Math.round(m.lamRefUm * 1e6) / 1000.0);
            o.put("t_ref_c", m.tRefC);
            o.put("t_ni_c", m.tni);
            o.put("b_o", m.bo);
            o.put("b_e", m.be);
            o.put("beta", m.beta);
            if (!Double.isNaN(m.tm)) o.put("t_m_c", m.tm);
            a.put(o);
        }
        JSONObject r = new JSONObject();
        r.put("format", FORMATO);
        r.put("version", 1);
        r.put("materials", a);
        return r.toString(2);
    }

    /** I materiali validi del testo; in scartati[0] il numero di voci non valide. Accetta anche una lista semplice. */
    static List<Fisica.Materiale> leggi(String testo, int[] scartati) throws JSONException {
        Object v = new JSONTokener(testo).nextValue();
        JSONArray a;
        if (v instanceof JSONArray) a = (JSONArray) v;
        else if (v instanceof JSONObject) a = ((JSONObject) v).getJSONArray("materials");
        else throw new JSONException("formato non riconosciuto");
        List<Fisica.Materiale> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            try {
                JSONObject o = a.getJSONObject(i);
                Fisica.Materiale m = new Fisica.Materiale(o.getString("name").trim(),
                        o.getDouble("n_o"), o.getDouble("n_e"), o.getDouble("t_ni_c"),
                        o.optDouble("b_o", 0.0060), o.optDouble("b_e", 0.0110),
                        o.optDouble("lambda_ref_nm", 589.0) / 1000, o.optDouble("t_ref_c", 25.0),
                        o.optDouble("beta", 0.2));
                if (o.has("t_m_c") && !o.isNull("t_m_c")) m.tm = o.getDouble("t_m_c");
                if (m.problema() == null) l.add(m); else scartati[0]++;
            } catch (JSONException e) {
                scartati[0]++;
            }
        }
        return l;
    }

    static Fisica.Materiale conNome(Fisica.Materiale m, String nome) {
        Fisica.Materiale c = new Fisica.Materiale(nome, m.no, m.ne, m.tni, m.bo, m.be, m.lamRefUm, m.tRefC, m.beta);
        c.tm = m.tm;
        return c;
    }

    /** Solidi aggiunti dall'utente (salvati solo nel telefono). */
    static String jsonSolidi(List<Fisica.Solido> solidi) throws JSONException {
        JSONArray a = new JSONArray();
        for (Fisica.Solido s : solidi) {
            JSONObject o = new JSONObject();
            o.put("name", s.nome);
            o.put("n_o", s.no);
            o.put("n_e", s.ne);
            o.put("lambda_ref_nm", Math.round(s.lamRefUm * 1e6) / 1000.0);
            o.put("b_o", s.bo);
            o.put("b_e", s.be);
            o.put("thickness_um", s.spessoreTipicoUm);
            a.put(o);
        }
        return a.toString();
    }

    static List<Fisica.Solido> leggiSolidi(String testo) throws JSONException {
        JSONArray a = new JSONArray(testo);
        List<Fisica.Solido> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String nome = o.getString("name").trim();
            Fisica.Solido s = new Fisica.Solido(nome, nome, o.optDouble("thickness_um", 30),
                    o.getDouble("n_o"), o.getDouble("n_e"), o.optDouble("b_o", 0.006), o.optDouble("b_e", 0.006),
                    o.optDouble("lambda_ref_nm", 589.0) / 1000);
            if (s.problema() == null) l.add(s);
        }
        return l;
    }

    /** Spettri di emissione delle sorgenti dell'utente (salvati solo nel telefono). */
    static String jsonSorgenti(List<Fisica.SpettroUtente> spettri) throws JSONException {
        JSONArray a = new JSONArray();
        for (Fisica.SpettroUtente s : spettri) {
            JSONObject o = new JSONObject();
            o.put("name", s.nome);
            JSONArray l = new JSONArray(), v = new JSONArray();
            for (int i = 0; i < s.lamNm.length; i++) { l.put(s.lamNm[i]); v.put(s.intensita[i]); }
            o.put("lambda_nm", l);
            o.put("intensity", v);
            a.put(o);
        }
        return a.toString();
    }

    static List<Fisica.SpettroUtente> leggiSorgenti(String testo) throws JSONException {
        JSONArray a = new JSONArray(testo);
        List<Fisica.SpettroUtente> r = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            JSONArray l = o.getJSONArray("lambda_nm"), v = o.getJSONArray("intensity");
            int n = Math.min(l.length(), v.length());
            double[] lam = new double[n], val = new double[n];
            for (int k = 0; k < n; k++) { lam[k] = l.getDouble(k); val[k] = v.getDouble(k); }
            Fisica.SpettroUtente s = new Fisica.SpettroUtente(o.getString("name").trim(), lam, val);
            if (s.problema() == null) r.add(s);
        }
        return r;
    }
}
