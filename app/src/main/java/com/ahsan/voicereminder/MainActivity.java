package com.ahsan.voicereminder;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_SPEECH = 11;
    private static final int REQ_NOTIF = 12;

    private LinearLayout listBox, setupBox;
    private Button urduBtn, englishBtn;
    private String lang = "ur-PK";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lang = prefs().getString("lang", "ur-PK");
        AlarmReceiver.ensureChannel(this);
        buildUi();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        if (!prefs().getBoolean("help_seen", false)) {
            prefs().edit().putBoolean("help_seen", true).apply();
            showHelp();
        }
    }

    // ---------------------------------------------------------------- help

    private void showHelp() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 6), p, Ui.dp(this, 10));
        sv.addView(box);

        helpHead(box, "Formula");
        helpLine(box, "DIN  +  WAQT  +  KAAM", Ui.AMBER, 18, true);
        helpLine(box, "\u201CKal shaam 5 baje doctor ke paas jana hai\u201D", Ui.TEXT, 15, false);

        helpHead(box, "1. Din (Day)");
        helpLine(box, "aaj \u00B7 kal \u00B7 parson \u00B7 Monday ko \u00B7 Jumme ko \u00B7 25 December ko \u00B7 15 tareekh ko \u00B7 agle hafte", Ui.TEXT, 14, false);
        helpLine(box, "Din na bolein to aaj ka din (ya waqt guzar gaya ho to kal).", Ui.MUTED, 13, false);

        helpHead(box, "2. Waqt (Time)");
        helpLine(box, "5 baje  \u2192 5:00", Ui.TEXT, 14, false);
        helpLine(box, "9 baj kar 40 minute  \u2192 9:40", Ui.TEXT, 14, false);
        helpLine(box, "sawa 9  \u2192 9:15", Ui.TEXT, 14, false);
        helpLine(box, "saarhe 4  \u2192 4:30", Ui.TEXT, 14, false);
        helpLine(box, "paune 10  \u2192 9:45", Ui.TEXT, 14, false);
        helpLine(box, "dedh baje  \u2192 1:30  \u00B7  dhai baje  \u2192 2:30", Ui.TEXT, 14, false);
        helpLine(box, "10 minute baad \u00B7 aadhe ghante baad \u00B7 2 ghante baad", Ui.TEXT, 14, false);

        helpHead(box, "3. Subah / Shaam zaroor bolein");
        helpLine(box, "subah \u00B7 dopahar \u00B7 shaam \u00B7 raat", Ui.TEXT, 14, false);
        helpLine(box, "\u201Csubah 7 baje\u201D = 7 AM,  \u201Cshaam 7 baje\u201D = 7 PM", Ui.TEXT, 14, false);
        helpLine(box, "Na bolein to: 1 se 6 baje = shaam (PM). 7 se 11 baje = subah (AM), lekin aaj ka wo waqt guzar chuka ho to shaam (PM).", Ui.MUTED, 13, false);
        helpLine(box, "Sirf din bolein, waqt nahi = subah 9 baje.", Ui.MUTED, 13, false);

        helpHead(box, "4. Kaam (Task)");
        helpLine(box, "Jo yaad dilana hai, aam zubaan mein bolein: \u201Cammi ko call karni hai\u201D, \u201Cdawai leni hai\u201D.", Ui.TEXT, 14, false);

        helpHead(box, "Misaalein (Examples)");
        helpLine(box, "\u2022 Kal subah 8 baje dawai leni hai", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Aaj raat 9 baj kar 40 minute par ammi ko call karni hai", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Monday ko saarhe 4 baje bank jana hai", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 25 December ko dopahar 2 baje shaadi par jana hai", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 10 minute baad chai band karni hai", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Tomorrow at 7:30 pm call Ali", Ui.TEXT, 14, false);

        helpHead(box, "Tips");
        helpLine(box, "\u2022 Urdu mein bolna ho to \u201CUrdu\u201D, Roman ya English ke liye \u201CEnglish / Roman\u201D chunein.", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Mic dabane ke baad ek saans mein, saaf aur aaram se bolein.", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Save se pehle \u201CWhen\u201D zaroor check karein. Ghalat ho to \u201CChange Time\u201D dabayein.", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Awaaz kaam na kare to \u201CType Instead\u201D dabayein aur yahi jumla likh dein.", Ui.TEXT, 14, false);
        helpLine(box, "\u2022 Voice ke liye phone mein Google app hona zaroori hai (Infinix, Tecno, itel par bhi).", Ui.TEXT, 14, false);

        new AlertDialog.Builder(this)
                .setTitle("How to Speak")
                .setView(sv)
                .setPositiveButton("Got it", null)
                .show();
    }

    private void helpHead(LinearLayout box, String t) {
        TextView h = Ui.text(this, t, 13, Ui.ACCENT, true);
        h.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4));
        box.addView(h);
    }

    private void helpLine(LinearLayout box, String t, int color, float sp, boolean bold) {
        TextView v = Ui.text(this, t, sp, color, bold);
        v.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        box.addView(v);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshSetup();
        refreshList();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("settings", MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 40), pad, Ui.dp(this, 40));
        scroll.addView(root);

        root.addView(Ui.text(this, "Yaad", 34, Ui.TEXT, true));
        TextView sub = Ui.text(this, "Voice Reminder \u00B7 Tap the mic and say the day, time and task.\nExample: \"Kal shaam 5 baje doctor ke paas jana hai\"", 14, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 18));
        root.addView(sub);

        // setup warnings (only shown when something is missing)
        setupBox = new LinearLayout(this);
        setupBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(setupBox);

        // language
        TextView langLabel = Ui.text(this, "I will speak in", 13, Ui.MUTED, false);
        langLabel.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        root.addView(langLabel);
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        urduBtn = Ui.button(this, "Urdu", Ui.CARD);
        englishBtn = Ui.button(this, "English / Roman", Ui.CARD);
        urduBtn.setOnClickListener(v -> setLang("ur-PK"));
        englishBtn.setOnClickListener(v -> setLang("en-IN"));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1f);
        l1.setMargins(0, 0, Ui.dp(this, 6), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1f);
        l2.setMargins(Ui.dp(this, 6), 0, 0, 0);
        langRow.addView(urduBtn, l1);
        langRow.addView(englishBtn, l2);
        root.addView(langRow);
        paintLang();

        // big mic button
        Button mic = Ui.button(this, "\uD83C\uDFA4  Tap & Speak", Ui.ACCENT);
        mic.setTextSize(22);
        mic.setBackground(Ui.rounded(this, Ui.ACCENT, 28));
        mic.setOnClickListener(v -> startListening());
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 120));
        micLp.setMargins(0, Ui.dp(this, 20), 0, Ui.dp(this, 10));
        root.addView(mic, micLp);

        Button type = Ui.button(this, "\u2328  Type Instead", Ui.CARD);
        type.setTextSize(14);
        type.setOnClickListener(v -> showTypeDialog());
        LinearLayout.LayoutParams typeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        typeLp.bottomMargin = Ui.dp(this, 10);
        root.addView(type, typeLp);

        Button help = Ui.button(this, "\u2753  How to Speak", Ui.CARD);
        help.setTextSize(14);
        help.setOnClickListener(v -> showHelp());
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        helpLp.bottomMargin = Ui.dp(this, 10);
        root.addView(help, helpLp);

        Button test = Ui.button(this, "Test Alarm (in 10 seconds)", Ui.CARD);
        test.setTextSize(14);
        test.setOnClickListener(v -> {
            ReminderStore.Reminder r = ReminderStore.add(this, System.currentTimeMillis() + 10_000,
                    "This is a test reminder", "test");
            AlarmScheduler.schedule(this, r);
            refreshList();
            Toast.makeText(this, "Test alarm in 10 seconds. Lock the screen to check.", Toast.LENGTH_LONG).show();
        });
        root.addView(test, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        TextView upcoming = Ui.text(this, "Upcoming reminders", 18, Ui.TEXT, true);
        upcoming.setPadding(0, Ui.dp(this, 26), 0, Ui.dp(this, 10));
        root.addView(upcoming);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        setContentView(scroll);
    }

    private void setLang(String l) {
        lang = l;
        prefs().edit().putString("lang", l).apply();
        paintLang();
    }

    private void paintLang() {
        boolean urdu = lang.startsWith("ur");
        urduBtn.setBackground(Ui.rounded(this, urdu ? Ui.ACCENT : Ui.CARD, 14));
        englishBtn.setBackground(Ui.rounded(this, urdu ? Ui.CARD : Ui.ACCENT, 14));
    }

    private void refreshList() {
        listBox.removeAllViews();
        List<ReminderStore.Reminder> all = ReminderStore.all(this);
        if (all.isEmpty()) {
            TextView empty = Ui.text(this, "No reminders yet.", 15, Ui.MUTED, false);
            empty.setPadding(0, Ui.dp(this, 8), 0, 0);
            listBox.addView(empty);
            return;
        }
        long now = System.currentTimeMillis();
        for (ReminderStore.Reminder r : all) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(Ui.rounded(this, Ui.CARD, 16));
            int p = Ui.dp(this, 14);
            card.setPadding(p, p, Ui.dp(this, 8), p);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(Ui.text(this, r.task, 17, Ui.TEXT, true));
            boolean late = r.time < now;
            TextView when = Ui.text(this, (late ? "Missed · " : "") + Ui.formatWhen(r.time), 14,
                    late ? Ui.RED : Ui.AMBER, false);
            when.setPadding(0, Ui.dp(this, 4), 0, 0);
            texts.addView(when);
            card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button del = Ui.button(this, "Delete", Color.parseColor("#334155"));
            del.setTextSize(13);
            del.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Delete reminder?")
                    .setMessage(r.task)
                    .setPositiveButton("Delete", (d, w) -> {
                        AlarmScheduler.cancel(this, r.id);
                        ReminderStore.remove(this, r.id);
                        getSystemService(NotificationManager.class).cancel(r.id);
                        refreshList();
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
            card.addView(del, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 10);
            listBox.addView(card, lp);
        }
    }

    // ---------------------------------------------------------------- setup checks

    private static boolean isBrand(String... names) {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(java.util.Locale.ROOT);
        for (String n : names) if (m.contains(n)) return true;
        return false;
    }

    private boolean skipped(String key) {
        return prefs().getBoolean("skip_" + key, false);
    }

    private void refreshSetup() {
        setupBox.removeAllViews();
        String pkg = getPackageName();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            addSetupRow("Allow Notifications", "Needed to show reminders.", null, () ->
                    openSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)));
        }
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (!nm.canUseFullScreenIntent()) {
                addSetupRow("Allow Full-Screen Alerts", "Lets the reminder fill the screen when the phone is locked.", null, () ->
                        openSettings(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:" + pkg))));
            }
        }
        // Android 9 and older can open the reminder screen without this permission.
        if (Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(this) && !skipped("overlay")) {
            addSetupRow("Allow \"Appear on Top\"",
                    "Optional. Opens the reminder even while you use other apps. Without it you still get the alarm, voice and a pop-up.",
                    "overlay", this::openOverlaySettings);
        }
        if (!AlarmScheduler.canSchedule(this) && Build.VERSION.SDK_INT >= 31) {
            addSetupRow("Allow Alarms", "Needed to ring at the exact time.", null, () ->
                    openSettings(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + pkg))));
        }
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (!pm.isIgnoringBatteryOptimizations(pkg) && !skipped("battery")) {
            addSetupRow("Battery: No Limits", "Stops the phone from putting the app to sleep.", "battery", () ->
                    openSettings(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + pkg))));
        }
        // Vivo / Xiaomi / Oppo / Realme block apps from starting in the background unless "Auto-start" is on.
        if (isBrand("vivo", "iqoo", "xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "infinix", "tecno", "itel") && !skipped("autostart")) {
            addSetupRow("Turn on Auto-start",
                    "Find Yaad in the list and switch it ON, then come back and tap Done.",
                    "autostart", this::openAutoStartSettings);
        }
        if (setupBox.getChildCount() > 0) {
            TextView h = Ui.text(this, "Finish setup (one time)", 13, Ui.AMBER, true);
            h.setPadding(0, 0, 0, Ui.dp(this, 8));
            setupBox.addView(h, 0);
        }
    }

    /** skipKey != null adds a small "Skip"/"Done" button that hides the row for good. */
    private void addSetupRow(String title, String desc, String skipKey, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.rounded(this, Color.parseColor("#3B2F0B"), 14));
        int p = Ui.dp(this, 12);
        card.setPadding(p, p, p, p);
        card.addView(Ui.text(this, title, 15, Ui.TEXT, true));
        TextView d = Ui.text(this, desc, 12, Ui.MUTED, false);
        d.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        card.addView(d);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button b = Ui.button(this, "Open Settings", Ui.AMBER);
        b.setTextSize(13);
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        b.setOnClickListener(v -> action.run());
        row.addView(b, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        if (skipKey != null) {
            Button skip = Ui.button(this, "autostart".equals(skipKey) ? "Done" : "Skip", Color.parseColor("#334155"));
            skip.setTextSize(13);
            skip.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
            skip.setOnClickListener(v -> {
                prefs().edit().putBoolean("skip_" + skipKey, true).apply();
                refreshSetup();
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
            slp.leftMargin = Ui.dp(this, 8);
            row.addView(skip, slp);
        }
        card.addView(row);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        setupBox.addView(card, lp);
    }

    private Intent component(String pkg, String cls) {
        return new Intent().setComponent(new android.content.ComponentName(pkg, cls));
    }

    private void openOverlaySettings() {
        String pkg = getPackageName();
        List<Intent> tries = new ArrayList<>();
        if (isBrand("vivo", "iqoo")) {
            tries.add(component("com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity").putExtra("packagename", pkg));
            tries.add(component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.FloatWindowManager")
                    .putExtra("packagename", pkg));
        } else if (isBrand("xiaomi", "redmi", "poco")) {
            tries.add(new Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", pkg));
        } else if (isBrand("oppo", "realme", "oneplus")) {
            tries.add(component("com.coloros.safecenter",
                    "com.coloros.safecenter.permission.floatwindow.FloatWindowListActivity"));
        }
        tries.add(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + pkg)));
        tries.add(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        startFirst(tries);
    }

    private void openAutoStartSettings() {
        List<Intent> tries = new ArrayList<>();
        // Infinix / Tecno / itel (Phone Master)
        tries.add(component("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"));
        tries.add(component("com.transsion.phonemanager", "com.itel.autobootmanager.activity.AutoBootMgrActivity"));
        tries.add(component("com.vivo.permissionmanager",
                "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"));
        tries.add(component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"));
        tries.add(component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"));
        tries.add(component("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        tries.add(component("com.coloros.safecenter",
                "com.coloros.safecenter.permission.startup.StartupAppListActivity"));
        tries.add(component("com.coloros.safecenter",
                "com.coloros.safecenter.startupapp.StartupAppListActivity"));
        tries.add(component("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"));
        startFirst(tries);
    }

    /** Opens the first settings screen that exists on this phone, else the app's info page. */
    private void startFirst(List<Intent> tries) {
        for (Intent i : tries) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        openSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
    }

    private void openSettings(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
        }
    }

    // ---------------------------------------------------------------- voice

    private static final String GOOGLE_APP = "com.google.android.googlequicksearchbox";

    private Intent speechIntent(String pkg) {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang);
        i.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, lang.startsWith("ur")
                ? "بولیں: دن، وقت اور کام" : "Say the day, time and task");
        if (pkg != null) i.setPackage(pkg);
        return i;
    }

    private void startListening() {
        // Google's voice typing understands Urdu best. Some phones (Infinix, Tecno, itel, Vivo)
        // have their own voice app that may open instead, so ask for Google's first.
        try {
            startActivityForResult(speechIntent(GOOGLE_APP), REQ_SPEECH);
            return;
        } catch (Exception ignored) {
        }
        try {
            startActivityForResult(speechIntent(null), REQ_SPEECH);
            return;
        } catch (Exception ignored) {
        }
        new AlertDialog.Builder(this)
                .setTitle("Voice input not available")
                .setMessage("Install or update the \u201CGoogle\u201D app from Play Store for voice input.\n\nFor now you can type the reminder instead.")
                .setPositiveButton("Type Instead", (d, w) -> showTypeDialog())
                .setNeutralButton("Open Play Store", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + GOOGLE_APP)));
                    } catch (Exception e) {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=" + GOOGLE_APP)));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Same as speaking, but typed: "kal 9 baj kar 40 minute meeting". */
    private void showTypeDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        EditText input = new EditText(this);
        input.setHint("kal 9 baj kar 40 minute meeting");
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.MUTED);
        input.setTextSize(17);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Type your reminder")
                .setView(box)
                .setPositiveButton("Next", (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (text.isEmpty()) return;
                    showConfirm(text, ReminderParser.parse(text, Calendar.getInstance()));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_SPEECH || resultCode != RESULT_OK || data == null) return;
        ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results == null || results.isEmpty()) return;

        // try every guess from the recogniser, keep the first one with a time in it
        Calendar now = Calendar.getInstance();
        ReminderParser.Result best = null;
        String heard = results.get(0);
        int bestScore = -1;
        for (String s : results) {
            ReminderParser.Result r = ReminderParser.parse(s, now);
            if (r == null || !(r.timeHeard || r.dateHeard)) continue;
            int score = (r.timeHeard ? 2 : 0) + (r.dateHeard ? 1 : 0);
            if (score > bestScore) { best = r; heard = s; bestScore = score; }
        }
        showConfirm(heard, best);
    }

    // ---------------------------------------------------------------- confirm & save

    private void showConfirm(String heard, ReminderParser.Result parsed) {
        final long[] when = new long[1];
        final boolean[] hasTime = new boolean[1];
        if (parsed != null) {
            when[0] = parsed.timeMillis;
            hasTime[0] = true;
        } else {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.HOUR_OF_DAY, 1);
            c.set(Calendar.SECOND, 0);
            when[0] = c.getTimeInMillis();
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, 0);

        TextView heardView = Ui.text(this, "You said: \u201C" + heard + "\u201D", 13, Ui.MUTED, false);
        box.addView(heardView);

        TextView taskLabel = Ui.text(this, "Task", 12, Ui.MUTED, true);
        taskLabel.setPadding(0, Ui.dp(this, 14), 0, 0);
        box.addView(taskLabel);
        EditText taskEdit = new EditText(this);
        taskEdit.setText(parsed != null ? parsed.task : heard);
        taskEdit.setTextColor(Ui.TEXT);
        taskEdit.setTextSize(18);
        box.addView(taskEdit);

        TextView timeLabel = Ui.text(this, "When", 12, Ui.MUTED, true);
        timeLabel.setPadding(0, Ui.dp(this, 10), 0, 0);
        box.addView(timeLabel);
        TextView timeView = Ui.text(this,
                hasTime[0] ? Ui.formatWhen(when[0]) : "Time not understood \u2014 tap Change Time",
                18, hasTime[0] ? Ui.AMBER : Ui.RED, true);
        timeView.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        box.addView(timeView);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(hasTime[0] ? "Save this reminder?" : "Couldn't catch the time")
                .setView(box)
                .setPositiveButton("Save", null)
                .setNeutralButton("Change Time", null)
                .setNegativeButton("Cancel", null)
                .create();
        dlg.setOnShowListener(d -> {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (!hasTime[0]) {
                    Toast.makeText(this, "Please set the time first (Change Time) or speak again.", Toast.LENGTH_LONG).show();
                    return;
                }
                if (when[0] <= System.currentTimeMillis()) {
                    Toast.makeText(this, "That time has already passed. Please change the time.", Toast.LENGTH_LONG).show();
                    return;
                }
                String task = taskEdit.getText().toString().trim();
                if (task.isEmpty()) task = heard;
                ReminderStore.Reminder r = ReminderStore.add(this, when[0], task, heard);
                AlarmScheduler.schedule(this, r);
                Toast.makeText(this, "Saved: " + Ui.formatWhen(when[0]), Toast.LENGTH_LONG).show();
                refreshList();
                dlg.dismiss();
            });
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> pickDateTime(when[0], picked -> {
                when[0] = picked;
                hasTime[0] = true;
                timeView.setText(Ui.formatWhen(picked));
                timeView.setTextColor(Ui.AMBER);
            }));
        });
        dlg.show();
    }

    private interface TimeCallback { void onPicked(long millis); }

    private void pickDateTime(long start, TimeCallback cb) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(start);
        new DatePickerDialog(this, (view, y, m, d) -> {
            c.set(Calendar.YEAR, y);
            c.set(Calendar.MONTH, m);
            c.set(Calendar.DAY_OF_MONTH, d);
            new TimePickerDialog(this, (tv, h, min) -> {
                c.set(Calendar.HOUR_OF_DAY, h);
                c.set(Calendar.MINUTE, min);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                cb.onPicked(c.getTimeInMillis());
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshSetup();
    }
}
