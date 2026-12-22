package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Photo import / recognition confirmation page.
 * The picked photo is already bound to the next page (p01, p02, ...) of the target ledger;
 * rows edited here are saved to that page and bound to the same photo.
 */
public class ImageImportActivity extends Activity {
    private AppStore store;
    private String ledgerId;
    private String page;
    private LinearLayout rowsBox;
    private final List<RowHolder> rowHolders = new ArrayList<>();
    private int nextAutoCol = 1;

    private static class RowHolder {
        LinearLayout card;
        EditText name, amount, note, col;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        ledgerId = getIntent().getStringExtra("ledgerId");
        page = LedgerData.normalizePage(getIntent().getStringExtra("page"));
        if (ledgerId == null || ledgerId.isEmpty()) ledgerId = store.activeId;
        AppStore.Ledger lg = store.findLedger(ledgerId);
        if (lg == null) { finish(); return; }
        buildUi(lg);
    }

    private void buildUi(AppStore.Ledger lg) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Ui.dp(this, 40));
        sv.addView(root);
        setContentView(sv);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 账簿", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView saveTop = Ui.tv(this, "保存", 15.5f, Ui.BLUE, true);
        saveTop.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        saveTop.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { saveRows(); } });
        top.addView(saveTop);
        root.addView(top, Ui.lpMatchWrap());

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 6));
        TextView title = Ui.tv(this, "图片识别 · " + page.toUpperCase(Locale.ROOT), 28f, Ui.TEXT, true);
        head.addView(title);
        TextView sub = Ui.tv(this, "账簿「" + lg.docName + "」· 本页照片已自动绑定为 " + page.toUpperCase(Locale.ROOT), 13f, Ui.SECONDARY, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        head.addView(sub);
        root.addView(head, Ui.lpMatchWrap());

        // photo preview
        LinearLayout photoCard = new LinearLayout(this);
        photoCard.setOrientation(LinearLayout.VERTICAL);
        photoCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        photoCard.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
        LinearLayout ph = new LinearLayout(this);
        ph.setOrientation(LinearLayout.HORIZONTAL);
        ph.setGravity(Gravity.CENTER_VERTICAL);
        ph.addView(Ui.tv(this, "本页照片", 15f, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ph.addView(Ui.tv(this, page.toUpperCase(Locale.ROOT) + " · 点击看大图", 12f, Ui.BLUE, true));
        photoCard.addView(ph, Ui.lpMatchWrap());
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Ui.roundRect(this, 0xFFE9E5DE, 12, 0, 0));
        frame.setClipToOutline(true);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        InputStream in = store.openPhoto(ledgerId, page, "user");
        if (in != null) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 4;
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            try { in.close(); } catch (Exception ignored) {}
            if (bmp != null) iv.setImageBitmap(bmp);
        }
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 190));
        flp.topMargin = Ui.dp(this, 10);
        photoCard.addView(frame, flp);
        frame.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent it = new Intent(ImageImportActivity.this, PhotoViewerActivity.class);
                it.putExtra("ledgerId", ledgerId);
                it.putExtra("page", page);
                it.putExtra("photo", "user");
                it.putExtra("title", page.toUpperCase(Locale.ROOT) + " · 本页照片");
                startActivity(it);
            }
        });
        root.addView(photoCard, cardLp(6, 8));

        // guidance card
        LinearLayout tip = new LinearLayout(this);
        tip.setOrientation(LinearLayout.VERTICAL);
        tip.setPadding(Ui.dp(this, 15), Ui.dp(this, 12), Ui.dp(this, 15), Ui.dp(this, 12));
        tip.setBackground(Ui.roundRect(this, 0xFFEAF3FF, 14, 0x22007AFF, 0.5f));
        TextView t1 = Ui.tv(this, "本页数据自动绑定 " + page.toUpperCase(Locale.ROOT) + " 与这张照片", 13.5f, Ui.BLUE, true);
        tip.addView(t1);
        TextView t2 = Ui.tv(this, "请对照照片核对/补录本页每行的姓名、礼金、备注与原表第几列；原表列号默认按 1、2、3… 顺序递增。保存后，这些明细都会绑定到 " + page.toUpperCase(Locale.ROOT) + "，在礼金明细 / 分页核对 / 待确认清单中点开即可看到这张照片。\n下一张照片导入时会自动绑定为下一序号页（" + store.nextPageForLedger(ledgerId).toUpperCase(Locale.ROOT) + "）。", 12.5f, 0xFF2B5B91, false);
        t2.setLineSpacing(Ui.dp(this, 3), 1f);
        t2.setPadding(0, Ui.dp(this, 6), 0, 0);
        tip.addView(t2);
        root.addView(tip, cardLp(0, 8));

        // existing rows (if any)
        rowsBox = new LinearLayout(this);
        rowsBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(rowsBox, Ui.lpMatchWrap());

        // load existing details of this page
        LedgerData.PageInfo pi = lg.data.findPage(page);
        List<LedgerData.Detail> existing = new ArrayList<>();
        if (lg.data != null) {
            for (LedgerData.Detail d : lg.data.details) if (page.equals(d.page)) existing.add(d);
        }
        if (existing.isEmpty()) {
            addRow("", null, "", 1);
        } else {
            java.util.Collections.sort(existing, new java.util.Comparator<LedgerData.Detail>() {
                @Override public int compare(LedgerData.Detail a, LedgerData.Detail b) { return Integer.compare(a.col, b.col); }
            });
            for (LedgerData.Detail d : existing) addRow(d.name, d.amount, d.note, d.col);
            nextAutoCol = 1;
            for (LedgerData.Detail d : existing) nextAutoCol = Math.max(nextAutoCol, d.col + 1);
        }

        TextView addRowBtn = Ui.tv(this, "＋ 添加一行", 15f, Ui.BLUE, true);
        addRowBtn.setGravity(Gravity.CENTER);
        addRowBtn.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        addRowBtn.setBackground(Ui.ripple(this, Ui.roundRect(this, 0xFFFFFFFF, 12, 0x33007AFF, 0.7f), 0x22007AFF));
        addRowBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                addRow("", null, "", nextAutoCol);
                scrollToBottom();
            }
        });
        root.addView(addRowBtn, cardLp(4, 8));

        TextView save = Ui.tv(this, "保存本页数据并绑定 " + page.toUpperCase(Locale.ROOT), 16f, 0xFFFFFFFF, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.BLUE, 12, 0, 0), 0x33FFFFFF));
        save.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { saveRows(); } });
        root.addView(save, cardLp(4, 12));

        TextView foot = Ui.tv(this, "所有明细保存到「" + lg.docName + "」账簿，并自动归入 " + page.toUpperCase(Locale.ROOT) + " 页核对；默认状态为待确认（黄色）。", 12f, Ui.TERTIARY, false);
        foot.setGravity(Gravity.CENTER);
        foot.setLineSpacing(Ui.dp(this, 3), 1f);
        foot.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        root.addView(foot, Ui.lpMatchWrap());
    }

    private void addRow(String name, Double amount, String note, int col) {
        if (nextAutoCol <= col) nextAutoCol = col + 1;
        final RowHolder h = new RowHolder();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 12));
        card.setBackground(Ui.roundRect(this, Ui.CARD, 14, 0, 0));
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        int idx = rowHolders.size() + 1;
        TextView label = Ui.tv(this, "第 " + idx + " 行", 13f, Ui.SECONDARY, true);
        r1.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView del = Ui.tv(this, "删除", 12.5f, Ui.RED, true);
        del.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), 0, Ui.dp(this, 2));
        r1.addView(del);
        card.addView(r1, Ui.lpMatchWrap());

        h.name = field("姓名 *", name, InputType.TYPE_CLASS_TEXT);
        card.addView(formRow("姓名", h.name), topMargin(Ui.dp(this, 8)));
        h.amount = field("礼金（元）", amount == null ? "" : Ui.plain(amount), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        card.addView(formRow("礼金", h.amount), topMargin(Ui.dp(this, 6)));
        h.note = field("备注", note, InputType.TYPE_CLASS_TEXT);
        card.addView(formRow("备注", h.note), topMargin(Ui.dp(this, 6)));
        h.col = field("原表列号", String.valueOf(col <= 0 ? idx : col), InputType.TYPE_CLASS_NUMBER);
        card.addView(formRow("第几列", h.col), topMargin(Ui.dp(this, 6)));
        h.card = card;

        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (rowHolders.size() <= 1) {
                    Toast.makeText(ImageImportActivity.this, "至少保留一行", Toast.LENGTH_SHORT).show();
                    return;
                }
                rowHolders.remove(h);
                rowsBox.removeView(card);
                renumberLabels();
            }
        });
        rowHolders.add(h);
        rowsBox.addView(card, cardLp(2, 5));
    }

    private void renumberLabels() {
        for (int i = 0; i < rowsBox.getChildCount(); i++) {
            View v = rowsBox.getChildAt(i);
            if (v instanceof LinearLayout) {
                View first = ((LinearLayout) v).getChildAt(0);
                if (first instanceof LinearLayout) {
                    View lbl = ((LinearLayout) first).getChildAt(0);
                    if (lbl instanceof TextView) ((TextView) lbl).setText("第 " + (i + 1) + " 行");
                }
            }
        }
    }

    private LinearLayout formRow(String label, EditText et) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = Ui.tv(this, label, 12.5f, Ui.SECONDARY, false);
        row.addView(l, new LinearLayout.LayoutParams(Ui.dp(this, 58), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private EditText field(String hint, String value, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value == null ? "" : value);
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14.5f);
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(Ui.TERTIARY);
        et.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        et.setBackground(Ui.roundRect(this, Ui.FIELD_BG, 9, 0x14000000, 0.5f));
        return et;
    }

    private LinearLayout.LayoutParams topMargin(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px;
        return lp;
    }

    private LinearLayout.LayoutParams cardLp(int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, topDp), Ui.dp(this, 16), Ui.dp(this, bottomDp));
        return lp;
    }

    private void scrollToBottom() {
        // no-op; ScrollView will keep focus on the new row
    }

    private void saveRows() {
        List<LedgerData.Detail> rows = new ArrayList<>();
        for (int i = 0; i < rowHolders.size(); i++) {
            RowHolder h = rowHolders.get(i);
            String nm = h.name.getText().toString().trim();
            String rawAmt = h.amount.getText().toString().trim().replace(",", "").replace("¥", "").replace("￥", "").replace("元", "");
            String note = h.note.getText().toString().trim();
            String rawCol = h.col.getText().toString().trim();
            if (nm.isEmpty() && rawAmt.isEmpty() && note.isEmpty()) continue;
            if (nm.isEmpty()) { h.name.setError("请填写姓名"); h.name.requestFocus(); return; }
            Double amount = null;
            if (!rawAmt.isEmpty()) {
                try { amount = Double.parseDouble(rawAmt); }
                catch (Exception e) { h.amount.setError("金额格式不正确"); h.amount.requestFocus(); return; }
                if (amount <= 0 || amount > 100000000d) { h.amount.setError("金额需大于 0"); h.amount.requestFocus(); return; }
                amount = LedgerData.round2(amount);
            }
            int col = i + 1;
            if (!rawCol.isEmpty()) {
                try { col = Integer.parseInt(rawCol); } catch (Exception ignored) {}
            }
            if (col <= 0) col = i + 1;
            LedgerData.Detail d = new LedgerData.Detail();
            d.name = nm;
            d.amount = amount;
            d.note = note;
            d.col = col;
            rows.add(d);
        }
        if (rows.isEmpty()) {
            Toast.makeText(this, "请至少填写一行姓名与礼金", Toast.LENGTH_SHORT).show();
            return;
        }
        store.setPageRows(ledgerId, page, rows);
        Toast.makeText(this, "已保存 " + rows.size() + " 条，绑定 " + page.toUpperCase(Locale.ROOT), Toast.LENGTH_SHORT).show();
        finish();
    }
}