package com.ahsan.voicereminder;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Saves reminders on the phone (SharedPreferences, as JSON). */
public final class ReminderStore {

    public static final class Reminder {
        public int id;
        public long time;
        public String task;
        public String spoken; // what the user actually said
    }

    private static final String PREFS = "reminders";
    private static final String KEY = "list";
    private static final String KEY_NEXT_ID = "next_id";

    private ReminderStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<Reminder> all(Context c) {
        List<Reminder> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Reminder r = new Reminder();
                r.id = o.getInt("id");
                r.time = o.getLong("time");
                r.task = o.optString("task", "");
                r.spoken = o.optString("spoken", "");
                out.add(r);
            }
        } catch (Exception ignored) {
        }
        Collections.sort(out, (a, b) -> Long.compare(a.time, b.time));
        return out;
    }

    private static void saveAll(Context c, List<Reminder> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Reminder r : list) {
                JSONObject o = new JSONObject();
                o.put("id", r.id);
                o.put("time", r.time);
                o.put("task", r.task);
                o.put("spoken", r.spoken == null ? "" : r.spoken);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply();
    }

    public static synchronized Reminder add(Context c, long time, String task, String spoken) {
        SharedPreferences p = prefs(c);
        int id = p.getInt(KEY_NEXT_ID, 1000);
        p.edit().putInt(KEY_NEXT_ID, id + 1).apply();
        Reminder r = new Reminder();
        r.id = id;
        r.time = time;
        r.task = task;
        r.spoken = spoken;
        List<Reminder> list = all(c);
        list.add(r);
        saveAll(c, list);
        return r;
    }

    public static synchronized Reminder get(Context c, int id) {
        for (Reminder r : all(c)) if (r.id == id) return r;
        return null;
    }

    public static synchronized void update(Context c, Reminder updated) {
        List<Reminder> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == updated.id) list.set(i, updated);
        }
        saveAll(c, list);
    }

    public static synchronized void remove(Context c, int id) {
        List<Reminder> list = all(c);
        List<Reminder> keep = new ArrayList<>();
        for (Reminder r : list) if (r.id != id) keep.add(r);
        saveAll(c, keep);
    }
}
