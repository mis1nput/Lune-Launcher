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

    interface Text { void done(String text); }

    /**
     * A one-line text box with Save and, if resetLabel is set, a reset button.
     * Save passes the typed text; reset passes null.
     */
    static Dialog prompt(Activity a, LuneTheme t, String title, String initial, String hint,
                         String resetLabel, final Text cb) {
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
        card.setPadding(dp(a, 24), dp(a, 20), dp(a, 24), dp(a, 12));

        TextView tv = new TextView(a);
        tv.setText(title);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(t.text);
        card.addView(tv);

        final android.widget.EditText input = new android.widget.EditText(a);
        input.setText(initial);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        input.setTextColor(t.text);
        input.setHintTextColor(LuneTheme.alpha(t.text, 0x66));
        input.setSelectAllOnFocus(true);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        GradientDrawable ib = new GradientDrawable();
        ib.setColor(LuneTheme.alpha(t.text, 0x14));
        ib.setCornerRadius(dp(a, 14));
        input.setBackground(ib);
        input.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(a, 16);
        card.addView(input, ilp);

        LinearLayout buttons = new LinearLayout(a);
        buttons.setGravity(Gravity.END);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(a, 12);
        card.addView(buttons, blp);

        if (resetLabel != null) {
            buttons.addView(button(a, t, resetLabel, new View.OnClickListener() {
                @Override public void onClick(View v) { d.dismiss(); cb.done(null); }
            }));
            View gap = new View(a);
            buttons.addView(gap, new LinearLayout.LayoutParams(0, 1, 1f));
        }
        buttons.addView(button(a, t, "Cancel", new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        }));
        final View.OnClickListener save = new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); cb.done(input.getText().toString()); }
        };
        buttons.addView(button(a, t, "Save", save));
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int id, android.view.KeyEvent e) {
                if (e != null && e.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
                save.onClick(v);
                return true;
            }
        });

        d.setContentView(card);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(Math.min((int) (dm.widthPixels * 0.88f), dp(a, 440)),
                    WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.55f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        d.show();
        input.requestFocus();
        return d;
    }

    private static TextView button(Activity a, LuneTheme t, String text, View.OnClickListener l) {
        TextView b = new TextView(a);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(t.accent);
        b.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(LuneTheme.alpha(t.text, 0x30)), null,
                new ColorDrawable(0xFFFFFFFF)));
        b.setOnClickListener(l);
        return b;
    }

    private static int dp(android.content.Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }
}
