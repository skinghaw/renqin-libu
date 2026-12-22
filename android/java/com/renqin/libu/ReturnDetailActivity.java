package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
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

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 回礼账本详细页（与礼金账本 DetailActivity 独立）：显示某一位的全部回礼情况、
 * 日期、备注与备注图片，并可添加 / 修改 / 删除回礼记录。
 */
public class ReturnDetailActivity extends Activity {
    private static final int REQ_RETURN_PHOTO = 2103;

    private AppStore store;
    private String personName = "";
    private boolean showProxy = false;
    private boolean onlyProxy = false;
    private LinearLayout content;
    private Ui.ReturnPhotoSlot pendingPhotoSlot;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        personName = getIntent().getStringExtra("name");
        if (personName == null) personName = "";
        personName = personName.trim();
        showProxy = getIntent().getBooleanExtra("showProxy", false);
        onlyProxy = getIntent().getBooleanExtra("onlyProxy", false);
        if (onlyProxy) showProxy = true;

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(this, 40));
        sv.addView(content);
        setContentView(sv);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        if (store != null && content != null) render();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_RETURN_PHOTO) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null && pendingPhotoSlot != null) {
                pendingPhotoSlot.setPicked(data.getData());
            }
            pendingPhotoSlot = null;
        }
    }

    private void render() {
        if (content == null || store == null) return;
        content.removeAllViews();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 返回", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        content.addView(top, Ui.lpMatchWrap());

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 8));
        String shownName = personName.isEmpty() ? "未填姓名" : personName;
        TextView title = Ui.tv(this, shownName + " 的回礼情况", 28f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        head.addView(title);
        TextView sub = Ui.tv(this, "回礼账本详细页 · 独立于礼金账本 · "
                        + (onlyProxy ? "仅看代登" : (showProxy ? "查看代登" : "不看代登")),
                12.5f, Ui.SECONDARY, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        head.addView(sub);
        content.addView(head, Ui.lpMatchWrap());

        final List<ReturnRecord> all = store.getReturnRecordsByName(personName);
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
                String ia = a == null || a.id == null ? "" : a.id;
                String ib = b == null || b.id == null ? "" : b.id;
                return ib.compareTo(ia);
            }
        });

        List<ReturnRecord> visible = new ArrayList<>();
        int normalCount = 0, proxyCount = 0;
        double normalTotal = 0, proxyTotal = 0;
        for (ReturnRecord r : sorted) {
            if (r == null) continue;
            if (r.proxy) {
                proxyCount++;
                if (r.amount != null) proxyTotal += r.amount;
                if (showProxy) visible.add(r);
            } else {
                normalCount++;
                if (r.amount != null) normalTotal += r.amount;
                if (!onlyProxy) visible.add(r);
            }
        }
        normalTotal = LedgerData.round2(normalTotal);
        proxyTotal = LedgerData.round2(proxyTotal);

        LinearLayout sum = new LinearLayout(this);
        sum.setOrientation(LinearLayout.VERTICAL);
        sum.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        sum.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
        if (onlyProxy) {
            sum.addView(Ui.tv(this, "代登总计 · 仅看代登", 12.5f, Ui.SECONDARY, false));
            TextView big = Ui.tv(this, Ui.totalMoney(proxyTotal, store.privacyMode), 27f, Ui.YELLOW_TEXT, true);
            big.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            sum.addView(big);
            sum.addView(Ui.tv(this, "共代登 " + proxyCount + " 次（不计入回礼总计）", 12.5f, Ui.SECONDARY, false));
            TextView normalNote = Ui.tv(this, "仅显示代登数据 · 普通回礼 " + normalCount + " 次不在此页显示", 11.5f, Ui.TERTIARY, false);
            normalNote.setPadding(0, Ui.dp(this, 4), 0, 0);
            sum.addView(normalNote);
        } else {
            sum.addView(Ui.tv(this, "回礼总计", 12.5f, Ui.SECONDARY, false));
            TextView big = Ui.tv(this, Ui.totalMoney(normalTotal, store.privacyMode), 27f, Ui.BRAND, true);
            big.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            sum.addView(big);
            if (showProxy) {
                TextView proxyLine = Ui.tv(this, "代登总计 " + Ui.totalMoney(proxyTotal, store.privacyMode)
                        + " · " + proxyCount + " 笔（不计入回礼总计）", 12.5f, Ui.YELLOW_TEXT, true);
                proxyLine.setPadding(0, 0, 0, Ui.dp(this, 4));
                sum.addView(proxyLine);
            }
            String countText = "共回礼 " + normalCount + " 次";
            if (showProxy) countText += " · 另有代登 " + proxyCount + " 次";
            sum.addView(Ui.tv(this, countText, 12f, Ui.SECONDARY, false));
        }
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 6));
        content.addView(sum, slp);

        TextView add = Ui.tv(this, "＋ 添加回礼记录", 15.5f, 0xFFFFFFFF, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.BLUE, 12, 0, 0), 0x33FFFFFF));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addDialog(); }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        alp.setMargins(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 10));
        content.addView(add, alp);

        TextView section = Ui.tv(this, "回礼记录（" + visible.size() + "）", 13f, Ui.SECONDARY, true);
        section.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 4));
        content.addView(section, Ui.lpMatchWrap());

        if (visible.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 18), Ui.dp(this, 28), Ui.dp(this, 18), Ui.dp(this, 28));
            empty.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
            String emptyTitle;
            if (normalCount == 0 && proxyCount == 0) emptyTitle = "还没有回礼记录";
            else if (onlyProxy) emptyTitle = "暂无代登回礼记录";
            else emptyTitle = "暂无普通回礼记录";
            TextView t1 = Ui.tv(this, emptyTitle, 15.5f, Ui.TEXT, true);
            t1.setGravity(Gravity.CENTER);
            empty.addView(t1);
            String emptyDesc = onlyProxy
                    ? "当前为「仅看代登」；可切换回礼账本「查看代登」查看普通回礼，添加时打开「代登记录」开关可记录代登回礼。"
                    : "点击上方「＋ 添加回礼记录」，可填写日期、金额、备注并添加备注图片；记录会同步到回礼账本。";
            TextView t2 = Ui.tv(this, emptyDesc, 12.5f, Ui.SECONDARY, false);
            t2.setGravity(Gravity.CENTER);
            t2.setLineSpacing(Ui.dp(this, 3), 1f);
            t2.setPadding(0, Ui.dp(this, 8), 0, 0);
            empty.addView(t2);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.setMargins(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 8));
            content.addView(empty, elp);
            return;
        }

        for (int i = 0; i < visible.size(); i++) {
            final ReturnRecord rec = visible.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(Ui.dp(this, 15), Ui.dp(this, 13), Ui.dp(this, 15), Ui.dp(this, 11));
            card.setBackground(Ui.roundRect(this, Ui.CARD, 14, 0, 0));

            LinearLayout row1 = new LinearLayout(this);
            row1.setOrientation(LinearLayout.HORIZONTAL);
            row1.setGravity(Gravity.CENTER_VERTICAL);
            String date = rec.date == null || rec.date.trim().isEmpty() ? "未填日期" : rec.date.trim();
            LinearLayout leftHead = new LinearLayout(this);
            leftHead.setOrientation(LinearLayout.VERTICAL);
            leftHead.addView(Ui.tv(this, date + " · 第 " + (i + 1) + " 次", 14.5f, Ui.TEXT, true));
            if (rec.proxy) {
                TextView badge = Ui.tv(this, "代登", 10.5f, Ui.YELLOW_TEXT, true);
                badge.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
                badge.setBackground(Ui.roundRect(this, Ui.YELLOW_BG_STRONG, 10, Ui.YELLOW_BORDER, 0.6f));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.topMargin = Ui.dp(this, 4);
                leftHead.addView(badge, blp);
            }
            row1.addView(leftHead, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView amt = Ui.tv(this, rec.amount == null ? "—" : Ui.money(rec.amount), 18f, Ui.BRAND, true);
            row1.addView(amt);
            card.addView(row1, Ui.lpMatchWrap());

            if (rec.note != null && !rec.note.trim().isEmpty()) {
                TextView note = Ui.tv(this, "备注：" + rec.note.trim(), 13f, Ui.SECONDARY, false);
                note.setPadding(0, Ui.dp(this, 6), 0, 0);
                note.setLineSpacing(Ui.dp(this, 2), 1f);
                card.addView(note, Ui.lpMatchWrap());
            }

            final File pf = store.returnPhotoFile(rec.id);
            final boolean hasPhoto = rec.photo != null && !rec.photo.isEmpty() && pf.exists();
            if (hasPhoto) {
                LinearLayout photoRow = new LinearLayout(this);
                photoRow.setOrientation(LinearLayout.HORIZONTAL);
                photoRow.setGravity(Gravity.CENTER_VERTICAL);
                photoRow.setPadding(0, Ui.dp(this, 8), 0, 0);
                photoRow.setBackground(Ui.ripple(this, Ui.roundRect(this, 0x00000000, 10, 0, 0), 0x10000000));

                FrameLayout thumb = new FrameLayout(this);
                thumb.setBackground(Ui.roundRect(this, 0xFFE5E5EA, 10, 0, 0));
                thumb.setClipToOutline(true);
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                Bitmap bmp = PhotoStore.decodeFilePreview(pf, 360);
                if (bmp != null) iv.setImageBitmap(bmp);
                thumb.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                photoRow.addView(thumb, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76)));

                LinearLayout cap = new LinearLayout(this);
                cap.setOrientation(LinearLayout.VERTICAL);
                cap.setPadding(Ui.dp(this, 11), 0, 0, 0);
                cap.addView(Ui.tv(this, "备注图片", 13f, Ui.TEXT, true));
                TextView cap2 = Ui.tv(this, "点击查看大图", 11.5f, Ui.BLUE, true);
                cap2.setPadding(0, Ui.dp(this, 4), 0, 0);
                cap.addView(cap2);
                photoRow.addView(cap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                photoRow.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { openReturnPhoto(rec); }
                });
                card.addView(photoRow, Ui.lpMatchWrap());
            }

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            actions.setPadding(0, Ui.dp(this, 6), 0, 0);
            TextView edit = Ui.tv(this, "修改", 13f, Ui.BLUE, true);
            edit.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
            edit.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { editDialog(rec); }
            });
            actions.addView(edit);
            TextView del = Ui.tv(this, "删除", 13f, Ui.RED, true);
            del.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 4), Ui.dp(this, 5));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { confirmDelete(rec); }
            });
            actions.addView(del);
            card.addView(actions, Ui.lpMatchWrap());

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 7));
            content.addView(card, clp);
        }

        TextView tip = Ui.tv(this, "这里的回礼记录与底栏「回礼」及回礼统计实时同步；备注图片仅保存在本机。",
                11.5f, Ui.TERTIARY, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        content.addView(tip, Ui.lpMatchWrap());
    }

    private void addDialog() {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
        Ui.showReturnRecordDialog(this, false, personName, null, today, "", onlyProxy, null,
                new Ui.ReturnPhotoPicker() {
                    @Override public void pickPhoto(Ui.ReturnPhotoSlot slot) { launchReturnPhotoPicker(slot); }
                },
                new Ui.OnReturnRecord() {
                    @Override public void onSave(String name, double amount, String date, String note, boolean proxy, Uri newPhotoUri, boolean removePhoto) {
                        ReturnRecord created = store.addReturnRecordRecord(name, amount, date, note, proxy);
                        if (created == null) {
                            Toast.makeText(ReturnDetailActivity.this, "保存失败，请检查姓名与金额", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean photoOk = true;
                        if (newPhotoUri != null) {
                            photoOk = PhotoStore.saveReturnPhoto(ReturnDetailActivity.this, store, created.id, newPhotoUri)
                                    && store.markReturnPhoto(created.id);
                        }
                        if (photoOk) {
                            String msg = proxy ? "已添加代登回礼记录" : "已添加回礼记录";
                            if (proxy && !showProxy) msg += "（当前页面不显示代登，可在回礼账本切换「查看代登」查看）";
                            else if (!proxy && onlyProxy) msg += "（当前为「仅看代登」，普通回礼不在此页显示）";
                            Toast.makeText(ReturnDetailActivity.this, msg, Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(ReturnDetailActivity.this, "记录已保存，但备注图片保存失败", Toast.LENGTH_LONG).show();
                        }
                        render();
                    }
                    @Override public void onDelete() {}
                });
    }

    private void editDialog(final ReturnRecord rec) {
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
                            Toast.makeText(ReturnDetailActivity.this, "保存失败，请检查姓名与金额", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean photoOk = true;
                        if (newPhotoUri != null) {
                            photoOk = PhotoStore.saveReturnPhoto(ReturnDetailActivity.this, store, rec.id, newPhotoUri)
                                    && store.markReturnPhoto(rec.id);
                        } else if (removePhoto) {
                            store.clearReturnPhoto(rec.id);
                        }
                        if (photoOk) {
                            String msg = "回礼记录已修改";
                            if (proxy && !showProxy) msg = "已设为代登记录（当前页面不显示代登）";
                            else if (!proxy && onlyProxy) msg = "已改为普通回礼记录（当前「仅看代登」页面不显示）";
                            Toast.makeText(ReturnDetailActivity.this, msg, Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(ReturnDetailActivity.this, "记录已修改，但备注图片保存失败", Toast.LENGTH_LONG).show();
                        }
                        render();
                    }
                    @Override public void onDelete() { confirmDelete(rec); }
                });
    }

    private void confirmDelete(final ReturnRecord rec) {
        if (rec == null) return;
        String label = (rec.name == null ? "" : rec.name) + " · "
                + (rec.amount == null ? "金额未填" : Ui.money(rec.amount))
                + (rec.date == null || rec.date.isEmpty() ? "" : " · " + rec.date)
                + (rec.proxy ? " · 代登" : "");
        Ui.showAlert(this, "删除这条回礼记录？", label + "\n删除后不会影响其他回礼记录，备注图片也会一并删除。", "删除", "取消", new Ui.OnAction() {
            @Override public void run() {
                if (store.deleteReturnRecord(rec.id)) {
                    Toast.makeText(ReturnDetailActivity.this, "回礼记录已删除", Toast.LENGTH_SHORT).show();
                    render();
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
}