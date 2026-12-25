package com.seemoova.tayf;

import android.content.Context;
import android.content.SharedPreferences;

public final class Config {
    private static final String FILE = "tayf";
    private final SharedPreferences sp;

    public Config(Context c){ sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public String key(){ return sp.getString("key", "").trim(); }
    public void setKey(String k){ sp.edit().putString("key", k == null ? "" : k.trim()).apply(); }
    public boolean hasKey(){ return key().length() > 10; }

    public boolean voice(){ return sp.getBoolean("voice", true); }
    public void setVoice(boolean v){ sp.edit().putBoolean("voice", v).apply(); }

    public boolean wake(){ return sp.getBoolean("wake", true); }
    public void setWake(boolean v){ sp.edit().putBoolean("wake", v).apply(); }

    public boolean persistent(){ return sp.getBoolean("persistent", true); }
    public void setPersistent(boolean v){ sp.edit().putBoolean("persistent", v).apply(); }

    public String textModel(){ String m = sp.getString("textModel", ""); return m.length() == 0 ? GeminiCore.TEXT_MODEL : m; }
    public void setTextModel(String m){ sp.edit().putString("textModel", m == null ? "" : m.trim()).apply(); }

    public int ttsRoute(){ return sp.getInt("ttsRoute", 0); }
    public void setTtsRoute(int r){ sp.edit().putInt("ttsRoute", r).apply(); }

    public String lastDiag(){ return sp.getString("diag", ""); }
    public void setLastDiag(String d){ sp.edit().putString("diag", d == null ? "" : d).apply(); }
}
