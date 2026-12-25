package com.seemoova.tayf;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.speech.tts.TextToSpeech;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Speaks replies: طيف's own online voice first, the phone's Arabic voice when that fails. */
public final class Speaker {
    public static final int RATE = 24000;
    private final Context ctx;
    private final Config cfg;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextToSpeech tts;
    private volatile boolean stopRequested = false;
    private volatile AudioTrack track;
    private volatile Runnable onDone;

    public Speaker(Context c, Config cfg){
        this.ctx = c.getApplicationContext();
        this.cfg = cfg;
    }

    public void stop(){
        stopRequested = true;
        AudioTrack t = track;
        track = null;
        if (t != null){ try { t.pause(); t.flush(); t.stop(); t.release(); } catch (Exception ignored){ } }
        if (tts != null) { try { tts.stop(); } catch (Exception ignored){ } }
    }

    public void speak(final String text, final Runnable done){
        if (text == null || text.trim().length() == 0){ if (done != null) done.run(); return; }
        stop();
        stopRequested = false;
        onDone = done;
        worker.execute(new Runnable(){
            public void run(){
                byte[] pcm = null;
                if (cfg.voice() && cfg.hasKey()) pcm = Gemini.tts(cfg, text);
                if (stopRequested) return;
                if (pcm != null && pcm.length > 2000) playPcm(pcm);
                else deviceVoice(text);
                if (onDone != null && !stopRequested) onDone.run();
            }
        });
    }

    private void playPcm(byte[] pcm){
        int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int buf = Math.max(min, 16384);
        AudioAttributes.Builder attrs = new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH);
        if (android.os.Build.VERSION.SDK_INT >= 26) attrs.setUsage(AudioAttributes.USAGE_ASSISTANT);
        else attrs.setUsage(AudioAttributes.USAGE_MEDIA);
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(attrs.build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(buf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
        track = t;
        try {
            t.play();
            int off = 0;
            while (off < pcm.length && !stopRequested){
                int n = Math.min(buf, pcm.length - off);
                int w = t.write(pcm, off, n);
                if (w <= 0) break;
                off += w;
            }
            if (!stopRequested) Thread.sleep(150);
        } catch (Exception ignored){ }
        finally { track = null; try { t.stop(); t.release(); } catch (Exception ignored){ } }
    }

    private void deviceVoice(final String text){
        if (!cfg.voice()) return;
        synchronized (this){
            if (tts == null){
                tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener(){
                    public void onInit(int status){
                        if (status != TextToSpeech.SUCCESS) return;
                        int r = tts.setLanguage(new Locale("ar", "EG"));
                        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                            tts.setLanguage(Locale.getDefault());
                        tts.setSpeechRate(0.98f);
                    }
                });
            }
        }
        try { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tayf"); } catch (Exception ignored){ }
    }

    public void shutdown(){
        stop();
        if (tts != null){ try { tts.shutdown(); } catch (Exception ignored){ } tts = null; }
        worker.shutdownNow();
    }
}
