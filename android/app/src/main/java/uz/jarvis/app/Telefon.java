package uz.jarvis.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import java.util.*;

final class Telefon {
    static String qongiroq(Context x, String raqam, String kim) {
        if (x.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED)
            return "Qo'ng'iroq qilishga ruxsat berilmagan.";
        try {
            x.startActivity(new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", raqam, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return kim + "ga qo'ng'iroq qilyapman.";
        } catch (Exception e) {
            return "Qo'ng'iroq qila olmadim.";
        }
    }

    // {ism, raqam} ro'yxati; aniq mos ism bo'lsa faqat o'sha
    static List<String[]> qidir(Context x, String ism) {
        Map<String, String> topildi = new LinkedHashMap<>();
        if (x.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            Uri u = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(ism));
            try (Cursor c = x.getContentResolver().query(u,
                    new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    String nom = c.getString(0), raqam = c.getString(1);
                    if (nom.equalsIgnoreCase(ism))
                        return Collections.singletonList(new String[]{nom, raqam});
                    topildi.put(nom, raqam);
                }
            }
        }
        List<String[]> r = new ArrayList<>();
        for (Map.Entry<String, String> e : topildi.entrySet()) r.add(new String[]{e.getKey(), e.getValue()});
        return r;
    }

    static String kontakt(Context x, String ism) {
        if (x.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
            return "Kontaktlarga ruxsat berilmagan.";
        List<String[]> k = qidir(x, ism);
        if (k.isEmpty()) return ism + " kontaktlarda topilmadi.";
        // noto'g'ri odamga qo'ng'iroq qilmaslik uchun
        if (k.size() > 1) {
            List<String> nomlar = new ArrayList<>();
            for (String[] a : k) nomlar.add(a[0]);
            return "Bir nechta kontakt topildi: " + String.join(", ", nomlar) + ". To'liq ismini ayting.";
        }
        return qongiroq(x, k.get(0)[1], k.get(0)[0]);
    }
}
