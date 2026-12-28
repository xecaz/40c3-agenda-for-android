package com.manonbrokenhorse.c3agenda;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Downloads the official Fahrplan and turns it into the app's compact form. */
final class Updater {
    static final String[] URLS = {
            "https://api.events.ccc.de/congress/2026/schedule.json",
            "https://fahrplan.events.ccc.de/congress/2026/schedules/schedule.json"};
    private static final int MAX = 24 * 1024 * 1024;

    static final class Result {
        int count;
        boolean older;
        List<String> moved = new ArrayList<>();
    }

    static synchronized Result run(Context c) throws Exception {
        Exception last = null;
        android.content.SharedPreferences sp = Store.get(c).sp;
        for (String u : URLS) {
            try {
                String[] tag = new String[1];
                String body = download(u, sp.getString("etag:" + u, null), tag);
                Result r;
                if (body == null) {
                    // Not changed since the last download.
                    r = new Result();
                    r.older = true;
                } else {
                    r = apply(c, new JSONObject(body));
                    sp.edit().putString("etag:" + u, tag[0]).apply();
                }
                return r;
            } catch (Exception x) {
                last = x;
            }
        }
        throw last;
    }

    private static String download(String url, String etag, String[] tag) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setRequestProperty("Accept", "application/json");
        if (etag != null) h.setRequestProperty("If-None-Match", etag);
        try {
            if (h.getResponseCode() == 304) return null;
            tag[0] = h.getHeaderField("ETag");
            if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
            if (h.getContentLengthLong() > MAX) throw new Exception("too large");
            try (InputStream in = h.getInputStream()) {
                return readCapped(in, MAX);
            }
        } finally {
            h.disconnect();
        }
    }

    /** Reads at most max bytes: a server that sends no length must not fill the memory. */
    static String readCapped(InputStream in, int max) throws Exception {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) {
            o.write(b, 0, n);
            if (o.size() > max) throw new Exception("too large");
        }
        return new String(o.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String lang(String l) {
        if (l == null || l.isEmpty() || l.equals("null")) return "";
        if (l.contains(",")) return "DE/EN";
        return l.substring(0, Math.min(2, l.length())).toUpperCase();
    }

    private static String str(JSONObject o, String k) {
        return o.isNull(k) ? "" : o.optString(k, "");
    }

    static Result apply(Context c, JSONObject j) throws Exception {
        JSONObject sch = j.getJSONObject("schedule");
        JSONArray days = sch.getJSONObject("conference").getJSONArray("days");
        JSONArray out = new JSONArray();
        for (int n = 0; n < days.length(); n++) {
            JSONObject dy = days.optJSONObject(n);
            JSONObject rooms = dy == null ? null : dy.optJSONObject("rooms");
            if (rooms == null) continue;
            for (Iterator<String> it = rooms.keys(); it.hasNext(); ) {
                String r = it.next();
                JSONArray l = rooms.optJSONArray(r);
                for (int i = 0; l != null && i < l.length(); i++) {
                    JSONObject e = l.optJSONObject(i);
                    if (e == null) continue;
                    String url = str(e, "url");
                    String[] seg = url.replaceAll("/+$", "").split("/");
                    String id = seg.length > 0 && !seg[seg.length - 1].isEmpty() ? seg[seg.length - 1] : str(e, "guid");
                    String date = str(e, "date");
                    long S = Store.millis(date);
                    String[] p = str(e, "duration").split(":");
                    if (S == 0 || p.length < 2 || id.isEmpty()) continue;
                    long min;
                    try {
                        min = p.length > 2
                                ? Long.parseLong(p[0]) * 1440 + Long.parseLong(p[1]) * 60 + Long.parseLong(p[2])
                                : Long.parseLong(p[0]) * 60 + Long.parseLong(p[1]);
                    } catch (NumberFormatException x) {
                        // One broken entry must not stop the whole update.
                        continue;
                    }
                    if (min <= 0 || min > 4 * 1440) continue;
                    String a = str(e, "abstract");
                    if (a.isEmpty()) a = str(e, "description");
                    a = a.replaceAll("[*_#`>]+", "").replaceAll("\\s+", " ").trim();
                    if (a.length() > 260) a = a.substring(0, 260) + "…";
                    StringBuilder who = new StringBuilder();
                    JSONArray ps = e.optJSONArray("persons");
                    for (int q = 0; ps != null && q < ps.length(); q++) {
                        JSONObject pe = ps.optJSONObject(q);
                        if (pe == null) continue;
                        String nm = str(pe, "public_name");
                        if (nm.isEmpty()) nm = str(pe, "name");
                        if (nm.isEmpty()) continue;
                        if (who.length() > 0) who.append(", ");
                        who.append(nm);
                    }
                    String k = str(e, "track");
                    if (k.isEmpty()) k = str(e, "type");
                    if (k.isEmpty()) k = "Session";
                    JSONObject o = new JSONObject();
                    o.put("id", id);
                    o.put("t", str(e, "title"));
                    o.put("s", date);
                    o.put("e", Instant.ofEpochMilli(S + min * 60000).toString());
                    o.put("d", dy.optInt("index", n + 1));
                    o.put("r", r);
                    o.put("k", k);
                    o.put("l", lang(str(e, "language")));
                    o.put("p", who.toString());
                    o.put("a", a);
                    o.put("u", url);
                    o.put("rec", e.optBoolean("do_not_record", false) ? 0 : 1);
                    o.put("src", 1);
                    out.put(o);
                }
            }
        }
        if (out.length() == 0) throw new Exception("no sessions");
        Matcher m = Pattern.compile("(\\d{4}-\\d\\d-\\d\\d) (\\d\\d:\\d\\d:\\d\\d)[\\d.]*\\+00:00$").matcher(sch.optString("version"));
        String asof = m.find() ? m.group(1) + "T" + m.group(2) + "Z" : Instant.now().toString();
        Store st = Store.get(c);
        Result res = new Result();
        if (Store.millis(asof) < Store.millis(st.asof)) {
            res.older = true;
            return res;
        }
        List<Ev> before = st.picks();
        st.adopt(out, asof);
        for (Ev b : before) {
            Ev x = st.by.get(b.id);
            if (x == null) res.moved.add(b.t + " (no longer in the schedule)");
            else if (x.S != b.S || !x.r.equals(b.r))
                res.moved.add(x.t + " (now " + Store.DN[Math.max(0, Math.min(4, x.d))] + " " + Store.hm(x.S) + ", " + x.r + ")");
        }
        res.count = st.ev.size();
        return res;
    }
}
