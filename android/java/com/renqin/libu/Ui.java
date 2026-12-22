package com.renqin.libu;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Apple HIG-flavoured design tokens and reusable dialog/control builders. */
public class Ui {
    public static final int BG = 0xFFF2F2F7;
    public static final int CARD = 0xFFFFFFFF;
    public static final int TEXT = 0xFF1C1C1E;
    public static final int SECONDARY = 0xFF6C6C70;
    public static final int TERTIARY = 0xFFAEAEB2;
    public static final int SEPARATOR = 0xFFE5E5EA;
    public static final int BLUE = 0xFF007AFF;
    public static final int GREEN = 0xFF34C759;
    public static final int GREEN_TEXT = 0xFF1E8E3E;
    public static final int GREEN_BG = 0xFFE8F8EC;
    public static final int ORANGE = 0xFFFF9500;
    public static final int BRAND = 0xFFC8553D;
    public static final int RED = 0xFFD9542F;
    public static final int YELLOW_BG = 0xFFFFF5D6;
    public static final int YELLOW_BG_STRONG = 0xFFFFF0BE;
    public static final int YELLOW_BORDER = 0xFFE8C45A;
    public static final int YELLOW_TEXT = 0xFF8A5A00;
    public static final int SEG_BG = 0xFFE4E4EA;
    public static final int FIELD_BG = 0xFFF2F2F7;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static TextView tv(Context c, CharSequence text, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(c, 2), 1f);
        return t;
    }

    public static GradientDrawable roundRect(Context c, int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0 && strokeDp > 0) g.setStroke(dp(c, strokeDp), strokeColor);
        return g;
    }

    public static GradientDrawable roundTop(Context c, int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    public static RippleDrawable ripple(Context c, GradientDrawable content, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static void applySystemBars(Activity a) {
        Window w = a.getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(CARD);
        int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);
    }

    public static String money(Double v) {
        if (v == null) return "未填";
        DecimalFormat df = new DecimalFormat("#,##0.##");
        return "¥" + df.format(v);
    }

    public static String money(double v) {
        DecimalFormat df = new DecimalFormat("#,##0.##");
        return "¥" + df.format(v);
    }

    /** Aggregate/total amount that respects the privacy mode. */
    public static String totalMoney(double v, boolean hide) {
        return hide ? "¥••••" : money(v);
    }

    public static String totalMoney(Double v, boolean hide) {
        if (v == null) return "未填";
        return totalMoney(v.doubleValue(), hide);
    }

    public static String plain(Double v) {
        if (v == null) return "";
        DecimalFormat df = new DecimalFormat("0.##");
        return df.format(v);
    }

    public static TextView statusPill(Context c, boolean confirmed) {
        TextView t = tv(c, confirmed ? "已确认" : "待确认", 11.5f, confirmed ? GREEN_TEXT : YELLOW_TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 9), dp(c, 4), dp(c, 9), dp(c, 4));
        t.setBackground(roundRect(c, confirmed ? GREEN_BG : YELLOW_BG_STRONG, 20, confirmed ? 0x3334C759 : YELLOW_BORDER, 0.6f));
        return t;
    }

    // ---------- Segmented control ----------
    public interface OnSegSelect { void onSelect(int index); }

    public static class Segmented {
        public final LinearLayout view;
        private final TextView[] tabs;
        private final OnSegSelect listener;
        private int selected;

        public Segmented(Context c, String[] labels, int selected, OnSegSelect listener) {
            this.listener = listener;
            this.selected = selected;
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.HORIZONTAL);
            view.setBackground(roundRect(c, SEG_BG, 10, 0, 0));
            view.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
            tabs = new TextView[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                TextView t = tv(c, labels[i], 12.5f, SECONDARY, false);
                t.setGravity(Gravity.CENTER);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setLayoutParams(new LinearLayout.LayoutParams(0, dp(c, 34), 1f));
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (Segmented.this.selected == idx) return;
                        setSelected(idx, true);
                    }
                });
                tabs[i] = t;
                view.addView(t);
            }
            updateTabs();
        }

        public int getSelected() { return selected; }

        public void setSelected(int idx, boolean notify) {
            if (idx < 0 || idx >= tabs.length) return;
            selected = idx;
            updateTabs();
            if (notify && listener != null) listener.onSelect(idx);
        }

        private void updateTabs() {
            Context c = view.getContext();
            for (int i = 0; i < tabs.length; i++) {
                TextView t = tabs[i];
                if (i == selected) {
                    GradientDrawable g = roundRect(c, CARD, 8, 0x14000000, 0.5f);
                    t.setBackground(g);
                    t.setTextColor(TEXT);
                    t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                    t.setElevation(dp(c, 1.5f));
                } else {
                    t.setBackgroundColor(Color.TRANSPARENT);
                    t.setTextColor(SECONDARY);
                    t.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                    t.setElevation(0);
                }
            }
        }
    }

    // ---------- Dialogs ----------
    public interface OnInput { void onInput(String text, Dialog dialog); }
    public interface OnAction { void run(); }

    private static void styleDialog(Dialog d, int widthPx) {
        Window w = d.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.CENTER);
    }

    public static Dialog showAlert(Activity a, String title, String message, String positive, String negative, final OnAction onPos) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundRect(a, 0xF5FFFFFF, 18, 0, 0));
        int p = dp(a, 22);
        box.setPadding(p, p, p, 0);

        TextView tvTitle = tv(a, title, 18f, TEXT, true);
        tvTitle.setGravity(Gravity.CENTER);
        box.addView(tvTitle);
        if (message != null && !message.isEmpty()) {
            TextView tvMsg = tv(a, message, 13.5f, SECONDARY, false);
            tvMsg.setGravity(Gravity.CENTER);
            tvMsg.setLineSpacing(dp(a, 3), 1f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(a, 8);
            box.addView(tvMsg, lp);
        }
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 18));
        box.addView(new View(a), sp);

        View divider = new View(a); divider.setBackgroundColor(SEPARATOR);
        box.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));

        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        if (negative != null) {
            TextView n = tv(a, negative, 16f, BLUE, false);
            n.setGravity(Gravity.CENTER);
            n.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
            n.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
            btns.addView(n);
            View vd = new View(a); vd.setBackgroundColor(SEPARATOR);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT);
            btns.addView(vd, vlp);
        }
        TextView y = tv(a, positive, 16f, BLUE, true);
        y.setGravity(Gravity.CENTER);
        y.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        y.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); if (onPos != null) onPos.run(); } });
        btns.addView(y);
        box.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));

        d.setContentView(box);
        d.show();
        int width = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.88f);
        styleDialog(d, width);
        return d;
    }

    public static Dialog showInputDialog(Activity a, String title, String message, String initial, String hint,
                                         int inputType, String positiveText, final OnInput onSave) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundRect(a, 0xF8FFFFFF, 18, 0, 0));
        int p = dp(a, 20);
        box.setPadding(p, p, p, 0);
        TextView tvTitle = tv(a, title, 18f, TEXT, true);
        tvTitle.setGravity(Gravity.CENTER);
        box.addView(tvTitle);
        if (message != null && !message.isEmpty()) {
            TextView tvMsg = tv(a, message, 13f, SECONDARY, false);
            tvMsg.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(a, 6);
            box.addView(tvMsg, lp);
        }
        final EditText et = new EditText(a);
        et.setText(initial == null ? "" : initial);
        et.setHint(hint == null ? "" : hint);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        et.setTextColor(TEXT);
        et.setHintTextColor(TERTIARY);
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setSelectAllOnFocus(true);
        et.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        et.setBackground(roundRect(a, FIELD_BG, 10, 0x1A000000, 0.5f));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dp(a, 16);
        box.addView(et, elp);
        box.addView(new View(a), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 18)));

        View divider = new View(a); divider.setBackgroundColor(SEPARATOR);
        box.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
        LinearLayout btns = new LinearLayout(a);
        TextView cancel = tv(a, "取消", 16f, BLUE, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        btns.addView(cancel);
        View vd = new View(a); vd.setBackgroundColor(SEPARATOR);
        btns.addView(vd, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        TextView save = tv(a, positiveText, 16f, BLUE, true);
        save.setGravity(Gravity.CENTER);
        save.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String text = et.getText().toString().trim();
                if (text.isEmpty()) { et.setError("不能为空"); return; }
                d.dismiss();
                if (onSave != null) onSave.onInput(text, d);
            }
        });
        btns.addView(save);
        box.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));
        d.setContentView(box);
        d.show();
        styleDialog(d, (int) (a.getResources().getDisplayMetrics().widthPixels * 0.88f));
        et.requestFocus();
        if (d.getWindow() != null) d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        return d;
    }

    public interface OnSheetSelect { void onSelect(int index); }

    public static Dialog showActionSheet(Activity a, String title, String subtitle, String[] options, int checkedIndex, int dangerIndex, final OnSheetSelect onSelect) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 10), dp(a, 10), dp(a, 10), dp(a, 14));

        LinearLayout sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(roundTop(a, 0xFAFFFFFF, 18));
        if (title != null && !title.isEmpty()) {
            TextView tt = tv(a, title, 14.5f, SECONDARY, true);
            tt.setGravity(Gravity.CENTER);
            tt.setPadding(dp(a, 16), dp(a, 16), dp(a, 16), dp(a, subtitle == null || subtitle.isEmpty() ? 14 : 4));
            sheet.addView(tt);
        }
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView st = tv(a, subtitle, 12.5f, TERTIARY, false);
            st.setGravity(Gravity.CENTER);
            st.setPadding(dp(a, 16), 0, dp(a, 16), dp(a, 12));
            sheet.addView(st);
        }
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            View div = new View(a); div.setBackgroundColor(SEPARATOR);
            sheet.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 20), 0, dp(a, 16), 0);
            row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 54)));
            row.setBackground(ripple(a, new GradientDrawable(), 0x14000000));
            TextView opt = tv(a, options[i], 17f, i == dangerIndex ? RED : BLUE, i == checkedIndex || i == dangerIndex);
            opt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(opt);
            if (i == checkedIndex) {
                TextView ck = tv(a, "✓", 17f, BLUE, true);
                row.addView(ck);
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (onSelect != null) onSelect.onSelect(idx);
                }
            });
            sheet.addView(row);
        }
        root.addView(sheet, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout cancelBox = new LinearLayout(a);
        cancelBox.setBackground(roundRect(a, 0xFAFFFFFF, 16, 0, 0));
        TextView cancel = tv(a, "取消", 17f, BLUE, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 54)));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        cancelBox.addView(cancel);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(a, 8);
        root.addView(cancelBox, clp);

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(a.getResources().getDisplayMetrics().widthPixels, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setWindowAnimations(android.R.style.Animation_Dialog);
        }
        d.show();
        return d;
    }

    /** Centered single-choice dialog for choosing a ledger (scrollable when there are many ledgers). */
    public static Dialog showLedgerPicker(Activity a, String title, String subtitle, List<String> options, int checkedIndex, final OnSheetSelect onSelect) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundRect(a, 0xFAFFFFFF, 18, 0, 0));
        int p = dp(a, 16);
        box.setPadding(p, dp(a, 16), p, dp(a, 6));

        TextView tt = tv(a, title, 18f, TEXT, true);
        tt.setGravity(Gravity.CENTER);
        box.addView(tt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView st = tv(a, subtitle, 12.5f, SECONDARY, false);
            st.setGravity(Gravity.CENTER);
            st.setPadding(0, dp(a, 6), 0, dp(a, 8));
            box.addView(st, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < options.size(); i++) {
            final int idx = i;
            if (i > 0) {
                View div = new View(a);
                div.setBackgroundColor(SEPARATOR);
                list.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
            }
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 10), 0, dp(a, 8), 0);
            row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 52)));
            row.setBackground(ripple(a, new GradientDrawable(), 0x14000000));
            TextView opt = tv(a, options.get(i), 15.5f, BLUE, i == checkedIndex);
            opt.setSingleLine(true);
            opt.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(opt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (i == checkedIndex) {
                TextView ck = tv(a, "✓ 当前", 12f, GREEN_TEXT, true);
                row.addView(ck);
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (onSelect != null) onSelect.onSelect(idx);
                }
            });
            list.addView(row);
        }
        sv.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int h = dp(a, Math.min(52 * Math.max(1, options.size()), 310));
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));

        View div = new View(a);
        div.setBackgroundColor(SEPARATOR);
        box.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
        TextView cancel = tv(a, "取消", 16f, BLUE, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        box.addView(cancel);

        d.setContentView(box);
        d.show();
        styleDialog(d, (int) (a.getResources().getDisplayMetrics().widthPixels * 0.86f));
        return d;
    }

    public static View hLine(Context c) {
        View v = new View(c); v.setBackgroundColor(SEPARATOR);
        return v;
    }

    public static LinearLayout.LayoutParams lpMatchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams lpMatch(int heightDp, Context c) {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp));
    }

    public static ScrollView scrollWrap(Context c, View child) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(child, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    // ---------- Edit detail dialog ----------
    public interface OnDetailEdit { void onSave(String name, Double amount, String note, String issue); }

    private static EditText formEdit(Activity a, String value, String hint, int inputType, boolean multiline, int minHeightDp) {
        EditText et = new EditText(a);
        et.setText(value == null ? "" : value);
        et.setHint(hint == null ? "" : hint);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        et.setTextColor(TEXT);
        et.setHintTextColor(TERTIARY);
        et.setInputType(inputType);
        if (multiline) {
            et.setSingleLine(false);
            et.setGravity(Gravity.TOP | Gravity.START);
            et.setMinLines(2);
            et.setMaxLines(4);
        } else {
            et.setSingleLine(true);
        }
        et.setPadding(dp(a, 11), dp(a, 9), dp(a, 11), dp(a, 9));
        et.setBackground(roundRect(a, FIELD_BG, 10, 0x1A000000, 0.5f));
        if (minHeightDp > 0) et.setMinHeight(dp(a, minHeightDp));
        return et;
    }

    private static void addFormLabel(Activity a, LinearLayout parent, String text, int topMarginDp) {
        TextView t = tv(a, text, 12.5f, SECONDARY, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(a, topMarginDp);
        lp.bottomMargin = dp(a, 5);
        parent.addView(t, lp);
    }

    public static Dialog showDetailEditDialog(final Activity a, final String name, Double amount,
                                              String note, String issue, final OnDetailEdit cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundRect(a, 0xFAFFFFFF, 18, 0, 0));
        int p = dp(a, 18);
        box.setPadding(p, dp(a, 16), p, 0);

        TextView title = tv(a, "编辑明细", 18f, TEXT, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        TextView sub = tv(a, "可修改姓名、礼金金额、备注与待确认说明。", 12f, SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(a, 4), 0, dp(a, 8));
        box.addView(sub);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout form = new LinearLayout(a);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(a, 2), 0, dp(a, 2), dp(a, 4));

        addFormLabel(a, form, "姓名", 2);
        final EditText etName = formEdit(a, name, "请输入姓名", InputType.TYPE_CLASS_TEXT, false, 0);
        form.addView(etName, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, form, "礼金金额（元，可留空）", 11);
        final EditText etAmount = formEdit(a, amount == null ? "" : plain(amount), "例如 200", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, false, 0);
        form.addView(etAmount, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, form, "备注", 11);
        final EditText etNote = formEdit(a, note, "可输入备注", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true, 62);
        form.addView(etNote, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, form, "待确认说明（可留空）", 11);
        final EditText etIssue = formEdit(a, issue, "例如：疑字 / 涂改 / 金额待核对", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true, 52);
        form.addView(etIssue, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(form);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 318));
        box.addView(sv, svlp);

        box.addView(new View(a), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 8)));
        View divider = new View(a); divider.setBackgroundColor(SEPARATOR);
        box.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancel = tv(a, "取消", 16f, BLUE, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        btns.addView(cancel);
        View vd = new View(a); vd.setBackgroundColor(SEPARATOR);
        btns.addView(vd, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        TextView save = tv(a, "保存", 16f, BLUE, true);
        save.setGravity(Gravity.CENTER);
        save.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String nm = etName.getText().toString().trim();
                if (nm.isEmpty()) { etName.setError("姓名不能为空"); return; }
                String raw = etAmount.getText().toString().trim().replace(",", "").replace("¥", "").replace("￥", "").replace("元", "");
                Double amt = null;
                if (!raw.isEmpty()) {
                    try { amt = Double.parseDouble(raw); }
                    catch (Exception e) { etAmount.setError("金额格式不正确"); return; }
                    if (amt < 0 || amt > 100000000d) { etAmount.setError("金额超出范围"); return; }
                    amt = LedgerData.round2(amt);
                }
                String nt = etNote.getText().toString().trim();
                String is = etIssue.getText().toString().trim();
                d.dismiss();
                if (cb != null) cb.onSave(nm, amt, nt, is);
            }
        });
        btns.addView(save);
        box.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));
        d.setContentView(box);
        d.show();
        styleDialog(d, (int) (a.getResources().getDisplayMetrics().widthPixels * 0.92f));
        if (d.getWindow() != null) d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return d;
    }

    // ---------- Filter dialog ----------
    public interface OnFilterApply { void onApply(Set<String> surnames, Set<String> pages); }

    private static void styleSelectChip(Context c, TextView t, boolean selected) {
        t.setTextColor(selected ? Color.WHITE : TEXT);
        t.setTypeface(Typeface.create("sans-serif", selected ? Typeface.BOLD : Typeface.NORMAL));
        t.setBackground(roundRect(c, selected ? BLUE : FIELD_BG, 14, selected ? 0 : 0x1A000000, 0.5f));
    }

    public static Dialog showFilterDialog(final Activity a, List<String> allSurnames, List<String> allPages,
                                          Collection<String> initialSurnames, Collection<String> initialPages,
                                          final OnFilterApply cb) {
        return showFilterDialog(a, allSurnames, allPages, initialSurnames, initialPages, true, cb);
    }

    /** 合计账本 mode uses allowPages=false: only surname filtering is offered. */
    public static Dialog showFilterDialog(final Activity a, List<String> allSurnames, List<String> allPages,
                                          Collection<String> initialSurnames, Collection<String> initialPages,
                                          final boolean allowPages, final OnFilterApply cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final Set<String> selS = new LinkedHashSet<>();
        final Set<String> selP = new LinkedHashSet<>();
        if (initialSurnames != null) selS.addAll(initialSurnames);
        if (allowPages && initialPages != null) selP.addAll(initialPages);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(roundRect(a, 0xFAFFFFFF, 18, 0, 0));
        root.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), 0);

        TextView title = tv(a, "筛选显示", 18f, TEXT, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = tv(a, allowPages
                ? "可多选姓氏和页码；同时选择时只显示同时满足的记录。不选表示不限。"
                : "合计账本模式仅按姓氏筛选（可多选）；不选表示不限。", 12f, SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(dp(a, 2), dp(a, 4), dp(a, 2), dp(a, 8));
        root.addView(sub);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);

        final TextView tvSCount = tv(a, "按姓氏（可多选）", 13.5f, TEXT, true);
        tvSCount.setPadding(0, dp(a, 8), 0, dp(a, 6));
        body.addView(tvSCount);
        final List<TextView> sChips = new ArrayList<>();
        addChipGrid(a, body, allSurnames, 4, selS, sChips, false);

        final TextView tvPCount = allowPages ? tv(a, "按页码（可多选）", 13.5f, TEXT, true) : null;
        final List<TextView> pChips = new ArrayList<>();
        if (allowPages) {
            tvPCount.setPadding(0, dp(a, 14), 0, dp(a, 6));
            body.addView(tvPCount);
            addChipGrid(a, body, allPages, 6, selP, pChips, true);
        }

        sv.addView(body);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(sv, svlp);

        TextView hint = tv(a, allowPages ? "已选 0 个姓氏 · 0 个页码" : "已选 0 个姓氏", 11.5f, TERTIARY, false);
        hint.setPadding(0, dp(a, 6), 0, dp(a, 4));
        root.addView(hint);

        View divider = new View(a); divider.setBackgroundColor(SEPARATOR);
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView reset = tv(a, "重置", 15.5f, RED, false);
        reset.setGravity(Gravity.CENTER);
        reset.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        btns.addView(reset);
        View vd1 = new View(a); vd1.setBackgroundColor(SEPARATOR);
        btns.addView(vd1, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        TextView cancel = tv(a, "取消", 16f, BLUE, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        btns.addView(cancel);
        View vd2 = new View(a); vd2.setBackgroundColor(SEPARATOR);
        btns.addView(vd2, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        final TextView apply = tv(a, "应用", 16f, BLUE, true);
        apply.setGravity(Gravity.CENTER);
        apply.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        btns.addView(apply);
        root.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));

        // wire clicks via local helper interface emulation
        final Runnable updateTexts = new Runnable() {
            @Override public void run() {
                if (allowPages) {
                    tvSCount.setText("按姓氏（可多选）· 已选 " + selS.size());
                    tvPCount.setText("按页码（可多选）· 已选 " + selP.size());
                    hint.setText("已选 " + selS.size() + " 个姓氏 · " + selP.size() + " 个页码；不选表示不限");
                    apply.setText(selS.isEmpty() && selP.isEmpty() ? "应用" : "应用 (" + (selS.size() + selP.size()) + ")");
                } else {
                    tvSCount.setText("按姓氏（可多选）· 已选 " + selS.size());
                    hint.setText("已选 " + selS.size() + " 个姓氏；不选表示不限");
                    apply.setText(selS.isEmpty() ? "应用" : "应用 (" + selS.size() + ")");
                }
            }
        };
        for (int i = 0; i < sChips.size(); i++) {
            final TextView chip = sChips.get(i);
            final String val = (String) chip.getTag();
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!selS.remove(val)) selS.add(val);
                    styleSelectChip(a, chip, selS.contains(val));
                    updateTexts.run();
                }
            });
        }
        for (int i = 0; i < pChips.size(); i++) {
            final TextView chip = pChips.get(i);
            final String val = (String) chip.getTag();
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!selP.remove(val)) selP.add(val);
                    styleSelectChip(a, chip, selP.contains(val));
                    updateTexts.run();
                }
            });
        }
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selS.clear(); selP.clear();
                for (TextView c : sChips) styleSelectChip(a, c, false);
                for (TextView c : pChips) styleSelectChip(a, c, false);
                updateTexts.run();
            }
        });
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Set<String> outS = new LinkedHashSet<>(selS);
                Set<String> outP = new LinkedHashSet<>(selP);
                d.dismiss();
                if (cb != null) cb.onApply(outS, outP);
            }
        });
        updateTexts.run();

        d.setContentView(root);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.92f);
            int height = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.82f);
            w.setLayout(width, height);
            w.setGravity(Gravity.CENTER);
        }
        return d;
    }

    private static void addChipGrid(Activity a, LinearLayout parent, List<String> values, int cols,
                                    Set<String> selected, List<TextView> chips, boolean pageStyle) {
        int innerWidth = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.92f) - dp(a, 36) - dp(a, 4);
        int gap = dp(a, 6);
        int chipW = (innerWidth - gap * (cols - 1)) / cols;
        LinearLayout row = null;
        for (int i = 0; i < values.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = gap;
                parent.addView(row, rlp);
            }
            final String v = values.get(i);
            TextView chip = tv(a, v, pageStyle ? 11.5f : 12.5f, TEXT, false);
            chip.setTag(v);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setPadding(dp(a, 2), 0, dp(a, 2), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(chipW, dp(a, 34));
            if (i % cols != cols - 1) lp.rightMargin = gap;
            styleSelectChip(a, chip, selected.contains(v));
            row.addView(chip, lp);
            chips.add(chip);
        }
    }

    // ---------- Return-gift edit dialog ----------
    public interface OnReturnEdit { void onSave(Double amount, String date); void onClear(); }

    public static Dialog showReturnEditDialog(final Activity a, String name, Double amount, String date,
                                              final OnReturnEdit cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundRect(a, 0xFAFFFFFF, 18, 0, 0));
        int p = dp(a, 20);
        box.setPadding(p, dp(a, 16), p, 0);

        TextView title = tv(a, "修改回礼记录", 18f, TEXT, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        TextView sub = tv(a, name == null ? "" : name, 13.5f, SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(a, 4), 0, dp(a, 10));
        box.addView(sub);

        addFormLabel(a, box, "回礼金额（元）", 2);
        final EditText etAmount = formEdit(a, amount == null ? "" : plain(amount), "例如 200", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, false, 0);
        box.addView(etAmount, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, box, "回礼日期（YYYY-MM-DD，可留空）", 11);
        LinearLayout dateRow = new LinearLayout(a);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText etDate = formEdit(a, date, "YYYY-MM-DD", InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE, false, 0);
        dateRow.addView(etDate, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pick = tv(a, "选择日期", 14f, BLUE, true);
        pick.setGravity(Gravity.CENTER);
        pick.setPadding(dp(a, 10), dp(a, 9), dp(a, 10), dp(a, 9));
        pick.setBackground(ripple(a, roundRect(a, 0xFFEAF3FF, 10, 0, 0), 0x22007AFF));
        LinearLayout.LayoutParams pkp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkp.leftMargin = dp(a, 8);
        dateRow.addView(pick, pkp);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Calendar cal = Calendar.getInstance();
                String cur = etDate.getText().toString().trim();
                if (cur.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    try {
                        String[] pp = cur.split("-");
                        cal.set(Integer.parseInt(pp[0]), Integer.parseInt(pp[1]) - 1, Integer.parseInt(pp[2]));
                    } catch (Exception ignored) {}
                }
                DatePickerDialog dlg = new DatePickerDialog(a, new DatePickerDialog.OnDateSetListener() {
                    @Override public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        etDate.setText(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
                    }
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
                dlg.show();
            }
        });
        LinearLayout.LayoutParams drlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drlp.topMargin = dp(a, 5);
        box.addView(dateRow, drlp);
        box.addView(new View(a), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 16)));

        View divider = new View(a); divider.setBackgroundColor(SEPARATOR);
        box.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView clear = tv(a, "清除", 15.5f, RED, false);
        clear.setGravity(Gravity.CENTER);
        clear.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                if (cb != null) cb.onClear();
            }
        });
        btns.addView(clear);
        View vd1 = new View(a); vd1.setBackgroundColor(SEPARATOR);
        btns.addView(vd1, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        TextView cancel = tv(a, "取消", 15.5f, BLUE, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        btns.addView(cancel);
        View vd2 = new View(a); vd2.setBackgroundColor(SEPARATOR);
        btns.addView(vd2, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        TextView save = tv(a, "保存", 16f, BLUE, true);
        save.setGravity(Gravity.CENTER);
        save.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String raw = etAmount.getText().toString().trim().replace(",", "").replace("¥", "").replace("￥", "").replace("元", "");
                if (raw.isEmpty()) { etAmount.setError("请填写回礼金额"); return; }
                double val;
                try { val = Double.parseDouble(raw); }
                catch (Exception e) { etAmount.setError("金额格式不正确"); return; }
                if (val < 0 || val > 100000000d) { etAmount.setError("金额超出范围"); return; }
                String dt = etDate.getText().toString().trim();
                if (!dt.isEmpty() && !dt.matches("\\d{4}-\\d{2}-\\d{2}")) { etDate.setError("日期格式请用 YYYY-MM-DD"); return; }
                d.dismiss();
                if (cb != null) cb.onSave(LedgerData.round2(val), dt);
            }
        });
        btns.addView(save);
        box.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));
        d.setContentView(box);
        d.show();
        styleDialog(d, (int) (a.getResources().getDisplayMetrics().widthPixels * 0.92f));
        if (d.getWindow() != null) d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return d;
    }

    // ---------- Standalone return-ledger record dialog ----------
    public interface OnReturnRecord {
        void onSave(String name, double amount, String date, String note, boolean proxy, Uri newPhotoUri, boolean removePhoto);
        void onDelete();
    }

    /** Lets an Activity launch the system image picker and feed the chosen image back into the open dialog. */
    public interface ReturnPhotoPicker {
        void pickPhoto(ReturnPhotoSlot slot);
    }

    /** The note-image slot inside the return record dialog; keeps a pending URI until the user saves. */
    public static class ReturnPhotoSlot {
        private final Context ctx;
        private final ImageView image;
        private final TextView placeholder;
        private final TextView pickBtn;
        private final TextView removeBtn;
        private final TextView hint;
        private Uri pickedUri;
        private boolean removed;
        private boolean hasPhoto;

        ReturnPhotoSlot(Context ctx, ImageView image, TextView placeholder, TextView pickBtn,
                        TextView removeBtn, TextView hint) {
            this.ctx = ctx;
            this.image = image;
            this.placeholder = placeholder;
            this.pickBtn = pickBtn;
            this.removeBtn = removeBtn;
            this.hint = hint;
            showEmpty();
        }

        public void setExisting(Bitmap bmp) {
            pickedUri = null;
            removed = false;
            if (bmp != null) {
                hasPhoto = true;
                image.setImageBitmap(bmp);
                image.setVisibility(View.VISIBLE);
                placeholder.setVisibility(View.GONE);
                removeBtn.setVisibility(View.VISIBLE);
                pickBtn.setText("更换图片");
                hint.setText("已添加备注图片（仅保存在本机）");
            } else {
                hasPhoto = false;
                showEmpty();
            }
        }

        public void setPicked(Uri uri) {
            if (uri == null) return;
            Bitmap bmp = PhotoStore.decodeUriPreview(ctx, uri, 360);
            if (bmp == null) {
                Toast.makeText(ctx, "无法读取所选图片，请换一张 JPG / PNG 图片", Toast.LENGTH_SHORT).show();
                return;
            }
            pickedUri = uri;
            removed = false;
            hasPhoto = true;
            image.setImageBitmap(bmp);
            image.setVisibility(View.VISIBLE);
            placeholder.setVisibility(View.GONE);
            removeBtn.setVisibility(View.VISIBLE);
            pickBtn.setText("更换图片");
            hint.setText("已选择新图片，保存后仅存本机");
        }

        public void clear() {
            pickedUri = null;
            removed = true;
            hasPhoto = false;
            showEmpty();
        }

        private void showEmpty() {
            image.setImageDrawable(null);
            image.setVisibility(View.GONE);
            placeholder.setVisibility(View.VISIBLE);
            removeBtn.setVisibility(View.GONE);
            pickBtn.setText("添加图片");
            hint.setText("未添加图片，可放截图");
        }

        public Uri pickedUri() { return pickedUri; }
        public boolean isRemoved() { return removed; }
        public boolean hasPhoto() { return hasPhoto; }
    }

    public static Dialog showReturnRecordDialog(final Activity a, boolean editing, String name, Double amount,
                                                String date, String note, boolean initialProxy, String existingPhotoPath,
                                                final ReturnPhotoPicker photoPicker,
                                                final OnReturnRecord cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundRect(a, 0xFAFFFFFF, 18, 0, 0));
        int p = dp(a, 20);
        box.setPadding(p, dp(a, 16), p, 0);

        TextView title = tv(a, editing ? "修改回礼记录" : "添加回礼记录", 18f, TEXT, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        TextView sub = tv(a, "独立回礼账本 · 不计入任何礼金账本 · 可标记代登", 12.5f, SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(a, 4), 0, dp(a, 6));
        box.addView(sub);

        addFormLabel(a, box, "姓名（必填）", 2);
        final EditText etName = formEdit(a, name == null ? "" : name, "对方姓名", InputType.TYPE_CLASS_TEXT, false, 0);
        box.addView(etName, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, box, "回礼金额（元）", 8);
        final EditText etAmount = formEdit(a, amount == null ? "" : plain(amount), "例如 200", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, false, 0);
        box.addView(etAmount, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, box, "回礼日期（YYYY-MM-DD，可留空）", 8);
        LinearLayout dateRow = new LinearLayout(a);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText etDate = formEdit(a, date == null ? "" : date, "YYYY-MM-DD", InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE, false, 0);
        dateRow.addView(etDate, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pickDate = tv(a, "选择日期", 14f, BLUE, true);
        pickDate.setGravity(Gravity.CENTER);
        pickDate.setPadding(dp(a, 10), dp(a, 9), dp(a, 10), dp(a, 9));
        pickDate.setBackground(ripple(a, roundRect(a, 0xFFEAF3FF, 10, 0, 0), 0x22007AFF));
        LinearLayout.LayoutParams pkp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkp.leftMargin = dp(a, 8);
        dateRow.addView(pickDate, pkp);
        pickDate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Calendar cal = Calendar.getInstance();
                String cur = etDate.getText().toString().trim();
                if (cur.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    try {
                        String[] pp = cur.split("-");
                        cal.set(Integer.parseInt(pp[0]), Integer.parseInt(pp[1]) - 1, Integer.parseInt(pp[2]));
                    } catch (Exception ignored) {}
                }
                new DatePickerDialog(a, new DatePickerDialog.OnDateSetListener() {
                    @Override public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        etDate.setText(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
                    }
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
            }
        });
        LinearLayout.LayoutParams drlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drlp.topMargin = dp(a, 5);
        box.addView(dateRow, drlp);

        addFormLabel(a, box, "备注（可留空）", 8);
        final EditText etNote = formEdit(a, note == null ? "" : note, "例如：现金 / 微信 / 礼品", InputType.TYPE_CLASS_TEXT, false, 0);
        box.addView(etNote, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFormLabel(a, box, "代登", 8);
        LinearLayout proxyRow = new LinearLayout(a);
        proxyRow.setOrientation(LinearLayout.HORIZONTAL);
        proxyRow.setGravity(Gravity.CENTER_VERTICAL);
        proxyRow.setPadding(dp(a, 12), dp(a, 7), dp(a, 10), dp(a, 7));
        proxyRow.setBackground(roundRect(a, FIELD_BG, 12, 0, 0));
        proxyRow.setClickable(true);
        LinearLayout proxyLeft = new LinearLayout(a);
        proxyLeft.setOrientation(LinearLayout.VERTICAL);
        proxyLeft.addView(tv(a, "代登记录", 14f, TEXT, true));
        TextView proxySub = tv(a, "开启后带「代登」标记，不计入回礼总计", 11.5f, SECONDARY, false);
        proxySub.setPadding(0, dp(a, 2), 0, 0);
        proxyLeft.addView(proxySub);
        proxyRow.addView(proxyLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final IosSwitch proxySwitch = new IosSwitch(a);
        proxySwitch.setLabel("代登");
        proxySwitch.setChecked(initialProxy);
        LinearLayout.LayoutParams proxySwLp = new LinearLayout.LayoutParams(dp(a, 48), dp(a, 29));
        proxySwLp.leftMargin = dp(a, 8);
        proxyRow.addView(proxySwitch, proxySwLp);
        proxyRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { proxySwitch.performClick(); }
        });
        LinearLayout.LayoutParams proxyRowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        proxyRowLp.topMargin = dp(a, 5);
        box.addView(proxyRow, proxyRowLp);

        addFormLabel(a, box, "备注图片（可选，可放截图）", 8);
        LinearLayout photoRow = new LinearLayout(a);
        photoRow.setOrientation(LinearLayout.HORIZONTAL);
        photoRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout thumbBox = new FrameLayout(a);
        thumbBox.setBackground(roundRect(a, FIELD_BG, 12, 0x1A000000, 0.5f));
        ImageView ivPhoto = new ImageView(a);
        ivPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivPhoto.setVisibility(View.GONE);
        thumbBox.addView(ivPhoto, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView tvPlaceholder = tv(a, "截图 / 照片", 11f, TERTIARY, false);
        tvPlaceholder.setGravity(Gravity.CENTER);
        thumbBox.addView(tvPlaceholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        photoRow.addView(thumbBox, new LinearLayout.LayoutParams(dp(a, 70), dp(a, 70)));

        LinearLayout photoRight = new LinearLayout(a);
        photoRight.setOrientation(LinearLayout.VERTICAL);
        photoRight.setPadding(dp(a, 11), 0, 0, 0);
        TextView tvPhotoHint = tv(a, "未添加图片，可放截图", 12f, SECONDARY, false);
        photoRight.addView(tvPhotoHint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout photoBtns = new LinearLayout(a);
        photoBtns.setOrientation(LinearLayout.HORIZONTAL);
        photoBtns.setGravity(Gravity.CENTER_VERTICAL);
        photoBtns.setPadding(0, dp(a, 7), 0, 0);
        TextView btnPickPhoto = tv(a, "添加图片", 14f, BLUE, true);
        btnPickPhoto.setPadding(0, dp(a, 4), dp(a, 12), dp(a, 4));
        photoBtns.addView(btnPickPhoto);
        TextView btnRemovePhoto = tv(a, "移除", 13f, RED, false);
        btnRemovePhoto.setPadding(dp(a, 4), dp(a, 4), dp(a, 4), dp(a, 4));
        btnRemovePhoto.setVisibility(View.GONE);
        photoBtns.addView(btnRemovePhoto);
        photoRight.addView(photoBtns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        photoRow.addView(photoRight, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(photoRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final ReturnPhotoSlot photoSlot = new ReturnPhotoSlot(a, ivPhoto, tvPlaceholder, btnPickPhoto, btnRemovePhoto, tvPhotoHint);
        if (existingPhotoPath != null && !existingPhotoPath.isEmpty()) {
            Bitmap bmp = PhotoStore.decodeFilePreview(new java.io.File(existingPhotoPath), 360);
            if (bmp != null) photoSlot.setExisting(bmp);
        }
        btnPickPhoto.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (photoPicker != null) photoPicker.pickPhoto(photoSlot);
            }
        });
        btnRemovePhoto.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { photoSlot.clear(); }
        });

        box.addView(new View(a), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 12)));

        View divider = new View(a); divider.setBackgroundColor(SEPARATOR);
        box.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(a, 0.5f))));
        LinearLayout btns = new LinearLayout(a);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        if (editing) {
            TextView del = tv(a, "删除", 15.5f, RED, false);
            del.setGravity(Gravity.CENTER);
            del.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (cb != null) cb.onDelete();
                }
            });
            btns.addView(del);
            View vd1 = new View(a); vd1.setBackgroundColor(SEPARATOR);
            btns.addView(vd1, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        }
        TextView cancel = tv(a, "取消", 15.5f, BLUE, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        btns.addView(cancel);
        View vd2 = new View(a); vd2.setBackgroundColor(SEPARATOR);
        btns.addView(vd2, new LinearLayout.LayoutParams(Math.max(1, dp(a, 0.5f)), ViewGroup.LayoutParams.MATCH_PARENT));
        TextView save = tv(a, "保存", 16f, BLUE, true);
        save.setGravity(Gravity.CENTER);
        save.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String nm = etName.getText().toString().trim();
                if (nm.isEmpty()) { etName.setError("请填写姓名"); return; }
                String raw = etAmount.getText().toString().trim().replace(",", "").replace("¥", "").replace("￥", "").replace("元", "");
                if (raw.isEmpty()) { etAmount.setError("请填写回礼金额"); return; }
                double val;
                try { val = Double.parseDouble(raw); }
                catch (Exception e) { etAmount.setError("金额格式不正确"); return; }
                if (val <= 0 || val > 100000000d) { etAmount.setError("金额需大于 0 且在范围内"); return; }
                String dt = etDate.getText().toString().trim();
                if (!dt.isEmpty()) {
                    if (!dt.matches("\\d{4}-\\d{2}-\\d{2}")) { etDate.setError("日期格式请用 YYYY-MM-DD"); return; }
                    try {
                        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
                        f.setLenient(false);
                        f.parse(dt);
                    } catch (Exception e) { etDate.setError("日期无效"); return; }
                }
                d.dismiss();
                if (cb != null) cb.onSave(nm, LedgerData.round2(val), dt, etNote.getText().toString().trim(),
                        proxySwitch.isChecked(), photoSlot.pickedUri(), photoSlot.isRemoved());
            }
        });
        btns.addView(save);
        box.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));
        ScrollView dialogScroll = new ScrollView(a);
        dialogScroll.setVerticalScrollBarEnabled(false);
        dialogScroll.setBackgroundColor(Color.TRANSPARENT);
        dialogScroll.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(dialogScroll);
        d.show();
        styleDialog(d, (int) (a.getResources().getDisplayMetrics().widthPixels * 0.92f));
        if (d.getWindow() != null) d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return d;
    }
}
