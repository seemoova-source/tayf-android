package com.seemoova.tayf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tiny dependency-free JSON reader/writer (pure Java, unit-testable off-device). */
public final class Json {
    private final String s; private int i;
    private Json(String s){ this.s = s; }
    public static Object parse(String text){ Json p = new Json(text); p.ws(); Object v = p.value(); return v; }

    private void ws(){ while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    private Object value(){
        ws();
        if (i >= s.length()) throw new IllegalArgumentException("eof");
        char c = s.charAt(i);
        switch (c) {
            case '{': return obj();
            case '[': return arr();
            case '"': return str();
            case 't': i += 4; return Boolean.TRUE;
            case 'f': i += 5; return Boolean.FALSE;
            case 'n': i += 4; return null;
            default: return num();
        }
    }
    private Map<String,Object> obj(){
        Map<String,Object> m = new LinkedHashMap<String,Object>();
        i++; ws();
        if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
        while (true){
            ws(); String k = str(); ws();
            if (i >= s.length() || s.charAt(i) != ':') throw new IllegalArgumentException("colon at " + i);
            i++; Object v = value(); m.put(k, v); ws();
            if (i < s.length() && s.charAt(i) == ',') { i++; continue; }
            if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
            throw new IllegalArgumentException("obj at " + i);
        }
    }
    private List<Object> arr(){
        List<Object> a = new ArrayList<Object>();
        i++; ws();
        if (i < s.length() && s.charAt(i) == ']') { i++; return a; }
        while (true){
            a.add(value()); ws();
            if (i < s.length() && s.charAt(i) == ',') { i++; continue; }
            if (i < s.length() && s.charAt(i) == ']') { i++; return a; }
            throw new IllegalArgumentException("arr at " + i);
        }
    }
    private String str(){
        if (s.charAt(i) != '"') throw new IllegalArgumentException("str at " + i);
        i++; StringBuilder b = new StringBuilder();
        while (i < s.length()){
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c == '\\'){
                char e = s.charAt(i++);
                switch (e){
                    case 'n': b.append('\n'); break;
                    case 't': b.append('\t'); break;
                    case 'r': b.append('\r'); break;
                    case 'b': b.append('\b'); break;
                    case 'f': b.append('\f'); break;
                    case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                    default: b.append(e);
                }
            } else b.append(c);
        }
        throw new IllegalArgumentException("unterminated");
    }
    private Double num(){
        int st = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (st == i) throw new IllegalArgumentException("num at " + st);
        return Double.valueOf(s.substring(st, i));
    }

    public static String esc(String v){
        if (v == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (int k = 0; k < v.length(); k++){
            char c = v.charAt(k);
            switch (c){
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.append('"').toString();
    }

    /** Walks maps and lists: path("a", "0", "b"). Returns null when any step is missing. */
    public static Object path(Object root, String... keys){
        Object cur = root;
        for (String k : keys){
            if (cur == null) return null;
            if (cur instanceof Map){
                cur = ((Map<?,?>) cur).get(k);
            } else if (cur instanceof List){
                int idx;
                try { idx = Integer.parseInt(k); } catch (NumberFormatException e){ return null; }
                List<?> l = (List<?>) cur;
                if (idx < 0 || idx >= l.size()) return null;
                cur = l.get(idx);
            } else return null;
        }
        return cur;
    }
    public static String strAt(Object root, String... keys){
        Object v = path(root, keys);
        return v instanceof String ? (String) v : null;
    }
}
