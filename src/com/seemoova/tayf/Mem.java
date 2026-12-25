package com.seemoova.tayf;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/** Durable conversation memory: recent turns plus a rolling note file the model keeps updating. */
public final class Mem {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int MAX_TURNS = 400;
    private final File turns;
    private final File notes;

    public Mem(Context c){
        File dir = new File(c.getApplicationContext().getFilesDir(), "tayf");
        if (!dir.exists()) dir.mkdirs();
        turns = new File(dir, "turns.tsv");
        notes = new File(dir, "notes.txt");
    }

    public synchronized void add(String role, String text){
        if (text == null) return;
        String clean = text.replace("\t", " ").replace("\r", " ").replace("\n", " ").trim();
        if (clean.length() == 0) return;
        List<String[]> all = load();
        all.add(new String[]{role, clean});
        while (all.size() > MAX_TURNS) all.remove(0);
        StringBuilder b = new StringBuilder();
        for (String[] t : all) b.append(t[0]).append('\t').append(t[1]).append('\n');
        write(turns, b.toString());
    }

    public synchronized List<String[]> load(){
        List<String[]> out = new ArrayList<String[]>();
        String raw = read(turns);
        if (raw == null) return out;
        for (String line : raw.split("\n")){
            if (line.length() == 0) continue;
            int p = line.indexOf('\t');
            if (p <= 0) continue;
            out.add(new String[]{line.substring(0, p), line.substring(p + 1)});
        }
        return out;
    }

    /** Last n turns as {role, text}. */
    public synchronized List<String[]> recent(int n){
        List<String[]> all = load();
        int from = Math.max(0, all.size() - n);
        return new ArrayList<String[]>(all.subList(from, all.size()));
    }

    public String notes(){ String s = read(notes); return s == null ? "" : s.trim(); }
    public void setNotes(String s){ write(notes, s == null ? "" : s); }
    public synchronized void clear(){ write(turns, ""); write(notes, ""); }

    private String read(File f){
        if (!f.exists()) return null;
        try {
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
            in.close();
            return new String(bos.toByteArray(), UTF8);
        } catch (IOException e){ return null; }
    }
    private void write(File f, String s){
        try {
            FileOutputStream out = new FileOutputStream(f, false);
            out.write(s.getBytes(UTF8));
            out.flush();
            out.close();
        } catch (IOException ignored){ }
    }
}
