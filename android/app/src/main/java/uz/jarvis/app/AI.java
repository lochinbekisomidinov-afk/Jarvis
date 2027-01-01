package uz.jarvis.app;

import java.io.*;
import java.net.*;
import org.json.*;

// Suzuvchi panel uchun savol-javob. Tarmoq so'rovi alohida oqimda chaqirilishi shart.
final class AI {
    static String sora(String kalit, String savol) {
        if (kalit.isEmpty()) return "Tushunmadim. Savollar uchun ilovada AI kalitni kiriting.";
        boolean batafsil = savol.toLowerCase().contains("batafsil");
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/"
                    + (batafsil ? "gemini-3.8-flash" : "gemini-3.5-flash-lite") + ":generateContent")
                    .openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(60000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("x-goog-api-key", kalit);
            JSONObject tizim = new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text",
                    "Sening isming Jarvis. Faqat o'zbek tilida, oddiy matnda javob ber. "
                    + (batafsil ? "Batafsil va aniq tushuntir, 6-10 gap. " : "1-2 qisqa gap bilan javob ber. ")
                    + "Ilova maxsus buyruqlar bilan bularni bajaradi: qo'ng'iroq qilish, Telegram va SMS xabar tayyorlash, ilovalarni ochish, chiroqni yoqish. Orqa fon rejimida yana ekrandagi tugmani bosish, yozish, sahifani surish va orqaga qaytish. Savollarga ham javob beraman. "
                    + "Sen hozir javob berayotganingda amal bajarilmaydi, shuning uchun bajardim dema.")));
            JSONObject s = new JSONObject().put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", savol)));
            try (OutputStream o = c.getOutputStream()) {
                o.write(new JSONObject().put("systemInstruction", tizim)
                        .put("contents", new JSONArray().put(s)).toString().getBytes("UTF-8"));
            }
            if (c.getResponseCode() != 200) return "Javob ololmadim. Xato " + c.getResponseCode() + ".";
            StringBuilder b = new StringBuilder();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                for (String q; (q = in.readLine()) != null; ) b.append(q);
            }
            return new JSONObject(b.toString()).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                    .getString("text").replaceAll("[*#`_]", "").trim();
        } catch (Exception e) {
            return "Javob ololmadim. Internetni tekshiring.";
        }
    }
}
