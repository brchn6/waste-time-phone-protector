package com.wastetimeprotector;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The screens drawn over Brave: pause, lock, Shorts block, and the small
 * pill (time left, or the grace countdown). All are
 * TYPE_ACCESSIBILITY_OVERLAY (no permission needed) and never take focus, so
 * Brave stays the active window underneath.
 */
final class Overlays {
    static final int PAUSE_COUNTDOWN_S = 10;
    static final int WARN_SECONDS = 180;

    private static final int BG = 0xF2121212;
    private static final int FG = 0xFFFFFFFF;
    private static final int MUTED = 0xFFB0B0B0;
    private static final int RED = 0xFFC62828;
    private static final int OK = 0xFF2E7D32;
    private static final int BLUE = 0xFF1565C0;
    private static final int WARN = 0xFFF9A825;

    enum Mode { NONE, PAUSE, LOCK, BLOCKED }

    private final AccessibilityService svc;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View full;
    private Mode mode = Mode.NONE;
    private Zone fullZone;
    private TextView pill;

    Overlays(AccessibilityService svc) {
        this.svc = svc;
        this.wm = (WindowManager) svc.getSystemService(Context.WINDOW_SERVICE);
    }

    Mode mode() { return mode; }

    void showPause(Zone zone, int remainingMin, Runnable onPass,
                   Consumer<Situation> onSituation, Runnable onBored) {
        if (mode == Mode.PAUSE && fullZone == zone) return;
        hidePill();
        LinearLayout box = column();
        box.addView(text("Why are you here?", 28, FG));
        box.addView(text(remainingMin + " minutes of " + zone.label + " left today", 16, MUTED));
        TextView wait = text("Wait " + PAUSE_COUNTDOWN_S, 18, WARN);
        box.addView(wait);
        // Everything that opens the site waits; only "Just bored" works at once.
        List<Button> locked = new ArrayList<>();
        box.addView(situationRow(onSituation, locked));
        for (String reason : zone.reasons) {
            Button b = button(reason, OK);
            b.setOnClickListener(v -> { hideFull(); onPass.run(); });
            box.addView(b);
            locked.add(b);
        }
        Button bored = button("Just bored", RED);
        box.addView(bored);
        bored.setOnClickListener(v -> { hideFull(); onBored.run(); });
        for (Button b : locked) { b.setEnabled(false); b.setAlpha(0.4f); }
        showFull(box, Mode.PAUSE, zone);
        final int[] left = {PAUSE_COUNTDOWN_S};
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (mode != Mode.PAUSE) return;
                left[0]--;
                if (left[0] > 0) {
                    wait.setText("Wait " + left[0]);
                    handler.postDelayed(this, 1000);
                } else {
                    wait.setText("Pick your reason");
                    for (Button b : locked) { b.setEnabled(true); b.setAlpha(1f); }
                }
            }
        }, 1000);
    }

    /** One row of buttons, each opening a session of its own few minutes; also added to {@code locked}. */
    private LinearLayout situationRow(Consumer<Situation> onSituation, List<Button> locked) {
        LinearLayout row = new LinearLayout(svc);
        for (Situation s : Situation.values()) {
            Button b = button(s.emoji + "\n" + s.label + "\n" + s.minutes + " min", BLUE);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            b.setPadding(dp(4), dp(8), dp(4), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(4), dp(12), dp(4), dp(4));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> { hideFull(); onSituation.accept(s); });
            row.addView(b);
            locked.add(b);
        }
        return row;
    }

    void showLock(Zone zone, Runnable onLeave) {
        if (mode == Mode.LOCK && fullZone == zone) return;
        hidePill();
        LinearLayout box = column();
        box.addView(text(zone.label + " is locked until tomorrow", 26, FG));
        Button leave = button("Leave", RED);
        leave.setOnClickListener(v -> { hideFull(); onLeave.run(); });
        box.addView(leave);
        showFull(box, Mode.LOCK, zone);
    }

    /** A page that could not be left with Back: Shorts or Reels. */
    void showBlocked(String what, Zone zone, Runnable onLeave) {
        if (mode == Mode.BLOCKED && fullZone == zone) return;
        hidePill();
        LinearLayout box = column();
        box.addView(text(what + " are blocked", 26, FG));
        Button leave = button("Leave", RED);
        leave.setOnClickListener(v -> { hideFull(); onLeave.run(); });
        box.addView(leave);
        showFull(box, Mode.BLOCKED, zone);
    }

    void showPill(Zone zone, int remainingSeconds) {
        String left = remainingSeconds >= 60 ? (remainingSeconds / 60) + "m" : remainingSeconds + "s";
        setPill(zone.pillTag + left, remainingSeconds <= WARN_SECONDS ? RED : 0xCC333333, FG);
    }

    /** Countdown of the grace before the pause or the lock covers the page. */
    void showGrace(int secondsLeft, boolean locked) {
        setPill((locked ? "Lock in " : "Pause in ") + secondsLeft + "s", WARN, 0xFF000000);
    }

    private void setPill(String label, int bgColor, int textColor) {
        hideFull();
        if (pill == null) {
            pill = new TextView(svc);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            pill.setPadding(dp(10), dp(4), dp(10), dp(4));
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.END;
            p.x = dp(12);
            p.y = dp(96);
            wm.addView(pill, p);
        }
        pill.setText(label);
        pill.setTextColor(textColor);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(bgColor);
        pill.setBackground(bg);
    }

    void hideAll() {
        hideFull();
        hidePill();
    }

    private void hidePill() {
        if (pill != null) { wm.removeView(pill); pill = null; }
    }

    private void hideFull() {
        if (full != null) { wm.removeView(full); full = null; }
        mode = Mode.NONE;
        fullZone = null;
    }

    private void showFull(View content, Mode m, Zone zone) {
        hideFull();
        FrameLayout frame = new FrameLayout(svc);
        frame.setBackgroundColor(BG);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        // Scrolls when the screen is too short for the buttons (landscape).
        ScrollView scroll = new ScrollView(svc);
        scroll.addView(content);
        frame.addView(scroll, lp);
        // Swallow touches so nothing reaches the page underneath.
        frame.setClickable(true);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        wm.addView(frame, p);
        full = frame;
        mode = m;
        fullZone = zone;
    }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(svc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(32), dp(32), dp(32), dp(32));
        return box;
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(svc);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private Button button(String s, int color) {
        Button b = new Button(svc);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(FG);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        bg.setColor(color);
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * svc.getResources().getDisplayMetrics().density);
    }
}
