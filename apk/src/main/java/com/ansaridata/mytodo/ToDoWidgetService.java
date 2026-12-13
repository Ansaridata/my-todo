package com.ansaridata.mytodo;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ToDoWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new ToDoRemoteViewsFactory(this.getApplicationContext());
    }

    static class WidgetTask {
        String id;
        String title;
        String sub;
        String sortKey;
        boolean isScheduled;
    }

    static class ToDoRemoteViewsFactory implements RemoteViewsFactory {
        private final Context context;
        private final List<WidgetTask> items = new ArrayList<>();

        ToDoRemoteViewsFactory(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            items.clear();
            try {
                SharedPreferences prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE);
                String raw = prefs.getString(MainActivity.KEY_WIDGET_JSON, "[]");
                JSONArray arr = new JSONArray(raw);
                String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj == null) continue;
                    String schedDate = obj.optString("scheduleDate", "");
                    String startTime = obj.optString("startTime", "");
                    String timeLabel = obj.optString("timeLabel", "");
                    String myDayDate = obj.optString("myDayDate", "");
                    String remindMe = obj.optString("remindMe", "");

                    boolean isTodaySched = today.equals(schedDate);
                    boolean isMyDay = !myDayDate.isEmpty();

                    if (!isTodaySched && !isMyDay) continue;

                    WidgetTask wt = new WidgetTask();
                    wt.id = obj.optString("id", "");
                    wt.title = obj.optString("title", "");
                    wt.isScheduled = isTodaySched;

                    if (isTodaySched) {
                        wt.sub = timeLabel.isEmpty() ? "Today • Scheduled" : timeLabel;
                        wt.sortKey = "0_" + (startTime.isEmpty() ? "23:59" : startTime);
                    } else {
                        String remPart = "";
                        if (remindMe.startsWith(today) && remindMe.length() >= 16) {
                            remPart = " • 🔔 " + remindMe.substring(11, 16);
                        }
                        wt.sub = "☀️ My Day" + remPart;
                        wt.sortKey = "1_" + (remindMe.isEmpty() ? "9999" : remindMe);
                    }
                    items.add(wt);
                }

                Collections.sort(items, new Comparator<WidgetTask>() {
                    @Override
                    public int compare(WidgetTask a, WidgetTask b) {
                        return a.sortKey.compareTo(b.sortKey);
                    }
                });
            } catch (Exception ignored) {}
        }

        @Override
        public void onDestroy() {
            items.clear();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            WidgetTask wt = items.get(position);

            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_todo_item);
            rv.setTextViewText(R.id.widget_item_badge, wt.isScheduled ? "📅" : "☀️");
            rv.setTextViewText(R.id.widget_item_title, wt.title);
            rv.setTextViewText(R.id.widget_item_sub, wt.sub);
            rv.setTextColor(R.id.widget_item_sub, Color.parseColor(wt.isScheduled ? "#188038" : "#2564CF"));

            Intent fillIntent = new Intent();
            fillIntent.putExtra("widget_task_id", wt.id);
            rv.setOnClickFillInIntent(R.id.widget_item_root, fillIntent);

            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
