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

    static String kontakt(Context x, String ism) {
        if (x.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
            return "Kontaktlarga ruxsat berilmagan.";
        Map<String, String> topildi = new LinkedHashMap<>();
        Uri u = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(ism));
        try (Cursor c = x.getContentResolver().query(u,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String nom = c.getString(0), raqam = c.getString(1);
                if (nom.equalsIgnoreCase(ism)) return qongiroq(x, raqam, nom);
                topildi.put(nom, raqam);
            }
        }
        if (topildi.isEmpty()) return ism + " kontaktlarda topilmadi.";
        // noto'g'ri odamga qo'ng'iroq qilmaslik uchun
        if (topildi.size() > 1) return "Bir nechta kontakt topildi: "
                + String.join(", ", topildi.keySet()) + ". To'liq ismini ayting.";
        Map.Entry<String, String> e = topildi.entrySet().iterator().next();
        return qongiroq(x, e.getValue(), e.getKey());
    }
}
