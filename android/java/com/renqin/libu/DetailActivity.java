package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.Locale;

/** Person detail page: fields, verification status and the page-bound photo. */
public class DetailActivity extends Activity {
    private AppStore store;
    private String detailId;
    private String ledgerId;
    private LedgerData.Detail detail;
    private TextView tvStatusHolder;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        detailId = getIntent().getStringExtra("detailId");
        ledgerId = getIntent().getStringExtra("ledgerId");
        if (ledgerId == null || ledgerId.isEmpty()) ledgerId = store.activeId;
        AppStore.Ledger lg = store.findLedger(ledgerId);
        detail = lg == null || lg.data == null ? null : lg.data.findDetail(detailId);
        if (detail == null) { finish(); return; }
        buildUi();
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Ui.dp(this, 36));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 明细", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView editBtn = Ui.tv(this, "编辑", 15.5f, Ui.BLUE, true);
        editBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        editBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { editDialog(); } });
        top.addView(editBtn);
        root.addView(top, Ui.lpMatchWrap());

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 6));
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvName = Ui.tv(this, detail.name, 30f, Ui.TEXT, true);
        tvName.setLetterSpacing(-0.02f);
        nameRow.addView(tvName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvStatusHolder = new TextView(this);
        updateStatusPill();
        tvStatusHolder.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { statusSheet(); } });
        nameRow.addView(tvStatusHolder);
        head.addView(nameRow, Ui.lpMatchWrap());

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        metaRow.addView(chip(detail.page.toUpperCase(Locale.ROOT)));
        metaRow.addView(space(Ui.dp(this, 6)));
        metaRow.addView(chip("原表第 " + detail.col + " 列"));
        metaRow.addView(space(Ui.dp(this, 6)));
        metaRow.addView(chip(hasPhoto() ? "本页照片" : "暂无照片"));
        head.addView(metaRow);
        root.addView(head, Ui.lpMatchWrap());

        LinearLayout amountCard = card();
        LinearLayout amountRow = new LinearLayout(this);
        amountRow.setOrientation(LinearLayout.HORIZONTAL);
        amountRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(Ui.tv(this, "礼金", 12.5f, Ui.SECONDARY, false));
        TextView amount = Ui.tv(this, detail.amount == null ? "未填" : Ui.money(detail.amount), 28f, Ui.BRAND, true);
        amount.setPadding(0, Ui.dp(this, 4), 0, 0);
        left.addView(amount);
        amountRow.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = Ui.tv(this, "礼金账簿", 12f, Ui.SECONDARY, false);
        badge.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        badge.setBackground(Ui.roundRect(this, Ui.FIELD_BG, 14, 0, 0));
        amountRow.addView(badge);
        amountCard.addView(amountRow, Ui.lpMatchWrap());
        if (detail.surname != null && !detail.surname.isEmpty()) {
            TextView sg = Ui.tv(this, "姓氏：" + detail.surname + " · 第 " + detail.seq + " 条", 12.5f, Ui.TERTIARY, false);
            sg.setPadding(0, Ui.dp(this, 10), 0, 0);
            amountCard.addView(sg);
        }
        addCard(root, amountCard);

        boolean pending = detail.pendingIssue != null && !detail.pendingIssue.isEmpty();
        if (pending || (detail.note != null && !detail.note.isEmpty())) {
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            info.setBackground(Ui.roundRect(this, pending ? Ui.YELLOW_BG : Ui.CARD, 16, pending ? Ui.YELLOW_BORDER : 0, pending ? 0.8f : 0));
            if (pending) {
                info.addView(Ui.tv(this, "待确认信息", 12.5f, Ui.YELLOW_TEXT, true));
                TextView issue = Ui.tv(this, detail.pendingIssue, 14.5f, Ui.YELLOW_TEXT, false);
                issue.setLineSpacing(Ui.dp(this, 3), 1f);
                issue.setPadding(0, Ui.dp(this, 6), 0, 0);
                info.addView(issue);
                TextView hint = Ui.tv(this, "点击上方状态标签可切换「已确认 / 待确认」", 11.5f, 0xFFA07A2A, false);
                hint.setPadding(0, Ui.dp(this, 8), 0, 0);
                info.addView(hint);
            } else {
                info.addView(Ui.tv(this, "备注", 12.5f, Ui.SECONDARY, false));
                TextView note = Ui.tv(this, detail.note, 15f, Ui.TEXT, false);
                note.setLineSpacing(Ui.dp(this, 3), 1f);
                note.setPadding(0, Ui.dp(this, 6), 0, 0);
                info.addView(note);
            }
            addCard(root, info);
        }
        if (pending && detail.note != null && !detail.note.isEmpty()) {
            LinearLayout noteCard = card();
            noteCard.addView(Ui.tv(this, "原备注", 12.5f, Ui.SECONDARY, false));
            TextView note = Ui.tv(this, detail.note, 14.5f, Ui.TEXT, false);
            note.setPadding(0, Ui.dp(this, 6), 0, 0);
            note.setLineSpacing(Ui.dp(this, 3), 1f);
            noteCard.addView(note);
            addCard(root, noteCard);
        }

        LinearLayout photoCard = card();
        LinearLayout photoHead = new LinearLayout(this);
        photoHead.setOrientation(LinearLayout.HORIZONTAL);
        photoHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView pt = Ui.tv(this, "账本原页", 17f, Ui.TEXT, true);
        photoHead.addView(pt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        photoHead.addView(Ui.tv(this, detail.page + " · " + (hasPhoto() ? "本页照片" : "暂无照片"), 12.5f, Ui.SECONDARY, false));
        photoCard.addView(photoHead, Ui.lpMatchWrap());

        FrameLayout photoWrap = new FrameLayout(this);
        photoWrap.setBackground(Ui.roundRect(this, 0xFFE9E5DE, 12, 0, 0));
        photoWrap.setClipToOutline(true);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(0xFFE9E5DE);
        photoWrap.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        InputStream pin = store.openPhoto(ledgerId, detail.page, detail.photo);
        if (pin != null) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            Bitmap bmp = BitmapFactory.decodeStream(pin, null, opts);
            try { pin.close(); } catch (Exception ignored) {}
            if (bmp != null) iv.setImageBitmap(bmp); else addMissingPhoto(photoWrap);
        } else {
            addMissingPhoto(photoWrap);
        }
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 218));
        plp.topMargin = Ui.dp(this, 12);
        photoCard.addView(photoWrap, plp);
        photoWrap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!hasPhoto()) { Toast.makeText(DetailActivity.this, "此页暂无照片", Toast.LENGTH_SHORT).show(); return; }
                Intent it = new Intent(DetailActivity.this, PhotoViewerActivity.class);
                it.putExtra("ledgerId", ledgerId);
                it.putExtra("page", detail.page);
                it.putExtra("photo", detail.photo);
                it.putExtra("title", detail.page + " · 本页照片 · " + detail.name);
                startActivity(it);
            }
        });
        TextView photoTip = Ui.tv(this, "点击照片可查看大图 · 双指缩放 / 双击放大", 12f, Ui.TERTIARY, false);
        photoTip.setPadding(0, Ui.dp(this, 9), 0, 0);
        photoCard.addView(photoTip);
        addCard(root, photoCard);

        LinearLayout tipCard = card();
        TextView tip = Ui.tv(this, "回礼已独立为「回礼账本」，不绑定任何礼金账簿；如需记录回礼，请到「我的 → 回礼记录」添加。", 13f, Ui.SECONDARY, false);
        tip.setLineSpacing(Ui.dp(this, 3), 1f);
        tipCard.addView(tip);
        addCard(root, tipCard);

        sv.addView(root);
        setContentView(sv);
    }

    private boolean hasPhoto() {
        return store.hasPhoto(ledgerId, detail.page, detail.photo);
    }

    private TextView chip(String text) {
        TextView t = Ui.tv(this, text, 12f, Ui.SECONDARY, false);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        t.setBackground(Ui.roundRect(this, 0xFFFFFFFF, 14, 0x14000000, 0.5f));
        return t;
    }

    private View space(int px) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(px, 1)); return v; }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 15), Ui.dp(this, 16), Ui.dp(this, 15));
        c.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
        return c;
    }

    private void addCard(LinearLayout root, View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(card, lp);
    }

    private void addMissingPhoto(FrameLayout wrap) {
        TextView t = Ui.tv(this, "此页暂无照片", 14f, Ui.SECONDARY, false);
        t.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        wrap.addView(t, lp);
    }

    private void updateStatusPill() {
        boolean confirmed = store.isConfirmed(detailId);
        tvStatusHolder.setText(confirmed ? "已确认" : "待确认");
        tvStatusHolder.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvStatusHolder.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvStatusHolder.setTextColor(confirmed ? Ui.GREEN_TEXT : Ui.YELLOW_TEXT);
        tvStatusHolder.setGravity(Gravity.CENTER);
        tvStatusHolder.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        tvStatusHolder.setBackground(Ui.roundRect(this, confirmed ? Ui.GREEN_BG : Ui.YELLOW_BG_STRONG, 20, confirmed ? 0x3334C759 : Ui.YELLOW_BORDER, 0.7f));
    }

    private void statusSheet() {
        boolean confirmed = store.isConfirmed(detailId);
        Ui.showActionSheet(this, detail.name, "当前：" + (confirmed ? "已确认（白色）" : "待确认（黄色）"),
                new String[]{"已确认（白色）", "待确认（黄色）"}, confirmed ? 0 : 1, -1,
                new Ui.OnSheetSelect() {
                    @Override public void onSelect(int index) {
                        store.setConfirmed(detailId, index == 0);
                        updateStatusPill();
                        Toast.makeText(DetailActivity.this, index == 0 ? "已标为已确认" : "已标为待确认", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void editDialog() {
        if (detail == null) return;
        String issue = detail.pendingIssue != null && !detail.pendingIssue.trim().isEmpty()
                ? detail.pendingIssue : (detail.uncertain == null ? "" : detail.uncertain);
        Ui.showDetailEditDialog(this, detail.name, detail.amount, detail.note, issue, new Ui.OnDetailEdit() {
            @Override public void onSave(String name, Double amount, String note, String issue) {
                if (store.updateDetail(detailId, name, amount, note, issue)) {
                    detail = store.data.findDetail(detailId);
                    if (detail != null) {
                        buildUi();
                        Toast.makeText(DetailActivity.this, "明细已保存", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });
    }
}