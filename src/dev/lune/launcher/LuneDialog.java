package dev.lune.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A rounded, theme-colored list dialog used for every Lune menu.
 * Items can be "Label" or "Label\tValue" (value shows on the right in the accent color).
 */
final class LuneDialog {

    interface Pick { void pick(int which); }

    static Dialog show(Activity a, LuneTheme t, String title, String[] items, int checked, final Pick cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCanceledOnTouchOutside(true);
        DisplayMetrics dm = a.getResources().getDisplayMetrics();

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(t.card);
        bg.setCornerRadius(dp(a, 28));
        card.setBackground(bg);
        card.setPadding(0, dp(a, 8), 0, dp(a, 12));

        if (title != null) {
            TextView tv = new TextView(a);
            tv.setText(title);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tv.setTextColor(t.text);
            tv.setPadding(dp(a, 24), dp(a, 16), dp(a, 24), dp(a, 10));
            card.addView(tv);
        }

        LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        View checkedRow = null;
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            String[] parts = items[i].split("\t", 2);
            boolean isChecked = i == checked;

            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 24), dp(a, 14), dp(a, 24), dp(a, 14));
            row.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(LuneTheme.alpha(t.text, 0x30)), null,
                    new ColorDrawable(0xFFFFFFFF)));

            TextView label = new TextView(a);
            label.setText(parts[0]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            label.setTextColor(isChecked ? t.accent : t.text);
            if (isChecked) label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            String right = parts.length > 1 ? parts[1] : (isChecked ? "✓" : null);
            if (right != null) {
                TextView value = new TextView(a);
                value.setText(right);
                value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                value.setTextColor(t.accent);
                value.setSingleLine(true);
                value.setPadding(dp(a, 12), 0, 0, 0);
                row.addView(value);
            }

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    cb.pick(which);
                }
            });
            rows.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (isChecked) checkedRow = row;
        }

        final ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(rows);
        int listH = items.length > 9 ? (int) (dm.heightPixels * 0.6f) : ViewGroup.LayoutParams.WRAP_CONTENT;
        card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH));

        d.setContentView(card);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(Math.min((int) (dm.widthPixels * 0.88f), dp(a, 440)),
                    WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.55f);
        }
        d.show();

        if (checkedRow != null) {
            final View target = checkedRow;
            scroll.post(new Runnable() {
                @Override public void run() { scroll.scrollTo(0, Math.max(0, target.getTop() - dp(scroll.getContext(), 80))); }
            });
        }
        return d;
    }

    private static int dp(android.content.Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }
}
