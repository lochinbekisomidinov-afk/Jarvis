package uz.jarvis.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.util.DisplayMetrics;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.*;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.SpeechService;
import org.vosk.android.StorageService;

// Ilovadan chiqqanda ekran chetida panel. Mikrofon FAQAT tugma bosilganda ishlaydi.
public class Xizmat extends AccessibilityService {
    static Xizmat joriy;
    private static boolean ochiq = false;

    private final Handler h = new Handler(Looper.getMainLooper());
    private SpeechRecognizer sr;
    private TextToSpeech tts;
    private WindowManager wm;
    private WindowManager.LayoutParams joy;
    private LinearLayout panel, tugmalar;
    private TextView pufak, holat;
    private final Runnable yashir = () -> { if (holat != null) holat.setVisibility(View.GONE); };

    // ---------- "Jarvis" so'zini kutish (internetsiz, signalsiz) ----------
    private Model model;
    private boolean suhbat = false, kutyapti = false, uzOvoz = false;
    private final Runnable davomi = this::davomEt;

    private void davom() {
        h.removeCallbacks(davomi);
        h.postDelayed(davomi, 900);
    }

    private void davomEt() {
        if (!suhbat || ochiq) return;
        if (kutyapti || (tts != null && tts.isSpeaking())) { h.postDelayed(davomi, 300); return; }
        if (sr == null) eshit();
    }

    private void suhbatTugadi() {
        suhbat = false;
        h.removeCallbacks(davomi);
        keyin(800);
    }
    private SpeechService kutuvchi;
    private static boolean ilovaBand = false;
    private final Runnable uyqu = this::kut;
    private final Runnable labbaydanKeyin = this::buyruqniKut;

    private boolean chaqiruvYoqiq() {
        return getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("chaqiruv", true);
    }

    // ilova o'zi tinglayotgan yoki gapirayotgan paytda mikrofon bo'shatiladi
    static void band(boolean x) {
        Xizmat z = joriy;
        if (z == null) { ilovaBand = x; return; }
        z.h.post(() -> {
            ilovaBand = x;
            if (x) z.kutishniToxtat(); else z.keyin(900);
        });
    }

    private void keyin(long ms) {
        h.removeCallbacks(uyqu);
        h.postDelayed(uyqu, ms);
    }

    private void kutishniToxtat() {
        h.removeCallbacks(uyqu);
        if (kutuvchi != null) { kutuvchi.stop(); kutuvchi.shutdown(); kutuvchi = null; }
    }

    private void kut() {
        if (model == null || kutuvchi != null || sr != null || ilovaBand || (suhbat && !ochiq) || !chaqiruvYoqiq()) return;
        if (tts != null && tts.isSpeaking()) { keyin(500); return; }
        try {
            final SpeechService s = new SpeechService(
                    new Recognizer(model, 16000.0f, "[\"jarvis\", \"[unk]\"]"), 16000.0f);
            kutuvchi = s;
            s.startListening(new org.vosk.android.RecognitionListener() {
                @Override public void onResult(String j) {
                    if (s == kutuvchi && j.contains("jarvis")) uygon();
                }
                @Override public void onPartialResult(String j) {}
                @Override public void onFinalResult(String j) {}
                @Override public void onError(Exception e) { kutishniToxtat(); keyin(5000); }
                @Override public void onTimeout() {}
            });
        } catch (Exception e) {
            korsat("Mikrofonni ocha olmadim.");
            keyin(5000);
        }
    }

    private void uygon() {
        kutishniToxtat();
        suhbat = true;
        javob("Labbay!");
        h.removeCallbacks(uyqu);
        h.postDelayed(labbaydanKeyin, 700);
    }

    private void buyruqniKut() {
        if (tts != null && tts.isSpeaking()) { h.postDelayed(labbaydanKeyin, 200); return; }
        if (ochiq && MainActivity.joriy != null) { MainActivity.joriy.uygon(); keyin(10000); }
        else eshit();
    }

    static void ilovaOchiq(boolean x) {
        ochiq = x;
        if (joriy == null) return;
        if (x) { joriy.tozala(); joriy.panelOl(); }
        else joriy.panelQoy();
        joriy.keyin(900);
        if (!x) joriy.davom();
    }

