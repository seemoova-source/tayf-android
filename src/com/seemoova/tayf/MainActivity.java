package com.seemoova.tayf;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity implements TayfService.Ui {

    private LinearLayout chat;
    private ScrollView scroll;
    private EditText input, keyInput;
    private TextView status, diag;
    private CheckBox cbVoice, cbWake, cbPersist;
    private Config cfg;
    private Mem mem;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        cfg = new Config(this);
        mem = new Mem(this);

        chat = (LinearLayout) findViewById(R.id.chat);
        scroll = (ScrollView) findViewById(R.id.scroll);
        input = (EditText) findViewById(R.id.input);
        keyInput = (EditText) findViewById(R.id.keyInput);
        status = (TextView) findViewById(R.id.status);
        diag = (TextView) findViewById(R.id.diag);
        cbVoice = (CheckBox) findViewById(R.id.cbVoice);
        cbWake = (CheckBox) findViewById(R.id.cbWake);
        cbPersist = (CheckBox) findViewById(R.id.cbPersist);

        cbVoice.setChecked(cfg.voice());
        cbWake.setChecked(cfg.wake());
        cbPersist.setChecked(cfg.persistent());
        if (cfg.hasKey()) keyInput.setHint("المفتاح محفوظ — الصق واحد جديد لو عايز تغيّره");

        findViewById(R.id.btnSend).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            String t = input.getText().toString().trim();
            if (t.length() == 0) return;
            input.setText("");
            bubble("أنت", t, false);
            if (TayfService.instance != null) TayfService.submit(MainActivity.this, t, 0);
            else answerLocally(t);
        }});
        findViewById(R.id.btnMic).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            startService(new Intent(MainActivity.this, TayfService.class).setAction(TayfService.ACTION_TALK));
        }});
        findViewById(R.id.btnStop).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            startService(new Intent(MainActivity.this, TayfService.class).setAction(TayfService.ACTION_HUSH));
        }});
        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            View p = findViewById(R.id.settingsScroll);
            p.setVisibility(p.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        }});
        findViewById(R.id.btnSaveKey).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            cfg.setKey(keyInput.getText().toString());
            keyInput.setText("");
            diag.setText("تم حفظ المفتاح (" + (cfg.hasKey() ? "موجود" : "فاضي") + ")");
        }});
        cbVoice.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ cfg.setVoice(cbVoice.isChecked()); }});
        cbWake.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            cfg.setWake(cbWake.isChecked());
            if (cbWake.isChecked()) TayfService.start(MainActivity.this);
        }});
        cbPersist.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ cfg.setPersistent(cbPersist.isChecked()); }});
        findViewById(R.id.btnPerms).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ askPermissions(); }});
        findViewById(R.id.btnBattery).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ askBattery(); }});
        findViewById(R.id.btnAssistant).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ askAssistant(); }});
        findViewById(R.id.btnTestVoice).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            diag.setText("بجرّب الصوت…");
            final Speaker sp = new Speaker(MainActivity.this, cfg);
            sp.speak("أهلاً يا حمدي، أنا طيف، صوتي واضح كده؟", new Runnable(){ public void run(){
                runOnUiThread(new Runnable(){ public void run(){ showDiag(); }});
                sp.shutdown();
            }});
        }});
        findViewById(R.id.btnDiag).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ showDiag(); }});

        loadHistory();
        askPermissions();
        if (cfg.persistent() && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            TayfService.start(this);
    }

    @Override protected void onResume(){
        super.onResume();
        TayfService.ui = this;
    }
    @Override protected void onDestroy(){
        if (localSpeaker != null) localSpeaker.shutdown();
        if (localWorker != null) localWorker.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onPause(){
        super.onPause();
        if (TayfService.ui == this) TayfService.ui = null;
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results){
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 10 && cfg.persistent()
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            TayfService.start(this);
    }

    private void loadHistory(){
        java.util.List<String[]> all = mem.recent(20);
        for (String[] t : all) bubble("user".equals(t[0]) ? "أنت" : "طيف", t[1], "user".equals(t[0]));
        if (all.isEmpty()) bubble("طيف", "أنا طيف. قول «يا طيف» وبعدها طلبك، أو اكتب هنا.", false);
    }

    private void bubble(String who, String text, boolean mine){
        LinearLayout row = new LinearLayout(this);
        row.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setGravity(mine ? Gravity.START : Gravity.END);
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#F2EEFF"));
        tv.setTextSize(15);
        tv.setPadding(22, 14, 22, 14);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(mine ? "#2A2340" : "#14131F"));
        bg.setCornerRadius(22);
        bg.setStroke(1, Color.parseColor(mine ? "#4B3F73" : "#2C2740"));
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(6, 6, 6, 6);
        tv.setLayoutParams(lp);
        tv.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.86));
        row.addView(tv);
        chat.addView(row);
        scroll.post(new Runnable(){ public void run(){ scroll.fullScroll(View.FOCUS_DOWN); }});
    }

    private Speaker localSpeaker;
    private java.util.concurrent.ExecutorService localWorker;

    /** Same pipeline as the service, for when the service is not running (no mic permission yet). */
    private void answerLocally(final String text){
        if (localSpeaker == null) localSpeaker = new Speaker(this, cfg);
        if (localWorker == null) localWorker = java.util.concurrent.Executors.newSingleThreadExecutor();
        final Arabic.Intent in = Arabic.parse(text);
        if (in.kind != Arabic.Kind.CHAT){
            Actions.Result r = Actions.run(this, in);
            if (r != null && r.say != null && r.say.length() > 0){
                bubble("طيف", r.say, false);
                mem.add("model", r.say);
                localSpeaker.speak(r.say, null);
                return;
            }
        }
        if (!cfg.hasKey()){
            String msg = "محتاج المفتاح من الإعدادات عشان أقدر أرد على الأسئلة. الأوامر زي فتح التطبيقات والمكالمات شغالة عادي.";
            bubble("طيف", msg, false);
            localSpeaker.speak(msg, null);
            return;
        }
        final String system = readPersona() + "\n\nملاحظات عن حمدي من كلام سابق:\n" + mem.notes();
        localWorker.execute(new Runnable(){ public void run(){
            final String reply = Gemini.chat(cfg, system, mem.recent(10), text);
            runOnUiThread(new Runnable(){ public void run(){
                String out = reply == null ? "مش قادر أوصل للمخ دلوقتي. شوف شاشة التشخيص في الإعدادات." : reply;
                bubble("طيف", out, false);
                mem.add("model", out);
                if (localSpeaker != null) localSpeaker.speak(out, null);
            }});
        }});
    }

    private String readPersona(){
        try {
            java.io.InputStream in = getAssets().open("persona.txt");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[4096]; int r;
            while ((r = in.read(b)) > 0) bos.write(b, 0, r);
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e){ return "اسمك طيف، مساعد حمدي الشخصي. رد بالمصري وباختصار."; }
    }

    @Override public void onEvent(final String who, final String text){
        runOnUiThread(new Runnable(){ public void run(){ bubble(who, text, "أنت".equals(who)); }});
    }
    @Override public void onStatus(final String s){
        runOnUiThread(new Runnable(){ public void run(){ status.setText(s); }});
    }

    private void askPermissions(){
        java.util.ArrayList<String> want = new java.util.ArrayList<String>();
        String[] all = {Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS,
                        Manifest.permission.SEND_SMS, Manifest.permission.READ_SMS};
        for (String p : all) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) want.add(p);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            want.add("android.permission.POST_NOTIFICATIONS");
        if (!want.isEmpty()) requestPermissions(want.toArray(new String[0]), 10);
    }

    private void askBattery(){
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm.isIgnoringBatteryOptimizations(getPackageName())){ diag.setText("البطارية مستثناة بالفعل"); return; }
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e){
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception ignored){ }
        }
    }

    private void askAssistant(){
        try {
            if (Build.VERSION.SDK_INT >= 29){
                RoleManager rm = (RoleManager) getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)){
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), 77);
                    return;
                }
                diag.setText(rm != null && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT) ? "طيف هو المساعد الافتراضي" : "الجهاز مش بيسمح بتبديل المساعد من هنا");
            } else diag.setText("الإصدار ده مش بيدعم تغيير المساعد من التطبيق");
        } catch (Exception e){ diag.setText("مش قادر أطلب المساعد الافتراضي: " + e.getClass().getSimpleName()); }
    }

    private void showDiag(){
        StringBuilder b = new StringBuilder();
        b.append("المفتاح: ").append(cfg.hasKey() ? "موجود" : "ناقص").append('\n');
        b.append("تعرف الكلام: ").append(Listener.available(this) ? "متاح" : "غير متاح").append('\n');
        b.append("مايك: ").append(checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ? "متاح" : "مرفوض").append('\n');
        b.append("جهات الاتصال: ").append(checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED ? "متاح" : "مرفوض").append('\n');
        b.append("مكالمات: ").append(checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED ? "متاح" : "مرفوض").append('\n');
        b.append("الخدمة: ").append(TayfService.instance != null ? "شغالة" : "واقفة").append('\n');
        b.append("صوت الرد: ").append(cfg.lastDiag()).append('\n');
        b.append("آخر خطأ تقني: ").append(Gemini.lastError).append('\n');
        b.append("الموديل: ").append(cfg.textModel());
        diag.setText(b.toString());
    }
}
