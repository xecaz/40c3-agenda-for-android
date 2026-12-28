package com.manonbrokenhorse.c3agenda;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class MainActivity extends Activity {
    private static final int[] LEADS = {5, 10, 15, 30};
    private static final Typeface DISPLAY = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private Store st;
    private String view = "all", q = "", fr = "", fk = "", fl = "";
    private int day = 0, seenDay = 0;
    private final Set<String> open = new HashSet<>();
    private final List<Object> rows = new ArrayList<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean wiring, updating, asked;

    private int cBg, cInk, cDim, cLine, cSoft, cHot, cHott, cBlack;
    private TextView next, nextMap, status, ver, msg, allow;
    private String nextRoom;
    private final TextView[] days = new TextView[4], nav = new TextView[3];
    private LinearLayout tools;
    private EditText search;
    private Spinner sRoom, sTrack, sLang, sLead;
    private ListView list;
    private ScrollView rem;
    private final Rows adapter = new Rows();
    private List<String> rooms = new ArrayList<>(), tracks = new ArrayList<>();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            h.postDelayed(this, 30000);
        }
    };

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView h2(String s) {
        TextView t = text(s, 26, cInk);
        t.setTypeface(DISPLAY);
        t.setPadding(0, dp(24), 0, dp(6));
        return t;
    }

    private TextView button(String s, boolean primary) {
        TextView t = text(s, 16, primary ? cBlack : cBg);
        t.setTypeface(MEDIUM);
        t.setBackgroundColor(primary ? cHot : cInk);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        t.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        t.setLayoutParams(lp);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = Store.get(this);
        cBg = getColor(R.color.bg);
        cInk = getColor(R.color.ink);
        cDim = getColor(R.color.dim);
        cLine = getColor(R.color.line);
        cSoft = getColor(R.color.soft);
        cHot = getColor(R.color.hot);
        cHott = getColor(R.color.hott);
        cBlack = getColor(R.color.black);
        view = st.sp.getString("view", "all");
        // Every start opens on the current Congress day (0 = follow the clock), not on the day picked last time.
        day = 0;
        fr = st.sp.getString("fr", "");
        fk = st.sp.getString("fk", "");
        fl = st.sp.getString("fl", "");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);

        // Header
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(cHot);
        TextView title = text("40C3 agenda", 40, cBlack);
        title.setTypeface(DISPLAY);
        title.setPadding(dp(16), dp(12), dp(16), 0);
        head.addView(title);
        LinearLayout nr = new LinearLayout(this);
        nr.setGravity(Gravity.CENTER_VERTICAL);
        next = text("", 15, cBlack);
        next.setTypeface(MEDIUM);
        next.setPadding(dp(16), dp(2), dp(8), dp(12));
        next.setMaxLines(2);
        next.setEllipsize(TextUtils.TruncateAt.END);
        nr.addView(next, weight());
        nextMap = text("Map ›", 15, cBlack);
        nextMap.setTypeface(Typeface.DEFAULT_BOLD);
        nextMap.setGravity(Gravity.CENTER);
        nextMap.setMinHeight(dp(48));
        nextMap.setPadding(dp(12), 0, dp(16), dp(10));
        nextMap.setOnClickListener(v -> {
            if (nextRoom != null) web(Store.mapUrl(nextRoom));
        });
        nr.addView(nextMap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(nr, wide());
        View bar = new View(this);
        bar.setBackgroundColor(cBlack);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        bl.setMargins(dp(16), 0, dp(16), 0);
        head.addView(bar, bl);
        LinearLayout dr = new LinearLayout(this);
        dr.setPadding(dp(16), 0, dp(16), 0);
        for (int i = 0; i < 4; i++) {
            final int d = i + 1;
            TextView t = new TextView(this);
            SpannableStringBuilder s = new SpannableStringBuilder("Day " + d + "\n" + Store.DN[d]);
            s.setSpan(new RelativeSizeSpan(1.7f), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(s);
            t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.NORMAL));
            t.setTextSize(14);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(2), dp(8), dp(2), dp(8));
            t.setOnClickListener(v -> {
                day = d;
                view = "all";
                q = "";
                search.setText("");
                save();
                refresh();
                list.setSelection(0);
            });
            days[i] = t;
            dr.addView(t, weight());
        }
        head.addView(dr);
        root.addView(head, wide());

        // Search and filters
        tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setPadding(dp(16), dp(8), dp(16), dp(4));
        search = new EditText(this);
        search.setHint("Search title, speaker, topic");
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setTextSize(16);
        search.setTextColor(cInk);
        search.setHintTextColor(cDim);
        search.setBackgroundColor(cSoft);
        search.setPadding(dp(10), dp(10), dp(10), dp(10));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b2, int c) {
            }

            public void afterTextChanged(Editable s) {
                String n = s.toString();
                if (n.equals(q)) return;
                q = n;
                refresh();
            }
        });
        tools.addView(search, wide());
        LinearLayout fr3 = new LinearLayout(this);
        sRoom = new Spinner(this);
        sTrack = new Spinner(this);
        sLang = new Spinner(this);
        fr3.addView(sRoom, weight());
        fr3.addView(sTrack, weight());
        fr3.addView(sLang, weight());
        tools.addView(fr3, wide());
        root.addView(tools, wide());
        View ln = new View(this);
        ln.setBackgroundColor(cLine);
        root.addView(ln, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // Content
        FrameLayout content = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(new ColorDrawable(cLine));
        list.setDividerHeight(dp(1));
        list.setAdapter(adapter);
        list.setSelector(new ColorDrawable(0));
        content.addView(list);
        rem = new ScrollView(this);
        rem.addView(reminders());
        content.addView(rem);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Bottom navigation
        LinearLayout nv = new LinearLayout(this);
        nv.setBackgroundColor(cBlack);
        String[] vs = {"all", "mine", "rem"}, names = {"Schedule", "My agenda", "Reminders"};
        for (int i = 0; i < 3; i++) {
            final String v = vs[i];
            TextView t = text(names[i], 15, 0xffffffff);
            t.setTypeface(MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(x -> go(v));
            nav[i] = t;
            nv.addView(t, new LinearLayout.LayoutParams(0, dp(56), 1));
        }
        root.addView(nv, wide());
        setContentView(root);

        fillSpinners();
        handle(getIntent());
        Alarms.channel(this);
        Alarms.sync(this);
        UpdateJob.ensure(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !st.sp.getBoolean("asked", false)) {
            st.sp.edit().putBoolean("asked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private View reminders() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(16), 0, dp(16), dp(32));
        p.addView(h2("Remind me before each starred session"));
        sLead = new Spinner(this);
        List<String> ls = new ArrayList<>();
        for (int l : LEADS) ls.add(l + " minutes before");
        sLead.setAdapter(spin(ls));
        for (int i = 0; i < LEADS.length; i++) if (LEADS[i] == st.lead()) sLead.setSelection(i);
        sLead.setOnItemSelectedListener(new Sel() {
            void on(int pos) {
                if (LEADS[pos] == st.lead()) return;
                st.sp.edit().putInt("lead", LEADS[pos]).apply();
                Alarms.sync(MainActivity.this);
            }
        });
        p.addView(sLead, wide());

        p.addView(h2("Phone notifications"));
        status = text("", 15, cInk);
        p.addView(status, wide());
        allow = button("Allow notifications", true);
        allow.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                asked = true;
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
            } else notifSettings();
        });
        p.addView(allow);
        TextView test = button("Test reminder (comes in 5 seconds)", false);
        test.setOnClickListener(v -> {
            Alarms.test(this);
            msg.setText("Test reminder set. You can leave the app; it arrives in 5 seconds.");
        });
        p.addView(test);
        p.addView(text("Reminders arrive with the app closed and after a restart of the phone. If they come late, "
                + "open the app's settings and set its battery use to Unrestricted.", 14, cDim), wide());
        TextView set = button("App settings", false);
        set.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        p.addView(set);

        p.addView(h2("Update the schedule"));
        ver = text("", 15, cInk);
        p.addView(ver, wide());
        p.addView(text("The app checks for a newer schedule every two hours, also when closed, and when you open it. Your stars stay.", 14, cDim), wide());
        TextView up = button("Download the latest schedule", true);
        up.setOnClickListener(v -> update(true));
        p.addView(up);
        msg = text("", 15, cHott);
        msg.setTypeface(MEDIUM);
        p.addView(msg, wide());
        return p;
    }

    /** Opens a page outside the app: the browser, or for the map the c3nav app when it is installed. */
    private void web(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }

    private void notifSettings() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        // Android stops showing its dialog after two refusals: then the settings page is the only way.
        if (!ok && code == 2 && asked && Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
            notifSettings();
        asked = false;
        if (ok) Alarms.sync(this);
        refresh();
    }

    private ArrayAdapter<String> spin(List<String> items) {
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    private abstract static class Sel implements AdapterView.OnItemSelectedListener {
        abstract void on(int pos);

        public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
            on(pos);
        }

        public void onNothingSelected(AdapterView<?> p) {
        }
    }

    private void fillSpinners() {
        wiring = true;
        rooms = new ArrayList<>();
        tracks = new ArrayList<>();
        TreeSet<String> rs = new TreeSet<>(String.CASE_INSENSITIVE_ORDER), ks = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Ev e : st.ev) {
            rs.add(e.r);
            ks.add(e.k);
        }
        rooms.add("All rooms");
        rooms.add("Main halls");
        rooms.addAll(rs);
        tracks.add("All tracks");
        tracks.addAll(ks);
        List<String> langs = new ArrayList<>();
        langs.add("Any language");
        langs.add("EN");
        langs.add("DE");
        sRoom.setAdapter(spin(rooms));
        sTrack.setAdapter(spin(tracks));
        sLang.setAdapter(spin(langs));
        int i = fr.equals("*") ? 1 : fr.isEmpty() ? 0 : rooms.indexOf(fr);
        if (i < 0 || (i < 2 && !fr.isEmpty() && !fr.equals("*"))) {
            i = 0;
            fr = "";
        }
        sRoom.setSelection(i);
        i = fk.isEmpty() ? 0 : tracks.indexOf(fk);
        if (i < 1) {
            i = 0;
            fk = "";
        }
        sTrack.setSelection(i);
        sLang.setSelection(Math.max(0, langs.indexOf(fl)));
        sRoom.setOnItemSelectedListener(new Sel() {
            void on(int pos) {
                String n = pos == 0 ? "" : pos == 1 ? "*" : rooms.get(pos);
                if (wiring || n.equals(fr)) return;
                fr = n;
                save();
                refresh();
            }
        });
        sTrack.setOnItemSelectedListener(new Sel() {
            void on(int pos) {
                String n = pos == 0 ? "" : tracks.get(pos);
                if (wiring || n.equals(fk)) return;
                fk = n;
                save();
                refresh();
            }
        });
        sLang.setOnItemSelectedListener(new Sel() {
            void on(int pos) {
                String n = pos == 0 ? "" : pos == 1 ? "EN" : "DE";
                if (wiring || n.equals(fl)) return;
                fl = n;
                save();
                refresh();
            }
        });
        h.post(() -> wiring = false);
    }

    private void save() {
        st.sp.edit().putString("view", view).putInt("day", day).putString("fr", fr).putString("fk", fk).putString("fl", fl).apply();
    }

    private void go(String v) {
        view = v;
        save();
        refresh();
        list.setSelection(0);
        rem.scrollTo(0, 0);
    }

    private void handle(Intent i) {
        String v = i == null ? null : i.getStringExtra("view");
        // Any app can start this screen with its own extras: accept the three known names only.
        if (v != null && (v.equals("all") || v.equals("mine") || v.equals("rem"))) {
            view = v;
            i.removeExtra("view");
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Back in front on a later Congress day than when it was last looked at: show that day.
        int nd = nowDay();
        if (seenDay != 0 && nd != seenDay) day = 0;
        seenDay = nd;
        h.removeCallbacks(tick);
        tick.run();
        long now = System.currentTimeMillis();
        if (now - st.sp.getLong("checked", 0) > 2 * 3600000L && now - st.sp.getLong("tried", 0) > 15 * 60000L) update(false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
    }

    @Override
    public void onBackPressed() {
        if (!view.equals("all")) go("all");
        else super.onBackPressed();
    }

    private void update(boolean byHand) {
        if (updating) return;
        updating = true;
        st.sp.edit().putLong("tried", System.currentTimeMillis()).apply();
        if (byHand) msg.setText("Downloading…");
        new Thread(() -> {
            Updater.Result r = null;
            String err = null;
            try {
                r = Updater.run(getApplicationContext());
            } catch (Exception x) {
                err = String.valueOf(x.getMessage());
            }
            final Updater.Result res = r;
            final String e = err;
            h.post(() -> {
                updating = false;
                if (res == null) {
                    if (byHand) msg.setText("The download failed (" + e + "). The schedule in the app is unchanged.");
                    return;
                }
                st.sp.edit().putLong("checked", System.currentTimeMillis()).apply();
                if (res.older) {
                    if (byHand) msg.setText("The published schedule is not newer than the one in the app.");
                    return;
                }
                Alarms.sync(this);
                fillSpinners();
                if (!res.moved.isEmpty())
                    Alarms.post(this, 2, "Starred sessions moved", TextUtils.join("; ", res.moved), 0);
                msg.setText("Loaded " + res.count + " sessions. " + (res.moved.isEmpty() ? "Nothing in your agenda moved."
                        : "Moved in your agenda: " + TextUtils.join("; ", res.moved) + ". The reminders follow."));
                refresh();
            });
        }).start();
    }

    private int nowDay() {
        long n = System.currentTimeMillis();
        for (Ev e : st.ev) if (e.E > n) return Math.max(1, Math.min(4, e.d));
        return 4;
    }

    private static final class Row {
        Ev e, clash;
    }

    private void refresh() {
        long n = System.currentTimeMillis();
        int d = day > 0 ? day : nowDay();
        List<Ev> P = st.picks();
        String[] vs = {"all", "mine", "rem"};
        for (int i = 0; i < 3; i++) {
            boolean on = vs[i].equals(view);
            nav[i].setBackgroundColor(on ? cHot : cBlack);
            nav[i].setTextColor(on ? cBlack : 0xffffffff);
        }
        nav[1].setText("My agenda" + (P.isEmpty() ? "" : " (" + P.size() + ")"));
        for (int i = 0; i < 4; i++) {
            boolean on = view.equals("all") && i + 1 == d;
            days[i].setBackgroundColor(on ? cBlack : 0);
            days[i].setTextColor(on ? 0xffffffff : cBlack);
        }
        tools.setVisibility(view.equals("all") ? View.VISIBLE : View.GONE);
        list.setVisibility(view.equals("rem") ? View.GONE : View.VISIBLE);
        rem.setVisibility(view.equals("rem") ? View.VISIBLE : View.GONE);

        Ev nx = null, cur = null;
        for (Ev e : P) {
            if (nx == null && e.S > n) nx = e;
            if (cur == null && e.S <= n && n < e.E) cur = e;
        }
        if (nx != null) {
            long m = (long) Math.ceil((nx.S - n) / 60000.0);
            next.setText("Next: " + nx.t + ", " + nx.r + ", " + (m < 90 ? "in " + m + " min" : Store.DN[Math.max(0, Math.min(4, nx.d))] + " at " + Store.hm(nx.S)));
        } else if (cur != null) next.setText("Now: " + cur.t + ", " + cur.r);
        else next.setText(st.ev.isEmpty() ? "The schedule could not load." : P.isEmpty() ? "Star a session to build your agenda" : "No more starred sessions");
        // The map button goes with the session named on this line.
        Ev shown = nx != null ? nx : cur;
        nextRoom = shown == null ? null : shown.r;
        nextMap.setVisibility(shown == null ? View.GONE : View.VISIBLE);
        if (shown != null) nextMap.setContentDescription("Show " + shown.r + " on the venue map");

        rows.clear();
        if (view.equals("all")) {
            String s = q.trim().toLowerCase(Locale.ROOT);
            List<Ev> up = new ArrayList<>(), old = new ArrayList<>();
            for (Ev e : st.ev) {
                if (s.isEmpty() && e.d != d) continue;
                if (!fr.isEmpty() && !(fr.equals("*") ? Store.HALLS.contains(e.r) : e.r.equals(fr))) continue;
                if (!fk.isEmpty() && !e.k.equals(fk)) continue;
                if (!fl.isEmpty() && !e.l.contains(fl)) continue;
                if (!s.isEmpty() && !(e.t + " " + e.p + " " + e.a + " " + e.r + " " + e.k).toLowerCase(Locale.ROOT).contains(s)) continue;
                (e.E > n ? up : old).add(e);
            }
            add(up, !s.isEmpty());
            if (!old.isEmpty() && !up.isEmpty()) rows.add("Already over");
            add(old, !s.isEmpty());
            if (rows.isEmpty()) rows.add("!Nothing matches. Clear the search or a filter.");
        } else if (view.equals("mine")) {
            int gone = st.gone();
            if (gone > 0) rows.add("!" + gone + " starred session" + (gone > 1 ? "s are" : " is") + " no longer in the schedule.");
            int ld = 0;
            for (Ev e : P) {
                if (e.d != ld) {
                    ld = e.d;
                    rows.add("Day " + ld + ", " + Store.DN[Math.max(0, Math.min(4, ld))] + " Dec");
                }
                Row r = new Row();
                r.e = e;
                for (Ev x : P)
                    if (x != e && x.S < e.E && e.S < x.E) {
                        r.clash = x;
                        break;
                    }
                rows.add(r);
            }
            if (P.isEmpty()) rows.add("!Nothing here yet. Tap the star next to a session in Schedule and it shows up here.");
        } else {
            boolean ok = getSystemService(NotificationManager.class).areNotificationsEnabled();
            status.setText(ok ? "Notifications are on. Each starred session gets one, " + st.lead() + " minutes before it starts."
                    : "Notifications are off for this app, so no reminders will arrive.");
            status.setTextColor(ok ? cInk : cHott);
            allow.setVisibility(ok ? View.GONE : View.VISIBLE);
            ver.setText("Schedule as published on " + st.asofText() + " (Hamburg time), " + st.ev.size() + " sessions.");
        }
        adapter.notifyDataSetChanged();
    }

    private void add(List<Ev> l, boolean heads) {
        int ld = 0;
        for (Ev e : l) {
            if (heads && e.d != ld) {
                ld = e.d;
                rows.add("Day " + ld);
            }
            Row r = new Row();
            r.e = e;
            rows.add(r);
        }
    }

    private static final class Card {
        TextView time, small, title, meta, clash, more, map, link, star;
        LinearLayout mid, links;
    }

    private final class Rows extends BaseAdapter {
        public int getCount() {
            return rows.size();
        }

        public Object getItem(int i) {
            return rows.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public int getViewTypeCount() {
            return 2;
        }

        public int getItemViewType(int i) {
            return rows.get(i) instanceof Row ? 1 : 0;
        }

        public boolean areAllItemsEnabled() {
            return false;
        }

        public boolean isEnabled(int i) {
            return false;
        }

        public View getView(int i, View v, ViewGroup parent) {
            Object o = rows.get(i);
            if (!(o instanceof Row)) {
                TextView t = v instanceof TextView ? (TextView) v : new TextView(MainActivity.this);
                String s = (String) o;
                boolean note = s.startsWith("!");
                t.setText(note ? s.substring(1) : s);
                t.setTypeface(note ? Typeface.DEFAULT : DISPLAY);
                t.setTextSize(note ? 15 : 26);
                t.setTextColor(note ? cDim : cInk);
                t.setPadding(dp(16), dp(note ? 28 : 22), dp(16), dp(note ? 28 : 6));
                return t;
            }
            Card c;
            if (v != null && v.getTag() instanceof Card) c = (Card) v.getTag();
            else {
                c = new Card();
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setPadding(dp(16), dp(12), dp(4), dp(12));
                LinearLayout left = new LinearLayout(MainActivity.this);
                left.setOrientation(LinearLayout.VERTICAL);
                c.time = text("", 24, cInk);
                c.time.setTypeface(DISPLAY);
                c.small = text("", 13, cDim);
                left.addView(c.time);
                left.addView(c.small);
                row.addView(left, new LinearLayout.LayoutParams(dp(68), ViewGroup.LayoutParams.WRAP_CONTENT));
                c.mid = new LinearLayout(MainActivity.this);
                c.mid.setOrientation(LinearLayout.VERTICAL);
                c.title = text("", 17, cInk);
                c.title.setTypeface(MEDIUM);
                c.meta = text("", 14, cDim);
                c.clash = text("", 14, cHott);
                c.clash.setTypeface(MEDIUM);
                c.more = text("", 15, cInk);
                c.more.setPadding(0, dp(8), 0, 0);
                c.map = text("Show on map", 15, cHott);
                c.map.setTypeface(MEDIUM);
                c.map.setPadding(0, dp(14), dp(24), dp(14));
                c.link = text("Full details", 15, cHott);
                c.link.setTypeface(MEDIUM);
                c.link.setPadding(0, dp(14), dp(16), dp(14));
                c.links = new LinearLayout(MainActivity.this);
                c.links.addView(c.map, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                c.links.addView(c.link, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                c.mid.addView(c.title);
                c.mid.addView(c.meta);
                c.mid.addView(c.clash);
                c.mid.addView(c.more);
                c.mid.addView(c.links, wide());
                row.addView(c.mid, weight());
                c.star = text("", 28, cDim);
                c.star.setGravity(Gravity.CENTER);
                row.addView(c.star, new LinearLayout.LayoutParams(dp(52), dp(52)));
                row.setTag(c);
                v = row;
            }
            final Row r = (Row) o;
            final Ev e = r.e;
            long n = System.currentTimeMillis();
            boolean on = e.S <= n && n < e.E, isOpen = open.contains(e.id), star = st.has(e.id);
            v.setAlpha(e.E <= n ? .55f : 1f);
            c.time.setText(Store.hm(e.S));
            c.time.setTextColor(on ? cHott : cInk);
            c.small.setText(on ? "now" : Store.dur((e.E - e.S) / 60000));
            c.title.setText(e.t);
            SpannableStringBuilder m = new SpannableStringBuilder(e.r);
            m.setSpan(new StyleSpan(Typeface.BOLD), 0, m.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            m.setSpan(new ForegroundColorSpan(cInk), 0, m.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            String loc = Store.place(e.r);
            m.append((loc != null ? " (" + loc + ")" : "") + " · " + e.k + (e.l.isEmpty() ? "" : " · " + e.l) + (e.rec ? "" : " · not recorded"));
            c.meta.setText(m);
            c.clash.setVisibility(r.clash != null ? View.VISIBLE : View.GONE);
            if (r.clash != null) c.clash.setText("Overlaps with " + r.clash.t);
            c.more.setVisibility(isOpen ? View.VISIBLE : View.GONE);
            final boolean web = e.u != null && e.u.startsWith("https://");
            c.links.setVisibility(isOpen ? View.VISIBLE : View.GONE);
            c.link.setVisibility(web ? View.VISIBLE : View.GONE);
            // A room the map does not know still gets a link, to the map's start page.
            c.map.setText(Store.onMap(e.r) ? "Show on map" : "Venue map");
            c.map.setContentDescription(Store.onMap(e.r) ? "Show " + e.r + " on the venue map" : "Open the venue map");
            c.map.setOnClickListener(x -> web(Store.mapUrl(e.r)));
            if (isOpen) {
                SpannableStringBuilder d = new SpannableStringBuilder();
                if (!e.p.isEmpty()) {
                    d.append(e.p);
                    d.setSpan(new StyleSpan(Typeface.BOLD), 0, d.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    d.append("\n");
                }
                if (!e.a.isEmpty()) d.append(e.a).append("\n");
                d.append("Until " + Store.hm(e.E) + (e.src == 2 ? " · time as of 23 Dec" : ""));
                c.more.setText(d);
            }
            c.link.setOnClickListener(x -> web(e.u));
            c.star.setText(star ? "★" : "☆");
            c.star.setTextColor(star ? cHot : cDim);
            c.star.setContentDescription((star ? "Remove star from " : "Star ") + e.t);
            c.star.setOnClickListener(x -> {
                st.toggle(e.id);
                Alarms.sync(MainActivity.this);
                refresh();
            });
            c.mid.setOnClickListener(x -> {
                if (!open.remove(e.id)) open.add(e.id);
                notifyDataSetChanged();
            });
            return v;
        }
    }
}
