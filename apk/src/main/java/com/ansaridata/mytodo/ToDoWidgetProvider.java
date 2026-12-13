package com.ansaridata.mytodo;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ToDoWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH_WIDGET = "com.ansaridata.mytodo.ACTION_REFRESH_WIDGET";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH_WIDGET.equals(intent.getAction())) {
            AppWidgetManager awm = AppWidgetManager.getInstance(context);
            int[] ids = awm.getAppWidgetIds(new ComponentName(context, ToDoWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                awm.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view);
                updateAllWidgets(context, awm, ids);
            }
        }
    }

    public static void updateAllWidgets(Context context, AppWidgetManager awm, int[] appWidgetIds) {
        int immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        int mutableFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);

        String dateLabel = new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(new Date());

        for (int widgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_todo);
            views.setTextViewText(R.id.widget_title, "☀️ Today • " + dateLabel);

            // Bind RemoteViewsService for ListView
            Intent svcIntent = new Intent(context, ToDoWidgetService.class);
            svcIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
            svcIntent.setData(Uri.parse(svcIntent.toUri(Intent.URI_INTENT_SCHEME)));
            views.setRemoteAdapter(R.id.widget_list_view, svcIntent);
            views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view);

            // Header tap -> Open App
            Intent openIntent = new Intent(context, MainActivity.class);
            PendingIntent openPi = PendingIntent.getActivity(context, 201, openIntent, immutableFlags);
            views.setOnClickPendingIntent(R.id.widget_title, openPi);

            // "+" tap -> Open App Quick Add
            Intent addIntent = new Intent(context, MainActivity.class);
            addIntent.putExtra("widget_action", "quickadd");
            PendingIntent addPi = PendingIntent.getActivity(context, 202, addIntent, immutableFlags);
            views.setOnClickPendingIntent(R.id.widget_btn_add, addPi);

            // Refresh button tap
            Intent refIntent = new Intent(context, ToDoWidgetProvider.class);
            refIntent.setAction(ACTION_REFRESH_WIDGET);
            PendingIntent refPi = PendingIntent.getBroadcast(context, 203, refIntent, immutableFlags);
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refPi);

            // Item click template (Mutable so FillInIntent attaches taskId)
            Intent itemTemplate = new Intent(context, MainActivity.class);
            PendingIntent itemPi = PendingIntent.getActivity(context, 204, itemTemplate, mutableFlags);
            views.setPendingIntentTemplate(R.id.widget_list_view, itemPi);

            awm.updateAppWidget(widgetId, views);
        }
    }
}
