package it.glocprodz.piante;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.webkit.JavascriptInterface;

public class Bridge {
    final Context ctx;
    final Activity act;

    Bridge(Context c, Activity a) {
        ctx = c;
        act = a;
    }

    void onReport(String json) {
    }

    @JavascriptInterface
    public void report(String json) {
        onReport(json);
    }

    @JavascriptInterface
    public boolean getOn() {
        return Notifier.enabled(ctx);
    }

    @JavascriptInterface
    public int getHour() {
        return Notifier.hour(ctx);
    }

    @JavascriptInterface
    public boolean canShow() {
        return Notifier.canShow(ctx);
    }

    @JavascriptInterface
    public void setOn(boolean on) {
        Notifier.channel(ctx);
        Notifier.setEnabled(ctx, on);
    }

    @JavascriptInterface
    public void setHour(int h) {
        Notifier.setHour(ctx, h);
    }

    @JavascriptInterface
    public void ask() {
        if (act == null || Build.VERSION.SDK_INT < 33) return;
        act.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (act.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    act.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 3);
                }
            }
        });
    }
}
