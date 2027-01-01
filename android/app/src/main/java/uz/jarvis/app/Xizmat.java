package uz.jarvis.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;

// Orqa fonda tinglaydi. Faqat "Jarvis" so'zi bor gapni bajaradi.
public class Xizmat extends AccessibilityService {
    private static Xizmat joriy;
    private static boolean ochiq = false;

    private final Handler h = new Handler(Looper.getMainLooper());
    private SpeechRecognizer sr;
    private TextToSpeech tts;
    private boolean toxtatilgan = false, gapiryapti = false;
    private final Runnable boshla = this::eshit;

    static void ilovaOchiq(boolean x) {
        ochiq = x;
        if (joriy == null) return;
        if (x) { joriy.toxtatilgan = false; joriy.tozala(); }
        else joriy.keyin(800);
    }

    @Override protected void onServiceConnected() {
        joriy = this;
        tts = new TextToSpeech(this, s -> {
            if (s != TextToSpeech.SUCCESS) return;
            if (tts.setLanguage(new Locale("uz", "UZ")) < 0) tts.setLanguage(new Locale("tr", "TR"));
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { h.post(() -> { gapiryapti = false; keyin(500); }); }
                @Override public void onError(String id) { onDone(id); }
            });
        });
        keyin(1000);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent i) {
        joriy = null;
        tozala();
        if (tts != null) tts.shutdown();
        return false;
    }

    private void keyin(long ms) {
        h.removeCallbacks(boshla);
        h.postDelayed(boshla, ms);
    }

    private void tozala() {
        h.removeCallbacks(boshla);
        if (sr != null) { sr.destroy(); sr = null; }
    }

    private void eshit() {
        tozala();
        if (ochiq || toxtatilgan || gapiryapti || !SpeechRecognizer.isRecognitionAvailable(this)) return;
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onResults(Bundle b) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                keyin(400);
                if (r != null && !r.isEmpty()) bajar(r.get(0));
            }
            @Override public void onError(int e) {
                keyin(e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ? 400 : 4000);
            }
            @Override public void onReadyForSpeech(Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int t, Bundle b) {}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ");
        // signal ovozini qisqa vaqtga o'chiramiz (musiqa chalinayotgan bo'lsa tegmaymiz)
        AudioManager a = getSystemService(AudioManager.class);
        if (!a.isMusicActive()) {
            a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
            h.postDelayed(() -> a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0), 700);
        }
        sr.startListening(i);
    }

    private void ayt(String m) {
        Toast.makeText(this, "Jarvis: " + m, Toast.LENGTH_SHORT).show();
        gapiryapti = true;
        tozala();
        getSystemService(AudioManager.class)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
        if (tts.speak(m, TextToSpeech.QUEUE_FLUSH, null, "j") != TextToSpeech.SUCCESS) {
            gapiryapti = false;
            keyin(500);
        }
    }

    private static final Pattern NOM = Pattern.compile("(?:jarvis|jarvus|djarvis|жарвис|джарвис)[\\s,.!]*(.*)");

    private static String top(String t, String qolip) {
        Matcher m = Pattern.compile(qolip).matcher(t);
        return m.find() ? m.group(1).trim() : null;
    }

    private void bajar(String gap) {
        String t = gap.toLowerCase().replaceAll("[‘’ʻʼ`´]", "'");
        Matcher m = NOM.matcher(t);
        if (!m.find()) return;
        String b = m.group(1).trim(), x;
        if (b.isEmpty()) ayt("Labbay!");
        else if (b.matches("(to'xta|uxla).*")) { toxtatilgan = true; ayt("To'xtadim. Ilovani ochsangiz, yana eshitaman."); }
        else if (b.contains("orqaga")) performGlobalAction(GLOBAL_ACTION_BACK);
        else if (b.contains("bosh ekran") || b.contains("uyga")) performGlobalAction(GLOBAL_ACTION_HOME);
        else if (b.contains("oxirgi ilovalar")) performGlobalAction(GLOBAL_ACTION_RECENTS);
        else if (b.contains("bildirishnoma")) performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        else if (b.startsWith("pastga")) sur(true);
        else if (b.startsWith("tepaga") || b.startsWith("yuqoriga")) sur(false);
        else if (b.contains("soat")) ayt("Hozir soat " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
        else if ((x = top(b, "^(.+?)(?:ga|ka|qa)\\s+(?:q[ou]'?ng'?iroq|telefon|tel)")) != null) ayt(Telefon.kontakt(this, x));
        else if (b.matches("yubor(ish)?")) {
            if (!bosMatn("send") && !bosMatn("yuborish") && !bosMatn("отправить")) ayt("Yuborish tugmasini topmadim.");
        }
        else if ((x = top(b, "^yoz\\s+(.+)")) != null) yoz(x);
        else if ((x = top(b, "^(.+?)(?:ni)?\\s+och$")) != null) ilovaOch(x);
        else if ((x = top(b, "^(.+?)(?:ni)?\\s+bos$")) != null) {
            if (!bosMatn(x)) ayt(x + " topilmadi.");
        }
        else ayt("Tushunmadim.");
    }

    private void ilovaOch(String nom) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0)) {
            String l = r.loadLabel(getPackageManager()).toString().toLowerCase();
            if (l.equals(nom) || l.startsWith(nom)) {
                Intent i = getPackageManager().getLaunchIntentForPackage(r.activityInfo.packageName);
                if (i != null) { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
            }
        }
        ayt(nom + " ilovasi topilmadi.");
    }

    // ekrandagi matni yoki tavsifi mos kelgan joyni bosadi
    private boolean bosMatn(String matn) {
        AccessibilityNodeInfo n = qidir(getRootInActiveWindow(), matn, true);
        if (n == null) n = qidir(getRootInActiveWindow(), matn, false);
        while (n != null && !n.isClickable()) n = n.getParent();
        return n != null && n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private AccessibilityNodeInfo qidir(AccessibilityNodeInfo n, String matn, boolean aniq) {
        if (n == null) return null;
        for (CharSequence c : new CharSequence[]{n.getText(), n.getContentDescription()}) {
            if (c == null || !n.isVisibleToUser()) continue;
            String s = c.toString().toLowerCase();
            if (aniq ? s.equals(matn) : s.contains(matn)) return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo topildi = qidir(n.getChild(i), matn, aniq);
            if (topildi != null) return topildi;
        }
        return null;
    }

    private void yoz(String matn) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        AccessibilityNodeInfo n = root == null ? null : root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (n == null || !n.isEditable() || n.isPassword()) { ayt("Avval yozish joyini bosing."); return; }
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                matn.substring(0, 1).toUpperCase() + matn.substring(1));
        n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    private void sur(boolean pastga) {
        DisplayMetrics d = getResources().getDisplayMetrics();
        Path p = new Path();
        p.moveTo(d.widthPixels / 2f, d.heightPixels * (pastga ? 0.75f : 0.3f));
        p.lineTo(d.widthPixels / 2f, d.heightPixels * (pastga ? 0.3f : 0.75f));
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 300)).build(), null, null);
    }
}
