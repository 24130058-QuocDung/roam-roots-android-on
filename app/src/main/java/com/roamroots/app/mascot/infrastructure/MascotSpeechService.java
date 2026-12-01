package com.roamroots.app.mascot.infrastructure;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/** Dịch vụ Android TextToSpeech dùng chung toàn app; đảm bảo đọc trọn vẹn từng câu không bị ngắt ngang. */
@Singleton
public class MascotSpeechService {
    private static volatile MascotSpeechService instance;

    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, Runnable> utteranceCallbacks = new ConcurrentHashMap<>();
    private final Object lock = new Object();

    private TextToSpeech tts;
    private volatile boolean ready;
    private volatile boolean enabled = true;

    private String pendingText;
    private Runnable pendingCallback;

    @Inject
    public MascotSpeechService(@ApplicationContext Context context) {
        this.context = context.getApplicationContext();
        if (instance == null) {
            instance = this;
        }
        initTts();
    }

    public static MascotSpeechService getOrCreate(Context context) {
        if (instance == null) {
            synchronized (MascotSpeechService.class) {
                if (instance == null) {
                    instance = new MascotSpeechService(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public static MascotSpeechService getInstance(Context context) {
        return getOrCreate(context);
    }

    private void initTts() {
        tts = new TextToSpeech(this.context, status -> {
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int result = tts.setLanguage(new Locale("vi", "VN"));
                boolean isReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED;
                tts.setPitch(1.3f);
                tts.setSpeechRate(1.0f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {
                    }

                    @Override
                    public void onDone(String utteranceId) {
                        dispatchDone(utteranceId);
                    }

                    @Override
                    public void onError(String utteranceId) {
                        dispatchDone(utteranceId);
                    }

                    @Override
                    public void onStop(String utteranceId, boolean interrupted) {
                        dispatchDone(utteranceId);
                    }
                });

                String textToSpeak = null;
                Runnable cb = null;
                synchronized (lock) {
                    ready = isReady;
                    if (ready && pendingText != null) {
                        textToSpeak = pendingText;
                        cb = pendingCallback;
                        pendingText = null;
                        pendingCallback = null;
                    }
                }
                if (textToSpeak != null) {
                    speakInternal(textToSpeak, cb, true);
                }
            }
        });
    }

    private void dispatchDone(String utteranceId) {
        if (utteranceId == null) return;
        Runnable cb = utteranceCallbacks.remove(utteranceId);
        if (cb != null) {
            mainHandler.post(cb);
        }
    }

    public boolean isReady() {
        return ready;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isMuted() {
        return !enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            synchronized (lock) {
                pendingText = null;
                pendingCallback = null;
            }
            stop();
        }
    }

    public boolean toggleMute() {
        setEnabled(!enabled);
        return !enabled;
    }

    public void speak(String text, @Nullable Runnable onDone) {
        if (!enabled || text == null || text.trim().isEmpty()) {
            if (onDone != null) mainHandler.post(onDone);
            return;
        }
        synchronized (lock) {
            if (!ready || tts == null) {
                // Lưu tạm để đọc ngay khoảnh khắc TTS khởi tạo xong, không bỏ lỡ câu chào đầu tiên
                pendingText = text;
                pendingCallback = onDone;
                return;
            }
        }
        boolean flush = !tts.isSpeaking();
        speakInternal(text, onDone, flush);
    }

    public void speak(String text, boolean forceInterrupt) {
        if (!enabled || text == null || text.trim().isEmpty()) {
            return;
        }
        synchronized (lock) {
            if (!ready || tts == null) {
                pendingText = text;
                pendingCallback = null;
                return;
            }
        }
        if (!forceInterrupt && tts.isSpeaking()) {
            return;
        }
        speakInternal(text, null, forceInterrupt || !tts.isSpeaking());
    }

    private void speakInternal(String text, @Nullable Runnable onDone, boolean flush) {
        String id = "BEMEO_" + System.nanoTime();
        if (onDone != null) {
            utteranceCallbacks.put(id, onDone);
        }
        int queueMode = flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
        int status = tts.speak(text, queueMode, null, id);
        if (status == TextToSpeech.ERROR) {
            dispatchDone(id);
        }
    }

    public void stop() {
        utteranceCallbacks.clear();
        if (ready && tts != null) {
            synchronized (lock) {
                pendingText = null;
                pendingCallback = null;
            }
            tts.stop();
        }
    }

    public void shutdown() {
        synchronized (lock) {
            pendingText = null;
            pendingCallback = null;
        }
        utteranceCallbacks.clear();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        ready = false;
        if (instance == this) {
            instance = null;
        }
    }
}