package com.wastetimeprotector;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Settings: protection status, then one tab per zone (YouTube, Facebook,
 * Marketplace) with today's minutes, the daily limit and a 7-day history.
 * Lowering a limit applies now; raising it applies from tomorrow.
 */
public class MainActivity extends Activity {
    private static final int GREEN = 0xFF2E7D32;
    private static final int RED = 0xFFC62828;
    private static final int AMBER = 0xFFF9A825;
    private static final int GRAY = 0xFF757575;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Budgets budgets;
    private Zone zone = Zone.YOUTUBE;
    private ScrollView scroll;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 5000);
        }
    };

    @Override
    protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) getActionBar().hide();
    }

    @Override
    protected void onResume() {
        super.onResume();
        budgets = new Budgets(new PrefsStore(this));
        handler.post(refresh);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    private void render() {
        LocalDate today = LocalDate.now();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(32), dp(24), dp(24));

        root.addView(text("Waste Time Protector", 26, 0));

        boolean on = GuardService.instance != null;
        root.addView(chip(on ? "Protection ON" : "Protection OFF", on ? GREEN : RED));
        if (!on) {
            root.addView(text("Turn it on: Settings -> Accessibility -> Installed apps -> Waste Time Protector.", 14, 0));
            Button open = new Button(this);
            open.setText("Open accessibility settings");
            open.setAllCaps(false);
            open.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            root.addView(open);
        }

        // One tab per zone: the colour is its state, a faded tab is not the one shown below.
        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(0, dp(12), 0, 0);
        for (Zone z : Zone.values()) {
            Budget b = budgets.get(z);
            TextView tab = chip(z.label + "\n" + (b.usedSeconds(today) / 60) + " / " + b.limitMinutes(today) + " min",
                    b.isLocked(today) ? RED : GREEN);
            tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tab.setGravity(Gravity.CENTER);
            tab.setAlpha(z == zone ? 1f : 0.45f);
            tab.setOnClickListener(v -> { zone = z; render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(dp(6));
            tabs.addView(tab, lp);
        }
        root.addView(tabs);

        // Today
        Budget budget = budgets.get(zone);
        int used = budget.usedSeconds(today);
        int limit = budget.limitMinutes(today);
        boolean locked = budget.isLocked(today);
        root.addView(header(zone.label + " today"));
        root.addView(text((used / 60) + " of " + limit + " min used", 34, 0));
        root.addView(progress(used, limit * 60, locked));
        if (locked) root.addView(chip(zone.label + " locked until tomorrow", RED));
        else root.addView(text((limit - used / 60) + " min left", 15, 0));

        // Limit
        root.addView(header(zone.label + " daily limit"));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button minus = new Button(this);
        minus.setText("-");
        Button plus = new Button(this);
        plus.setText("+");
        Integer pending = budget.pendingLimit();
        int shown = pending != null ? pending : limit;
        TextView value = text(" " + shown + " min ", 22, 0);
        minus.setOnClickListener(v -> { budget.requestLimit(shown - step(shown, false), LocalDate.now()); render(); });
        plus.setOnClickListener(v -> {
            int next = shown + step(shown, true);
            if (Challenge.needed(zone, next)) runChallenge(budget, next, Challenge.make(new Random()), 0);
            else { budget.requestLimit(next, LocalDate.now()); render(); }
        });
        row.addView(minus);
        row.addView(value);
        row.addView(plus);
        root.addView(row);
        if (pending != null) root.addView(chip("From tomorrow: " + pending + " min (today stays " + limit + ")", AMBER));
        root.addView(text("Lowering applies now. Raising applies from tomorrow."
                + (zone.puzzle ? " Above " + zone.defaultLimitMin + " min each step costs 3 solved problems."
                               : " No puzzle for " + zone.label + "."), 13, GRAY));

        // History
        root.addView(header(zone.label + ", last 7 days"));
        int[] days = budget.lastDaysMinutes(today, 7);
        int max = Math.max(1, limit);
        for (int d : days) max = Math.max(max, d);
        for (int i = 0; i < days.length; i++) {
            LocalDate day = today.minusDays(days.length - 1 - i);
            String name = i == days.length - 1 ? "Today"
                    : day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            root.addView(historyRow(name, days[i], max, days[i] >= limit));
        }

        root.addView(header("Privacy"));
        root.addView(text("No internet permission. Only minutes per day are stored; no addresses, no titles.", 13, GRAY));

        // Keep the scroll position across refreshes, and never jump to a focused button.
        int y = scroll == null ? 0 : scroll.getScrollY();
        root.setFocusableInTouchMode(true);
        root.setDescendantFocusability(LinearLayout.FOCUS_BEFORE_DESCENDANTS);
        scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        root.requestFocus();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    /** 1-minute steps up to 10, then 5-minute steps. */
    private static int step(int current, boolean up) {
        return (up ? current >= 10 : current > 10) ? 5 : 1;
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (color != 0) t.setTextColor(color);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private TextView header(String s) {
        TextView t = text(s, 13, GRAY);
        t.setAllCaps(true);
        t.setPadding(0, dp(20), 0, dp(4));
        return t;
    }

    private TextView chip(String s, int color) {
        TextView t = text(s, 14, 0xFFFFFFFF);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(color);
        t.setBackground(bg);
        t.setPadding(dp(12), dp(4), dp(12), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private View progress(int value, int max, boolean full) {
        LinearLayout track = new LinearLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(5));
        bg.setColor(0x33888888);
        track.setBackground(bg);
        View fill = new View(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setCornerRadius(dp(5));
        fg.setColor(full ? RED : GREEN);
        fill.setBackground(fg);
        float frac = max == 0 ? 1f : Math.min(1f, value / (float) max);
        track.setWeightSum(1f);
        track.addView(fill, new LinearLayout.LayoutParams(0, dp(10), frac));
        track.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(10)));
        return track;
    }

    private View historyRow(String name, int minutes, int max, boolean over) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text(name, 14, 0);
        row.addView(label, new LinearLayout.LayoutParams(dp(60), LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout barBox = new LinearLayout(this);
        barBox.setWeightSum(1f);
        View bar = new View(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setCornerRadius(dp(4));
        fg.setColor(over ? RED : GREEN);
        bar.setBackground(fg);
        barBox.addView(bar, new LinearLayout.LayoutParams(0, dp(12), Math.max(0.01f, minutes / (float) max)));
        row.addView(barBox, new LinearLayout.LayoutParams(0, dp(12), 1f));
        row.addView(text("  " + minutes + "m", 14, 0));
        return row;
    }

    /**
     * Above a zone's default, each +5 step costs three solved problems in a
     * row (zones with a puzzle only). A wrong answer starts over with a fresh
     * set. The raise still applies from tomorrow, so today's lock never opens.
     */
    private void runChallenge(Budget budget, int target, List<Challenge.Problem> set, int index) {
        if (index == set.size()) {
            budget.requestLimit(target, LocalDate.now());
            render();
            return;
        }
        Challenge.Problem p = set.get(index);
        EditText answer = new EditText(this);
        answer.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        answer.setHint("Answer");
        new AlertDialog.Builder(this)
                .setTitle("Earn " + target + " min (" + (index + 1) + " of " + set.size() + ")")
                .setMessage(p.question)
                .setView(answer)
                .setCancelable(false)
                .setNegativeButton("Give up", null)
                .setPositiveButton("Check", (d, w) -> {
                    if (p.check(answer.getText().toString())) {
                        runChallenge(budget, target, set, index + 1);
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("Wrong")
                                .setMessage("The answer was " + p.answer + ". New problems, from the start.")
                                .setPositiveButton("Try again", (d2, w2) ->
                                        runChallenge(budget, target, Challenge.make(new Random()), 0))
                                .setNegativeButton("Give up", null)
                                .show();
                    }
                })
                .show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
