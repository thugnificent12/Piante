package it.glocprodz.piante;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.concurrent.atomic.AtomicBoolean;

public class Notifier extends BroadcastReceiver {
    static final String CH = "promemoria";
    static final String ACT_DAILY = "it.glocprodz.piante.DAILY";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return prefs(c).getBoolean("on", false);
    }

    static int hour(Context c) {
        return prefs(c).getInt("hour", 9);
    }

    static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean("on", on).apply();
        if (on) schedule(c); else cancel(c);
    }

    static void setHour(Context c, int h) {
        if (h < 0 || h > 23) return;
        prefs(c).edit().putInt("hour", h).apply();
        if (enabled(c)) schedule(c);
    }

    static boolean canShow(Context c) {
        return NotificationManagerCompat.from(c).areNotificationsEnabled();
    }

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Promemoria piante", NotificationManager.IMPORTANCE_DEFAULT);
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }

    static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, Notifier.class).setAction(ACT_DAILY);
        return PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(alarmIntent(c));
    }

    static void schedule(Context c) {
        if (!enabled(c)) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, hour(c));
        t.set(Calendar.MINUTE, 0);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis() + 60000) t.add(Calendar.DAY_OF_YEAR, 1);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), alarmIntent(c));
    }

    @Override
    public void onReceive(final Context ctx, Intent intent) {
        final Context c = ctx.getApplicationContext();
        String a = intent.getAction();
        schedule(c);
        if (!ACT_DAILY.equals(a)) return;
        if (!enabled(c) || !canShow(c)) return;
        final PendingResult pr = goAsync();
        final AtomicBoolean done = new AtomicBoolean(false);
        final Handler main = new Handler(Looper.getMainLooper());
        final WebView[] holder = new WebView[1];
        final Runnable finish = new Runnable() {
            @Override
            public void run() {
                if (!done.compareAndSet(false, true)) return;
                try {
                    if (holder[0] != null) holder[0].destroy();
                } catch (Exception e) {
                    // niente
                }
                pr.finish();
            }
        };
        try {
            WebView w = new WebView(c);
            holder[0] = w;
            WebSettings s = w.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            w.addJavascriptInterface(new Bridge(c, null) {
                @Override
                void onReport(final String json) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!done.get()) show(c, json);
                            finish.run();
                        }
                    });
                }
            }, "AndroidApp");
            w.loadUrl(MainActivity.URL + "?bg=1");
            main.postDelayed(finish, 9000);
        } catch (Exception e) {
            finish.run();
        }
    }

    static void show(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONArray al = o.optJSONArray("alerts");
            JSONArray li = o.optJSONArray("list");
            channel(c);
            NotificationManagerCompat nm = NotificationManagerCompat.from(c);
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            int n = 0;
            if (al != null) {
                for (int i = 0; i < al.length() && i < 3; i++) {
                    String t = al.getString(i);
                    NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH)
                            .setSmallIcon(R.drawable.ic_notif)
                            .setContentTitle("Attenzione")
                            .setContentText(t)
                            .setStyle(new NotificationCompat.BigTextStyle().bigText(t))
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setContentIntent(pi)
                            .setAutoCancel(true);
                    nm.notify(100 + i, b.build());
                    n++;
                }
            }
            if (li != null && li.length() > 0) {
                int tot = li.length();
                NotificationCompat.InboxStyle st = new NotificationCompat.InboxStyle();
                for (int i = 0; i < tot && i < 6; i++) st.addLine(li.getString(i));
                if (tot > 6) st.addLine("e altre " + (tot - 6));
                String title = tot == 1 ? "Oggi hai 1 cosa da fare" : "Oggi hai " + tot + " cose da fare";
                NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH)
                        .setSmallIcon(R.drawable.ic_notif)
                        .setContentTitle(title)
                        .setContentText(li.getString(0))
                        .setStyle(st)
                        .setContentIntent(pi)
                        .setAutoCancel(true);
                nm.notify(1, b.build());
            }
        } catch (Exception e) {
            // niente da mostrare
        }
    }
}
