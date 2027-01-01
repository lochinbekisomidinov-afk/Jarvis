package uz.jarvis.app;

import java.io.*;
import java.net.*;
import org.json.*;

// Ilova ham, suzuvchi panel ham shu yerdan javob oladi. Alohida oqimda chaqiriladi.
final class AI {
    private static final JSONArray tarix = new JSONArray();

    static synchronized String sora(String kalit, String savol) {
        if (kalit.isEmpty()) return "Buning uchun ilovada sun'iy intellekt kalitini kiriting.";
        boolean batafsil = savol.toLowerCase().contains("batafsil");
        String[] modellar = batafsil
                ? new String[]{"gemini-3.8-flash", "gemini-3.5-flash-lite"}
                : new String[]{"gemini-3.5-flash-lite", "gemini-3.8-flash"};
        int holat = 0;
        for (String model : modellar) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent")
                        .openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(batafsil ? 60000 : 30000);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.setRequestProperty("x-goog-api-key", kalit);
                String korsatma = "Sening isming Jarvis. Foydalanuvchi: " + Buyruqlar.ISM + ". "
                        + "Faqat o'zbek tilida (lotin yozuvida), belgilarsiz oddiy matnda javob ber. "
                        + (batafsil ? "Batafsil va aniq tushuntir, 6-10 gap. " : "1-3 qisqa gap bilan javob ber. ")
                        + "Kim yaratgani so'ralsa: " + Buyruqlar.YARATUVCHI + " "
                        + "Ilova maxsus buyruqlar bilan qo'ng'iroq qiladi, xabar tayyorlaydi, ilova ochadi va "
                        + "ekranni boshqaradi. Sen hozir javob berayotganingda amal bajarilmaydi, bajardim dema.";
                JSONObject savolQismi = qism("user", savol);
                JSONArray hammasi = new JSONArray();
                for (int i = 0; i < tarix.length(); i++) hammasi.put(tarix.get(i));
                hammasi.put(savolQismi);
                JSONObject tana = new JSONObject()
                        .put("systemInstruction", new JSONObject().put("parts",
                                new JSONArray().put(new JSONObject().put("text", korsatma))))
                        .put("contents", hammasi);
                try (OutputStream o = c.getOutputStream()) {
                    o.write(tana.toString().getBytes("UTF-8"));
                }
                holat = c.getResponseCode();
                if (holat != 200) continue;
                StringBuilder b = new StringBuilder();
                try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                    for (String q; (q = in.readLine()) != null; ) b.append(q);
                }
                JSONArray p = new JSONObject(b.toString()).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts");
                StringBuilder j = new StringBuilder();
                for (int i = 0; i < p.length(); i++)
                    if (!p.getJSONObject(i).optBoolean("thought")) j.append(p.getJSONObject(i).optString("text"));
                String javob = j.toString().replaceAll("[*#`_]", "").trim();
                if (javob.isEmpty()) continue;
                tarix.put(savolQismi).put(qism("model", javob));
                while (tarix.length() > 8) tarix.remove(0);
                return javob;
            } catch (Exception e) {
                holat = 0;
            }
        }
        if (holat == 429) return "Bepul limit tugadi. Birozdan keyin so'rang.";
        if (holat == 400 || holat == 401 || holat == 403) return "Kalit ishlamadi. Uni qayta kiriting.";
        return "Javob ololmadim. " + (holat == 0 ? "Internetni tekshiring." : "Xato " + holat + ".");
    }

    private static JSONObject qism(String kim, String matn) throws JSONException {
        return new JSONObject().put("role", kim)
                .put("parts", new JSONArray().put(new JSONObject().put("text", matn)));
    }
}
