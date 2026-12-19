package com.ahsan.voicereminder;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Full-screen reminder: turns the screen on (even when locked), rings,
 * and reads the reminder out loud. Repeats until you press a button.
 */
public class AlarmActivity extends Activity {

    private static final int MAX_ROUNDS = 6;
    private static final long RING_MS = 3500;
    private static final int SNOOZE_MIN = 10;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private int rounds = 0;
    private boolean stopped = false;
    private ReminderStore.Reminder reminder;
    private TextView taskView, timeView;

    public static Intent intentFor(Context c, int id) {
        Intent i = new Intent(c, AlarmActivity.class);
        i.setData(Uri.parse("voicereminder://alarm/" + id));
        i.putExtra(AlarmScheduler.EXTRA_ID, id);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        return i;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON);

        buildUi();
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true;
                tts.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {}
                    @Override public void onDone(String utteranceId) { handler.postDelayed(AlarmActivity.this::nextRound, 2500); }
                    @Override public void onError(String utteranceId) { handler.postDelayed(AlarmActivity.this::nextRound, 2500); }
                });
            }
        }, "com.google.android.tts"); // Google voice has Urdu; falls back to the phone's default voice
        loadReminder(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        loadReminder(intent);
    }

    private void loadReminder(Intent intent) {
        int id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1);
        ReminderStore.Reminder r = ReminderStore.get(this, id);
        if (r == null && id == -1) { finish(); return; }
        if (r == null) {
            r = new ReminderStore.Reminder();
            r.id = id;
            r.task = "Reminder";
            r.time = System.currentTimeMillis();
        }
        reminder = r;
        // stop the notification's own ringing; this screen rings and speaks instead
        getSystemService(NotificationManager.class).cancel(id);
        taskView.setText(r.task);
        timeView.setText(Ui.formatWhen(r.time));
        stopped = false;
        rounds = 0;
        handler.removeCallbacksAndMessages(null);
        stopSound();
        nextRound();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 24);
        root.setPadding(pad, Ui.dp(this, 72), pad, Ui.dp(this, 40));

        TextView bell = Ui.text(this, "\u23F0", 64, Ui.TEXT, false);
        bell.setGravity(Gravity.CENTER);
        root.addView(bell);

        TextView label = Ui.text(this, "REMINDER", 16, Ui.AMBER, true);
        label.setLetterSpacing(0.2f);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
        root.addView(label);

        taskView = Ui.text(this, "", 34, Ui.TEXT, true);
        taskView.setGravity(Gravity.CENTER);
        root.addView(taskView);

        timeView = Ui.text(this, "", 18, Ui.MUTED, false);
        timeView.setGravity(Gravity.CENTER);
        timeView.setPadding(0, Ui.dp(this, 14), 0, 0);
        root.addView(timeView);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        Button done = Ui.button(this, "Done", Ui.GREEN);
        done.setTextSize(20);
        done.setOnClickListener(v -> onDone());
        root.addView(done, fullWidth(Ui.dp(this, 64)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button snooze = Ui.button(this, "Snooze " + SNOOZE_MIN + " min", Ui.ACCENT);
        snooze.setOnClickListener(v -> onSnooze());
        Button speak = Ui.button(this, "Speak Again", Ui.CARD);
        speak.setOnClickListener(v -> { stopSound(); handler.removeCallbacksAndMessages(null); speakNow(); });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1f);
        half.setMargins(0, 0, Ui.dp(this, 6), 0);
        row.addView(snooze, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1f);
        half2.setMargins(Ui.dp(this, 6), 0, 0, 0);
        row.addView(speak, half2);
        LinearLayout.LayoutParams rowLp = fullWidth(LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = Ui.dp(this, 12);
        root.addView(row, rowLp);

        setContentView(root);
    }

    private LinearLayout.LayoutParams fullWidth(int h) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
    }

    /** One round = ring for a few seconds, then speak the reminder. */
    private void nextRound() {
        if (stopped || isFinishing()) return;
        if (rounds >= MAX_ROUNDS) { stopSound(); return; }
        rounds++;
        startRing();
        handler.postDelayed(() -> {
            if (stopped) return;
            stopRing();
            speakNow();
        }, RING_MS);
    }

    private void speakNow() {
        if (stopped || reminder == null) return;
        if (!ttsReady) { // voice engine still loading: try again shortly
            handler.postDelayed(this::speakNow, 700);
            return;
        }
        String text;
        Locale loc;
        if (Ui.hasUrduScript(reminder.task)) {
            loc = new Locale("ur", "PK");
            text = "یاد دہانی۔ " + reminder.task;
        } else if (Ui.hasDevanagari(reminder.task)) {
            loc = new Locale("hi", "IN");
            text = "रिमाइंडर। " + reminder.task;
        } else {
            loc = new Locale("en", "IN"); // reads Roman Urdu more naturally than US English
            text = "Reminder. " + reminder.task;
        }
        int res = tts.setLanguage(loc);
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (Ui.hasUrduScript(reminder.task) || Ui.hasDevanagari(reminder.task)) {
                // no Urdu/Hindi voice on this phone
                tts.setLanguage(Locale.US);
                text = "Reminder. Please check your screen.";
            } else {
                tts.setLanguage(Locale.US);
            }
        }
        Bundle params = new Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
        tts.setSpeechRate(0.9f);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "reminder-" + rounds);
    }

    private void startRing() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            ringtone = RingtoneManager.getRingtone(this, uri);
            if (ringtone != null) {
                ringtone.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
                ringtone.play();
            }
        } catch (Exception ignored) {
        }
        try {
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 300, 700, 300, 700}, -1));
            }
        } catch (Exception ignored) {
        }
    }

    private void stopRing() {
        try { if (ringtone != null && ringtone.isPlaying()) ringtone.stop(); } catch (Exception ignored) {}
        try { if (vibrator != null) vibrator.cancel(); } catch (Exception ignored) {}
    }

    private void stopSound() {
        stopRing();
        try { if (tts != null) tts.stop(); } catch (Exception ignored) {}
    }

    private void stopAll() {
        stopped = true;
        handler.removeCallbacksAndMessages(null);
        stopSound();
    }

    private void onDone() {
        stopAll();
        if (reminder != null) {
            ReminderStore.remove(this, reminder.id);
            getSystemService(NotificationManager.class).cancel(reminder.id);
        }
        finish();
    }

    private void onSnooze() {
        stopAll();
        if (reminder != null) {
            reminder.time = System.currentTimeMillis() + SNOOZE_MIN * 60_000L;
            if (ReminderStore.get(this, reminder.id) != null) {
                ReminderStore.update(this, reminder);
            } else {
                reminder = ReminderStore.add(this, reminder.time, reminder.task, reminder.spoken);
            }
            AlarmScheduler.schedule(this, reminder);
            Toast.makeText(this, "Snoozed for " + SNOOZE_MIN + " minutes", Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        // Back = snooze, so a reminder is never lost by accident
        onSnooze();
    }

    @Override
    protected void onDestroy() {
        stopAll();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
