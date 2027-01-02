package com.kraftplay.openiptv.lsposed;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.ResultReceiver;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;


final class RailLayout {
    private static final String HANDLE = "com.kraftplay.openiptv.RAIL_HANDLE";
    private final WeakHashMap<FrameLayout, Boolean> panels = new WeakHashMap<>();
    private final Set<View> hiddenControls = Collections.newSetFromMap(new WeakHashMap<>());
    private ResultReceiver toggle;
    private boolean collapsed;

    private final String rail;

    RailLayout(String rail) {
        this.rail = rail;
    }

    void panel(FrameLayout root, boolean vertical) {
        if (panels.put(root, vertical) == null) {
            root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                int old = vertical ? or - ol : ob - ot;
                int size = vertical ? r - l : b - t;
                int grip = dp(root, 20);
                if (old > 0 && old <= grip && size > grip) {
                    root.post(() -> {
                        View controls = named(root, rail);
                        if (controls != null) {
                            controls.requestLayout();
                            controls.invalidate();
                        }
                    });
                }
            });
        }
        drawPanel(root, vertical);
    }

    void update(ResultReceiver receiver, boolean hide) {
        boolean changed = (toggle == null) != (receiver == null) || collapsed != (receiver != null && hide);
        toggle = receiver;
        collapsed = receiver != null && hide;
        if (!changed) return;
        for (Map.Entry<FrameLayout, Boolean> entry : panels.entrySet()) {
            FrameLayout root = entry.getKey();
            if (root != null) {
                drawPanel(root, Boolean.TRUE.equals(entry.getValue()));
            }
        }
    }

    private void drawPanel(FrameLayout root, boolean vertical) {
        View controls = named(root, rail);
        if (controls == null || controls == root) return;
        TextView grip = root.findViewWithTag(HANDLE);
        if (collapsed) {
            if (controls.getVisibility() == View.VISIBLE) {
                hiddenControls.add(controls);
                controls.setVisibility(View.INVISIBLE);
            }
        } else if (hiddenControls.remove(controls) && controls.getVisibility() == View.INVISIBLE) {
            controls.setVisibility(View.VISIBLE);
        }
        if (toggle == null) {
            if (grip != null) root.removeView(grip);
            return;
        }
        if (grip == null) {
            grip = new TextView(root.getContext());
            grip.setTag(HANDLE);
            grip.setFocusable(true);
            grip.setAlpha(0.5f);
            grip.setGravity(Gravity.CENTER);
            grip.setTextSize(15);
            grip.setTextColor(Color.WHITE);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xff30445a);
            bg.setCornerRadius(dp(root, 9));
            grip.setBackground(bg);
            grip.setOnClickListener(v -> {
                if (toggle != null) toggle.send(collapsed ? 0 : 1, null);
            });
            root.addView(grip);
        }
        int thickness = dp(root, 20), length = dp(root, collapsed ? 56 : 32);
        boolean ru = Locale.getDefault().getLanguage().equals("ru");
        grip.setContentDescription(collapsed
                ? (ru ? "Показать панель AA" : "Show AA bar")
                : (ru ? "Скрыть панель AA" : "Collapse AA bar"));
        grip.setText(collapsed ? "+" : "\u2212");
        grip.setLayoutParams(new FrameLayout.LayoutParams(
                vertical ? thickness : length,
                vertical ? length : thickness,
                collapsed ? Gravity.CENTER : Gravity.BOTTOM | Gravity.END
        ));
    }

    private static int dp(View v, int value) {
        return Math.round(v.getResources().getDisplayMetrics().density * value);
    }

    private static View named(View root, String name) {
        int id = root.getResources().getIdentifier(name, "id", root.getContext().getPackageName());
        return id == 0 ? null : root.findViewById(id);
    }
}
