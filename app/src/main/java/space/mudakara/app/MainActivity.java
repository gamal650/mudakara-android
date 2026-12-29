package space.mudakara.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;


public class MainActivity extends android.app.Activity {

    private static final String SITE = "https://mudakara-9ah.pages.dev/";
    private WebView web;
    private Button blockBtn;
    private TextView status;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int REQ_FILE = 1001;
    private static final int REQ_MIC = 1002;

    private final String BRIDGE_JS =
        "(function(){if(window.__mkHook)return;window.__mkHook=1;" +
        "function st(){var o={running:false,endAt:0,left:0};try{" +
        "var raw=localStorage.getItem('mk.live.v1');" +
        "if(raw){var s=JSON.parse(raw);var len=(+s.len||0)*60000;var start=+s.startedAt||0;" +
        "var end=start+len;var now=Date.now();" +
        "if(!s.paused&&end>now){o.running=true;o.endAt=end;o.left=end-now;}}}" +
        "catch(e){}return o;}" +
        "function tick(){try{if(window.MudakaraNative)window.MudakaraNative.report(JSON.stringify(st()));}catch(e){}}" +
        "tick();setInterval(tick,3000);document.addEventListener('visibilitychange',tick);" +
        "window.addEventListener('focus',tick);})();";

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#080B11"));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " MudakaraApp/1.0");
        web.setBackgroundColor(Color.parseColor("#080B11"));
        web.addJavascriptInterface(new NativeBridge(), "MudakaraNative");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript(BRIDGE_JS, null);
                refreshState();
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r != null && r.isForMainFrame()) {
                    Toast.makeText(MainActivity.this, "مفيش نت — جرّب تاني", Toast.LENGTH_LONG).show();
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        boolean mic = false;
                        for (String r : request.getResources()) {
                            if (r.equals(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) mic = true;
                        }
                        if (mic && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                                == PackageManager.PERMISSION_GRANTED) {
                            request.grant(request.getResources());
                        } else {
                            if (mic) requestMicPermission();
                            request.deny();
                        }
                    }
                });
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb,
                                                      FileChooserParams params) {
                filePathCallback = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (Throwable t) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });
        web.loadUrl(SITE);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        blp.setMargins(dp(10), 0, dp(10), dp(12));
        root.addView(buildBar(), blp);
        setContentView(root);
    }

    private View buildBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#E6111722"));
        bg.setCornerRadius(dp(22));
        bar.setBackground(bg);

        blockBtn = pill("قفل التطبيقات", "#39D98A", "#08120C");
        blockBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBlockButton(); }
        });
        bar.addView(blockBtn, new LinearLayout.LayoutParams(0, dp(46), 1.2f));

        Button apps = pill("اختار التطبيقات", "#1B2330", "#EDF2F7");
        apps.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AppPickerActivity.class));
            }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        alp.setMarginStart(dp(8));
        bar.addView(apps, alp);

        Button perm = pill("إذن القفل", "#1B2330", "#EDF2F7");
        perm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openAccessibilitySettings(); }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(46), 0.8f);
        plp.setMarginStart(dp(8));
        bar.addView(perm, plp);

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        status.setTextColor(Color.parseColor("#8A97A8"));
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(6), 0, 0);
        status.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openBatterySettings(); }
        });
        wrap.addView(status, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private Button pill(String text, String bgColor, String fgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(Color.parseColor(fgColor));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(bgColor));
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        b.setPadding(dp(6), 0, dp(6), 0);
        return b;
    }

    private void onBlockButton() {
        if (!isAccessibilityOn()) {
            new AlertDialog.Builder(this)
                    .setTitle("محتاج إذن القفل")
                    .setMessage("شغّل «قفل تطبيقات مذاكرة» من إعدادات الوصول، وبعدها القفل هيشتغل.")
                    .setPositiveButton("افتح الإعدادات", (d, w) -> openAccessibilitySettings())
                    .setNegativeButton("بعدين", null)
                    .show();
            return;
        }
        if (BlockConfig.needsSetup(this)) {
            Toast.makeText(this, "اختار التطبيقات اللي تتقفل الأول", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, AppPickerActivity.class));
            return;
        }
        long now = System.currentTimeMillis();
        if (BlockConfig.manualEnd(this) > now) {
            BlockConfig.stopManual(this);
            Toast.makeText(this, "القفل اليدوي اتوقف", Toast.LENGTH_SHORT).show();
        } else {
            BlockConfig.startManual(this, now + 60L * 60L * 1000L);
            Toast.makeText(this, "القفل شغال لمدة ساعة", Toast.LENGTH_SHORT).show();
        }
        refreshState();
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Toast.makeText(this, "اختار «قفل تطبيقات مذاكرة» وشغّله", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "افتح إعدادات الوصول يدوي", Toast.LENGTH_LONG).show();
        }
    }

    private void openBatterySettings() {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            i.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Throwable ignored) { }
        }
    }

    private boolean batteryExempt() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) { return true; }
    }

    private boolean isAccessibilityOn() {
        try {
            String want = getPackageName() + "/" + GuardAccessibilityService.class.getName();
            String on = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return on != null && on.contains(want);
        } catch (Throwable t) { return false; }
    }

    private void requestMicPermission() {
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        }
    }

    private void refreshState() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                long now = System.currentTimeMillis();
                boolean manual = BlockConfig.manualEnd(MainActivity.this) > now;
                boolean active = BlockConfig.blockingActive(MainActivity.this);
                blockBtn.setText(manual ? "إيقاف القفل" : "قفل التطبيقات");
                String st;
                if (!isAccessibilityOn()) st = "إذن القفل مش متشغّل";
                else if (BlockConfig.needsSetup(MainActivity.this)) st = "مفيش تطبيقات مختارة";
                else if (active) st = "القفل شغال دلوقتي";
                else if (BlockConfig.autoMode(MainActivity.this)) st = "هيقفل لوحده مع جلسة المذاكرة";
                else st = "القفل متوقف";
                if (!batteryExempt()) st = st + " · دوس هنا تمنع النظام يوقفه";
                status.setText(st);
            }
        });
    }

    private void onSessionReport(boolean running, long endAt) {
        BlockConfig.setSession(this, running, endAt);
        refreshState();
    }

    public class NativeBridge {
        @JavascriptInterface
        public void report(String json) {
            try {
                JSONObject o = new JSONObject(json == null ? "{}" : json);
                final boolean running = o.optBoolean("running", false);
                final long endAt = o.optLong("endAt", 0L);
                runOnUiThread(new Runnable() {
                    @Override public void run() { onSessionReport(running, endAt); }
                });
            } catch (Throwable ignored) { }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshState();
        if (web != null) web.evaluateJavascript(BRIDGE_JS, null);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_FILE) {
            if (filePathCallback != null) {
                Uri[] out = null;
                if (res == RESULT_OK && data != null && data.getData() != null) {
                    out = new Uri[]{data.getData()};
                }
                filePathCallback.onReceiveValue(out);
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(req, res, data);
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}
