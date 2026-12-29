package space.mudakara.app;

import android.accessibilityservice.AccessibilityService;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Watches which app is in front and covers the ones the user chose while a
 * study session (or a manual block) is running. The cover is a real
 * accessibility overlay: the app behind it cannot be used until the block
 * ends or the user takes the emergency stop.
 */
public class GuardAccessibilityService extends AccessibilityService {

    private WindowManager wm;
    private View overlay;
    private String overlayPkg;
    private TextView remainingView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private UsageStatsManager usm;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            try {
                String pkg = foregroundPackage();
                if (pkg != null) evaluate(pkg);
            } catch (Throwable ignored) { }
            handler.postDelayed(this, 2000);
        }
    };

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        handler.removeCallbacks(poll);
        handler.postDelayed(poll, 1200);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;
        CharSequence p = event.getPackageName();
        if (p == null) return;
        evaluate(p.toString());
    }

    @Override public void onInterrupt() { hide(); }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        hide();
        super.onDestroy();
    }

    private void evaluate(String pkg) {
        if (pkg == null) return;
        boolean own = pkg.equals(getPackageName());
        boolean systemish = pkg.equals("com.android.systemui") || pkg.contains("launcher");
        if (own || systemish) { hide(); return; }

        boolean should = BlockConfig.blockingActive(this) && BlockConfig.blocked(this).contains(pkg);
        if (should) show(pkg); else hide();
    }

    private String foregroundPackage() {
        if (usm == null) return null;
        long now = System.currentTimeMillis();
        UsageEvents ev = usm.queryEvents(now - 6000L, now);
        if (ev == null) return null;
        UsageEvents.Event e = new UsageEvents.Event();
        String last = null;
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            int t = e.getEventType();
            if (t == UsageEvents.Event.ACTIVITY_RESUMED || t == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                last = e.getPackageName();
            }
        }
        return last;
    }

    private void show(String pkg) {
        try {
            if (overlay != null && pkg.equals(overlayPkg)) { updateRemaining(); return; }
            hide();
            overlayPkg = pkg;
            overlay = buildOverlay(pkg);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            wm.addView(overlay, lp);
        } catch (Throwable t) {
            // the overlay could not be drawn: send the user home instead
            overlay = null;
            overlayPkg = null;
            try { performGlobalAction(GLOBAL_ACTION_HOME); } catch (Throwable ignored) { }
        }
    }

    private void hide() {
        if (overlay != null && wm != null) {
            try { wm.removeView(overlay); } catch (Throwable ignored) { }
        }
        overlay = null;
        overlayPkg = null;
        remainingView = null;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private View buildOverlay(String pkg) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#F2080B11"));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        int pad = dp(28);
        box.setPadding(pad, pad, pad, pad);

        TextView icon = new TextView(this);
        icon.setText("⏳");
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        icon.setGravity(Gravity.CENTER);
        box.addView(icon);

        TextView title = new TextView(this);
        title.setText("وقت المذاكرة");
        title.setTextColor(Color.parseColor("#EDF2F7"));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(10), 0, 0);
        box.addView(title);

        remainingView = new TextView(this);
        remainingView.setTextColor(Color.parseColor("#39D98A"));
        remainingView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        remainingView.setGravity(Gravity.CENTER);
        remainingView.setPadding(0, dp(8), 0, 0);
        box.addView(remainingView);

        TextView sub = new TextView(this);
        sub.setText(appLabel(pkg) + " مقفول لحد ما الجلسة تخلص");
        sub.setTextColor(Color.parseColor("#8A97A8"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, 0);
        box.addView(sub);

        Button back = new Button(this);
        back.setText("ارجع لمذاكرة");
        back.setAllCaps(false);
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        back.setTextColor(Color.parseColor("#08120C"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#39D98A"));
        bg.setCornerRadius(dp(18));
        back.setBackground(bg);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(220), dp(52));
        blp.topMargin = dp(28);
        back.setLayoutParams(blp);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(GuardAccessibilityService.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                try { startActivity(i); } catch (Throwable ignored) { }
            }
        });
        box.addView(back);

        TextView stop = new TextView(this);
        stop.setText("إيقاف طارئ (اضغط مطوّل ٣ ثواني)");
        stop.setTextColor(Color.parseColor("#8A97A8"));
        stop.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        stop.setGravity(Gravity.CENTER);
        stop.setPadding(dp(10), dp(26), dp(10), dp(10));
        stop.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                BlockConfig.snooze(GuardAccessibilityService.this, 10 * 60 * 1000L);
                hide();
                Toast.makeText(GuardAccessibilityService.this,
                        "اتوقف القفل ١٠ دقايق", Toast.LENGTH_LONG).show();
                return true;
            }
        });
        box.addView(stop);

        root.addView(box, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        updateRemaining();
        return root;
    }

    private void updateRemaining() {
        if (remainingView == null) return;
        long end = BlockConfig.activeUntil(this);
        if (end <= 0) { remainingView.setText(""); return; }
        long left = end - System.currentTimeMillis();
        long mins = Math.max(1L, Math.round(left / 60000.0));
        remainingView.setText("فاضل " + mins + " دقيقة");
    }

    private String appLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Throwable t) { return "التطبيق"; }
    }
}
