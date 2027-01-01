package uz.jarvis.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import java.util.*;
import java.util.regex.*;

// Telefonda bajariladigan buyruqlar: ilova ichida ham, suzuvchi panelda ham bir xil
final class Buyruqlar {
    static String tozala(String gap) {
        return gap.toLowerCase()
                .replaceAll("[‘’ʻʼ`´]", "'")
                .replaceAll("[\"“”«».,!?]", "")
                .replaceAll("yutub|yutup|you tube", "youtube")
                .replaceAll("^\\s*(jarvis|jarvus|djarvis|жарвис|джарвис)\\s*", "")
                .trim();
    }

    private static Matcher top(String t, String qolip) {
        Matcher m = Pattern.compile(qolip).matcher(t);
        return m.find() ? m : null;
    }

    // Javob matnini qaytaradi; bu telefon buyrug'i bo'lmasa null
    static String bajar(Context x, Xizmat xz, String gap) {
        String t = tozala(gap);
        Matcher m;

        if (t.isEmpty()) return "Labbay, " + ISM + "! Eshitaman.";
        if (t.contains("kim") && (t.contains("sen") || t.contains("siz")) && t.matches(".*(yarat|yasa).*"))
            return YARATUVCHI;
        if (t.startsWith("salom") && t.split(" ").length <= 2)
            return "Salom, " + ISM + "! Sizga qanday yordam beray?";

        // "batafsil" savollari to'g'ridan-to'g'ri sun'iy intellektga boradi
        if (t.contains("batafsil")) return null;

        // "nima qila olasan", "qo'lingdan nimalar keladi"
        if (top(t, "nima\\S*\\s+qila ol|qo'ling\\S*\\s+nima|nima\\S*\\s+.*qo'ling") != null)
            return "Men bajara olaman: qo'ng'iroq qilish, Telegram va SMS xabar tayyorlash, ilovalarni ochish, chiroqni yoqish. Orqa fon rejimida yana ekrandagi tugmani bosish, yozish, sahifani surish va orqaga qaytish. Savollarga ham javob beraman.";

        if (t.matches(".*\\byoz.*") || t.contains("xabar")) t = emoji(t);
        if (top(t, "ish\\s*rej[ie]m") != null) return ishRejimi(x);
        if ((m = top(t, "youtube\\S*\\s+(.+?)\\s+(?:qidir|izla)")) != null)
            return ochish(x, new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://www.youtube.com/results?search_query=" + Uri.encode(m.group(1)))))
                    ? "YouTube'dan " + m.group(1) + " qidiryapman." : "YouTube'ni ocha olmadim.";

        if (t.contains("chiroq")) return chiroq(x, !t.contains("o'chir"));

        if ((m = top(t, "^(.+?)(?:ga|ka|qa)\\s+(?:q[ou]'?ng'?iroq|telefon|tel)\\b")) != null)
            return Telefon.kontakt(x, m.group(1));
        if (top(t, "q[ou]'?ng'?iroq|telefon qil|tel qil") != null) {
            String raqam = t.replaceAll("[^0-9+]", "");
            return raqam.length() >= 3 ? Telefon.qongiroq(x, raqam, raqam + " raqami")
                    : "Kimga qo'ng'iroq qilay? Ism yoki raqam ayting.";
        }

        // "sardorga telegramdan yoz", "telegramda sardorga salom deb yoz", "aliga sms yoz salom"
        if (!t.startsWith("yoz ") && top(t, "\\b(yoz\\b|yozib yubor|xabar\\b)") != null) {
            boolean telegram = t.contains("telegram");
            boolean sms = !telegram && t.contains("sms");
            String s = t.replaceAll("\\btelegram\\S*(\\s+orqali)?", " ").replaceAll("\\s+", " ").trim();
            if ((m = top(s, "^(.+?)(?:ga|ka|qa)\\s+(.*)$")) != null
                    && !m.group(1).equals("men")
                    && top(m.group(2), "\\b(yoz\\b|yozib yubor|xabar\\b)") != null) {
                String matn = m.group(2)
                        .replaceAll("\\b(sms|deb)\\b", " ")
                        .replaceAll("\\bxabar\\s+(yoz|yubor)\\S*", " ")
                        .replaceFirst("\\byoz(ib)?\\b(\\s+(yubor|qo'y))?", " ")
                        .replaceAll("\\s+", " ").trim();
                if (!matn.isEmpty()) matn = matn.substring(0, 1).toUpperCase() + matn.substring(1);
                return sms ? sms(x, m.group(1), matn) : telegram(x, xz, m.group(1), matn);
            }
        }

        if (t.matches("yubor(ish)?|jo'nat(ish)?")) {
            if (xz == null) return FON_KERAK;
            return xz.yubor() ? "Yuborildi." : "Yuborish tugmasini topmadim.";
        }
        if (t.equals("orqaga") || t.equals("uyga") || t.equals("bosh ekran") || t.equals("oxirgi ilovalar")
                || t.startsWith("bildirishnoma") || t.matches("(pastga|tepaga|yuqoriga)( sur)?")
                || t.startsWith("yoz ") || t.matches(".+\\s+bos$")) {
            if (xz == null) return FON_KERAK;
            return xz.ekran(t);
        }

        if ((m = top(t, "^(.+?)(?:ni)?\\s+och(ib ber)?$")) != null) return ilovaOch(x, m.group(1));
        return null;
    }

    private static final String FON_KERAK = "Buning uchun avval orqa fon rejimini yoqing.";

    static final String ISM = "Lochinbek";
    static final String YARATUVCHI = "Meni siz, " + ISM + ", va Claude birgalikda yaratgansizlar.";

    // "emoji yurak" -> belgi; "emoji" so'zisiz yozilgan so'z o'zgarmaydi
    static String emoji(String s) {
        String[][] r = {{"kulgich", "😊"}, {"kulgi", "😂"}, {"yurak", "❤️"}, {"zo'r", "👍"}, {"olov", "🔥"},
                {"gul", "🌹"}, {"salom", "👋"}, {"rahmat", "🙏"}, {"yig'i", "😢"}};
        for (String[] a : r) s = s.replaceAll("\\bemoji\\s+" + a[0] + "(?![a-z'])", a[1]);
        return s;
    }

    private static String ishRejimi(Context x) {
        try {
            org.json.JSONArray a = new org.json.JSONArray(
                    x.getSharedPreferences("jarvis", Context.MODE_PRIVATE).getString("saytlar", "[]"));
            if (a.length() == 0) return "Saytlar ro'yxati hali yo'q. Ilovani bir marta oching.";
            android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            for (int i = 0; i < a.length(); i++) {
                Uri u = Uri.parse(a.getJSONObject(i).getString("url"));
                h.postDelayed(() -> ochish(x, new Intent(Intent.ACTION_VIEW, u)), i * 1500L);
            }
            return "Ish rejimi yoqildi.";
        } catch (org.json.JSONException e) {
            return "Saytlar ro'yxatini o'qiy olmadim.";
        }
    }

    // o'zbekcha ovoz bo'lmaganda turkcha ovoz o'qiy oladigan yozuv
    static String turkcha(String s) {
        return s.toLowerCase().replaceAll("[‘’ʻʼ`´]", "'").replace("o'", "o").replace("g'", "ğ")
                .replace("sh", "ş").replace("ch", "ç").replace("q", "k").replace("x", "h").replace("j", "c");
    }

    static boolean ochish(Context x, Intent i) {
        try {
            x.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String chiroq(Context x, boolean yoq) {
        try {
            CameraManager c = x.getSystemService(CameraManager.class);
            for (String id : c.getCameraIdList()) {
                if (Boolean.TRUE.equals(c.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    c.setTorchMode(id, yoq);
                    return yoq ? "Chiroq yoqildi." : "Chiroq o'chirildi.";
                }
            }
        } catch (Exception ignored) {}
        return "Chiroqni boshqara olmadim.";
    }

    private static String telegram(Context x, Xizmat xz, String ism, String matn) {
        List<String[]> k = Telefon.qidir(x, ism);
        if (k.size() == 1) {
            String raqam = k.get(0)[1].replaceAll("[^0-9]", "");
            if (raqam.length() == 9) raqam = "998" + raqam;
            String url = "tg://resolve?phone=" + raqam + (matn.isEmpty() ? "" : "&text=" + Uri.encode(matn));
            if (!ochish(x, new Intent(Intent.ACTION_VIEW, Uri.parse(url)))) return "Telegram topilmadi.";
            return k.get(0)[0] + (matn.isEmpty() ? " bilan suhbat ochildi. Endi: yoz, deb matnni ayting."
                    : "ga xabar tayyor. Tekshirib, yubor deng.");
        }
        // kontakt topilmadi yoki bir nechta: Telegram qidiruvini ochamiz, odamni o'zingiz tanlaysiz
        if (xz == null) return ism + " kontaktlarda aniq topilmadi.";
        if (!ochish(x, x.getPackageManager().getLaunchIntentForPackage("org.telegram.messenger")))
            return "Telegram topilmadi.";
        xz.telegramQidir(ism);
        return "Telegramda " + ism + "ni qidiryapman. Kerakli odamni o'zingiz tanlang.";
    }

    private static String sms(Context x, String ism, String matn) {
        List<String[]> k = Telefon.qidir(x, ism);
        if (k.size() != 1) return ism + " kontaktlarda aniq topilmadi.";
        Intent i = new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", k.get(0)[1], null))
                .putExtra("sms_body", matn);
        return ochish(x, i) ? k.get(0)[0] + "ga SMS tayyor." : "SMS ilovasini ocha olmadim.";
    }

    private static String ilovaOch(Context x, String nom) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        String tanlangan = null;
        for (ResolveInfo r : x.getPackageManager().queryIntentActivities(q, 0)) {
            String l = r.loadLabel(x.getPackageManager()).toString().toLowerCase().replaceAll("[‘’ʻʼ`´]", "'");
            if (l.equals(nom)) { tanlangan = r.activityInfo.packageName; break; }
            if (l.startsWith(nom) && tanlangan == null) tanlangan = r.activityInfo.packageName;
        }
        if (tanlangan == null) return nom + " ilovasi topilmadi.";
        return ochish(x, x.getPackageManager().getLaunchIntentForPackage(tanlangan))
                ? nom + " ochilyapti." : nom + "ni ocha olmadim.";
    }
}
