package dev.custom.bgkeeper;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final class Item {
        final String pkg, label;
        Item(String pkg, String label) { this.pkg = pkg; this.label = label; }
        @Override public String toString() { return label + "\n" + pkg; }
    }

    private final List<Item> items = new ArrayList<>();
    private Set<String> selected;
    private TextView status, logView;
    private ScrollView logScroll;
    private ListView list;

    private final Shizuku.OnRequestPermissionResultListener permListener =
            (code, result) -> refreshStatus();
    private final Shizuku.OnBinderReceivedListener binderListener = this::refreshStatus;
    private final Shizuku.OnBinderDeadListener deadListener = this::refreshStatus;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        selected = Granter.selected(this);
        int pad = dp(12);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setFitsSystemWindows(true);

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        root.addView(status);

        LinearLayout row1 = row();
        row1.addView(button("Cấp quyền", v -> run(() -> Granter.apply(this))), weight());
        row1.addView(button("Kiểm tra", v -> run(() -> Granter.check(this))), weight());
        row1.addView(button("Hoàn tác", v -> run(() -> Granter.undo(this))), weight());
        root.addView(row1);

        LinearLayout row2 = row();
        row2.addView(button("Trang Tự khởi chạy", v -> openAutostart()), weight());
        row2.addView(button("Mở Shizuku", v -> openShizuku()), weight());
        root.addView(row2);

        CheckBox auto = new CheckBox(this);
        auto.setText("Tự cấp lại mỗi khi Shizuku khởi động");
        auto.setChecked(Granter.auto(this));
        auto.setOnCheckedChangeListener((v, on) -> Granter.setAuto(this, on));
        root.addView(auto);

        TextView hint = new TextView(this);
        hint.setText("Chạm để chọn app. Giữ lâu để mở cài đặt pin của app đó.");
        hint.setPadding(0, dp(6), 0, dp(4));
        root.addView(hint);

        list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 3f));

        logView = new TextView(this);
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logView.setTextIsSelectable(true);
        logScroll = new ScrollView(this);
        logScroll.addView(logView);
        root.addView(logScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 2f));

        setContentView(root);
        loadApps();

        list.setOnItemClickListener((p, v, pos, id) -> {
            Item it = items.get(pos);
            if (list.isItemChecked(pos)) selected.add(it.pkg); else selected.remove(it.pkg);
            Granter.saveSelected(this, selected);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            openBattery(items.get(pos));
            return true;
        });

        Granter.log = s -> runOnUiThread(() -> {
            logView.append(s + "\n");
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        });
        Shizuku.addRequestPermissionResultListener(permListener);
        Shizuku.addBinderReceivedListenerSticky(binderListener);
        Shizuku.addBinderDeadListener(deadListener);
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        Granter.log = null;
        Shizuku.removeRequestPermissionResultListener(permListener);
        Shizuku.removeBinderReceivedListener(binderListener);
        Shizuku.removeBinderDeadListener(deadListener);
        super.onDestroy();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        items.clear();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            boolean user = (ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0;
            if (!user && !selected.contains(ai.packageName)) continue;
            if (ai.packageName.equals(getPackageName())) continue;
            items.add(new Item(ai.packageName, String.valueOf(pm.getApplicationLabel(ai))));
        }
        items.sort((a, c) -> {
            boolean sa = selected.contains(a.pkg), sc = selected.contains(c.pkg);
            if (sa != sc) return sa ? -1 : 1;
            return a.label.compareToIgnoreCase(c.label);
        });
        list.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_multiple_choice, items));
        for (int i = 0; i < items.size(); i++)
            list.setItemChecked(i, selected.contains(items.get(i).pkg));
    }

    private void refreshStatus() {
        runOnUiThread(() -> {
            String s;
            try {
                if (!Shizuku.pingBinder()) {
                    s = "Shizuku CHƯA CHẠY. Cài Shizuku, bật Gỡ lỗi không dây rồi khởi động nó.";
                } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                    s = "Shizuku đang chạy, chưa cấp quyền cho app này. Bấm Cấp quyền để xin.";
                } else {
                    s = "Shizuku sẵn sàng (uid " + Shizuku.getUid() + ").";
                }
            } catch (Throwable t) {
                s = "Không đọc được trạng thái Shizuku: " + t.getMessage();
            }
            status.setText(s);
        });
    }

    private void run(Runnable action) {
        try {
            if (!Shizuku.pingBinder()) {
                toast("Shizuku chưa chạy");
                refreshStatus();
                return;
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1);
                return;
            }
        } catch (Throwable t) {
            toast("Lỗi Shizuku: " + t.getMessage());
            return;
        }
        action.run();
    }

    private void openAutostart() {
        Intent i = new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        if (!tryStart(i)) tryStart(new Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS));
    }

    private void openBattery(Item it) {
        Intent i = new Intent().setComponent(new ComponentName("com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"));
        i.putExtra("package_name", it.pkg);
        i.putExtra("package_label", it.label);
        if (!tryStart(i)) {
            tryStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + it.pkg)));
        }
    }

    private void openShizuku() {
        Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (i == null || !tryStart(i)) toast("Chưa cài Shizuku");
    }

    private boolean tryStart(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }
}
