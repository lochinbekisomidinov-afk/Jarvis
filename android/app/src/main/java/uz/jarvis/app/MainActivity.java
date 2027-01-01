package uz.jarvis.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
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
    static MainActivity joriy;

    // "Jarvis" deb chaqirilganda ilova ichida tinglashni boshlaydi
    void uygon() { js("window.__uygon && window.__uygon()"); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        joriy = this;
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
                @Override public void onDone(String id) { Xizmat.band(false); js("window.__gapTugadi()"); }
                @Override public void onError(String id) { Xizmat.band(false); js("window.__gapTugadi()"); }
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
            @Override public void onResults(Bundle b) { Xizmat.band(false); natija(b, true); js("window.__tugadi('')"); }
            @Override public void onPartialResults(Bundle b) { natija(b, false); }
            @Override public void onError(int e) {
                Xizmat.band(false);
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

    class Kopruk {
        @JavascriptInterface public void eshit() { Xizmat.band(true); runOnUiThread(MainActivity.this::eshitishniBoshla); }
        @JavascriptInterface public void toxta() { Xizmat.band(false); runOnUiThread(MainActivity.this::tozala); }
        @JavascriptInterface public String ovozTili() { return til; }
        @JavascriptInterface public void gapir(String m) { Xizmat.band(true); tts.speak(m, TextToSpeech.QUEUE_FLUSH, null, "j"); }
        @JavascriptInterface public void jim() { Xizmat.band(false); tts.stop(); }
        @JavascriptInterface public void och(String url) { runOnUiThread(() -> ochish(url)); }
        @JavascriptInterface public String qongiroq(String raqam) {
            return Telefon.qongiroq(MainActivity.this, raqam, raqam + " raqami");
        }
        @JavascriptInterface public String kontakt(String ism) { return Telefon.kontakt(MainActivity.this, ism); }
        @JavascriptInterface public String buyruq(String gap) {
            String r = Buyruqlar.bajar(MainActivity.this, Xizmat.joriy, gap);
            return r == null ? "-" : r;
        }
        @JavascriptInterface public void kalit(String k) {
            getSharedPreferences("jarvis", MODE_PRIVATE).edit().putString("kalit", k).apply();
        }
        @JavascriptInterface public void saytlar(String json) {
            getSharedPreferences("jarvis", MODE_PRIVATE).edit().putString("saytlar", json).apply();
        }
        @JavascriptInterface public void sora(String savol) {
            String kalit = getSharedPreferences("jarvis", MODE_PRIVATE).getString("kalit", "");
            new Thread(() -> js("window.__aiJavob(" + JSONObject.quote(AI.sora(getApplicationContext(), Xizmat.joriy, kalit, savol)) + ")")).start();
        }
        @JavascriptInterface public void orqaFon() {
            runOnUiThread(() -> startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        }
    }

    // ilova ochiq turganda xizmat mikrofonni bo'shatadi
    @Override protected void onResume() { super.onResume(); Xizmat.ilovaOchiq(true); }

    @Override protected void onPause() {
        tozala();
        js("window.__tugadi('')");
        Xizmat.band(false);
        Xizmat.ilovaOchiq(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        tozala();
        joriy = null;
        Xizmat.band(false);
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
