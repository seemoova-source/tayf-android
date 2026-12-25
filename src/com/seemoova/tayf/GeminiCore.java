package com.seemoova.tayf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Request builders and response readers for the Gemini REST API. Pure Java (no Android types). */
public final class GeminiCore {

    public static final String BASE = "https://generativelanguage.googleapis.com/v1beta";
    public static final String TEXT_MODEL = "gemini-3.8-flash";
    public static final String TTS_MODEL = "gemini-3.8-flash-tts";
    public static final String TTS_MODEL_LEGACY = "gemini-2.5-flash-preview-tts";
    public static final String VOICE = "Charon";

    private GeminiCore(){}

    public static String chatUrl(String model, String key){
        return BASE + "/models/" + model + ":generateContent?key=" + key;
    }
    public static String ttsInteractionsUrl(String key){ return BASE + "/interactions?key=" + key; }
    public static String ttsLegacyUrl(String model, String key){
        return BASE + "/models/" + model + ":generateContent?key=" + key;
    }

    /** history: list of {role, text} with role "user" or "model". */
    public static String buildChatRequest(String system, List<String[]> history, String userText){
        StringBuilder b = new StringBuilder(512);
        b.append("{\"systemInstruction\":{\"parts\":[{\"text\":").append(Json.esc(system)).append("}]},");
        b.append("\"contents\":[");
        boolean first = true;
        if (history != null){
            for (String[] t : history){
                if (t == null || t.length < 2 || t[1] == null || t[1].length() == 0) continue;
                if (!first) b.append(',');
                first = false;
                b.append("{\"role\":").append(Json.esc("model".equals(t[0]) ? "model" : "user"))
                 .append(",\"parts\":[{\"text\":").append(Json.esc(t[1])).append("}]}");
            }
        }
        if (!first) b.append(',');
        b.append("{\"role\":\"user\",\"parts\":[{\"text\":").append(Json.esc(userText)).append("}]}");
        b.append("],\"generationConfig\":{\"temperature\":0.85,\"topP\":0.95,\"maxOutputTokens\":1024}}");
        return b.toString();
    }

    public static String buildTtsInteractions(String model, String voice, String text, String style){
        StringBuilder b = new StringBuilder(512);
        b.append("{\"model\":").append(Json.esc(model)).append(",\"input\":[{\"type\":\"user_input\",\"content\":[{\"type\":\"text\",\"text\":")
         .append(Json.esc(text)).append(",\"annotations\":[{\"type\":\"speech_metadata\",\"style\":").append(Json.esc(style == null ? "warm, calm and clear" : style)).append("}]}]}],");
        b.append("\"response_format\":{\"type\":\"audio\"},");
        b.append("\"generation_config\":{\"speech_config\":[{\"voice\":").append(Json.esc(voice)).append("}]}}");
        return b.toString();
    }

    public static String buildTtsLegacy(String voice, String text){
        StringBuilder b = new StringBuilder(512);
        b.append("{\"contents\":[{\"parts\":[{\"text\":").append(Json.esc(text)).append("}]}],");
        b.append("\"generationConfig\":{\"responseModalities\":[\"AUDIO\"],");
        b.append("\"speechConfig\":{\"voiceConfig\":{\"prebuiltVoiceConfig\":{\"voiceName\":").append(Json.esc(voice)).append("}}}}}}");
        return b.toString();
    }

    /** Base64 audio chunks from either response shape. */
    public static List<String> ttsChunks(Object root){
        List<String> out = new ArrayList<String>();
        Object steps = Json.path(root, "steps");
        if (steps instanceof List){
            for (Object step : (List<?>) steps){
                Object content = Json.path(step, "content");
                if (!(content instanceof List)) continue;
                for (Object part : (List<?>) content){
                    Object data = Json.path(part, "data");
                    if (data instanceof String) out.add((String) data);
                }
            }
        }
        Object outAudio = Json.path(root, "output_audio", "data");
        if (outAudio instanceof String && out.size() == 0) out.add((String) outAudio);
        Object parts = Json.path(root, "candidates", "0", "content", "parts");
        if (parts instanceof List){
            for (Object part : (List<?>) parts){
                Object inl = Json.path(part, "inlineData", "data");
                if (inl == null) inl = Json.path(part, "inline_data", "data");
                if (inl instanceof String) out.add((String) inl);
            }
        }
        return out;
    }

    public static String chatText(Object root){
        Object parts = Json.path(root, "candidates", "0", "content", "parts");
        StringBuilder b = new StringBuilder();
        if (parts instanceof List){
            for (Object part : (List<?>) parts){
                Object t = Json.path(part, "text");
                if (t instanceof String) b.append((String) t);
            }
        }
        if (b.length() == 0){
            String s = Json.strAt(root, "steps", "0", "content", "0", "text");
            if (s != null) b.append(s);
        }
        return b.toString().trim();
    }

    public static String errorMessage(Object root){
        String m = Json.strAt(root, "error", "message");
        if (m != null) return m;
        m = Json.strAt(root, "message");
        if (m != null) return m;
        return null;
    }

    /** Drops a RIFF/WAV header when the API returns a container instead of raw PCM. */
    public static byte[] stripWav(byte[] audio){
        if (audio == null || audio.length < 44) return audio;
        if (audio[0] == 'R' && audio[1] == 'I' && audio[2] == 'F' && audio[3] == 'F') return tail(audio, 44);
        return audio;
    }
    private static byte[] tail(byte[] a, int from){
        byte[] r = new byte[a.length - from];
        System.arraycopy(a, from, r, 0, r.length);
        return r;
    }

    public static String describe(Object root){
        if (root instanceof Map){
            String e = errorMessage(root);
            if (e != null) return "خطأ: " + e;
        }
        return String.valueOf(root).substring(0, Math.min(300, String.valueOf(root).length()));
    }
}
