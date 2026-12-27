package com.zyro.phototools;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Local-only list of files this app created. Stored in SharedPreferences. */
public final class HistoryStore {
    private static final String PREFS = "zyro_history";
    private static final String KEY = "items";
    private static final int MAX = 200;

    public static final class Item {
        public String uri, name, kind, path;
        public long size, time;
    }

    private HistoryStore() {}

    public static synchronized List<Item> load(Context c) {
        List<Item> out = new ArrayList<>();
        if (c == null) return out;
        try {
            String raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, "[]");
            JSONArray arr = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < arr.length(); i++) {
                // Per-item guard: one corrupt entry never hides the rest.
                try {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Item it = new Item();
                    it.uri = o.optString("uri");
                    it.name = o.optString("name");
                    it.kind = o.optString("kind");
                    it.path = o.optString("path");
                    it.size = o.optLong("size");
                    it.time = o.optLong("time");
                    if (it.uri == null || it.uri.isEmpty()) continue;
                    out.add(it);
                } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
        return out;
    }

    public static synchronized void add(Context c, Uri uri, String name,
                                        String kind, long size, String path) {
        if (c == null || uri == null) return;
        List<Item> items = load(c);
        Item it = new Item();
        it.uri = uri.toString();
        it.name = name == null ? "" : name;
        it.kind = kind == null ? "" : kind;
        it.path = path == null ? "" : path;
        it.size = size;
        it.time = System.currentTimeMillis();
        items.add(0, it);
        while (items.size() > MAX) items.remove(items.size() - 1);
        save(c, items);
    }

    public static synchronized void remove(Context c, Item target) {
        if (c == null || target == null || target.uri == null) return;
        List<Item> items = load(c);
        for (int i = items.size() - 1; i >= 0; i--) {
            if (target.uri.equals(items.get(i).uri)
                    && items.get(i).time == target.time) {
                items.remove(i);
            }
        }
        save(c, items);
    }

    /** Clear the History list only. Saved files stay on the phone. */
    public static synchronized void clear(Context c) {
        if (c == null) return;
        save(c, new ArrayList<>());
    }

    private static void save(Context c, List<Item> items) {
        if (c == null || items == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Item it : items) {
                if (it == null) continue;
                JSONObject o = new JSONObject();
                o.put("uri", it.uri);
                o.put("name", it.name);
                o.put("kind", it.kind);
                o.put("path", it.path);
                o.put("size", it.size);
                o.put("time", it.time);
                arr.put(o);
            }
            SharedPreferences.Editor e =
                    c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
            e.putString(KEY, arr.toString());
            e.apply();
        } catch (Exception ignored) { }
    }
}
