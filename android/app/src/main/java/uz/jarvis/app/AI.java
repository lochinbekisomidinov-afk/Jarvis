package uz.jarvis.app;

import java.io.*;
import java.net.*;
import org.json.*;

// Ilova ham, suzuvchi panel ham shu yerdan javob oladi. Alohida oqimda chaqiriladi.
final class AI {
    private static final JSONArray tarix = new JSONArray();

    static synchronized String sora(android.content.Context x, Xizmat xz, String kalit, String savol) {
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
                        + "Hozirgi vaqt: " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm, EEEE",
                                java.util.Locale.US).format(new java.util.Date()) + ". "
                        + "Faqat JSON qaytar: {\"amallar\":[...],\"javob\":\"...\"}. "
                        + "Foydalanuvchi telefonda ish buyursa, amallar ro'yxatiga ko'pi bilan 3 ta amal yoz va "
                        + "javobni bo'sh qoldir. Savol yoki suhbat bo'lsa, amallar bo'sh, javobni javob ga yoz. "
                        + "Amallar: {tur:musiqa,nima:qidiruv so'zi}, {tur:youtube_qidir,nima}, "
                        + "{tur:internet_qidir,nima}, {tur:xarita,nima:joy}, {tur:ilova_och,nima:ilova nomi}, "
                        + "{tur:qongiroq,kim:kontakt ismi}, {tur:telegram,kim,nima:xabar matni}, {tur:sms,kim,nima}, "
                        + "{tur:chiroq,nima:yoq|ochir}, {tur:budilnik,soat:0-23,daqiqa}, {tur:taymer,soniya}, "
                        + "{tur:ovoz,nima:baland|past}. Ismlardan kelishik qo'shimchasini olib tashla. "
                        + "Foydalanuvchi aniq so'ramagan qo'ng'iroq yoki xabarni qo'shma. "
                        + "Ro'yxatda yo'q ishni bajara olmasligingni javob da ayt.";
                JSONObject savolQismi = qism("user", savol);
                JSONArray hammasi = new JSONArray();
                for (int i = 0; i < tarix.length(); i++) hammasi.put(tarix.get(i));
                hammasi.put(savolQismi);
                JSONObject tana = new JSONObject()
                        .put("systemInstruction", new JSONObject().put("parts",
                                new JSONArray().put(new JSONObject().put("text", korsatma))))
                        .put("contents", hammasi)
                        .put("generationConfig", new JSONObject().put("responseMimeType", "application/json"));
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
                String xom = j.toString().trim();
                if (xom.isEmpty()) continue;
                JSONObject natija = new JSONObject(xom);
                tarix.put(savolQismi).put(qism("model", xom));
                while (tarix.length() > 8) tarix.remove(0);
                JSONArray amallar = natija.optJSONArray("amallar");
                if (amallar == null || amallar.length() == 0) {
                    String javob = natija.optString("javob").replaceAll("[*#`_]", "").trim();
                    return javob.isEmpty() ? "Tushunmadim, qayta ayting." : javob;
                }
                StringBuilder hisobot = new StringBuilder();
                for (int i = 0; i < Math.min(3, amallar.length()); i++) {
                    if (i > 0) Thread.sleep(2500);
                    hisobot.append(Buyruqlar.amal(x, xz, amallar.getJSONObject(i))).append(' ');
                }
                return hisobot.toString().trim();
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
