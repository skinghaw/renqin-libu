package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Searchable person picker used by 我的 → 回礼数据 → 添加回礼记录. */
public class PersonPickerActivity extends Activity {
    private AppStore store;
    private EditText etSearch;
    private TextView tvCount;
    private List<LedgerData.Detail> rows = new ArrayList<>();
    private PickerAdapter adapter;
    private int total = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        buildUi();
        applyFilter("");
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 回礼数据", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        root.addView(top, Ui.lpMatchWrap());

        TextView title = Ui.tv(this, "添加回礼", 30f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        title.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), 0);
        root.addView(title, Ui.lpMatchWrap());
        tvCount = Ui.tv(this, "", 12.5f, Ui.SECONDARY, false);
        tvCount.setPadding(Ui.dp(this, 18), Ui.dp(this, 5), Ui.dp(this, 18), Ui.dp(this, 10));
        root.addView(tvCount, Ui.lpMatchWrap());

        LinearLayout searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(Ui.roundRect(this, Ui.CARD, 12, 0x14000000, 0.5f));
        searchBox.setPadding(Ui.dp(this, 11), 0, Ui.dp(this, 10), 0);
        GlyphView icon = new GlyphView(this);
        icon.setType(GlyphView.SEARCH);
        icon.setTint(Ui.SECONDARY);
        searchBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        etSearch = new EditText(this);
        etSearch.setHint("搜索姓名或拼音");
        etSearch.setSingleLine(true);
        etSearch.setBackground(null);
        etSearch.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15.5f);
        etSearch.setTextColor(Ui.TEXT);
        etSearch.setHintTextColor(Ui.TERTIARY);
        etSearch.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9));
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { applyFilter(s == null ? "" : s.toString()); }
        });
        searchBox.addView(etSearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        sblp.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(searchBox, sblp);

        ListView lv = new ListView(this);
        lv.setBackgroundColor(Ui.BG);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setClipToPadding(false);
        lv.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 30));
        lv.setVerticalScrollBarEnabled(false);
        adapter = new PickerAdapter();
        lv.setAdapter(adapter);
        root.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void applyFilter(String q) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        rows = new ArrayList<>();
        for (LedgerData.Detail d : store.data.sortedBySurname()) {
            if (query.isEmpty() || matches(d, query)) rows.add(d);
        }
        total = store.data.details.size();
        tvCount.setText(query.isEmpty() ? ("当前账本：" + store.docName + " · 共 " + total + " 人")
                : ("找到 " + rows.size() + " 人 / 共 " + total + " 人"));
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private boolean matches(LedgerData.Detail d, String q) {
        if (d.name.toLowerCase(Locale.ROOT).contains(q)) return true;
        if (d.surname != null && d.surname.toLowerCase(Locale.ROOT).contains(q)) return true;
        String py = store.data.pinyinOf(d.surname);
        if (!py.isEmpty() && (py.startsWith(q) || py.contains(q))) return true;
        return false;
    }

    private class PickerAdapter extends BaseAdapter {
        @Override public int getCount() { return rows.size() + (rows.isEmpty() ? 1 : 0); }
        @Override public Object getItem(int position) { return position < rows.size() ? rows.get(position) : null; }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout outer = new LinearLayout(PersonPickerActivity.this);
            outer.setOrientation(LinearLayout.VERTICAL);
            outer.setPadding(0, Ui.dp(PersonPickerActivity.this, 4), 0, Ui.dp(PersonPickerActivity.this, 4));
            if (rows.isEmpty()) {
                TextView empty = Ui.tv(PersonPickerActivity.this, "没有找到匹配的人名", 14.5f, Ui.SECONDARY, false);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, Ui.dp(PersonPickerActivity.this, 40), 0, 0);
                outer.addView(empty);
                return outer;
            }
            final LedgerData.Detail d = rows.get(position);
            LinearLayout card = new LinearLayout(PersonPickerActivity.this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(Ui.dp(PersonPickerActivity.this, 14), Ui.dp(PersonPickerActivity.this, 12), Ui.dp(PersonPickerActivity.this, 14), Ui.dp(PersonPickerActivity.this, 12));
            card.setBackground(Ui.ripple(PersonPickerActivity.this, Ui.roundRect(PersonPickerActivity.this, Ui.CARD, 14, 0, 0), 0x10000000));
            LinearLayout left = new LinearLayout(PersonPickerActivity.this);
            left.setOrientation(LinearLayout.VERTICAL);
            TextView name = Ui.tv(PersonPickerActivity.this, d.name, 16.5f, Ui.TEXT, true);
            left.addView(name);
            TextView meta = Ui.tv(PersonPickerActivity.this, d.page + " · 第" + d.col + "列 · 礼金 " + Ui.money(d.amount), 12f, Ui.SECONDARY, false);
            meta.setPadding(0, Ui.dp(PersonPickerActivity.this, 5), 0, 0);
            left.addView(meta);
            card.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            int rn = store.getReturnRecordCount(d.id);
            if (rn > 0) {
                TextView r = Ui.tv(PersonPickerActivity.this, "已回礼 " + rn + " 笔 ›", 12.5f, Ui.GREEN_TEXT, true);
                card.addView(r);
            } else {
                TextView r = Ui.tv(PersonPickerActivity.this, "填写回礼 ›", 12.5f, Ui.BLUE, true);
                card.addView(r);
            }
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent it = new Intent(PersonPickerActivity.this, DetailActivity.class);
                    it.putExtra("detailId", d.id);
                    it.putExtra("editMode", false);
                    it.putExtra("focusGift", true);
                    startActivity(it);
                    finish();
                }
            });
            outer.addView(card, Ui.lpMatchWrap());
            return outer;
        }
    }
}
