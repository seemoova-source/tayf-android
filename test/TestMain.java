package com.seemoova.tayf;

import java.util.ArrayList;
import java.util.List;

public class TestMain {
    static int pass = 0, fail = 0;
    static void eq(String name, Object got, Object want){
        boolean ok = (got == null && want == null) || (got != null && got.equals(want));
        if (ok) { pass++; } else { fail++; System.out.println("FAIL " + name + "\n   got  = " + got + "\n   want = " + want); }
    }
    static void ok(String name, boolean cond){ if (cond) pass++; else { fail++; System.out.println("FAIL " + name); } }

    public static void main(String[] a){
        // ---- normalisation
        eq("norm tashkeel", Arabic.normalize("كَانَ"), "كان");
        eq("norm alef", Arabic.normalize("أحمد إبراهيم آدم"), "احمد ابراهيم ادم");
        eq("norm teh", Arabic.normalize("حياة"), "حياه");
        eq("norm maqsura", Arabic.normalize("مصطفى"), "مصطفي");
        eq("norm tatweel", Arabic.normalize("طـــيف"), "طيف");
        eq("norm punct", Arabic.normalize("افتح، يوتيوب!"), "افتح يوتيوب");

        // ---- wake word
        ok("wake yes", Arabic.isWake(Arabic.normalize("يا طيف افتح يوتيوب")));
        ok("wake no", !Arabic.isWake(Arabic.normalize("افتح يوتيوب")));
        eq("wake strip", Arabic.stripWake(Arabic.normalize("يا طيف افتح يوتيوب")), "افتح يوتيوب");

        // ---- intents
        Arabic.Intent i;
        i = Arabic.parse("يا طيف افتح واتساب"); eq("app kind", i.kind, Arabic.Kind.OPEN_APP); eq("app target", i.target, "واتساب");
        i = Arabic.parse("افتح الكاميرا"); eq("app2", i.target, "الكاميرا");
        i = Arabic.parse("اتصل بأحمد"); eq("call kind", i.kind, Arabic.Kind.CALL); eq("call name", i.target, "احمد");
        i = Arabic.parse("كلم ماما"); eq("call2", i.target, "ماما");
        i = Arabic.parse("ابعت رسالة لأحمد بيقول أنا جاي بكرة"); eq("sms kind", i.kind, Arabic.Kind.SMS);
        eq("sms name", i.target, "احمد"); eq("sms body", i.extra, "انا جاي بكره");
        i = Arabic.parse("ابعت واتساب لمحمد وقل خلصت الشغل"); eq("wa kind", i.kind, Arabic.Kind.WHATSAPP);
        eq("wa name", i.target, "محمد"); eq("wa body", i.extra, "خلصت الشغل");
        i = Arabic.parse("اعمل منبه 7 الصبح"); eq("alarm", i.kind, Arabic.Kind.ALARM); eq("alarm t", i.target, "7 الصبح");
        i = Arabic.parse("اقرأ لي الفصل الأول"); eq("read", i.kind, Arabic.Kind.READ_TEXT);
        i = Arabic.parse("الساعة كام"); eq("time", i.kind, Arabic.Kind.TIME);
        i = Arabic.parse("اسكت"); eq("stop", i.kind, Arabic.Kind.STOP);
        i = Arabic.parse("شغل الواي فاي"); eq("wifi", i.kind, Arabic.Kind.WIFI);
        i = Arabic.parse("ابحث عن أسعار اللابتوبات"); eq("search", i.kind, Arabic.Kind.SEARCH_WEB);
        i = Arabic.parse("ايه رأيك في روايتي الجديدة"); eq("chat", i.kind, Arabic.Kind.CHAT);
        eq("chat text", i.extra, "ايه رايك في روايتي الجديده");
        i = Arabic.parse("شغل يوتيوب عن الطبخ"); eq("yt", i.kind, Arabic.Kind.SEARCH_YT); eq("yt q", i.target, "الطبخ");

        // ---- json
        String raw = "{\"a\":\"سَلام \\\"quoted\\\"\",\"b\":[1,2,{\"c\":true}],\"d\":null,\"e\":12.5}";
        Object root = Json.parse(raw);
        eq("json str", Json.strAt(root, "a"), "سَلام \"quoted\"");
        eq("json num", Json.path(root, "b", "2", "c"), Boolean.TRUE);
        ok("json null", Json.path(root, "d") == null);
        eq("json roundtrip", Json.strAt(Json.parse("{\"x\":" + Json.esc("سطر\nجديد \"مقتبس\"") + "}"), "x"), "سطر\nجديد \"مقتبس\"");

        // ---- chat request
        List<String[]> hist = new ArrayList<String[]>();
        hist.add(new String[]{"user", "ازيك"});
        hist.add(new String[]{"model", "تمام"});
        String req = GeminiCore.buildChatRequest("انت طيف", hist, "ايه الاخبار");
        ok("chat has system", req.contains("\"systemInstruction\""));
        ok("chat has model role", req.contains("\"role\":\"model\""));
        Object reqObj = Json.parse(req);
        eq("chat contents", ((List<?>) Json.path(reqObj, "contents")).size(), 3);
        eq("chat last", Json.strAt(reqObj, "contents", "2", "parts", "0", "text"), "ايه الاخبار");

        // ---- tts responses (both shapes)
        String inter = "{\"id\":\"i1\",\"steps\":[{\"type\":\"model_output\",\"content\":[{\"type\":\"audio\",\"mime_type\":\"audio/l16\",\"data\":\"AAAABBBB\"}]}]}";
        List<String> ch = GeminiCore.ttsChunks(Json.parse(inter));
        eq("tts interactions chunks", ch.size(), 1); eq("tts interactions data", ch.get(0), "AAAABBBB");

        String legacy = "{\"candidates\":[{\"content\":{\"parts\":[{\"inlineData\":{\"mimeType\":\"audio/L16;codec=pcm;rate=24000\",\"data\":\"CCCC\"}}]}}]}";
        ch = GeminiCore.ttsChunks(Json.parse(legacy));
        eq("tts legacy data", ch.get(0), "CCCC");

        String chatResp = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"أهلاً \"},{\"text\":\"يا حمدي\"}]}}]}";
        eq("chat text", GeminiCore.chatText(Json.parse(chatResp)), "أهلاً يا حمدي");
        eq("err msg", GeminiCore.errorMessage(Json.parse("{\"error\":{\"code\":400,\"message\":\"API key not valid\"}}")), "API key not valid");

        byte[] wav = new byte[50];
        wav[0]='R'; wav[1]='I'; wav[2]='F'; wav[3]='F';
        eq("strip wav len", GeminiCore.stripWav(wav).length, 6);
        eq("strip pcm keeps", GeminiCore.stripWav(new byte[50]).length, 50);

        String ttsReq = GeminiCore.buildTtsInteractions(GeminiCore.TTS_MODEL, GeminiCore.VOICE, "يا حمدي، أنا طيف", null);
        Object tr = Json.parse(ttsReq);
        eq("tts voice", Json.strAt(tr, "generation_config", "speech_config", "0", "voice"), "Charon");
        eq("tts model", Json.strAt(tr, "model"), "gemini-3.8-flash-tts");
        eq("tts format", Json.strAt(tr, "response_format", "type"), "audio");
        String leg = GeminiCore.buildTtsLegacy(GeminiCore.VOICE, "نص");
        Object lr = Json.parse(leg);
        eq("legacy voice", Json.strAt(lr, "generationConfig", "speechConfig", "voiceConfig", "prebuiltVoiceConfig", "voiceName"), "Charon");

        int[] hm;
        hm = Arabic.parseTime("7 الصبح"); ok("alarm 7am", hm != null && hm[0] == 7 && hm[1] == 0);
        hm = Arabic.parseTime("٧ الصبح"); ok("alarm arabic digits", hm != null && hm[0] == 7);
        hm = Arabic.parseTime("10 بالليل"); ok("alarm 10pm", hm != null && hm[0] == 22);
        hm = Arabic.parseTime("6 ونص الصبح"); ok("alarm 6:30", hm != null && hm[0] == 6 && hm[1] == 30);
        hm = Arabic.parseTime("7:45"); ok("alarm 7:45", hm != null && hm[0] == 7 && hm[1] == 45);
        hm = Arabic.parseTime("من غير رقم"); ok("alarm none", hm == null);

        System.out.println("\nPASS " + pass + "  FAIL " + fail);
        if (fail > 0) System.exit(1);
    }
}
