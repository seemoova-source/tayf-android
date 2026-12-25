package com.seemoova.tayf;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.List;

/** Finds installed apps by their Arabic or English name. */
public final class Apps {

    public static final class Entry {
        public final String label, pkg, activity;
        Entry(String l, String p, String a){ label = l; pkg = p; activity = a; }
    }

    private static final String[][] ALIASES = {
        {"واتساب", "whatsapp"}, {"يوتيوب", "youtube"}, {"فيسبوك", "facebook"}, {"تليجرام", "telegram"},
        {"انستجرام", "instagram"}, {"تيك توك", "tiktok"}, {"كروم", "chrome"}, {"جيميل", "gmail"},
        {"خرايط", "maps"}, {"الخرايط", "maps"}, {"كاميرا", "camera"}, {"الكاميرا", "camera"},
        {"تليفون", "phone"}, {"التليفون", "phone"}, {"رسايل", "messages"}, {"الرسايل", "messages"},
        {"صور", "photos"}, {"الصور", "photos"}, {"معرض", "gallery"}, {"ساعه", "clock"}, {"الساعه", "clock"},
        {"اله حاسبه", "calculator"}, {"حاسبه", "calculator"}, {"اعدادات", "settings"}, {"الاعدادات", "settings"},
        {"طيف", "tayf"}, {"متصفح", "browser"}, {"النت", "browser"},
        {"تلجرام", "telegram"}, {"فيس", "facebook"}, {"واتس", "whatsapp"}, {"يوتيوب جو", "youtube"}
    };

    private Apps(){}

    public static List<Entry> list(Context c){
        List<Entry> out = new ArrayList<Entry>();
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        for (ResolveInfo ri : ris){
            String label = ri.loadLabel(pm).toString();
            out.add(new Entry(label, ri.activityInfo.packageName, ri.activityInfo.name));
        }
        return out;
    }

    public static Entry find(Context c, String query){
        String q = Arabic.normalize(query);
        if (q.length() == 0) return null;
        List<Entry> all = list(c);
        Entry best = null; int bestScore = 0;
        for (Entry e : all){
            String label = Arabic.normalize(e.label);
            int score = 0;
            if (label.equals(q)) score = 100;
            else if (label.startsWith(q)) score = 80;
            else if (label.contains(q)) score = 60;
            else if (q.contains(label) && label.length() > 2) score = 50;
            if (score == 0){
                for (String[] alias : ALIASES){
                    if (alias[0].equals(q) && label.contains(alias[1])) { score = 70; break; }
                }
            }
            if (score == 0){
                for (String[] alias : ALIASES){
                    if (q.contains(alias[0]) && label.contains(alias[1])) { score = 40; break; }
                }
            }
            if (score > bestScore){ bestScore = score; best = e; }
        }
        return best;
    }

    public static boolean launch(Context c, Entry e){
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setClassName(e.pkg, e.activity);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Exception ex){ return false; }
    }
}