    @Override protected void onServiceConnected() {
        joriy = this;
        wm = getSystemService(WindowManager.class);
        tts = new TextToSpeech(this, s -> {
            if (s != TextToSpeech.SUCCESS) return;
            uzOvoz = tts.setLanguage(new Locale("uz", "UZ")) >= 0;
            if (!uzOvoz) tts.setLanguage(new Locale("tr", "TR"));
        });
        if (!ochiq) panelQoy();
        StorageService.unpack(this, "model-en-us", "model",
                m -> { model = m; keyin(500); },
                e -> korsat("Chaqiruv modeli yuklanmadi: " + e.getMessage()));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent i) {
        joriy = null;
        kutishniToxtat();
        h.removeCallbacks(labbaydanKeyin);
        h.removeCallbacks(davomi);
        suhbat = false;
        tozala();
        panelOl();
        if (tts != null) tts.shutdown();
        return false;
    }

    // ---------- Panel ----------
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private GradientDrawable fon(int rang) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(rang);
        g.setCornerRadius(dp(28));
        g.setStroke(dp(1), 0xFFFF8A1F);
        return g;
    }

    private TextView tugma(String belgi, Runnable ish) {
        TextView v = new TextView(this);
        v.setText(belgi);
        v.setTextSize(22);
        v.setTextColor(Color.WHITE);
        v.setGravity(Gravity.CENTER);
        v.setBackground(fon(0xEE111111));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(52), dp(52));
        p.topMargin = dp(6);
        v.setLayoutParams(p);
        if (ish != null) v.setOnClickListener(a -> ish.run());
        return v;
    }

    private void panelQoy() {
        if (panel != null || wm == null) return;
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.END);

        holat = new TextView(this);
        holat.setTextColor(0xFFFFD3A1);
        holat.setTextSize(14);
        holat.setMaxWidth(dp(230));
        holat.setPadding(dp(12), dp(8), dp(12), dp(8));
        holat.setBackground(fon(0xEE000000));
        holat.setVisibility(View.GONE);

        tugmalar = new LinearLayout(this);
        tugmalar.setOrientation(LinearLayout.VERTICAL);
        tugmalar.setVisibility(View.GONE);
        tugmalar.addView(tugma("🎤", () -> { suhbat = true; eshit(); }));
        tugmalar.addView(tugma("👂", () -> {
            boolean yangi = !chaqiruvYoqiq();
            getSharedPreferences("jarvis", MODE_PRIVATE).edit().putBoolean("chaqiruv", yangi).apply();
            if (yangi) keyin(500); else kutishniToxtat();
            korsat(yangi ? "Jarvis deb chaqirish yoqildi." : "Jarvis deb chaqirish o'chirildi.");
        }));
        tugmalar.addView(tugma("➤", () -> korsat(yubor() ? "Yuborildi." : "Yuborish tugmasini topmadim.")));
        tugmalar.addView(tugma("←", () -> performGlobalAction(GLOBAL_ACTION_BACK)));
        tugmalar.addView(tugma("🏠", () -> performGlobalAction(GLOBAL_ACTION_HOME)));
        tugmalar.addView(tugma("⤢", () -> Buyruqlar.ochish(this, new Intent(this, MainActivity.class))));

        pufak = tugma("J", null);
        pufak.setTextColor(0xFFFF8A1F);
        pufak.setOnTouchListener(new View.OnTouchListener() {
            float x0, y0; int bx, by; boolean surildi;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        x0 = e.getRawX(); y0 = e.getRawY(); bx = joy.x; by = joy.y; surildi = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - x0, dy = e.getRawY() - y0;
                        if (Math.abs(dx) + Math.abs(dy) > dp(10)) surildi = true;
                        if (surildi && panel != null) {
                            joy.x = bx - (int) dx; joy.y = by + (int) dy;
                            wm.updateViewLayout(panel, joy);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!surildi) tugmalar.setVisibility(
                                tugmalar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                        return true;
                }
                return false;
            }
        });

        panel.addView(holat);
        panel.addView(pufak);
        panel.addView(tugmalar);

        joy = new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        joy.gravity = Gravity.TOP | Gravity.END;
        joy.x = dp(4);
        joy.y = dp(160);
        wm.addView(panel, joy);
    }

    private void panelOl() {
        h.removeCallbacks(yashir);
        if (panel != null) wm.removeView(panel);
        panel = null;
        holat = null;
    }

    private void korsat(String m) {
        if (holat == null) return;
        holat.setText(m);
        holat.setVisibility(View.VISIBLE);
        h.removeCallbacks(yashir);
        h.postDelayed(yashir, Math.max(7000, m.length() * 80));
    }

    // ---------- Tinglash va javob ----------
    private void tozala() {
        if (sr != null) { sr.destroy(); sr = null; }
        if (pufak != null) pufak.setText("J");
    }

    private void eshit() {
        kutishniToxtat();
        tozala();
        if (tts != null) tts.stop();
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { korsat("Nutqni tanish xizmati topilmadi."); return; }
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onResults(Bundle b) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                tozala();
                keyin(1200);
                if (r != null && !r.isEmpty()) { buyruq(r.get(0)); davom(); }
                else suhbatTugadi();
            }
            @Override public void onPartialResults(Bundle b) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && !r.isEmpty()) korsat(r.get(0));
            }
            @Override public void onError(int e) { tozala(); suhbatTugadi(); korsat("Jim turaman. Kerak bo'lsam, Jarvis deng."); }
            @Override public void onReadyForSpeech(Bundle b) { korsat("Gapiring..."); }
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
        pufak.setText("●");
        sr.startListening(i);
    }

    private void javob(String m) {
        korsat(m);
        kutishniToxtat();
        keyin(1500);
        if (tts != null) tts.speak(uzOvoz ? m : Buyruqlar.turkcha(m), TextToSpeech.QUEUE_FLUSH, null, "j");
    }

    private void buyruq(String gap) {
        String t = Buyruqlar.tozala(gap);
        if (t.matches("(rahmat|bo'ldi|yetarli|to'xta|bo'ldi rahmat|rahmat bo'ldi)")) {
            suhbatTugadi();
            javob("Xo'p.");
            return;
        }
        String r = Buyruqlar.bajar(this, this, gap);
        if (r != null) { if (!r.isEmpty()) javob(r); return; }
        if (t.contains("soat") && t.matches(".*(necha|nechi|qancha).*"))
            javob("Hozir soat " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
        else {
            korsat("O'ylayapman...");
            kutyapti = true;
            String kalit = getSharedPreferences("jarvis", MODE_PRIVATE).getString("kalit", "");
            new Thread(() -> {
                String j = AI.sora(this, this, kalit, gap);
                h.post(() -> { kutyapti = false; javob(j); });
            }).start();
        }
    }

    // ---------- Ekrandagi amallar ----------
    String ekran(String t) {
        if (t.equals("orqaga")) performGlobalAction(GLOBAL_ACTION_BACK);
        else if (t.equals("uyga") || t.equals("bosh ekran")) performGlobalAction(GLOBAL_ACTION_HOME);
        else if (t.equals("oxirgi ilovalar")) performGlobalAction(GLOBAL_ACTION_RECENTS);
        else if (t.startsWith("bildirishnoma")) performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        else if (t.startsWith("pastga")) sur(true);
        else if (t.startsWith("tepaga") || t.startsWith("yuqoriga")) sur(false);
        else if (t.startsWith("yoz ")) return yoz(t.substring(4)) ? "Yozdim." : "Avval yozish joyini bosing.";
        else {
            String nima = t.replaceFirst("(ni)?\\s+bos$", "");
            if (!bosMatn(nima)) return nima + " topilmadi.";
        }
        return "";
    }

    boolean yubor() {
        return bosMatn("send") || bosMatn("yuborish") || bosMatn("jo'natish") || bosMatn("отправить");
    }

    // Telegram ochilgach qidiruvni bosib ismni yozadi. Odamni foydalanuvchi tanlaydi.
    void telegramQidir(String ism) {
        h.postDelayed(() -> {
            if (bosMatn("search") || bosMatn("qidirish") || bosMatn("поиск"))
                h.postDelayed(() -> yoz(ism), 900);
        }, 1800);
    }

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
            String s = c.toString().toLowerCase().replaceAll("[‘’ʻʼ`´]", "'");
            if (aniq ? s.equals(matn) : s.contains(matn)) return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo topildi = qidir(n.getChild(i), matn, aniq);
            if (topildi != null) return topildi;
        }
        return null;
    }

    private AccessibilityNodeInfo yozishJoyi(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (n.isEditable() && n.isVisibleToUser() && !n.isPassword()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo t = yozishJoyi(n.getChild(i));
            if (t != null) return t;
        }
        return null;
    }

    private boolean yoz(String matn) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        AccessibilityNodeInfo n = root == null ? null : root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (n != null && n.isPassword()) return false;
        if (n == null || !n.isEditable()) n = yozishJoyi(root);
        if (n == null || matn.isEmpty()) return false;
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                matn.substring(0, 1).toUpperCase() + matn.substring(1));
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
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
