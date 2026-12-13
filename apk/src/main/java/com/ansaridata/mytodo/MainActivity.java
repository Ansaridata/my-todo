package com.ansaridata.mytodo;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView webView;
    private boolean pageLoaded = false;
    private String pendingAction = "";
    private String pendingTaskId = "";
    private static final String APP_URL = "https://ansaridata.github.io/my-todo/";
    public static final String PREFS_NAME = "MyToDoWidgetPrefs";
    public static final String KEY_WIDGET_JSON = "widget_candidates_json";

    public class ToDoBridge {
        @JavascriptInterface
        public void scheduleAlarm(String taskId, String title, long triggerAtMillis) {
            try {
                AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                Intent intent = new Intent(MainActivity.this, AlarmReceiver.class);
                intent.putExtra("title", title);
                int reqCode = taskId.hashCode();
                intent.putExtra("notifId", reqCode);
                PendingIntent pi = PendingIntent.getBroadcast(
                        MainActivity.this, reqCode, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                if (am != null) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
                }
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void cancelAlarm(String taskId) {
            try {
                AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                Intent intent = new Intent(MainActivity.this, AlarmReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(
                        MainActivity.this, taskId.hashCode(), intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                if (am != null) am.cancel(pi);
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void updateWidgetData(String candidatesJson) {
            try {
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                prefs.edit().putString(KEY_WIDGET_JSON, candidatesJson).apply();
                notifyWidgetUpdate(MainActivity.this);
            } catch (Exception ignored) {}
        }
    }

    public static void notifyWidgetUpdate(Context context) {
        try {
            AppWidgetManager awm = AppWidgetManager.getInstance(context);
            ComponentName cn = new ComponentName(context, ToDoWidgetProvider.class);
            int[] ids = awm.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                awm.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view);
                ToDoWidgetProvider.updateAllWidgets(context, awm, ids);
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(Color.parseColor("#2564cf"));
        getWindow().setNavigationBarColor(Color.parseColor("#ffffff"));

        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        extractLaunchExtras(getIntent());

        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        if (isOnline()) {
            webView.clearCache(true);
        }

        webView.addJavascriptInterface(new ToDoBridge(), "AndroidBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageLoaded = true;
                dispatchPendingLaunch();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost();
                if (host != null && host.endsWith("ansaridata.github.io")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {}
                return true;
            }
        });

        setContentView(webView);
        webView.loadUrl(APP_URL);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        extractLaunchExtras(intent);
        if (pageLoaded) {
            dispatchPendingLaunch();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        notifyWidgetUpdate(this);
    }

    private void extractLaunchExtras(Intent intent) {
        if (intent == null) return;
        String act = intent.getStringExtra("widget_action");
        String tid = intent.getStringExtra("widget_task_id");
        if (act != null) pendingAction = act;
        if (tid != null) pendingTaskId = tid;
    }

    private void dispatchPendingLaunch() {
        if (webView == null) return;
        if (pendingAction.isEmpty() && pendingTaskId.isEmpty()) return;
        String safeAct = pendingAction.replace("'", "");
        String safeId = pendingTaskId.replace("'", "");
        pendingAction = "";
        pendingTaskId = "";
        webView.evaluateJavascript(
                "if(window.handleAndroidLaunch){window.handleAndroidLaunch('" + safeAct + "','" + safeId + "');}",
                null
        );
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = cm != null ? cm.getActiveNetworkInfo() : null;
            return info != null && info.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
