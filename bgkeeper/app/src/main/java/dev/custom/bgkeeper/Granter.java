package dev.custom.bgkeeper;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

/** Chạy lệnh shell qua Shizuku để cấp/thu quyền chạy nền cho app khác. */
final class Granter {
    /** Luôn được cấp: kênh đẩy của Google (và MicroG nếu có). */
    static final String[] ALWAYS = {
            "com.google.android.gms", "com.google.android.gsf", "app.revanced.android.gms"};

    /** App nhắn tin và mạng xã hội được chọn sẵn ở lần chạy đầu. */
    static final Set<String> KNOWN = new HashSet<>(Arrays.asList(
            "org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram",
            "com.facebook.orca", "com.facebook.katana", "com.facebook.lite", "com.facebook.mlite",
            "com.zing.zalo", "com.whatsapp", "com.whatsapp.w4b", "com.instagram.android",
            "com.instagram.barcelona", "com.twitter.android", "com.viber.voip",
            "jp.naver.line.android", "com.discord", "com.tencent.mm", "com.skype.raider",
            "com.microsoft.teams", "com.Slack", "com.google.android.gm",
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.snapchat.android",
            "org.thoughtcrime.securesms", "com.linkedin.android", "com.reddit.frontpage",
            "com.google.android.apps.messaging", "com.microsoft.office.outlook"));

    private static final Pattern PKG = Pattern.compile("[A-Za-z0-9._]+");
    private static final ExecutorService EX = Executors.newSingleThreadExecutor();
    private static final String PREFS = "bgkeeper", KEY_SEL = "selected", KEY_AUTO = "auto";

    interface Log { void line(String s); }
    static volatile Log log;

    private Granter() {}

    static void out(String s) {
        android.util.Log.i("BgKeeper", s);
        Log l = log;
        if (l != null) l.line(s);
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean auto(Context c) { return prefs(c).getBoolean(KEY_AUTO, true); }
    static void setAuto(Context c, boolean v) { prefs(c).edit().putBoolean(KEY_AUTO, v).apply(); }

    /** Danh sách đã chọn; lần đầu = các app nhắn tin/mạng xã hội đang cài. */
    static Set<String> selected(Context c) {
        Set<String> s = prefs(c).getStringSet(KEY_SEL, null);
        if (s != null) return new HashSet<>(s);
        Set<String> d = new HashSet<>();
        for (ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0))
            if (KNOWN.contains(ai.packageName)) d.add(ai.packageName);
        return d;
    }

    static void saveSelected(Context c, Set<String> s) {
        prefs(c).edit().putStringSet(KEY_SEL, new HashSet<>(s)).apply();
    }

    static boolean ready() {
        try {
            return Shizuku.pingBinder() && !Shizuku.isPreV11()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Chạy một đoạn sh với quyền shell của Shizuku, trả về stdout+stderr. */
    static String sh(String script) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod(
                "newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null,
                new String[]{"sh", "-c", "{ " + script + "\n} 2>&1"}, null, null);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
        }
        p.waitFor();
        p.destroy();
        return sb.toString().trim();
    }

    private static List<String> targets(Context c) {
        Set<String> all = new LinkedHashSet<>();
        PackageManager pm = c.getPackageManager();
        for (String p : ALWAYS) {
            try { pm.getApplicationInfo(p, 0); all.add(p); } catch (Exception ignored) { }
        }
        for (String p : selected(c)) if (PKG.matcher(p).matches()) all.add(p);
        return new ArrayList<>(all);
    }

    private static String tidy(String raw) {
        StringBuilder sb = new StringBuilder();
        for (String l : raw.split("\n")) {
            String t = l.trim();
            if (t.isEmpty()) continue;
            sb.append("    ").append(t.endsWith(":") ? t + " ok" : t).append('\n');
        }
        return sb.toString().replaceAll("\\s+$", "");
    }

    private static void each(Context c, String title, String template) {
        final Context app = c.getApplicationContext();
        EX.execute(() -> {
            if (!ready()) { out("Shizuku chưa sẵn sàng, không chạy được."); return; }
            List<String> t = targets(app);
            out("== " + title + " (" + t.size() + " app)");
            for (String p : t) {
                try {
                    out(p + "\n" + tidy(sh(template.replace("@P", p))));
                } catch (Throwable e) {
                    out(p + ": lỗi " + e);
                }
            }
            out("== xong");
        });
    }

    static void apply(Context c) {
        each(c, "Cấp quyền chạy nền",
                "echo \"bỏ tối ưu pin: $(dumpsys deviceidle whitelist +@P | head -1)\"\n"
                + "echo \"chạy nền: $(cmd appops set @P RUN_IN_BACKGROUND allow; cmd appops set @P RUN_ANY_IN_BACKGROUND allow)\"\n"
                + "echo \"tự khởi chạy: $(cmd appops set @P 10008 allow)\"\n"
                + "echo \"mở từ nền: $(cmd appops set @P 10021 allow)\"\n"
                + "echo \"mức ưu tiên: $(am set-standby-bucket @P active)\"");
    }

    static void undo(Context c) {
        each(c, "Trả về mặc định",
                "echo \"tối ưu pin: $(dumpsys deviceidle whitelist -@P | head -1)\"\n"
                + "echo \"appops: $(for o in RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND 10008 10021; do cmd appops set @P $o default; done)\"");
    }

    static void check(Context c) {
        each(c, "Trạng thái hiện tại",
                "echo \"bỏ tối ưu pin: $(dumpsys deviceidle whitelist | grep -q ,@P, && echo có || echo KHÔNG)\"\n"
                + "echo \"chạy nền: $(cmd appops get @P RUN_ANY_IN_BACKGROUND | head -1)\"\n"
                + "echo \"tự khởi chạy: $(cmd appops get @P 10008 | head -1)\"\n"
                + "echo \"mức ưu tiên: $(am get-standby-bucket @P)\"\n"
                + "echo \"đang chạy: $(pidof @P || echo KHÔNG)\"");
    }
}
