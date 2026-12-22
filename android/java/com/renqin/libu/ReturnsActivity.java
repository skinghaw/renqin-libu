package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Standalone return-gift ledger shared across the whole app; never tied to any gift ledger. */
public class ReturnsActivity extends Activity {
    private static final int REQ_EXPORT = 2001;
    private AppStore store;
    private ScrollView scroll;
    private LinearLayout content;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        buildUi();
    }

    @Override protected void onResume() {
        super.onResume();
        buildUi();
    }

    private void buildUi() {
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(this, 36));
        scroll.addView(content);
        setContentView(scroll);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 我的", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView stats = Ui.tv(this, "统计明细", 14.5f, Ui.BLUE, true);
        stats.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        stats.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent it = new Intent(ReturnsActivity.this, StatsActivity.class);
                it.putExtra("tab", 1);
                startActivity(it);
            }
        });
        top.addView(stats);
        TextView export = Ui.tv(this, "导出", 14.5f, Ui.BLUE, true);
        export.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        export.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { exportReturns(); } });
        top.addView(export);
        content.addView(top, Ui.lpMatchWrap());

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 6));
        TextView title = Ui.tv(this, "回礼账本", 32f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        head.addView(title);
        TextView sub = Ui.tv(this, "独立总账 · 所有回礼都记录在这里，不计入任何礼金账簿", 13f, Ui.SECONDARY, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        head.addView(sub);
        content.addView(head, Ui.lpMatchWrap());

        List<ReturnRecord> all = store.getReturnRecords();
        final List<ReturnRecord> sorted = new ArrayList<>(all);
        Collections.sort(sorted, new Comparator<ReturnRecord>() {
            @Override public int compare(ReturnRecord a, ReturnRecord b) {
                String da = a == null || a.date == null ? "" : a.date.trim();
                String db = b == null || b.date == null ? "" : b.date.trim();
                if (da.isEmpty() && db.isEmpty()) return 0;
                if (da.isEmpty()) return 1;
                if (db.isEmpty()) return -1;
                int c = db.compareTo(da);
                if (c != 0) return c;
                String na = a == null || a.name == null ? "" : a.name;
                String nb = b == null || b.name == null ? "" : b.name;
                return na.compareTo(nb);
            }
        });

        // summary card
        LinearLayout sum = new LinearLayout(this);
        sum.setOrientation(LinearLayout.VERTICAL);
        sum.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        sum.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
        sum.addView(Ui.tv(this, "回礼总计", 12.5f, Ui.SECONDARY, false));
        TextView big = Ui.tv(this, Ui.totalMoney(store.returnTotal(), store.privacyMode), 29f, Ui.BRAND, true);
        big.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        sum.addView(big);
        String maskedNote = store.privacyMode ? " · 隐私模式已隐藏合计" : "";
        sum.addView(Ui.tv(this, "共 " + all.size() + " 笔回礼 · 同一人可多次记录" + maskedNote, 12.5f, Ui.SECONDARY, false));
        addCard(sum, 8, 6);

        // add button
        TextView add = Ui.tv(this, "＋ 添加回礼记录", 16f, 0xFFFFFFFF, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.BLUE, 12, 0, 0), 0x33FFFFFF));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addDialog(); }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        alp.setMargins(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 10));
        content.addView(add, alp);

        if (sorted.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 20), Ui.dp(this, 34), Ui.dp(this, 20), Ui.dp(this, 34));
            empty.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
            TextView t1 = Ui.tv(this, "还没有回礼记录", 16f, Ui.TEXT, true);
            t1.setGravity(Gravity.CENTER);
            empty.addView(t1);
            TextView t2 = Ui.tv(this, "点击上方「＋ 添加回礼记录」，填写姓名、金额与日期；\n以后每次回礼都可以继续添加，不会覆盖之前的记录。", 13f, Ui.SECONDARY, false);
            t2.setGravity(Gravity.CENTER);
            t2.setLineSpacing(Ui.dp(this, 3), 1f);
            t2.setPadding(0, Ui.dp(this, 8), 0, 0);
            empty.addView(t2);
            addCard(empty, 2, 8);
        } else {
            for (int i = 0; i < sorted.size(); i++) {
                content.addView(buildRecordCard(sorted.get(i)), cardLp(2, 5));
            }
        }

        TextView tip = Ui.tv(this, "回礼是独立账本：无论导入多少个礼金账簿，这里都是同一份总账；\n礼金账簿只统计礼金，不计入回礼。", 12f, Ui.TERTIARY, false);
        tip.setGravity(Gravity.CENTER);
        tip.setLineSpacing(Ui.dp(this, 3), 1f);
        tip.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 12));
        content.addView(tip, Ui.lpMatchWrap());
    }

    private View buildRecordCard(final ReturnRecord rec) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 15), Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 11));
        card.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.CARD, 14, 0, 0), 0x10000000));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = Ui.tv(this, rec.name == null || rec.name.trim().isEmpty() ? "未填姓名" : rec.name, 16.5f, Ui.TEXT, true);
        name.setSingleLine(true);
        row1.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amt = Ui.tv(this, rec.amount == null ? "金额未填" : Ui.money(rec.amount), 17f, Ui.BRAND, true);
        row1.addView(amt);
        card.addView(row1, Ui.lpMatchWrap());

        String date = rec.date == null || rec.date.trim().isEmpty() ? "未填日期" : rec.date.trim();
        TextView meta = Ui.tv(this, "回礼日期 " + date, 12.5f, Ui.SECONDARY, false);
        meta.setPadding(0, Ui.dp(this, 5), 0, 0);
        card.addView(meta);

        if (rec.note != null && !rec.note.trim().isEmpty()) {
            TextView note = Ui.tv(this, "备注：" + rec.note.trim(), 12.5f, Ui.SECONDARY, false);
            note.setPadding(0, Ui.dp(this, 3), 0, 0);
            card.addView(note);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        actions.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView edit = Ui.tv(this, "修改", 12.5f, Ui.BLUE, true);
        edit.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        edit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editDialog(rec); }
        });
        actions.addView(edit);
        TextView del = Ui.tv(this, "删除", 12.5f, Ui.RED, true);
        del.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmDelete(rec); }
        });
        actions.addView(del);
        card.addView(actions, Ui.lpMatchWrap());

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editDialog(rec); }
        });
        return card;
    }

    private void addDialog() {
        Ui.showReturnRecordDialog(this, false, "", null, today(), "", new Ui.OnReturnRecord() {
            @Override public void onSave(String name, double amount, String date, String note) {
                if (store.addReturnRecord(name, amount, date, note)) {
                    Toast.makeText(ReturnsActivity.this, "已添加回礼记录", Toast.LENGTH_SHORT).show();
                    buildUi();
                }
            }
            @Override public void onDelete() {}
        });
    }

    private void editDialog(final ReturnRecord rec) {
        if (rec == null) return;
        Ui.showReturnRecordDialog(this, true, rec.name, rec.amount, rec.date, rec.note, new Ui.OnReturnRecord() {
            @Override public void onSave(String name, double amount, String date, String note) {
                if (store.updateReturnRecord(rec.id, name, amount, date, note)) {
                    Toast.makeText(ReturnsActivity.this, "回礼记录已修改", Toast.LENGTH_SHORT).show();
                    buildUi();
                }
            }
            @Override public void onDelete() { confirmDelete(rec); }
        });
    }

    private void confirmDelete(final ReturnRecord rec) {
        if (rec == null) return;
        String label = (rec.name == null ? "" : rec.name) + " · "
                + (rec.amount == null ? "金额未填" : Ui.money(rec.amount))
                + (rec.date == null || rec.date.isEmpty() ? "" : " · " + rec.date);
        Ui.showAlert(this, "删除这条回礼记录？", label + "\n删除后不会影响其他回礼记录。", "删除", "取消", new Ui.OnAction() {
            @Override public void run() {
                if (store.deleteReturnRecord(rec.id)) {
                    Toast.makeText(ReturnsActivity.this, "回礼记录已删除", Toast.LENGTH_SHORT).show();
                    buildUi();
                }
            }
        });
    }

    private void exportReturns() {
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(new Date());
        it.putExtra(Intent.EXTRA_TITLE, "回礼账本_" + ts + ".xlsx");
        try { startActivityForResult(it, REQ_EXPORT); }
        catch (Exception e) { Ui.showAlert(this, "无法导出", String.valueOf(e.getMessage()), "好", null, null); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) throw new Exception("无法打开输出文件");
                store.exportReturnsXlsx(os);
                os.close();
                Toast.makeText(this, "回礼账本已导出 xlsx", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Ui.showAlert(this, "导出失败", String.valueOf(e.getMessage()), "好", null, null);
            }
        }
    }

    private static String today() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private void addCard(View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, topDp), Ui.dp(this, 16), Ui.dp(this, bottomDp));
        content.addView(v, lp);
    }

    private LinearLayout.LayoutParams cardLp(int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, topDp), Ui.dp(this, 16), Ui.dp(this, bottomDp));
        return lp;
    }
}