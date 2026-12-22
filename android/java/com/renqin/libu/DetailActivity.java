package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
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

import java.io.File;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Person detail page.
 * Normal mode: one ledger record + its own note/photo + return records of this person.
 * 合计账本 mode: one card per source ledger record (amount, ledger badge, that ledger's note,
 * page photo, pXX / original column) + return records at the bottom.
 */
public class DetailActivity extends Activity {
    private static final int REQ_RETURN_PHOTO = 2102;

    private AppStore store;
    private boolean aggregateMode;
    private String personName = "";
    private String singleLedgerId = "";
    private String singleDetailId = "";
    private List<AppStore.AggregateEntry> entries = new ArrayList<>();
    private ScrollView scrollView;
    private Ui.ReturnPhotoSlot pendingPhotoSlot;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        aggregateMode = getIntent().getBooleanExtra("aggregate", false);
        if (aggregateMode) {
            personName = getIntent().getStringExtra("personName");
            if (personName == null) personName = "";
            personName = personName.trim();
            reloadEntries();
            if (entries.isEmpty()) { finish(); return; }
        } else {
            singleDetailId = getIntent().getStringExtra("detailId");
            singleLedgerId = getIntent().getStringExtra("ledgerId");
            if (singleLedgerId == null || singleLedgerId.isEmpty()) singleLedgerId = store.activeId;
            AppStore.Ledger lg = store.findLedger(singleLedgerId);
            LedgerData.Detail d = lg == null || lg.data == null ? null : lg.data.findDetail(singleDetailId);
            if (d == null) { finish(); return; }
            personName = d.name == null ? "" : d.name.trim();
            reloadEntries();
            if (entries.isEmpty()) { finish(); return; }
        }
        render(false);
    }

    private void reloadEntries() {
        entries = new ArrayList<>();
        if (aggregateMode) {
            entries.addAll(store.getDetailEntriesByName(personName));
        } else {
            AppStore.Ledger lg = store.findLedger(singleLedgerId);
            LedgerData.Detail d = lg == null || lg.data == null ? null : lg.data.findDetail(singleDetailId);
            if (lg != null && d != null) {
                entries.add(new AppStore.AggregateEntry(lg.id, lg.docName, lg, d));
                if (personName.isEmpty() && d.name != null) personName = d.name.trim();
            }
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_RETURN_PHOTO && resultCode == RESULT_OK && data != null && pendingPhotoSlot != null) {
            Uri uri = data.getData();
            if (uri != null) pendingPhotoSlot.setPicked(uri);
            pendingPhotoSlot = null;
        }
    }

    private void render(boolean scrollToBottom) {
        final int keepY = scrollView == null ? 0 : scrollView.getScrollY();
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Ui.dp(this, 36));

        // top bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 明细", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        if (!aggregateMode && !entries.isEmpty()) {
            TextView editBtn = Ui.tv(this, "编辑", 15.5f, Ui.BLUE, true);
            editBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            editBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!entries.isEmpty()) editEntryDialog(entries.get(0));
                }
            });
            top.addView(editBtn);
        }
        root.addView(top, Ui.lpMatchWrap());

        // header
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 6));
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvName = Ui.tv(this, personName.isEmpty() ? "（未命名）" : personName, 30f, Ui.TEXT, true);
        tvName.setLetterSpacing(-0.02f);
        nameRow.addView(tvName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (aggregateMode) {
            HashSet<String> lids = new HashSet<>();
            for (AppStore.AggregateEntry e : entries) lids.add(e.ledgerId);
            TextView cntPill = Ui.tv(this, lids.size() + " 个账本", 12f, Ui.BLUE, true);
            cntPill.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
            cntPill.setBackground(Ui.roundRect(this, 0xFFEAF3FF, 20, 0, 0));
            nameRow.addView(cntPill);
        } else if (!entries.isEmpty()) {
            final AppStore.AggregateEntry only = entries.get(0);
            boolean confirmed = store.isConfirmedIn(only.ledgerId, only.detail.id);
            TextView statusPill = makeStatusPill(confirmed);
            statusPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { statusSheet(only); }
            });
            nameRow.addView(statusPill);
        }
        head.addView(nameRow, Ui.lpMatchWrap());

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        metaRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        if (aggregateMode) {
            double total = 0;
            boolean hasAmount = false;
            for (AppStore.AggregateEntry e : entries) {
                if (e.detail != null && e.detail.amount != null) {
                    total += e.detail.amount;
                    hasAmount = true;
                }
            }
            metaRow.addView(chip("共 " + entries.size() + " 笔记录"));
            metaRow.addView(space(Ui.dp(this, 6)));
            metaRow.addView(chip("合计 " + (hasAmount ? Ui.totalMoney(LedgerData.round2(total), store.privacyMode) : "—")));
        } else if (!entries.isEmpty()) {
            AppStore.AggregateEntry only = entries.get(0);
            metaRow.addView(chip(only.detail.page.toUpperCase(Locale.ROOT)));
            metaRow.addView(space(Ui.dp(this, 6)));
            metaRow.addView(chip("原表第 " + only.detail.col + " 列"));
            metaRow.addView(space(Ui.dp(this, 6)));
            metaRow.addView(chip(hasPhoto(only) ? "本页照片" : "暂无照片"));
        }
        head.addView(metaRow);
        root.addView(head, Ui.lpMatchWrap());

        // one card per source ledger record
        for (int i = 0; i < entries.size(); i++) {
            addCard(root, buildLedgerCard(entries.get(i)));
        }

        // return-gift records section (always present, normal and aggregate modes)
        addCard(root, buildReturnCard());

        sv.addView(root);
        setContentView(sv);
        scrollView = sv;
        final ScrollView finalSv = sv;
        sv.post(new Runnable() {
            @Override public void run() {
                if (scrollToBottom) finalSv.fullScroll(View.FOCUS_DOWN);
                else finalSv.scrollTo(0, keepY);
            }
        });
    }

    private TextView makeStatusPill(boolean confirmed) {
        TextView t = Ui.tv(this, confirmed ? "已确认" : "待确认", 12.5f, confirmed ? Ui.GREEN_TEXT : Ui.YELLOW_TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        t.setBackground(Ui.roundRect(this, confirmed ? Ui.GREEN_BG : Ui.YELLOW_BG_STRONG, 20,
                confirmed ? 0x3334C759 : Ui.YELLOW_BORDER, 0.7f));
        return t;
    }

    private View buildLedgerCard(final AppStore.AggregateEntry entry) {
        final LedgerData.Detail d = entry.detail;
        LinearLayout c = card();

        // card header: seq hint left, status pill (aggregate) + edit link right
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        String headText = (d.surname == null || d.surname.trim().isEmpty() ? "" : "姓氏：" + d.surname + " · ")
                + "第 " + d.seq + " 条";
        topRow.addView(Ui.tv(this, headText, 12f, Ui.TERTIARY, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (aggregateMode) {
            boolean confirmed = store.isConfirmedIn(entry.ledgerId, d.id);
            TextView st = makeStatusPill(confirmed);
            st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            st.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
            st.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { statusSheet(entry); }
            });
            topRow.addView(st);
        }
        TextView edit = Ui.tv(this, "编辑", 13f, Ui.BLUE, true);
        edit.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4));
        edit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editEntryDialog(entry); }
        });
        topRow.addView(edit);
        c.addView(topRow, Ui.lpMatchWrap());

        // amount row: "礼金" + amount + gray ledger-name badge right after the amount
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(0, Ui.dp(this, 4), 0, 0);
        left.addView(Ui.tv(this, "礼金", 12.5f, Ui.SECONDARY, false));
        LinearLayout amtLine = new LinearLayout(this);
        amtLine.setOrientation(LinearLayout.HORIZONTAL);
        amtLine.setGravity(Gravity.CENTER_VERTICAL);
        amtLine.setPadding(0, Ui.dp(this, 4), 0, 0);
        TextView amount = Ui.tv(this, d.amount == null ? "未填" : Ui.money(d.amount), 28f,
                d.amount == null ? Ui.ORANGE : Ui.BRAND, true);
        amtLine.addView(amount);
        TextView ledgerBadge = Ui.tv(this,
                entry.ledgerName == null || entry.ledgerName.trim().isEmpty() ? "未命名账本" : entry.ledgerName.trim(),
                12f, Ui.SECONDARY, false);
        ledgerBadge.setSingleLine(true);
        ledgerBadge.setEllipsize(TextUtils.TruncateAt.END);
        ledgerBadge.setMaxWidth(Ui.dp(this, 170));
        ledgerBadge.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        ledgerBadge.setBackground(Ui.roundRect(this, 0xFFEFEFF4, 20, 0x14000000, 0.5f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = Ui.dp(this, 8);
        amtLine.addView(ledgerBadge, blp);
        left.addView(amtLine, Ui.lpMatchWrap());
        c.addView(left, Ui.lpMatchWrap());

        // page + column chips
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        metaRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        metaRow.addView(chip(d.page.toUpperCase(Locale.ROOT)));
        metaRow.addView(space(Ui.dp(this, 6)));
        metaRow.addView(chip("原表第 " + d.col + " 列"));
        c.addView(metaRow, Ui.lpMatchWrap());

        // note inside this ledger's own card (each ledger shows its own note)
        c.addView(divider());
        c.addView(Ui.tv(this, "备注", 12.5f, Ui.SECONDARY, false));
        String note = d.note == null ? "" : d.note.trim();
        TextView noteTv = Ui.tv(this, note.isEmpty() ? "无备注" : note, note.isEmpty() ? 13.5f : 14.5f,
                note.isEmpty() ? Ui.TERTIARY : Ui.TEXT, false);
        noteTv.setLineSpacing(Ui.dp(this, 3), 1f);
        noteTv.setPadding(0, Ui.dp(this, 5), 0, 0);
        c.addView(noteTv, Ui.lpMatchWrap());

        String issue = d.pendingIssue == null ? "" : d.pendingIssue.trim();
        if (!issue.isEmpty()) {
            LinearLayout pendingBox = new LinearLayout(this);
            pendingBox.setOrientation(LinearLayout.VERTICAL);
            pendingBox.setPadding(Ui.dp(this, 11), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 9));
            pendingBox.setBackground(Ui.roundRect(this, Ui.YELLOW_BG, 10, Ui.YELLOW_BORDER, 0.7f));
            pendingBox.addView(Ui.tv(this, "待确认信息", 11.5f, Ui.YELLOW_TEXT, true));
            TextView isTv = Ui.tv(this, issue, 13f, Ui.YELLOW_TEXT, false);
            isTv.setLineSpacing(Ui.dp(this, 2), 1f);
            isTv.setPadding(0, Ui.dp(this, 4), 0, 0);
            pendingBox.addView(isTv, Ui.lpMatchWrap());
            LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pblp.topMargin = Ui.dp(this, 9);
            c.addView(pendingBox, pblp);
        }

        // original page photo inside this ledger card
        c.addView(divider());

        LinearLayout photoHead = new LinearLayout(this);
        photoHead.setOrientation(LinearLayout.HORIZONTAL);
        photoHead.setGravity(Gravity.CENTER_VERTICAL);
        photoHead.setPadding(0, Ui.dp(this, 2), 0, 0);
        photoHead.addView(Ui.tv(this, "账本原页", 16f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean hasPh = hasPhoto(entry);
        photoHead.addView(Ui.tv(this, d.page.toUpperCase(Locale.ROOT) + " · " + (hasPh ? "本页照片" : "暂无照片"),
                12.5f, Ui.SECONDARY, false));
        c.addView(photoHead, Ui.lpMatchWrap());

        FrameLayout photoWrap = new FrameLayout(this);
        photoWrap.setBackground(Ui.roundRect(this, 0xFFE9E5DE, 12, 0, 0));
        photoWrap.setClipToOutline(true);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(0xFFE9E5DE);
        photoWrap.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        InputStream pin = store.openPhoto(entry.ledgerId, d.page, d.photo);
        if (pin != null) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            Bitmap bmp = BitmapFactory.decodeStream(pin, null, opts);
            try { pin.close(); } catch (Exception ignored) {}
            if (bmp != null) iv.setImageBitmap(bmp); else addMissingPhoto(photoWrap);
        } else {
            addMissingPhoto(photoWrap);
        }
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 205));
        plp.topMargin = Ui.dp(this, 10);
        c.addView(photoWrap, plp);
        photoWrap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!hasPhoto(entry)) {
                    Toast.makeText(DetailActivity.this, "此页暂无照片", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent it = new Intent(DetailActivity.this, PhotoViewerActivity.class);
                it.putExtra("ledgerId", entry.ledgerId);
                it.putExtra("page", d.page);
                it.putExtra("photo", d.photo);
                it.putExtra("title", entry.ledgerName + " · " + d.page.toUpperCase(Locale.ROOT) + " · 本页照片 · " + d.name);
                startActivity(it);
            }
        });
        TextView photoTip = Ui.tv(this, "点击照片可查看大图 · 双指缩放 / 双击放大", 12f, Ui.TERTIARY, false);
        photoTip.setPadding(0, Ui.dp(this, 8), 0, 0);
        c.addView(photoTip, Ui.lpMatchWrap());
        return c;
    }

    private boolean hasPhoto(AppStore.AggregateEntry entry) {
        return entry != null && entry.detail != null
                && store.hasPhoto(entry.ledgerId, entry.detail.page, entry.detail.photo);
    }

    private View divider() {
        View div = new View(this);
        div.setBackgroundColor(Ui.SEPARATOR);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f)));
        lp.topMargin = Ui.dp(this, 12);
        lp.bottomMargin = Ui.dp(this, 10);
        div.setLayoutParams(lp);
        return div;
    }

    private View buildReturnCard() {
        LinearLayout c = card();
        List<ReturnRecord> recs = store.getReturnRecordsByName(personName);

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        headRow.addView(Ui.tv(this, "回礼记录", 17f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView addBtn = Ui.tv(this, "＋ 添加回礼", 13.5f, Ui.BLUE, true);
        addBtn.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 2), Ui.dp(this, 5));
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addReturnDialog(); }
        });
        headRow.addView(addBtn);
        c.addView(headRow, Ui.lpMatchWrap());

        int normalCount = 0, proxyCount = 0;
        double proxyTotal = 0;
        for (ReturnRecord r : recs) {
            if (r == null) continue;
            if (r.proxy) {
                proxyCount++;
                if (r.amount != null) proxyTotal += r.amount;
            } else {
                normalCount++;
            }
        }
        proxyTotal = LedgerData.round2(proxyTotal);
        double total = store.returnTotalForName(personName);
        String sumText = "共回礼 " + normalCount + " 次"
                + (normalCount == 0 ? "" : " · 合计 " + Ui.totalMoney(total, store.privacyMode))
                + (proxyCount > 0 ? " · 含代登 " + proxyCount + " 次（代登 " + Ui.totalMoney(proxyTotal, store.privacyMode) + "，不计入合计）" : "");
        TextView sub = Ui.tv(this, sumText, 12.5f, Ui.SECONDARY, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        c.addView(sub, Ui.lpMatchWrap());

        if (recs.isEmpty()) {
            TextView empty = Ui.tv(this, "还没有回礼记录。点击右上角「＋ 添加回礼」记录回礼时间与金额；记录会自动写入独立回礼账本，并同步到底栏「回礼」和回礼统计。",
                    12.5f, Ui.TERTIARY, false);
            empty.setLineSpacing(Ui.dp(this, 3), 1f);
            empty.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
            c.addView(empty, Ui.lpMatchWrap());
            return c;
        }

        for (int i = 0; i < recs.size(); i++) {
            final ReturnRecord rec = recs.get(i);
            c.addView(divider());
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            String dateText = rec.date == null || rec.date.trim().isEmpty() ? "日期未填" : rec.date.trim();
            LinearLayout recHead = new LinearLayout(this);
            recHead.setOrientation(LinearLayout.HORIZONTAL);
            recHead.setGravity(Gravity.CENTER_VERTICAL);
            recHead.addView(Ui.tv(this, dateText + " · 第 " + (i + 1) + " 次", 14f, Ui.TEXT, true));
            if (rec.proxy) {
                TextView badge = Ui.tv(this, "代登", 10.5f, Ui.YELLOW_TEXT, true);
                badge.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
                badge.setBackground(Ui.roundRect(this, Ui.YELLOW_BG_STRONG, 10, Ui.YELLOW_BORDER, 0.6f));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.leftMargin = Ui.dp(this, 7);
                recHead.addView(badge, blp);
            }
            left.addView(recHead);
            String note = rec.note == null ? "" : rec.note.trim();
            if (!note.isEmpty()) {
                TextView nt = Ui.tv(this, note, 12.5f, Ui.SECONDARY, false);
                nt.setPadding(0, Ui.dp(this, 4), 0, 0);
                nt.setLineSpacing(Ui.dp(this, 2), 1f);
                left.addView(nt, Ui.lpMatchWrap());
            }
            if (rec.photo != null && !rec.photo.isEmpty() && store.returnPhotoFile(rec.id).exists()) {
                TextView photoLink = Ui.tv(this, "查看备注图片 ›", 12.5f, Ui.BLUE, true);
                photoLink.setPadding(0, Ui.dp(this, 5), 0, 0);
                photoLink.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { openReturnPhoto(rec); }
                });
                left.addView(photoLink);
            }
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView amt = Ui.tv(this, rec.amount == null ? "—" : Ui.money(rec.amount), 17f, Ui.BRAND, true);
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            al.leftMargin = Ui.dp(this, 10);
            row.addView(amt, al);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { editReturnDialog(rec); }
            });
            c.addView(row, Ui.lpMatchWrap());
        }
        TextView hint = Ui.tv(this, "点击某条回礼可修改或删除 · 记录与底栏「回礼」及回礼统计实时同步",
                11.5f, Ui.TERTIARY, false);
        hint.setPadding(0, Ui.dp(this, 10), 0, 0);
        c.addView(hint, Ui.lpMatchWrap());
        return c;
    }

    private void addReturnDialog() {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
        Ui.showReturnRecordDialog(this, false, personName, null, today, "", false, null,
                new Ui.ReturnPhotoPicker() {
                    @Override public void pickPhoto(Ui.ReturnPhotoSlot slot) { launchReturnPhotoPicker(slot); }
                },
                new Ui.OnReturnRecord() {
                    @Override public void onSave(String name, double amount, String date, String note, boolean proxy, Uri newPhotoUri, boolean removePhoto) {
                        ReturnRecord created = store.addReturnRecordRecord(name, amount, date, note, proxy);
                        if (created == null) {
                            Toast.makeText(DetailActivity.this, "保存失败，请检查姓名与金额", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean photoOk = true;
                        if (newPhotoUri != null) {
                            photoOk = PhotoStore.saveReturnPhoto(DetailActivity.this, store, created.id, newPhotoUri)
                                    && store.markReturnPhoto(created.id);
                        }
                        if (photoOk) Toast.makeText(DetailActivity.this, proxy ? "已添加代登回礼记录" : "已添加回礼记录", Toast.LENGTH_SHORT).show();
                        else Toast.makeText(DetailActivity.this, "记录已保存，但备注图片保存失败", Toast.LENGTH_LONG).show();
                        render(true);
                    }
                    @Override public void onDelete() {}
                });
    }

    private void editReturnDialog(final ReturnRecord rec) {
        if (rec == null) return;
        File pf = store.returnPhotoFile(rec.id);
        final boolean hasExisting = rec.photo != null && !rec.photo.isEmpty() && pf.exists();
        Ui.showReturnRecordDialog(this, true, rec.name, rec.amount, rec.date, rec.note, rec.proxy,
                hasExisting ? pf.getAbsolutePath() : null,
                new Ui.ReturnPhotoPicker() {
                    @Override public void pickPhoto(Ui.ReturnPhotoSlot slot) { launchReturnPhotoPicker(slot); }
                },
                new Ui.OnReturnRecord() {
                    @Override public void onSave(String name, double amount, String date, String note, boolean proxy, Uri newPhotoUri, boolean removePhoto) {
                        if (!store.updateReturnRecord(rec.id, name, amount, date, note, proxy)) {
                            Toast.makeText(DetailActivity.this, "保存失败，请检查姓名与金额", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean photoOk = true;
                        if (newPhotoUri != null) {
                            photoOk = PhotoStore.saveReturnPhoto(DetailActivity.this, store, rec.id, newPhotoUri)
                                    && store.markReturnPhoto(rec.id);
                        } else if (removePhoto) {
                            store.clearReturnPhoto(rec.id);
                        }
                        if (photoOk) Toast.makeText(DetailActivity.this, "回礼记录已修改", Toast.LENGTH_SHORT).show();
                        else Toast.makeText(DetailActivity.this, "记录已修改，但备注图片保存失败", Toast.LENGTH_LONG).show();
                        render(false);
                    }
                    @Override public void onDelete() { confirmDeleteReturn(rec); }
                });
    }

    private void confirmDeleteReturn(final ReturnRecord rec) {
        if (rec == null) return;
        String label = (rec.name == null ? "" : rec.name) + " · "
                + (rec.amount == null ? "金额未填" : Ui.money(rec.amount))
                + (rec.date == null || rec.date.isEmpty() ? "" : " · " + rec.date);
        Ui.showAlert(this, "删除这条回礼记录？", label + "\n删除后不会影响其他回礼记录，备注图片也会一并删除。", "删除", "取消", new Ui.OnAction() {
            @Override public void run() {
                if (store.deleteReturnRecord(rec.id)) {
                    Toast.makeText(DetailActivity.this, "回礼记录已删除", Toast.LENGTH_SHORT).show();
                    render(false);
                }
            }
        });
    }

    private void launchReturnPhotoPicker(Ui.ReturnPhotoSlot slot) {
        pendingPhotoSlot = slot;
        try {
            startActivityForResult(PhotoStore.galleryImagePickIntent(), REQ_RETURN_PHOTO);
        } catch (Exception e1) {
            try {
                startActivityForResult(PhotoStore.fallbackImagePickIntent(), REQ_RETURN_PHOTO);
            } catch (Exception e2) {
                pendingPhotoSlot = null;
                Ui.showAlert(this, "无法打开图库", "请确认设备已安装相册 / 图库应用。\n" + e2.getMessage(), "好", null, null);
            }
        }
    }

    private void openReturnPhoto(ReturnRecord rec) {
        if (rec == null) return;
        File f = store.returnPhotoFile(rec.id);
        if (rec.photo == null || rec.photo.isEmpty() || !f.exists()) {
            Toast.makeText(this, "这条回礼没有备注图片", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent it = new Intent(this, PhotoViewerActivity.class);
        it.putExtra("returnId", rec.id);
        it.putExtra("title", "回礼备注图片" + (rec.name == null || rec.name.trim().isEmpty() ? "" : " · " + rec.name.trim()));
        startActivity(it);
    }

    private TextView chip(String text) {
        TextView t = Ui.tv(this, text, 12f, Ui.SECONDARY, false);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        t.setBackground(Ui.roundRect(this, 0xFFFFFFFF, 14, 0x14000000, 0.5f));
        return t;
    }

    private View space(int px) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(px, 1));
        return v;
    }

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

    private void statusSheet(final AppStore.AggregateEntry entry) {
        final boolean confirmed = store.isConfirmedIn(entry.ledgerId, entry.detail.id);
        String issue = entry.detail.pendingIssue == null ? "" : entry.detail.pendingIssue;
        String sub = entry.ledgerName + " · " + entry.detail.page + " · 第" + entry.detail.col + "列"
                + (issue.isEmpty() ? "" : " · " + issue);
        Ui.showActionSheet(this, entry.detail.name, sub,
                new String[]{"已确认（白色）", "待确认（黄色）"}, confirmed ? 0 : 1, -1,
                new Ui.OnSheetSelect() {
                    @Override public void onSelect(int index) {
                        store.setConfirmedIn(entry.ledgerId, entry.detail.id, index == 0);
                        reloadEntries();
                        render(false);
                        Toast.makeText(DetailActivity.this, index == 0 ? "已标为已确认" : "已标为待确认", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void editEntryDialog(final AppStore.AggregateEntry entry) {
        if (entry == null || entry.detail == null) return;
        final LedgerData.Detail d = entry.detail;
        String issue = d.pendingIssue != null && !d.pendingIssue.trim().isEmpty()
                ? d.pendingIssue : (d.uncertain == null ? "" : d.uncertain);
        Ui.showDetailEditDialog(this, d.name, d.amount, d.note, issue, new Ui.OnDetailEdit() {
            @Override public void onSave(String name, Double amount, String note, String issue) {
                if (store.updateDetailIn(entry.ledgerId, d.id, name, amount, note, issue)) {
                    String newName = name == null ? "" : name.trim();
                    if (!newName.isEmpty() && !newName.equals(personName)) personName = newName;
                    reloadEntries();
                    if (entries.isEmpty()) { finish(); return; }
                    render(false);
                    Toast.makeText(DetailActivity.this, "明细已保存", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(DetailActivity.this, "保存失败：请检查姓名或金额", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}