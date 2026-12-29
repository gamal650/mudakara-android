package space.mudakara.app;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import androidx.appcompat.app.AppCompatActivity;

/** Pick the apps that get covered while a study session runs. */
public class AppPickerActivity extends AppCompatActivity {

    private static class AppRow {
        String pkg;
        String label;
    }

    private final List<AppRow> all = new ArrayList<>();
    private final Set<String> chosen = new HashSet<>();
    private LinearLayout list;
    private String query = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chosen.addAll(BlockConfig.blocked(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#080B11"));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("اختار التطبيقات اللي تتقفل وقت المذاكرة");
        title.setTextColor(Color.parseColor("#EDF2F7"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setGravity(Gravity.CENTER);
        title.setPadding(dp(16), dp(18), dp(16), dp(10));
        root.addView(title);

        EditText search = new EditText(this);
        search.setHint("دوّر على تطبيق");
        search.setHintTextColor(Color.parseColor("#8A97A8"));
        search.setTextColor(Color.parseColor("#EDF2F7"));
        search.setSingleLine(true);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setColor(Color.parseColor("#111722"));
        sbg.setCornerRadius(dp(14));
        search.setBackground(sbg);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(16), 0, dp(16), dp(8));
        root.addView(search, slp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) {
                query = e.toString().trim();
                render();
            }
        });

        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), 0, dp(12), dp(12));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView hint = new TextView(this);
        hint.setText("القفل بيشتغل مع جلسة المذاكرة على مذاكرة، أو لما تدوس «قفل التطبيقات» في الشاشة الرئيسية.");
        hint.setTextColor(Color.parseColor("#8A97A8"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setPadding(dp(16), dp(10), dp(16), dp(14));
        root.addView(hint);

        setContentView(root);
        loadApps();
        render();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> acts = pm.queryIntentActivities(main, 0);
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : acts) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            if (seen.contains(pkg)) continue;
            seen.add(pkg);
            AppRow r = new AppRow();
            r.pkg = pkg;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                r.label = pm.getApplicationLabel(ai).toString();
            } catch (Throwable t) {
                r.label = pkg;
            }
            all.add(r);
        }
        Collections.sort(all, new Comparator<AppRow>() {
            @Override public int compare(AppRow a, AppRow b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    private void render() {
        if (list == null) return;
        list.removeAllViews();
        String q = query.toLowerCase();
        int shown = 0;
        for (final AppRow r : all) {
            if (!q.isEmpty() && !r.label.toLowerCase().contains(q) && !r.pkg.contains(q)) continue;
            shown++;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(6), dp(10), dp(6));
            GradientDrawable rbg = new GradientDrawable();
            rbg.setColor(Color.parseColor("#111722"));
            rbg.setCornerRadius(dp(14));
            row.setBackground(rbg);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(6);
            row.setLayoutParams(rlp);

            final CheckBox cb = new CheckBox(this);
            cb.setChecked(chosen.contains(r.pkg));
            cb.setText(r.label);
            cb.setTextColor(Color.parseColor("#EDF2F7"));
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(
                    Color.parseColor("#39D98A")));
            cb.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (cb.isChecked()) chosen.add(r.pkg); else chosen.remove(r.pkg);
                    BlockConfig.setBlocked(AppPickerActivity.this, chosen);
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(cb, clp);

            try {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(getPackageManager().getApplicationIcon(r.pkg));
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(32), dp(32));
                row.addView(icon, ilp);
            } catch (Throwable ignored) { }

            list.addView(row);
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText("مفيش نتايج");
            empty.setTextColor(Color.parseColor("#8A97A8"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(24), 0, 0);
            list.addView(empty);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        BlockConfig.setBlocked(this, chosen);
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}
