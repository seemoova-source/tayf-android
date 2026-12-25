package com.seemoova.tayf;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Foreground assistant service: wake word, commands, conversation. */
public final class TayfService extends Service implements Listener.Callback {

    public interface Ui { void onEvent(String who, String text); void onStatus(String status); }

    public static final String ACTION_START = "com.seemoova.tayf.START";
    public static final String ACTION_STOP = "com.seemoova.tayf.STOP";
    public static final String ACTION_TALK = "com.seemoova.tayf.TALK";
    public static final String ACTION_HUSH = "com.seemoova.tayf.HUSH";
    private static final String CHANNEL = "tayf";
    private static final int NOTIF = 42;

    public static volatile TayfService instance;
    public static volatile Ui ui;

    private Config cfg;
    private Mem mem;
    private Speaker speaker;
    private Listener listener;
    private ExecutorService worker;
    private PowerManager.WakeLock lock;
    private ToneGenerator tone;
    private volatile boolean wantListening = false;
    private int errorStreak = 0;
    private String persona = "";

    @Override public void onCreate(){
        super.onCreate();
        instance = this;
        cfg = new Config(this);
        mem = new Mem(this);
        speaker = new Speaker(this, cfg);
        worker = Executors.newSingleThreadExecutor();
        persona = readAsset("persona.txt");
        listener = new Listener(this, this);
        createChannel();
        boolean canMic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        Notification n = buildNotification(canMic ? getString(R.string.app_name) + " بيسمع…" : "محتاج صلاحية المايك");
        try {
            if (Build.VERSION.SDK_INT >= 29){
                int type = canMic ? android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                                  : android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_NONE;
                startForeground(NOTIF, n, type);
            } else startForeground(NOTIF, n);
        } catch (Exception e){
            try { startForeground(NOTIF, n); } catch (Exception ignored){ stopSelf(); }
        }
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tayf:listen");
        lock.setReferenceCounted(false);
        try { tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 60); } catch (Exception ignored){ }
        status("جاهز");
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId){
        String action = intent == null ? ACTION_START : (intent.getAction() == null ? ACTION_START : intent.getAction());
        if (ACTION_STOP.equals(action)){ stopEverything(); return START_NOT_STICKY; }
        if (ACTION_HUSH.equals(action)){ speaker.stop(); return START_STICKY; }
        if (ACTION_TALK.equals(action)){ startCommandMode(); return START_STICKY; }
        startListening();
        return START_STICKY;
    }

    private void startListening(){
        if (!cfg.wake()){ status("الاستماع مقفول"); return; }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED){
            status("محتاج صلاحية المايك"); return;
        }
        if (!Listener.available(this)){ status("مفيش خدمة تعرف كلام على الجهاز"); return; }
        wantListening = true;
        try { if (!lock.isHeld()) lock.acquire(15 * 60 * 1000L); } catch (Exception ignored){ }
        errorStreak = 0;
        listener.start(true);
        status("بيسمع «يا طيف»");
        updateNotification("بيسمع «يا طيف»");
    }

    private void startCommandMode(){
        wantListening = true;
        listener.stop();
        listener.start(false);
        status("بسمع سؤالك…");
    }

    private void stopEverything(){
        wantListening = false;
        if (listener != null) listener.stop();
        if (speaker != null) speaker.stop();
        try { if (lock != null && lock.isHeld()) lock.release(); } catch (Exception ignored){ }
        status("مقفول");
        stopForeground(true);
        stopSelf();
    }

    // ---- Listener callbacks

    @Override public void onHeard(String text, boolean finalResult, boolean wakeMode){
        if (text == null) return;
        String norm = Arabic.normalize(text);
        if (wakeMode){
            if (Arabic.isWake(norm)){
                beep();
                String rest = Arabic.stripWake(norm);
                listener.stop();
                if (rest.length() > 2 && finalResult) handle(rest);
                else { listener.start(false); status("بسمع…"); }
            }
            return;
        }
        if (!finalResult) return;
        handle(text);
    }

    @Override public void onError(int code){
        if (code == 9){ status("محتاج صلاحية المايك"); return; }
        errorStreak++;
        if (errorStreak > 12){
            wantListening = false;
            status("المايك مش راضي يشتغل — افتح التطبيق وأعد التشغيل");
            return;
        }
        postRestart(400 + Math.min(4000, errorStreak * 350));
    }

    private void postRestart(final int delayMs){
        if (!wantListening) return;
        try { if (lock != null && !lock.isHeld()) lock.acquire(15 * 60 * 1000L); } catch (Exception ignored){ }
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable(){ public void run(){
            if (!wantListening) return;
            listener.start(true);
        }}, delayMs);
    }

    // ---- command handling

    void handle(String text){
        final String spoken = text.trim();
        if (spoken.length() == 0){ postRestart(300); return; }
        event("أنت", spoken);
        mem.add("user", spoken);
        Arabic.Intent in = Arabic.parse(spoken);
        if (in.kind == Arabic.Kind.CHAT){
            askModel(spoken);
            return;
        }
        Actions.Result r = Actions.run(this, in);
        if (r == null){ askModel(spoken); return; }
        if (in.kind == Arabic.Kind.STOP){ speaker.stop(); postRestart(300); return; }
        if (r.say != null && r.say.length() > 0){
            event("طيف", r.say);
            mem.add("model", r.say);
            speaker.speak(r.say, new Runnable(){ public void run(){ postRestart(300); } });
        } else postRestart(300);
    }

    private void askModel(final String userText){
        status("بفكر…");
        worker.execute(new Runnable(){ public void run(){
            String system = persona + "\n\nملاحظات عن حمدي من كلام سابق:\n" + safe(mem.notes())
                    + "\n\nالوقت دلوقتي: " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(new java.util.Date());
            List<String[]> hist = mem.recent(12);
            if (hist.size() > 0) hist = hist.subList(0, Math.max(0, hist.size() - 1));
            String reply = Gemini.chat(cfg, system, hist, userText);
            if (reply == null){
                reply = cfg.hasKey()
                        ? "مش قادر أوصل للمخ دلوقتي. شوف شاشة التشخيص في الإعدادات."
                        : "محتاج المفتاح من الإعدادات عشان أقدر أرد على الأسئلة. الأوامر زي فتح التطبيقات والمكالمات شغالة عادي.";
            }
            final String out = reply;
            mem.add("model", out);
            event("طيف", out);
            speaker.speak(out, new Runnable(){ public void run(){ postRestart(300); } });
            status(cfg.wake() ? "بيسمع «يا طيف»" : "جاهز");
        }});
    }

    private static String safe(String s){ return s == null ? "" : s; }

    private void event(String who, String text){
        Ui u = ui;
        if (u != null) u.onEvent(who, text);
    }
    private void status(String s){
        Ui u = ui;
        if (u != null) u.onStatus(s);
        updateNotification(s);
    }

    private void beep(){
        try { if (tone != null) tone.startTone(ToneGenerator.TONE_PROP_ACK, 90); } catch (Exception ignored){ }
    }

    private String readAsset(String name){
        try {
            InputStream in = getAssets().open(name);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int r;
            while ((r = in.read(b)) > 0) bos.write(b, 0, r);
            in.close();
            return new String(bos.toByteArray(), Charset.forName("UTF-8"));
        } catch (Exception e){ return "اسمك طيف، مساعد حمدي الشخصي. رد بالمصري وباختصار."; }
    }

    // ---- notification

    private void createChannel(){
        if (Build.VERSION.SDK_INT >= 26){
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "طيف", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String text){
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags());
        Intent talk = new Intent(this, TayfService.class).setAction(ACTION_TALK);
        PendingIntent pTalk = PendingIntent.getService(this, 1, talk, flags());
        Intent stop = new Intent(this, TayfService.class).setAction(ACTION_STOP);
        PendingIntent pStop = PendingIntent.getService(this, 2, stop, flags());
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setContentTitle("طيف").setContentText(text)
         .setSmallIcon(android.R.drawable.ic_btn_speak_now)
         .setOngoing(true).setContentIntent(pi)
         .addAction(new Notification.Action.Builder(android.R.drawable.ic_btn_speak_now, "اتكلم", pTalk).build())
         .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "قف", pStop).build());
        return b.build();
    }

    private int flags(){
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT;
    }

    private void updateNotification(String text){
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTIF, buildNotification(text));
        } catch (Exception ignored){ }
    }

    @Override public void onTaskRemoved(Intent rootIntent){
        super.onTaskRemoved(rootIntent);
        if (!cfg.persistent()) return;
        try {
            Intent restart = new Intent(this, RestartReceiver.class).setAction(RestartReceiver.ACTION_RESTART);
            PendingIntent pi = PendingIntent.getBroadcast(this, 9, restart, flags());
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 3000, pi);
        } catch (Exception ignored){ }
    }

    @Override public void onDestroy(){
        instance = null;
        wantListening = false;
        try { if (lock != null && lock.isHeld()) lock.release(); } catch (Exception ignored){ }
        if (listener != null) listener.destroy();
        if (speaker != null) speaker.shutdown();
        if (worker != null) worker.shutdownNow();
        if (tone != null) try { tone.release(); } catch (Exception ignored){ }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent){ return null; }

    /** Entry point for typed text from the UI. */
    public static void submit(final Context c, final String text, final int attempt){
        start(c);
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){ public void run(){
            TayfService s = instance;
            if (s != null) s.handle(text);
            else if (attempt < 12) submit(c, text, attempt + 1);
        }}, attempt == 0 ? 250 : 200);
    }

    public static void start(Context c){
        Intent i = new Intent(c, TayfService.class).setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }
}
