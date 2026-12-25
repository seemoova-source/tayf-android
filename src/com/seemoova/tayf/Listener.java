package com.seemoova.tayf;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;

/** Continuous speech recognition with a wake-word mode and a command mode. */
public final class Listener {

    public interface Callback {
        void onHeard(String text, boolean finalResult, boolean wakeMode);
        void onError(int code);
    }

    private final Context ctx;
    private final Callback cb;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer sr;
    private boolean wakeMode = true;
    private boolean running = false;

    public Listener(Context c, Callback cb){ this.ctx = c.getApplicationContext(); this.cb = cb; }

    public boolean isRunning(){ return running; }
    public boolean isWakeMode(){ return wakeMode; }

    public void start(final boolean wake){
        wakeMode = wake;
        running = true;
        main.post(new Runnable(){ public void run(){
            try {
                if (sr == null){
                    sr = SpeechRecognizer.createSpeechRecognizer(ctx);
                    sr.setRecognitionListener(new RecognitionListener(){
                        public void onReadyForSpeech(Bundle p){ }
                        public void onBeginningOfSpeech(){ }
                        public void onRmsChanged(float v){ }
                        public void onBufferReceived(byte[] b){ }
                        public void onEndOfSpeech(){ }
                        public void onPartialResults(Bundle b){ emit(b, false); }
                        public void onResults(Bundle b){ emit(b, true); }
                        public void onError(int code){ if (cb != null) cb.onError(code); }
                        public void onEvent(int t, Bundle b){ }
                    });
                }
                Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG");
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-EG");
                i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
                i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
                i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400);
                i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200);
                sr.startListening(i);
            } catch (Exception e){ if (cb != null) cb.onError(-1); }
        }});
    }

    private void emit(Bundle b, boolean finalResult){
        ArrayList<String> list = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (list == null || list.isEmpty()) return;
        if (cb != null) cb.onHeard(list.get(0), finalResult, wakeMode);
    }

    public void stop(){
        running = false;
        main.post(new Runnable(){ public void run(){
            try { if (sr != null) sr.cancel(); } catch (Exception ignored){ }
        }});
    }

    public void destroy(){
        running = false;
        main.post(new Runnable(){ public void run(){
            try { if (sr != null){ sr.cancel(); sr.destroy(); } } catch (Exception ignored){ }
            sr = null;
        }});
    }

    public static boolean available(Context c){ return SpeechRecognizer.isRecognitionAvailable(c); }
}
