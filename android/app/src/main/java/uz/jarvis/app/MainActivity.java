package uz.jarvis.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.*;
import org.json.JSONObject;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private WebView web;
    private SpeechRecognizer sr;
    private TextToSpeech tts;
    private String til = "tr-TR";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Kopruk(), "Android");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest r) {
                // faqat chiroq uchun kamera
                r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
            }
        });
        // Tashqi havolalar ilova ichida ochilmaydi: ko'prik faqat o'z sahifamizga ochiq
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                ochish(r.getUrl().toString());
                return true;
            }
        });
        tts = new TextToSpeech(this, s -> {
            if (s != TextToSpeech.SUCCESS) return;
            if (tts.setLanguage(new Locale("uz", "UZ")) >= 0) til = "uz-UZ";
            else tts.setLanguage(new Locale("tr", "TR"));
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { js("window.__gapTugadi()"); }
                @Override public void onError(String id) { js("window.__gapTugadi()"); }
            });
            yukla();
        });
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS, Manifest.permission.CAMERA}, 1);
    }

    private void yukla() {
        runOnUiThread(() -> {
            try (InputStream in = getAssets().open("index.html")) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                web.loadDataWithBaseURL("https://jarvis.local/", out.toString("UTF-8"),
                        "text/html", "utf-8", null);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
    }

    private void js(String kod) {
        runOnUiThread(() -> web.evaluateJavascript(kod, null));
    }

    private boolean ruxsat(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private void ochish(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {}
    }

    private void tozala() {
        if (sr != null) { sr.destroy(); sr = null; }
    }

    private void eshitishniBoshla() {
        tozala();
        if (!ruxsat(Manifest.permission.RECORD_AUDIO)) { js("window.__tugadi('not-allowed')"); return; }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { js("window.__tugadi('service-not-allowed')"); return; }
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            private void natija(Bundle b, boolean yakuniy) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r == null || r.isEmpty() || r.get(0).isEmpty()) return;
                js("window.__natija(" + JSONObject.quote(r.get(0)) + "," + yakuniy + ")");
            }
            @Override public void onResults(Bundle b) { natija(b, true); js("window.__tugadi('')"); }
            @Override public void onPartialResults(Bundle b) { natija(b, false); }
            @Override public void onError(int e) {
                String x = e == SpeechRecognizer.ERROR_NETWORK ? "network"
                        : e == SpeechRecognizer.ERROR_AUDIO ? "audio-capture"
                        : e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                        ? "" : "xato " + e;
                js("window.__tugadi(" + JSONObject.quote(x) + ")");
            }
            @Override public void onReadyForSpeech(Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onEvent(int t, Bundle b) {}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        sr.startListening(i);
    }

    private String qil(String raqam, String kim) {
        if (!ruxsat(Manifest.permission.CALL_PHONE)) return "Qo'ng'iroq qilishga ruxsat berilmagan.";
        try {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", raqam, null)));
            return kim + "ga qo'ng'iroq qilyapman.";
        } catch (Exception e) {
            return "Qo'ng'iroq qila olmadim.";
        }
    }

    class Kopruk {
        @JavascriptInterface public void eshit() { runOnUiThread(MainActivity.this::eshitishniBoshla); }
        @JavascriptInterface public void toxta() { runOnUiThread(MainActivity.this::tozala); }
        @JavascriptInterface public String ovozTili() { return til; }
        @JavascriptInterface public void gapir(String m) { tts.speak(m, TextToSpeech.QUEUE_FLUSH, null, "j"); }
        @JavascriptInterface public void jim() { tts.stop(); }
        @JavascriptInterface public void och(String url) { runOnUiThread(() -> ochish(url)); }
        @JavascriptInterface public String qongiroq(String raqam) { return qil(raqam, raqam + " raqami"); }

        @JavascriptInterface public String kontakt(String ism) {
            if (!ruxsat(Manifest.permission.READ_CONTACTS)) return "Kontaktlarga ruxsat berilmagan.";
            Map<String, String> topildi = new LinkedHashMap<>();
            Uri u = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(ism));
            try (Cursor c = getContentResolver().query(u,
                    new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    String nom = c.getString(0), raqam = c.getString(1);
                    if (nom.equalsIgnoreCase(ism)) return qil(raqam, nom);
                    topildi.put(nom, raqam);
                }
            }
            if (topildi.isEmpty()) return ism + " kontaktlarda topilmadi.";
            // noto'g'ri odamga qo'ng'iroq qilmaslik uchun
            if (topildi.size() > 1) return "Bir nechta kontakt topildi: "
                    + String.join(", ", topildi.keySet()) + ". To'liq ismini ayting.";
            Map.Entry<String, String> e = topildi.entrySet().iterator().next();
            return qil(e.getValue(), e.getKey());
        }
    }

    @Override
    protected void onDestroy() {
        tozala();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
