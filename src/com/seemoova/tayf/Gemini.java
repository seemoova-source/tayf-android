package com.seemoova.tayf;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.List;

/** HTTP side of the Gemini API (kept off the UI thread by callers). */
public final class Gemini {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    public static volatile String lastError = "";

    private Gemini(){}

    private static String post(String url, String body, int readTimeoutMs, String key) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(15000);
        c.setReadTimeout(readTimeoutMs);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        if (key != null && key.length() > 0) c.setRequestProperty("x-goog-api-key", key);
        byte[] payload = body.getBytes(UTF8);
        c.setFixedLengthStreamingMode(payload.length);
        OutputStream out = c.getOutputStream();
        out.write(payload);
        out.flush();
        out.close();
        int code = c.getResponseCode();
        InputStream in = (code >= 200 && code < 300) ? c.getInputStream() : c.getErrorStream();
        String text = in == null ? "" : readAll(in);
        c.disconnect();
        if (code < 200 || code >= 300){
            Object root = null;
            try { root = Json.parse(text); } catch (Exception ignored){ }
            String msg = GeminiCore.errorMessage(root);
            lastError = "HTTP " + code + (msg == null ? "" : " - " + msg);
            return null;
        }
        return text;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
        in.close();
        return new String(bos.toByteArray(), UTF8);
    }

    /** Returns the model's reply text, or null (lastError set). */
    public static String chat(Config cfg, String system, List<String[]> history, String user){
        String key = cfg.key();
        if (key.length() == 0){ lastError = "مفيش مفتاح"; return null; }
        try {
            String body = GeminiCore.buildChatRequest(system, history, user);
            String resp = post(GeminiCore.chatUrl(cfg.textModel(), key), body, 60000, key);
            if (resp == null) return null;
            String text = GeminiCore.chatText(Json.parse(resp));
            if (text == null || text.length() == 0){ lastError = "رد فاضي"; return null; }
            return text;
        } catch (Exception e){
            lastError = String.valueOf(e);
            return null;
        }
    }

    /** Returns raw 24 kHz mono PCM bytes for the reply, or null (lastError set). */
    public static byte[] tts(Config cfg, String text){
        String key = cfg.key();
        if (key.length() == 0){ lastError = "مفيش مفتاح"; return null; }
        int start = cfg.ttsRoute();
        int[] order = {1, 2, 3};
        if (start >= 1 && start <= 3) order = new int[]{start, start % 3 + 1, (start + 1) % 3 + 1};
        for (int route : order){
            byte[] pcm = tryTts(cfg, key, text, route);
            if (pcm != null && pcm.length > 2000){ cfg.setTtsRoute(route); return pcm; }
        }
        return null;
    }

    private static byte[] tryTts(Config cfg, String key, String text, int route){
        try {
            String url; String body;
            if (route == 1){
                url = GeminiCore.ttsInteractionsUrl(key);
                body = GeminiCore.buildTtsInteractions(GeminiCore.TTS_MODEL, GeminiCore.VOICE, text, "warm, calm, clear, friendly");
            } else if (route == 2){
                url = GeminiCore.ttsLegacyUrl(GeminiCore.TTS_MODEL_LEGACY, key);
                body = GeminiCore.buildTtsLegacy(GeminiCore.VOICE, text);
            } else {
                url = GeminiCore.ttsLegacyUrl(GeminiCore.TTS_MODEL, key);
                body = GeminiCore.buildTtsLegacy(GeminiCore.VOICE, text);
            }
            String resp = post(url, body, 90000, key);
            if (resp == null){ cfg.setLastDiag("محاولة الصوت " + route + ": " + lastError); return null; }
            List<String> chunks = GeminiCore.ttsChunks(Json.parse(resp));
            if (chunks.isEmpty()){ cfg.setLastDiag("محاولة الصوت " + route + ": مفيش صوت في الرد"); return null; }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            for (String b64 : chunks) bos.write(GeminiCore.stripWav(Base64.decode(b64, Base64.DEFAULT)));
            cfg.setLastDiag("محاولة الصوت " + route + " شغالة (" + bos.size() + " بايت)");
            return bos.toByteArray();
        } catch (Exception e){
            cfg.setLastDiag("محاولة الصوت " + route + ": " + e);
            return null;
        }
    }
}
