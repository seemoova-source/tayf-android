package com.seemoova.tayf;

import java.util.ArrayList;
import java.util.List;

/** Arabic text normalisation + intent parsing. Pure Java so it can be tested on a desktop JVM. */
public final class Arabic {

    public enum Kind { OPEN_APP, CALL, SMS, WHATSAPP, ALARM, WIFI, BLUETOOTH, SETTINGS, SEARCH_WEB, SEARCH_YT,
                       READ_TEXT, TIME, STOP, TORCH, CHAT }

    public static final class Intent {
        public final Kind kind; public final String target; public final String extra;
        public Intent(Kind k, String t, String e){ kind = k; target = t; extra = e; }
        public String toString(){ return kind + "|" + target + "|" + extra; }
    }

    private Arabic(){}

    public static String normalize(String in){
        if (in == null) return "";
        StringBuilder b = new StringBuilder(in.length());
        for (int i = 0; i < in.length(); i++){
            char c = in.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;   // tashkeel
            if (c == 0x0670) continue;                   // superscript alef
            if (c == 0x0640) continue;                   // tatweel
            if (c == 0x0623 || c == 0x0625 || c == 0x0622 || c == 0x0671) { b.append('ا'); continue; }
            if (c == 0x0649) { b.append('ي'); continue; }        // alef maqsura
            if (c == 0x0626) { b.append('ي'); continue; }        // yeh hamza
            if (c == 0x0624) { b.append('و'); continue; }        // waw hamza
            if (c == 0x0629) { b.append('ه'); continue; }        // teh marbuta
            if (c == 0x060C || c == 0x061B || c == 0x061F || c == 0x066B || c == 0x066C) { b.append(' '); continue; }
            if ("،؟!.,؛:\"'()[]{}«»…".indexOf(c) >= 0) { b.append(' '); continue; }
            b.append(Character.toLowerCase(c));
        }
        String out = b.toString().replaceAll("\\s+", " ").trim();
        return out;
    }

    /** Wake-word check on already-normalised text. */
    public static boolean isWake(String normalized){
        String t = " " + normalized + " ";
        return t.contains(" يا طيف ") || t.contains(" يا تايف ") || t.contains(" يااطيف ")
            || t.startsWith(" طيف ") || t.contains(" يا طيفا ");
    }

    public static String stripWake(String normalized){
        String t = normalized;
        String[] marks = {"يا طيف", "يا تايف", "يااطيف", "يا طيفا"};
        for (String m : marks){
            int p = t.indexOf(m);
            if (p >= 0) return (t.substring(0, p) + " " + t.substring(p + m.length())).trim();
        }
        return t.trim();
    }

    private static boolean starts(String t, String... prefixes){
        for (String p : prefixes) if (t.equals(p) || t.startsWith(p + " ") || t.startsWith(p)) return true;
        return false;
    }
    private static String after(String t, String... prefixes){
        for (String p : prefixes){
            if (t.startsWith(p)) return t.substring(p.length()).trim();
        }
        return null;
    }
    /** Drops a leading Arabic lam/ba that glues onto a name ("\u0644\u0627\u062d\u0645\u062f" -> "\u0627\u062d\u0645\u062f"). */
    public static String cleanName(String s){
        if (s == null) return "";
        String r = s.trim();
        while (r.length() > 1 && (r.charAt(0) == 0x0644 || r.charAt(0) == 0x0628)){
            String rest = r.substring(1).trim();
            if (rest.length() == 0) break;
            r = rest;
        }
        return r;
    }
    private static String[] splitMessage(String s){
        String[] seps = {" \u0628\u064a\u0642\u0648\u0644 ", " \u064a\u0642\u0648\u0644 ", " \u0648\u0642\u0644 ", " \u0648\u0642\u0648\u0644 ", " \u0641\u064a\u0647\u0627 ", " \u0646\u0635\u0647\u0627 ", " \u0631\u0633\u0627\u0644\u0647 ", " \u0648\u0631\u0633\u0627\u0644\u0647 "};
        for (String sep : seps){
            int q = s.indexOf(sep);
            if (q > 0) return new String[]{ cleanName(s.substring(0, q)), s.substring(q + sep.length()).trim() };
        }
        return new String[]{ cleanName(s), null };
    }

