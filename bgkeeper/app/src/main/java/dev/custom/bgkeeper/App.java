package dev.custom.bgkeeper;

import android.app.Application;

import rikka.shizuku.Shizuku;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Shizuku gửi binder tới provider của app mỗi lần nó khởi động,
        // nên quyền được áp lại tự động mà không cần mở app.
        Shizuku.addBinderReceivedListenerSticky(() -> {
            if (Granter.auto(this) && Granter.ready()) Granter.apply(this);
        });
    }
}
