package com.manonbrokenhorse.c3agenda;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** One session of the schedule. */
final class Ev {
    String id, t, s, e, r, k, l, p, a, u;
    int d, src;
    boolean rec;
    long S, E;
}

/** Schedule, stars and settings. Everything lives on the phone. */
final class Store {
    static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    static final String BUILTIN_ASOF = "2026-12-26T11:47:43Z";
    static final List<String> HALLS = Arrays.asList("access", "distribute", "fork", "inspect", "modify");
    static final String[] DN = {"", "Sun 27", "Mon 28", "Tue 29", "Wed 30"};
    static final Map<String, String> LOC = new HashMap<>();
    /** The venue map (c3nav), the one linked on the Congress homepage. */
    static final String MAP = "https://40c3.c3nav.de/";
    /** Room name to {c3nav location, where it is}, from assets/rooms.json (made by tools/rooms.py). */
    private static final Map<String, String[]> ROOMS = new HashMap<>();
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter ASOF = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);

    static {
        LOC.put("access", "Hall A4");
        LOC.put("distribute", "Hall B7");
        LOC.put("fork", "Hall B7");
        LOC.put("inspect", "Hall B4");
        LOC.put("modify", "Conference A, 3rd floor");
        LOC.put("Hexenhaus", "Workshop-Room");
        LOC.put("Workshop Room 1 + 2", "A1");
        LOC.put("Workshop Room 1", "A1");
        LOC.put("Workshop Room 2", "A1");
    }

    private static Store inst;

    final Context ctx;
    final SharedPreferences sp;
    List<Ev> ev = new ArrayList<>();
    Map<String, Ev> by = new HashMap<>();
    String asof = BUILTIN_ASOF;
    Set<String> stars;
    Set<String> fired;

    static synchronized Store get(Context c) {
        if (inst == null) inst = new Store(c.getApplicationContext());
        return inst;
    }

    /** For the tests: the next get() reads everything from the phone again. */
    static synchronized void reset() {
        inst = null;
    }

    private Store(Context c) {
        ctx = c;
        sp = c.getSharedPreferences("c3", Context.MODE_PRIVATE);
        if (!sp.contains("stars")) sp.edit().putStringSet("stars", new HashSet<>(Arrays.asList(Picks.SEED))).apply();
        stars = new HashSet<>(sp.getStringSet("stars", new HashSet<>()));
        if (sp.getInt("picks", 0) < 2) {
            stars = new HashSet<>(Arrays.asList(Picks.PICKS));
            sp.edit().putStringSet("stars", new HashSet<>(stars)).putInt("picks", 2).apply();
        }
        if (sp.getInt("picks", 0) < 3) {
            stars.addAll(Arrays.asList(Picks.MORE));
            sp.edit().putStringSet("stars", new HashSet<>(stars)).putInt("picks", 3).apply();
        }
        fired = new HashSet<>(sp.getStringSet("fired", new HashSet<>()));
        try (InputStream in = c.getAssets().open("rooms.json")) {
            JSONObject j = new JSONObject(read(in));
            Map<String, String[]> m = new HashMap<>();
            for (java.util.Iterator<String> it = j.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONArray a = j.optJSONArray(k);
                if (a != null && a.optString(0).matches("[a-z0-9][a-z0-9:_-]*")) m.put(k, new String[]{a.optString(0), a.optString(1)});
            }
            synchronized (ROOMS) {
                ROOMS.clear();
                ROOMS.putAll(m);
            }
        } catch (Exception ignored) {
        }
        boolean ok = false;
        File f = file();
        String saved = sp.getString("asof", null);
        if (f.exists() && saved != null && millis(saved) > millis(BUILTIN_ASOF)) {
            try (InputStream in = new FileInputStream(f)) {
                set(parse(new JSONArray(read(in))), saved);
                ok = !ev.isEmpty();
            } catch (Exception ignored) {
            }
        }
        if (!ok) {
            try (InputStream in = c.getAssets().open("schedule.json")) {
                set(parse(new JSONArray(read(in))), BUILTIN_ASOF);
            } catch (Exception ignored) {
            }
        }
    }

    File file() {
        return new File(ctx.getFilesDir(), "sched.json");
    }

    static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }

    static long millis(String iso) {
        try {
            return OffsetDateTime.parse(iso).toInstant().toEpochMilli();
        } catch (Exception x) {
            try {
                return Instant.parse(iso).toEpochMilli();
            } catch (Exception y) {
                return 0;
            }
        }
    }

    static List<Ev> parse(JSONArray a) {
        List<Ev> o = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            Ev e = new Ev();
            e.id = j.optString("id");
            e.t = j.optString("t");
            e.s = j.optString("s");
            e.e = j.optString("e");
            e.r = j.optString("r");
            e.k = j.optString("k");
            e.l = j.optString("l");
            e.p = j.optString("p");
            e.a = j.optString("a");
            e.u = j.optString("u");
            e.d = j.optInt("d", 1);
            e.src = j.optInt("src", 1);
            e.rec = j.optInt("rec", 1) != 0;
            e.S = millis(e.s);
            e.E = millis(e.e);
            if (e.S > 0 && e.E > 0 && !e.id.isEmpty()) o.add(e);
        }
        o.sort((x, y) -> x.S != y.S ? Long.compare(x.S, y.S) : x.r.compareTo(y.r));
        return o;
    }

    synchronized void set(List<Ev> l, String as) {
        Map<String, Ev> m = new HashMap<>();
        for (Ev e : l) m.put(e.id, e);
        ev = l;
        by = m;
        asof = as;
    }

    /** Saves a newer schedule (compact form) and switches to it. */
    void adopt(JSONArray compact, String as) throws Exception {
        List<Ev> l = parse(compact);
        if (l.isEmpty()) throw new Exception("empty schedule");
        File tmp = new File(ctx.getFilesDir(), "sched.tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(compact.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (!tmp.renameTo(file())) throw new Exception("could not save");
        sp.edit().putString("asof", as).apply();
        set(l, as);
    }

    boolean has(String id) {
        return stars.contains(id);
    }

    void toggle(String id) {
        if (!stars.remove(id)) stars.add(id);
        sp.edit().putStringSet("stars", new HashSet<>(stars)).apply();
    }

    List<Ev> picks() {
        List<Ev> o = new ArrayList<>();
        for (Ev e : ev) if (stars.contains(e.id)) o.add(e);
        return o;
    }

    int gone() {
        int n = 0;
        for (String s : stars) if (!by.containsKey(s)) n++;
        return n;
    }

    int lead() {
        return sp.getInt("lead", 10);
    }

    void markFired(String key) {
        fired.add(key);
        sp.edit().putStringSet("fired", new HashSet<>(fired)).apply();
    }

    static String hm(long t) {
        return HM.format(Instant.ofEpochMilli(t).atZone(BERLIN));
    }

    String asofText() {
        return ASOF.format(Instant.ofEpochMilli(millis(asof)).atZone(BERLIN));
    }

    static String dur(long m) {
        return m < 60 ? m + " min" : (m / 60) + " h" + (m % 60 != 0 ? " " + (m % 60) : "");
    }

    /** Hall and floor of a room: from the venue map, else from the Fahrplan, else null. */
    static String place(String room) {
        String[] m;
        synchronized (ROOMS) {
            m = ROOMS.get(room);
        }
        return m != null && !m[1].isEmpty() ? m[1] : LOC.get(room);
    }

    /** True when the venue map knows the room, so that mapUrl() points at it. */
    static boolean onMap(String room) {
        synchronized (ROOMS) {
            return ROOMS.containsKey(room);
        }
    }

    /** The room on the venue map; the map's start page for a room it does not know. */
    static String mapUrl(String room) {
        String[] m;
        synchronized (ROOMS) {
            m = ROOMS.get(room);
        }
        return m == null ? MAP : MAP + "l/" + m[0] + "/";
    }

    static String where(Ev e) {
        String l = place(e.r);
        return l == null ? e.r : e.r + " (" + l + ")";
    }
}
