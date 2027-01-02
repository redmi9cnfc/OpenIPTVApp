package com.kraftplay.openiptv.auto;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.kraftplay.openiptv.ui.I18nKt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


public final class OpenSmartLauncherActivity extends Activity {

    private static final String PREFS_NAME = "iptv_prefs";
    private static final String KEY_PINNED = "opensmart_pinned_apps";

    private static final class AppEntry {
        final String label;
        final String packageName;
        final String activityName;
        final Drawable icon;
        boolean pinned;

        AppEntry(String label, String packageName, String activityName, Drawable icon, boolean pinned) {
            this.label = label;
            this.packageName = packageName;
            this.activityName = activityName;
            this.icon = icon;
            this.pinned = pinned;
        }
    }

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> filteredApps = new ArrayList<>();
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private AppGridAdapter adapter;
    private String currentQuery = "";
    private int targetDisplayId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        targetDisplayId = resolveDisplayId(getIntent());
        setContentView(buildUi());
        loadApps();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        targetDisplayId = resolveDisplayId(intent);
    }

    @Override
    protected void onDestroy() {
        loader.shutdownNow();
        super.onDestroy();
    }

    private int resolveDisplayId(Intent intent) {
        if (intent != null) {
            int extraId = intent.getIntExtra("opensmart_display_id", 0);
            if (extraId > 0) return extraId;
        }
        if (getDisplay() != null) {
            return getDisplay().getDisplayId();
        }
        return 0;
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        int pad = dp(16);
        root.setPadding(pad, dp(12), pad, pad);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(12));

        TextView title = new TextView(this);
        title.setText("OpenSmart");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setPadding(dp(4), 0, dp(16), 0);
        header.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        EditText search = new EditText(this);
        search.setHint(I18nKt.tr("Поиск приложения…"));
        search.setHintTextColor(Color.parseColor("#8B949E"));
        search.setTextColor(Color.WHITE);
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(Color.parseColor("#161B22"));
        searchBg.setCornerRadius(dp(12));
        searchBg.setStroke(dp(1), Color.parseColor("#30363D"));
        search.setBackground(searchBg);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                currentQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                applyFilter();
            }
        });
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        header.addView(search, searchLp);

        root.addView(header);

        GridView grid = new GridView(this);
        grid.setColumnWidth(dp(124));
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setHorizontalSpacing(dp(12));
        grid.setVerticalSpacing(dp(12));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setClipToPadding(false);

        adapter = new AppGridAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < filteredApps.size()) {
                launchApp(filteredApps.get(position));
            }
        });
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < filteredApps.size()) {
                togglePin(filteredApps.get(position));
                return true;
            }
            return false;
        });

        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));
        return root;
    }

    private void loadApps() {
        loader.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(query, 0);
            Set<String> pinned = getPinnedSet();

            List<AppEntry> items = new ArrayList<>();
            for (ResolveInfo info : resolved) {
                if (info.activityInfo == null) continue;
                String pkg = info.activityInfo.packageName;
                String act = info.activityInfo.name;
                if (OpenSmartLauncherActivity.class.getName().equals(act)) continue;
                CharSequence labelCs = info.loadLabel(pm);
                String label = labelCs != null ? labelCs.toString() : pkg;
                Drawable icon = info.loadIcon(pm);
                items.add(new AppEntry(label, pkg, act, icon, pinned.contains(pkg)));
            }

            Collections.sort(items, (a, b) -> {
                if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
                return a.label.compareToIgnoreCase(b.label);
            });

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                allApps.clear();
                allApps.addAll(items);
                applyFilter();
            });
        });
    }

    private void applyFilter() {
        filteredApps.clear();
        for (AppEntry entry : allApps) {
            if (currentQuery.isEmpty()
                    || entry.label.toLowerCase(Locale.ROOT).contains(currentQuery)
                    || entry.packageName.toLowerCase(Locale.ROOT).contains(currentQuery)) {
                filteredApps.add(entry);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void togglePin(AppEntry entry) {
        entry.pinned = !entry.pinned;
        Set<String> pinned = new HashSet<>(getPinnedSet());
        if (entry.pinned) pinned.add(entry.packageName);
        else pinned.remove(entry.packageName);
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_PINNED, pinned)
                .apply();
        Collections.sort(allApps, (a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return a.label.compareToIgnoreCase(b.label);
        });
        applyFilter();
        Toast.makeText(
                this,
                entry.pinned ? I18nKt.tr("Закреплено: {0}", entry.label) : I18nKt.tr("Откреплено: {0}", entry.label),
                Toast.LENGTH_SHORT
        ).show();
    }

    private Set<String> getPinnedSet() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(KEY_PINNED, null);
        return saved != null ? new HashSet<>(saved) : Collections.emptySet();
    }

    private void launchApp(AppEntry entry) {
        ComponentName cn = new ComponentName(entry.packageName, entry.activityName);
        int displayId = targetDisplayId > 0 ? targetDisplayId : (getDisplay() != null ? getDisplay().getDisplayId() : 0);

        Intent intent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && displayId > 0) {
                ActivityOptions opts = ActivityOptions.makeBasic().setLaunchDisplayId(displayId);
                startActivity(intent, opts.toBundle());
                return;
            }
            startActivity(intent);
        } catch (Throwable err) {
            if (displayId > 0) {
                new Thread(() -> {
                    boolean ok = OpenSmartRootBackend.launchComponentViaRoot(displayId, cn.flattenToString());
                    if (!ok) {
                        runOnUiThread(() -> Toast.makeText(
                                OpenSmartLauncherActivity.this,
                                I18nKt.tr("Не удалось запустить {0}", entry.label),
                                Toast.LENGTH_SHORT
                        ).show());
                    }
                }, "OpenSmartLaunch").start();
            } else {
                Toast.makeText(this, I18nKt.tr("Не удалось запустить {0}", entry.label), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private final class AppGridAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredApps.size(); }
        @Override public Object getItem(int position) { return filteredApps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout card;
            ImageView iconView;
            TextView labelView;

            if (convertView instanceof LinearLayout existing) {
                card = existing;
                iconView = (ImageView) existing.getChildAt(0);
                labelView = (TextView) existing.getChildAt(1);
            } else {
                card = new LinearLayout(OpenSmartLauncherActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setGravity(Gravity.CENTER);
                int p = dp(10);
                card.setPadding(p, p, p, p);

                iconView = new ImageView(OpenSmartLauncherActivity.this);
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                card.addView(iconView, new LinearLayout.LayoutParams(dp(56), dp(56)));

                labelView = new TextView(OpenSmartLauncherActivity.this);
                labelView.setTextColor(Color.WHITE);
                labelView.setTextSize(13);
                labelView.setGravity(Gravity.CENTER);
                labelView.setMaxLines(2);
                labelView.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                lp.topMargin = dp(8);
                card.addView(labelView, lp);
            }

            AppEntry entry = filteredApps.get(position);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(entry.pinned ? Color.parseColor("#1F2937") : Color.parseColor("#161B22"));
            bg.setCornerRadius(dp(14));
            bg.setStroke(dp(1), entry.pinned ? Color.parseColor("#3B82F6") : Color.parseColor("#21262D"));
            card.setBackground(bg);

            iconView.setImageDrawable(entry.icon);
            labelView.setText(entry.pinned ? "★ " + entry.label : entry.label);
            return card;
        }
    }
}