    public static String toLatinDigits(String s){
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++){
            char ch = s.charAt(i);
            if (ch >= 0x0660 && ch <= 0x0669) b.append((char) ('0' + (ch - 0x0660)));
            else if (ch >= 0x06F0 && ch <= 0x06F9) b.append((char) ('0' + (ch - 0x06F0)));
            else b.append(ch);
        }
        return b.toString();
    }

    /** Parses "\u0667 \u0627\u0644\u0635\u0628\u062d", "7:30", "6 \u0648\u0646\u0635", "10 \u0628\u0627\u0644\u0644\u064a\u0644" into {hour, minute}. */
    public static int[] parseTime(String raw){
        String t = toLatinDigits(raw == null ? "" : raw);
        int hour = -1, minute = 0;
        int colonAt = t.indexOf(':');
        if (colonAt > 0){
            StringBuilder digits = new StringBuilder();
            for (int i = colonAt - 1; i >= 0 && Character.isDigit(t.charAt(i)); i--) digits.insert(0, t.charAt(i));
            StringBuilder mins = new StringBuilder();
            for (int i = colonAt + 1; i < t.length() && Character.isDigit(t.charAt(i)); i++) mins.append(t.charAt(i));
            if (digits.length() > 0) hour = Integer.parseInt(digits.toString());
            if (mins.length() > 0) minute = Integer.parseInt(mins.toString());
        } else {
            StringBuilder digits = new StringBuilder();
            for (int i = 0; i < t.length(); i++){
                char ch = t.charAt(i);
                if (Character.isDigit(ch)) digits.append(ch);
                else if (digits.length() > 0) break;
            }
            if (digits.length() > 0) hour = Integer.parseInt(digits.toString());
        }
        if (hour < 0) return null;
        String words = normalize(t);
        t = words;
        if (t.contains("\u0648\u0646\u0635")) minute = 30;
        if (t.contains("\u0648\u0627\u0644\u0631\u0628\u0639") || t.contains("\u0648\u0631\u0628\u0639")) minute = 15;
        if (t.contains("\u0627\u0644\u0627 \u0631\u0628\u0639")) minute = 45;
        if (t.contains("\u0627\u0644\u0627 \u062a\u0644\u062a")) minute = 40;
        boolean pm = t.contains("\u0628\u0627\u0644\u0644\u064a\u0644") || t.contains("\u0627\u0644\u0639\u0635\u0631") || t.contains("\u0628\u0639\u062f \u0627\u0644\u0636\u0647\u0631") || t.contains("\u0628\u0639\u062f \u0627\u0644\u0638\u0647\u0631") || t.contains("\u0627\u0644\u0645\u0633\u0627");
        boolean am = t.contains("\u0627\u0644\u0635\u0628\u062d") || t.contains("\u0627\u0644\u0641\u062c\u0631") || t.contains("\u0635\u0628\u0627\u062d");
        if (pm && hour < 12) hour += 12;
        if (am && hour == 12) hour = 0;
        hour = Math.max(0, Math.min(23, hour));
        minute = Math.max(0, Math.min(59, minute));
        return new int[]{hour, minute};
    }

    public static Intent parse(String raw){
        String t = normalize(stripWake(normalize(raw)));
        if (t.length() == 0) return new Intent(Kind.CHAT, "", raw == null ? "" : raw.trim());

        if (starts(t, "\u0627\u0633\u0643\u062a", "\u0628\u0633", "\u0642\u0641", "\u0627\u0642\u0641\u0644 \u0627\u0644\u0635\u0648\u062a", "\u0627\u0642\u0641\u0644", "\u062e\u0644\u0627\u0635")) return new Intent(Kind.STOP, "", "");

        for (String p : new String[]{"\u0627\u0628\u0639\u062a \u0648\u0627\u062a\u0633\u0627\u0628 \u0644", "\u0627\u0628\u0639\u062a \u0648\u0627\u062a\u0633 \u0644", "\u0648\u0627\u062a\u0633\u0627\u0628 \u0644", "\u0648\u0627\u062a\u0633 \u0644", "\u0643\u0644\u0645 \u0648\u0627\u062a\u0633\u0627\u0628 \u0644"}){
            if (t.startsWith(p)){
                String[] nm = splitMessage(t.substring(p.length()).trim());
                return new Intent(Kind.WHATSAPP, nm[0], nm[1]);
            }
        }
        if (t.startsWith("\u0648\u0627\u062a\u0633\u0627\u0628 ") || t.equals("\u0648\u0627\u062a\u0633\u0627\u0628")){
            String[] nm = splitMessage(t.substring(7).trim());
            return new Intent(Kind.WHATSAPP, nm[0], nm[1]);
        }

        for (String p : new String[]{"\u0627\u062a\u0635\u0644 \u0628", "\u0627\u062a\u0635\u0644 \u0639\u0644\u064a", "\u0627\u062a\u0635\u0644 \u0639\u0644\u0649", "\u0627\u062a\u0635\u0644", "\u0643\u0644\u0645", "\u0631\u0646 \u0639\u0644\u064a", "\u0631\u0646 \u0639\u0644\u0649", "\u0627\u0639\u0645\u0644 \u0645\u0643\u0627\u0644\u0647 \u0644", "\u0627\u0639\u0645\u0644 \u0645\u0643\u0627\u0644\u0647"}){
            if (t.startsWith(p)){
                String name = cleanName(t.substring(p.length()).trim());
                if (name.length() > 0) return new Intent(Kind.CALL, name, "");
            }
        }

        for (String p : new String[]{"\u0627\u0628\u0639\u062a \u0631\u0633\u0627\u0644\u0647 \u0644", "\u0627\u0628\u0639\u062a \u0631\u0633\u0627\u0644\u0647 \u0627\u0644\u064a", "\u0627\u0628\u0639\u062a \u0631\u0633\u0627\u0644\u0647", "\u0627\u0628\u0639\u062a \u0644", "\u0631\u0633\u0627\u0644\u0647 \u0644", "\u0627\u0628\u0639\u062a \u0645\u0633\u062c \u0644", "\u0627\u0628\u0639\u062a \u0645\u0633\u062c"}){
            if (t.startsWith(p)){
                String[] nm = splitMessage(t.substring(p.length()).trim());
                if (nm[0].length() > 0) return new Intent(Kind.SMS, nm[0], nm[1]);
            }
        }

        for (String p : new String[]{"\u0634\u063a\u0644 \u064a\u0648\u062a\u064a\u0648\u0628 \u0639\u0646", "\u0634\u063a\u0644 \u064a\u0648\u062a\u064a\u0648\u0628", "\u064a\u0648\u062a\u064a\u0648\u0628 \u0639\u0646", "\u062f\u0648\u0631 \u0641\u064a \u064a\u0648\u062a\u064a\u0648\u0628 \u0639\u0644\u064a", "\u062f\u0648\u0631 \u0641\u064a \u064a\u0648\u062a\u064a\u0648\u0628 \u0639\u0644\u0649"}){
            if (t.startsWith(p)){
                String q = t.substring(p.length()).trim();
                if (q.length() > 0) return new Intent(Kind.SEARCH_YT, q, "");
            }
        }
        for (String p : new String[]{"\u0627\u0628\u062d\u062b \u0641\u064a \u062c\u0648\u062c\u0644 \u0639\u0646", "\u0627\u0628\u062d\u062b \u0641\u064a \u062c\u0648\u062c\u0644", "\u0627\u0628\u062d\u062b \u0639\u0646", "\u062f\u0648\u0631 \u0639\u0644\u064a", "\u062f\u0648\u0631 \u0639\u0644\u0649", "\u062c\u0648\u062c\u0644 \u0639\u0646"}){
            if (t.startsWith(p)){
                String q = t.substring(p.length()).trim();
                if (q.length() > 0) return new Intent(Kind.SEARCH_WEB, q, "");
            }
        }

        for (String p : new String[]{"\u0627\u0641\u062a\u062d", "\u0634\u063a\u0644", "\u0641\u062a\u062d", "\u0627\u062f\u062e\u0644 \u0639\u0644\u064a", "\u0627\u062f\u062e\u0644 \u0639\u0644\u0649", "\u0634\u063a\u0644\u064a"}){
            if (t.startsWith(p)){
                String app = t.substring(p.length()).trim();
                if (app.length() == 0) break;
                if (app.contains("\u0648\u0627\u064a \u0641\u0627\u064a") || app.contains("wifi") || app.contains("wi-fi")) return new Intent(Kind.WIFI, app, "");
                if (app.contains("\u0628\u0644\u0648\u062a\u0648\u062b") || app.contains("bluetooth")) return new Intent(Kind.BLUETOOTH, app, "");
                if (app.contains("\u0643\u0634\u0627\u0641") || app.contains("\u0641\u0644\u0627\u0634") || app.contains("torch")) return new Intent(Kind.TORCH, app, "");
                if (app.contains("\u0627\u0639\u062f\u0627\u062f\u0627\u062a") || app.contains("settings")) return new Intent(Kind.SETTINGS, app, "");
                return new Intent(Kind.OPEN_APP, app, "");
            }
        }
        if (t.equals("\u0627\u0644\u0648\u0627\u064a \u0641\u0627\u064a") || t.equals("\u0648\u0627\u064a \u0641\u0627\u064a")) return new Intent(Kind.WIFI, t, "");
        if (t.equals("\u0627\u0644\u0628\u0644\u0648\u062a\u0648\u062b") || t.equals("\u0628\u0644\u0648\u062a\u0648\u062b")) return new Intent(Kind.BLUETOOTH, t, "");
        if (t.equals("\u0627\u0644\u0627\u0639\u062f\u0627\u062f\u0627\u062a") || t.equals("\u0627\u0644\u0636\u0628\u0637")) return new Intent(Kind.SETTINGS, t, "");

        for (String p : new String[]{"\u0627\u0639\u0645\u0644 \u0645\u0646\u0628\u0647", "\u0646\u0628\u0647\u0646\u064a", "\u0627\u0644\u0645\u0646\u0628\u0647", "\u0645\u0646\u0628\u0647", "\u0635\u062d\u064a\u0646\u064a", "\u0627\u0639\u0645\u0644 \u062a\u0646\u0628\u064a\u0647", "\u062d\u0637 \u0645\u0646\u0628\u0647"}){
            if (t.startsWith(p)){
                String when = t.substring(p.length()).trim();
                if (when.length() > 0) return new Intent(Kind.ALARM, when, "");
            }
        }

        for (String p : new String[]{"\u0627\u0642\u0631\u0627 \u0644\u064a", "\u0627\u0642\u0631\u0627", "\u0642\u0648\u0644 \u0644\u064a", "\u0642\u0648\u0644\u064a", "\u0647\u0627\u062a \u0644\u064a", "\u0642\u0648\u0644"}){
            if (t.startsWith(p)){
                String txt = t.substring(p.length()).trim();
                if (txt.length() > 2) return new Intent(Kind.READ_TEXT, txt, "");
            }
        }

        if (t.contains("\u0627\u0644\u0633\u0627\u0639\u0647 \u0643\u0627\u0645") || t.equals("\u0627\u0644\u0648\u0642\u062a") || t.contains("\u0643\u0627\u0645 \u0627\u0644\u0633\u0627\u0639\u0647")
                || t.equals("\u0627\u0644\u062a\u0627\u0631\u064a\u062e") || t.contains("\u062a\u0627\u0631\u064a\u062e \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647")) return new Intent(Kind.TIME, t, "");

        return new Intent(Kind.CHAT, "", t);
    }
}
