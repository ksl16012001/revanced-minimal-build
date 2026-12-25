package app.revanced.extension.shared;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.os.Build;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Installs the GmsCore APK that the "Bundle GmsCore" patch stored in the app assets.
 * GmsCore stays a separate app (it must be, the patched app talks to it over IPC),
 * but the user only needs this one APK file and a single install confirmation.
 */
@SuppressWarnings("unused")
public final class BundledGmsCoreInstaller {
    private static final String ASSET_NAME = "revanced_gmscore.apk";
    private static final String ACTION_STATUS = "app.revanced.extension.shared.BUNDLED_GMSCORE_STATUS";

    private static volatile boolean running;

    private BundledGmsCoreInstaller() {
    }

    private static boolean isBundled(Context context) {
        try (InputStream ignored = context.getAssets().open(ASSET_NAME)) {
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /**
     * @return true if a bundled GmsCore exists and its installation was started
     *         (the caller should then skip the "open download page" fallback).
     */
    public static boolean install(Activity activity) {
        try {
            if (!isBundled(activity)) return false;
            if (running) return true;
            running = true;

            final Context app = activity.getApplicationContext();
            Utils.showToastLong("Preparing bundled MicroG GmsCore, please wait...");
            registerStatusReceiver(activity);

            Utils.runOnBackgroundThread(() -> {
                try {
                    writeAndCommit(app);
                } catch (Exception ex) {
                    running = false;
                    Logger.printException(() -> "Bundled GmsCore install failure", ex);
                }
            });
            return true;
        } catch (Exception ex) {
            running = false;
            Logger.printException(() -> "Bundled GmsCore install failure", ex);
            return false;
        }
    }

    private static void writeAndCommit(Context app) throws Exception {
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        int sessionId = installer.createSession(params);

        try (PackageInstaller.Session session = installer.openSession(sessionId)) {
            try (InputStream in = app.getAssets().open(ASSET_NAME);
                 OutputStream out = session.openWrite("gmscore", 0, -1)) {
                byte[] buffer = new byte[1 << 16];
                int read;
                while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                session.fsync(out);
            }

            Intent intent = new Intent(ACTION_STATUS).setPackage(app.getPackageName());
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= 0x02000000; // PendingIntent.FLAG_MUTABLE
            PendingIntent pending = PendingIntent.getBroadcast(app, sessionId, intent, flags);
            session.commit(pending.getIntentSender());
        }
    }

    private static void registerStatusReceiver(Activity activity) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                try {
                    int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS,
                            PackageInstaller.STATUS_FAILURE);

                    if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                        if (confirm != null) {
                            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            activity.startActivity(confirm);
                        }
                        return;
                    }

                    running = false;
                    try {
                        context.getApplicationContext().unregisterReceiver(this);
                    } catch (Exception ignored) {
                    }

                    if (status == PackageInstaller.STATUS_SUCCESS) {
                        Utils.showToastLong("MicroG GmsCore installed. Restarting...");
                        Utils.runOnMainThreadDelayed(() -> {
                            try {
                                activity.recreate();
                            } catch (Exception ignored) {
                            }
                        }, 1500);
                    } else {
                        String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                        Utils.showToastLong("MicroG GmsCore was not installed"
                                + (message == null ? "" : ": " + message));
                    }
                } catch (Exception ex) {
                    running = false;
                    Logger.printException(() -> "Bundled GmsCore status failure", ex);
                }
            }
        };

        Context app = activity.getApplicationContext();
        IntentFilter filter = new IntentFilter(ACTION_STATUS);
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, filter, 4); // Context.RECEIVER_NOT_EXPORTED
        } else {
            app.registerReceiver(receiver, filter);
        }
    }
}
