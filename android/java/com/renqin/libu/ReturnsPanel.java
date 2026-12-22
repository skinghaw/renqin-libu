package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.OutputStream;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Standalone return-gift ledger panel used both inside the 账本 tab (embedded)
 * and as the 我的 → 回礼记录 page (standalone). Supports top search, right-edge
 * pinyin initial index and locally stored note screenshots.
 */
public class ReturnsPanel extends LinearLayout {
    private static final int REQ_EXPORT = 2001;
    private static final int REQ_RETURN_PHOTO = 2002;

    private final Activity activity;
    private final AppStore store;
    private final boolean standalone;
    private final Runnable onBack;
    private final Runnable onChanged;

    private EditText etSearch;
    private TextView btnClearSearch;
    private GlyphView searchIcon;
    private LinearLayout filterRow;
    private TextView tvFilterInfo;
    private TextView sumTitle, sumBig, sumSub, sumProxy;
    private LinearLayout listBox;
    private ScrollView listScroll;
    private AlphaIndexBar alphaBar;

    private String searchQuery = "";
    private String letterFilter = null;
    /** 0 = 查看代登（默认）, 1 = 不看代登, 2 = 仅看代登. Return totals always exclude 代登. */
    private static final int PROXY_VIEW = 0;
    private static final int PROXY_HIDE = 1;
    private static final int PROXY_ONLY = 2;
    private int proxyMode = PROXY_VIEW;
    private Ui.Segmented proxySeg;
    private boolean ignoreSearchChange = false;
    private Ui.ReturnPhotoSlot pendingPhotoSlot;
    private final Map<String, String> pinyinCache = new HashMap<>();

    public ReturnsPanel(Activity activity, AppStore store, boolean standalone, Runnable onBack, Runnable onChanged) {
        super(activity);
        this.activity = activity;
        this.store = store;
        this.standalone = standalone;
        this.onBack = onBack;
        this.onChanged = onChanged;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);

        buildHeader();
        buildListArea();
        rebuildList();
    }

    /** Rebuilds summary and list from the store; safe to call from Activity.onResume(). */
    public void reload() {
        rebuildList();
    }

    /** Forwards export and note-image picker results from the host Activity. */
    public boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_RETURN_PHOTO) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null && pendingPhotoSlot != null) {
                pendingPhotoSlot.setPicked(data.getData());
            }
            pendingPhotoSlot = null;
            return true;
        }
        if (requestCode == REQ_EXPORT) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                Uri uri = data.getData();
                try {
                    OutputStream os = activity.getContentResolver().openOutputStream(uri);
                    if (os == null) throw new Exception("无法打开输出文件");
                    try { store.exportReturnsXlsx(os); } finally { os.close(); }
                    Toast.makeText(activity, "回礼账本已导出 xlsx", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Ui.showAlert(activity, "导出失败", String.valueOf(e.getMessage()), "好", null, null);
                }
            }
            return true;
        }
        return false;
    }

    // ======================= Header =======================

    private void buildHeader() {
        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 4), Ui.dp(activity, 10), Ui.dp(activity, 2));

        if (standalone && onBack != null) {
            TextView back = Ui.tv(activity, "‹ 返回", 16f, Ui.BLUE, false);
            back.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 12), Ui.dp(activity, 8));
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onBack.run(); }
            });
            top.addView(back);
        } else if (!standalone) {
            TextView miniTitle = Ui.tv(activity, "回礼账本", 17f, Ui.TEXT, true);
            miniTitle.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), 0, Ui.dp(activity, 8));
            top.addView(miniTitle);
        }
        top.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView stats = Ui.tv(activity, "统计明细", 14.5f, Ui.BLUE, true);
        stats.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 8), Ui.dp(activity, 10), Ui.dp(activity, 8));
        stats.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent it = new Intent(activity, StatsActivity.class);
                it.putExtra("tab", 1);
                activity.startActivity(it);
            }
        });
        top.addView(stats);

        TextView export = Ui.tv(activity, "导出", 14.5f, Ui.BLUE, true);
        export.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        export.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportReturns(); }
        });
        top.addView(export);
        addView(top, Ui.lpMatchWrap());

        if (standalone) {
            LinearLayout head = new LinearLayout(activity);
            head.setOrientation(VERTICAL);
            head.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 0), Ui.dp(activity, 18), Ui.dp(activity, 4));
            TextView title = Ui.tv(activity, onBack == null ? "回礼" : "回礼账本", 30f, Ui.TEXT, true);
            title.setLetterSpacing(-0.02f);
            head.addView(title);
            TextView sub = Ui.tv(activity, "独立总账 · 所有回礼都记录在这里，不计入任何礼金账本", 12.5f, Ui.SECONDARY, false);
            sub.setPadding(0, Ui.dp(activity, 4), 0, 0);
            head.addView(sub);
            addView(head, Ui.lpMatchWrap());
        } else {
            TextView sub = Ui.tv(activity, "独立总账 · 所有回礼都记录在这里，不计入任何礼金账本", 12f, Ui.SECONDARY, false);
            sub.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), Ui.dp(activity, 4));
            addView(sub, Ui.lpMatchWrap());
        }

        // top search box
        LinearLayout searchRow = new LinearLayout(activity);
        searchRow.setOrientation(HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 3), Ui.dp(activity, 16), Ui.dp(activity, 5));

        LinearLayout searchBox = new LinearLayout(activity);
        searchBox.setOrientation(HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(Ui.roundRect(activity, Ui.CARD, 12, 0x1A000000, 0.5f));
        searchBox.setPadding(Ui.dp(activity, 10), 0, Ui.dp(activity, 8), 0);
        searchBox.setClickable(true);
        searchIcon = new GlyphView(activity);
        searchIcon.setType(GlyphView.SEARCH);
        searchIcon.setTint(Ui.SECONDARY);
        searchBox.addView(searchIcon, new LinearLayout.LayoutParams(Ui.dp(activity, 17), Ui.dp(activity, 17)));

        etSearch = new EditText(activity);
        etSearch.setHint("搜索姓名 / 备注 / 拼音");
        etSearch.setSingleLine(true);
        etSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        etSearch.setBackground(null);
        etSearch.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f);
        etSearch.setTextColor(Ui.TEXT);
        etSearch.setHintTextColor(Ui.TERTIARY);
        etSearch.setPadding(Ui.dp(activity, 7), Ui.dp(activity, 8), Ui.dp(activity, 4), Ui.dp(activity, 8));
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (ignoreSearchChange) return;
                searchQuery = s == null ? "" : s.toString().trim();
                updateSearchClear();
                rebuildList();
            }
        });
        etSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                hideKeyboard();
                return true;
            }
        });
        searchBox.addView(etSearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnClearSearch = Ui.tv(activity, "✕", 13.5f, Ui.SECONDARY, true);
        btnClearSearch.setGravity(Gravity.CENTER);
        btnClearSearch.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 5), Ui.dp(activity, 5), Ui.dp(activity, 5));
        btnClearSearch.setVisibility(View.GONE);
        btnClearSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setSearchText(""); }
        });
        searchBox.addView(btnClearSearch);
        searchBox.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                etSearch.requestFocus();
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, Ui.dp(activity, 40), 1f));
        addView(searchRow, Ui.lpMatchWrap());

        // 查看代登 / 不看代登 / 仅看代登 switch
        LinearLayout proxyWrap = new LinearLayout(activity);
        proxyWrap.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), Ui.dp(activity, 4));
        proxySeg = new Ui.Segmented(activity, new String[]{"查看代登", "不看代登", "仅看代登"}, proxyMode, new Ui.OnSegSelect() {
            @Override public void onSelect(int index) {
                proxyMode = index;
                rebuildList();
                if (listScroll != null) listScroll.post(new Runnable() { @Override public void run() { listScroll.scrollTo(0, 0); } });
            }
        });
        proxyWrap.addView(proxySeg.view, Ui.lpMatchWrap());
        addView(proxyWrap, Ui.lpMatchWrap());

        filterRow = new LinearLayout(activity);
        filterRow.setOrientation(HORIZONTAL);
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        filterRow.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), Ui.dp(activity, 4));
        tvFilterInfo = Ui.tv(activity, "", 12f, Ui.BLUE, false);
        tvFilterInfo.setSingleLine(true);
        filterRow.addView(tvFilterInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clearFilter = Ui.tv(activity, "清除", 12.5f, Ui.BLUE, true);
        clearFilter.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 3), 0, Ui.dp(activity, 3));
        clearFilter.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                letterFilter = null;
                if (alphaBar != null) alphaBar.setActiveLetter(null);
                rebuildList();
            }
        });
        filterRow.addView(clearFilter);
        filterRow.setVisibility(View.GONE);
        addView(filterRow, Ui.lpMatchWrap());

        // summary card
        LinearLayout summaryOuter = new LinearLayout(activity);
        summaryOuter.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 2), Ui.dp(activity, 16), Ui.dp(activity, 4));
        LinearLayout sum = new LinearLayout(activity);
        sum.setOrientation(VERTICAL);
        sum.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 11), Ui.dp(activity, 16), Ui.dp(activity, 11));
        sum.setBackground(Ui.roundRect(activity, Ui.CARD, 16, 0, 0));
        sumTitle = Ui.tv(activity, "回礼总计", 12f, Ui.SECONDARY, false);
        sum.addView(sumTitle);
        sumBig = Ui.tv(activity, "¥0", 25f, Ui.BRAND, true);
        sumBig.setPadding(0, Ui.dp(activity, 3), 0, Ui.dp(activity, 3));
        sum.addView(sumBig);
        sumProxy = Ui.tv(activity, "", 12.5f, Ui.YELLOW_TEXT, true);
        sumProxy.setPadding(0, 0, 0, Ui.dp(activity, 4));
        sumProxy.setVisibility(View.GONE);
        sum.addView(sumProxy);
        sumSub = Ui.tv(activity, "", 12f, Ui.SECONDARY, false);
        sumSub.setLineSpacing(Ui.dp(activity, 2), 1f);
        sum.addView(sumSub);
        summaryOuter.addView(sum, Ui.lpMatchWrap());
        addView(summaryOuter, Ui.lpMatchWrap());

        // add button
        TextView add = Ui.tv(activity, "＋ 添加回礼记录", 15.5f, 0xFFFFFFFF, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.ripple(activity, Ui.roundRect(activity, Ui.BLUE, 12, 0, 0), 0x33FFFFFF));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addDialog(); }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 44));
        alp.setMargins(Ui.dp(activity, 16), Ui.dp(activity, 4), Ui.dp(activity, 16), Ui.dp(activity, 7));
        addView(add, alp);
    }

    private void buildListArea() {
        FrameLayout listFrame = new FrameLayout(activity);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        addView(listFrame, flp);

        listScroll = new ScrollView(activity);
        listScroll.setBackgroundColor(Ui.BG);
        listScroll.setFillViewport(true);
        listScroll.setVerticalScrollBarEnabled(false);
        listScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        listBox = new LinearLayout(activity);
        listBox.setOrientation(VERTICAL);
        listBox.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 2), Ui.dp(activity, 34), Ui.dp(activity, 26));
        listScroll.addView(listBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listFrame.addView(listScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        alphaBar = new AlphaIndexBar(activity);
        FrameLayout.LayoutParams albp = new FrameLayout.LayoutParams(Ui.dp(activity, 26), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        albp.topMargin = Ui.dp(activity, 4);
        albp.bottomMargin = Ui.dp(activity, 12);
        alphaBar.setLayoutParams(albp);
        alphaBar.setOnLetterListener(new AlphaIndexBar.OnLetterListener() {
            @Override public void onLetter(String letter) {
                if (letter == null) return;
                if (letter.equals(letterFilter)) letterFilter = null;
                else letterFilter = letter;
                alphaBar.setActiveLetter(letterFilter);
                rebuildList();
                listScroll.post(new Runnable() { @Override public void run() { listScroll.scrollTo(0, 0); } });
            }
            @Override public void onRelease() {}
        });
        listFrame.addView(alphaBar);
    }

    // ======================= List / filtering =======================

    private String initialOf(ReturnRecord rec) {
        if (rec == null) return "#";
        String py = surnamePinyin(rec.name);
        if (py.isEmpty()) {
            String full = fullPinyinLetters(rec.name);
            if (!full.isEmpty()) py = full;
        }
        if (py.isEmpty()) {
            String nm = rec.name == null ? "" : rec.name.trim();
            if (!nm.isEmpty()) {
                char c = Character.toLowerCase(nm.charAt(0));
                if (c >= 'a' && c <= 'z') return String.valueOf(Character.toUpperCase(c));
            }
            return "#";
        }
        char c = py.charAt(0);
        return c >= 'a' && c <= 'z' ? String.valueOf(Character.toUpperCase(c)) : "#";
    }

    private String surnamePinyin(String name) {
        if (store == null || store.data == null) return "";
        String py = store.data.pinyinOf(LedgerData.guessSurname(name));
        return py == null ? "" : py.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Full-name pinyin and initials, e.g. 张三 -> "zhang zhang san zhangsan zs".
     * Uses Android ICU Han-Latin on Android 10+; older versions fall back to the
     * built-in surname table so surname pinyin search still works.
     */
    private String pinyinVariantsOfName(String rawName) {
        if (rawName == null) return "";
        String name = rawName.trim();
        if (name.isEmpty()) return "";
        String cached = pinyinCache.get(name);
        if (cached != null) return cached;

        String surname = surnamePinyin(name);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                Class<?> tc = Class.forName("android.icu.text.Transliterator");
                Object tr = tc.getMethod("getInstance", String.class).invoke(null, "Han-Latin");
                String out = (String) tc.getMethod("transliterate", String.class).invoke(tr, name);
                if (out == null) out = "";
                out = Normalizer.normalize(out, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
                String lower = out.toLowerCase(Locale.ROOT);
                StringBuilder spaced = new StringBuilder();
                StringBuilder letters = new StringBuilder();
                StringBuilder ini = new StringBuilder();
                boolean newToken = true;
                for (int i = 0; i < lower.length(); i++) {
                    char c = lower.charAt(i);
                    if (c >= 'a' && c <= 'z') {
                        if (newToken && letters.length() > 0) spaced.append(' ');
                        spaced.append(c);
                        letters.append(c);
                        if (newToken) ini.append(c);
                        newToken = false;
                    } else if (c >= '0' && c <= '9') {
                        // tone number attached to a syllable, ignore
                    } else {
                        newToken = true;
                    }
                }
                if (letters.length() > 0) {
                    spaced.append(' ').append(letters);
                    if (ini.length() > 1) spaced.append(' ').append(ini);
                }
                String variants = spaced.toString().trim();
                if (!surname.isEmpty()) variants = surname + " " + variants;
                pinyinCache.put(name, variants);
                return variants;
            } catch (Exception ignored) {}
        }
        pinyinCache.put(name, surname);
        return surname;
    }

    private String fullPinyinLetters(String rawName) {
        String v = pinyinVariantsOfName(rawName);
        if (v == null || v.isEmpty()) return "";
        String surname = surnamePinyin(rawName);
        String[] parts = v.split(" ");
        for (String part : parts) {
            if (part.length() >= 2 && Character.isLetter(part.charAt(0)) && !part.equals(surname)) {
                return part;
            }
        }
        return v.replace(" ", "");
    }

    private boolean matchesSearch(ReturnRecord rec, String q) {
        if (q == null || q.isEmpty()) return true;
        String lq = q.toLowerCase(Locale.ROOT);
        if (rec.name != null && rec.name.toLowerCase(Locale.ROOT).contains(lq)) return true;
        if (pinyinVariantsOfName(rec.name).contains(lq)) return true;
        if (rec.note != null && rec.note.toLowerCase(Locale.ROOT).contains(lq)) return true;
        if (rec.date != null && rec.date.toLowerCase(Locale.ROOT).contains(lq)) return true;
        if (rec.amount != null && Ui.money(rec.amount).toLowerCase(Locale.ROOT).contains(lq)) return true;
        return false;
    }

    private void setSearchText(String text) {
        ignoreSearchChange = true;
        etSearch.setText(text == null ? "" : text);
        ignoreSearchChange = false;
        searchQuery = text == null ? "" : text.trim();
        updateSearchClear();
        rebuildList();
    }

    private void updateSearchClear() {
        if (btnClearSearch != null) btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
        if (searchIcon != null) searchIcon.setTint(searchQuery.isEmpty() ? Ui.SECONDARY : Ui.BLUE);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
        if (imm != null && activity.getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(activity.getCurrentFocus().getWindowToken(), 0);
        }
    }

    private void clearSearchAndFilter() {
        letterFilter = null;
        if (alphaBar != null) alphaBar.setActiveLetter(null);
        ignoreSearchChange = true;
        if (etSearch != null) etSearch.setText("");
        ignoreSearchChange = false;
        searchQuery = "";
        updateSearchClear();
    }

    private boolean isVisibleInMode(ReturnRecord r) {
        if (r == null) return false;
        if (proxyMode == PROXY_ONLY) return r.proxy;
        if (proxyMode == PROXY_HIDE) return !r.proxy;
        return true;
    }

    private String visibilityHint(boolean proxy) {
        if (proxy && proxyMode == PROXY_HIDE) return "（当前为「不看代登」，切换「查看代登」或「仅看代登」可查看）";
        if (!proxy && proxyMode == PROXY_ONLY) return "（当前为「仅看代登」，切换「查看代登」可查看）";
        return "";
    }

    private void rebuildList() {
        if (listBox == null || store == null) return;
        List<ReturnRecord> allRecords = store.getReturnRecords();
        List<ReturnRecord> normalRecords = new ArrayList<>();
        List<ReturnRecord> proxyRecords = new ArrayList<>();
        for (ReturnRecord r : allRecords) {
            if (r == null) continue;
            if (r.proxy) proxyRecords.add(r); else normalRecords.add(r);
        }
        final List<ReturnRecord> sorted = new ArrayList<>(allRecords);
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

        Set<String> avail = new HashSet<>();
        for (ReturnRecord r : sorted) {
            if (!isVisibleInMode(r)) continue;
            avail.add(initialOf(r));
        }
        if (alphaBar != null) {
            alphaBar.setAvailableLetters(avail);
            alphaBar.setActiveLetter(letterFilter);
            alphaBar.setVisibility(avail.isEmpty() ? View.GONE : View.VISIBLE);
        }

        List<ReturnRecord> filtered = new ArrayList<>();
        for (ReturnRecord r : sorted) {
            if (!isVisibleInMode(r)) continue;
            if (letterFilter != null && !letterFilter.equals(initialOf(r))) continue;
            if (!matchesSearch(r, searchQuery)) continue;
            filtered.add(r);
        }

        int filteredNormal = 0, filteredProxy = 0;
        double shownNormal = 0, shownProxy = 0;
        for (ReturnRecord r : filtered) {
            if (r.proxy) {
                filteredProxy++;
                if (r.amount != null) shownProxy += r.amount;
            } else {
                filteredNormal++;
                if (r.amount != null) shownNormal += r.amount;
            }
        }
        shownNormal = LedgerData.round2(shownNormal);
        shownProxy = LedgerData.round2(shownProxy);
        double normalAll = 0, proxyAll = 0;
        for (ReturnRecord r : normalRecords) if (r.amount != null) normalAll += r.amount;
        for (ReturnRecord r : proxyRecords) if (r.amount != null) proxyAll += r.amount;
        normalAll = LedgerData.round2(normalAll);
        proxyAll = LedgerData.round2(proxyAll);

        boolean active = letterFilter != null || !searchQuery.isEmpty();
        String maskedNote = store.privacyMode ? " · 隐私模式已隐藏合计" : "";

        if (sumTitle != null) {
            if (proxyMode == PROXY_ONLY) {
                sumBig.setTextColor(Ui.YELLOW_TEXT);
                if (active) {
                    StringBuilder t = new StringBuilder("筛选结果 · 代登 ").append(filteredProxy).append(" 笔");
                    if (letterFilter != null) t.append(" · 首字母 ").append(letterFilter);
                    if (!searchQuery.isEmpty()) t.append(" · 搜索「").append(searchQuery).append("」");
                    sumTitle.setText(t.toString());
                    sumBig.setText(Ui.totalMoney(shownProxy, store.privacyMode));
                    if (sumProxy != null) {
                        sumProxy.setVisibility(View.VISIBLE);
                        sumProxy.setText("代登 " + filteredProxy + " 笔（不计入回礼总计）");
                    }
                    sumSub.setText("仅看代登 · 普通回礼 " + normalRecords.size() + " 笔不在此列表显示 · 普通回礼合计 "
                            + Ui.totalMoney(normalAll, store.privacyMode) + maskedNote);
                } else {
                    sumTitle.setText("代登总计 · 仅看代登");
                    sumBig.setText(Ui.totalMoney(proxyAll, store.privacyMode));
                    if (sumProxy != null) {
                        sumProxy.setVisibility(View.VISIBLE);
                        sumProxy.setText("代登 " + proxyRecords.size() + " 笔（不计入回礼总计）");
                    }
                    sumSub.setText("仅显示代登数据 · 普通回礼 " + normalRecords.size() + " 笔不在此列表显示 · 普通回礼合计 "
                            + Ui.totalMoney(normalAll, store.privacyMode) + maskedNote);
                }
            } else {
                sumBig.setTextColor(Ui.BRAND);
                boolean showProxy = proxyMode == PROXY_VIEW;
                if (active) {
                    StringBuilder t = new StringBuilder("筛选结果 · ").append(filteredNormal).append(" 笔回礼");
                    if (showProxy) t.append(" · 代登 ").append(filteredProxy).append(" 笔");
                    if (letterFilter != null) t.append(" · 首字母 ").append(letterFilter);
                    if (!searchQuery.isEmpty()) t.append(" · 搜索「").append(searchQuery).append("」");
                    sumTitle.setText(t.toString());
                    sumBig.setText(Ui.totalMoney(shownNormal, store.privacyMode));
                    if (sumProxy != null) {
                        if (showProxy) {
                            sumProxy.setVisibility(View.VISIBLE);
                            sumProxy.setText("代登总计 " + Ui.totalMoney(shownProxy, store.privacyMode)
                                    + " · " + filteredProxy + " 笔（不计入回礼总计）");
                        } else {
                            sumProxy.setVisibility(View.GONE);
                        }
                    }
                    sumSub.setText("全部回礼 " + normalRecords.size() + " 笔 · 合计 "
                            + Ui.totalMoney(normalAll, store.privacyMode) + maskedNote);
                } else {
                    sumTitle.setText("回礼总计");
                    sumBig.setText(Ui.totalMoney(normalAll, store.privacyMode));
                    if (sumProxy != null) {
                        if (showProxy) {
                            sumProxy.setVisibility(View.VISIBLE);
                            sumProxy.setText("代登总计 " + Ui.totalMoney(proxyAll, store.privacyMode)
                                    + " · " + proxyRecords.size() + " 笔（不计入回礼总计）");
                        } else {
                            sumProxy.setVisibility(View.GONE);
                        }
                    }
                    sumSub.setText("共 " + normalRecords.size() + " 笔回礼 · 同一人可多次记录"
                            + (showProxy ? " · 另含代登 " + proxyRecords.size() + " 笔" : "") + maskedNote);
                }
            }
        }
        if (filterRow != null) {
            if (letterFilter != null) {
                filterRow.setVisibility(View.VISIBLE);
                tvFilterInfo.setText("已按拼音首字母筛选：" + letterFilter + " · " + filtered.size() + " 笔");
            } else {
                filterRow.setVisibility(View.GONE);
            }
        }

        listBox.removeAllViews();
        if (normalRecords.isEmpty() && proxyRecords.isEmpty()) {
            LinearLayout empty = new LinearLayout(activity);
            empty.setOrientation(VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 30), Ui.dp(activity, 18), Ui.dp(activity, 30));
            empty.setBackground(Ui.roundRect(activity, Ui.CARD, 16, 0, 0));
            TextView t1 = Ui.tv(activity, "还没有回礼记录", 16f, Ui.TEXT, true);
            t1.setGravity(Gravity.CENTER);
            empty.addView(t1);
            TextView t2 = Ui.tv(activity, "点击上方「＋ 添加回礼记录」，填写姓名、金额、日期与备注；\n备注里还可以添加截图或照片，以后每次回礼都可以继续添加。", 12.5f, Ui.SECONDARY, false);
            t2.setGravity(Gravity.CENTER);
            t2.setLineSpacing(Ui.dp(activity, 3), 1f);
            t2.setPadding(0, Ui.dp(activity, 8), 0, 0);
            empty.addView(t2);
            listBox.addView(empty, cardLp(2, 8));
        } else if (filtered.isEmpty()) {
            LinearLayout empty = new LinearLayout(activity);
            empty.setOrientation(VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 28), Ui.dp(activity, 18), Ui.dp(activity, 28));
            empty.setBackground(Ui.roundRect(activity, Ui.CARD, 16, 0, 0));
            String title;
            String desc;
            if (proxyMode == PROXY_HIDE && normalRecords.isEmpty() && !proxyRecords.isEmpty()) {
                title = "当前为「不看代登」模式";
                desc = "当前没有普通回礼记录；切换上方「查看代登」或「仅看代登」可查看 " + proxyRecords.size() + " 笔代登记录。";
            } else if (proxyMode == PROXY_ONLY && proxyRecords.isEmpty()) {
                title = "还没有代登回礼记录";
                desc = "点击上方「＋ 添加回礼记录」时打开「代登记录」开关即可添加；也可切换上方「查看代登」查看全部回礼记录。";
            } else if (proxyMode == PROXY_ONLY && filteredProxy == 0) {
                title = "没有匹配的代登记录";
                desc = "可以换个关键词，或点击右侧字母 / 上方「清除」查看全部代登记录。";
            } else {
                title = "没有匹配的回礼记录";
                desc = "可以换个关键词，或点击右侧字母 / 上方「清除」查看全部。";
            }
            TextView t1 = Ui.tv(activity, title, 15.5f, Ui.TEXT, true);
            t1.setGravity(Gravity.CENTER);
            empty.addView(t1);
            TextView t2 = Ui.tv(activity, desc, 12.5f, Ui.SECONDARY, false);
            t2.setGravity(Gravity.CENTER);
            t2.setPadding(0, Ui.dp(activity, 7), 0, 0);
            empty.addView(t2);
            listBox.addView(empty, cardLp(2, 8));
        } else {
            for (ReturnRecord rec : filtered) {
                listBox.addView(buildRecordCard(rec), cardLp(2, 7));
            }
        }

        TextView tip = Ui.tv(activity, "回礼是独立账本：无论导入多少个礼金账本，这里都是同一份总账；\n代登记录不计入回礼总计，顶部可切换「查看代登 / 不看代登 / 仅看代登」；备注图片仅保存在本机。", 11.5f, Ui.TERTIARY, false);
        tip.setGravity(Gravity.CENTER);
        tip.setLineSpacing(Ui.dp(activity, 3), 1f);
        tip.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 12), Ui.dp(activity, 8), Ui.dp(activity, 8));
        listBox.addView(tip, Ui.lpMatchWrap());
    }

    // ======================= Cards =======================

    private View buildRecordCard(final ReturnRecord rec) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(VERTICAL);
        card.setPadding(Ui.dp(activity, 15), Ui.dp(activity, 13), Ui.dp(activity, 12), Ui.dp(activity, 11));
        card.setBackground(Ui.ripple(activity, Ui.roundRect(activity, Ui.CARD, 14, 0, 0), 0x10000000));

        LinearLayout row1 = new LinearLayout(activity);
        row1.setOrientation(HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = Ui.tv(activity, rec.name == null || rec.name.trim().isEmpty() ? "未填姓名" : rec.name, 16.5f, Ui.BLUE, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, Ui.dp(activity, 2), 0, Ui.dp(activity, 2));
        name.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openReturnDetail(rec); }
        });
        row1.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rec.proxy) {
            TextView badge = Ui.tv(activity, "代登", 10.5f, Ui.YELLOW_TEXT, true);
            badge.setPadding(Ui.dp(activity, 7), Ui.dp(activity, 3), Ui.dp(activity, 7), Ui.dp(activity, 3));
            badge.setBackground(Ui.roundRect(activity, Ui.YELLOW_BG_STRONG, 10, Ui.YELLOW_BORDER, 0.6f));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.leftMargin = Ui.dp(activity, 5);
            blp.rightMargin = Ui.dp(activity, 7);
            row1.addView(badge, blp);
        }
        TextView amt = Ui.tv(activity, rec.amount == null ? "金额未填" : Ui.money(rec.amount), 17f, Ui.BRAND, true);
        row1.addView(amt);
        card.addView(row1, Ui.lpMatchWrap());

        String date = rec.date == null || rec.date.trim().isEmpty() ? "未填日期" : rec.date.trim();
        TextView meta = Ui.tv(activity, "回礼日期 " + date, 12.5f, Ui.SECONDARY, false);
        meta.setPadding(0, Ui.dp(activity, 5), 0, 0);
        card.addView(meta);

        if (rec.note != null && !rec.note.trim().isEmpty()) {
            TextView note = Ui.tv(activity, "备注：" + rec.note.trim(), 12.5f, Ui.SECONDARY, false);
            note.setPadding(0, Ui.dp(activity, 3), 0, 0);
            card.addView(note);
        }

        final File pf = store.returnPhotoFile(rec.id);
        final boolean hasPhoto = rec.photo != null && !rec.photo.isEmpty() && pf.exists();
        if (hasPhoto) {
            LinearLayout photoRow = new LinearLayout(activity);
            photoRow.setOrientation(HORIZONTAL);
            photoRow.setGravity(Gravity.CENTER_VERTICAL);
            photoRow.setPadding(0, Ui.dp(activity, 8), 0, 0);
            photoRow.setBackground(Ui.ripple(activity, Ui.roundRect(activity, 0x00000000, 10, 0, 0), 0x10000000));

            FrameLayout thumb = new FrameLayout(activity);
            thumb.setBackground(Ui.roundRect(activity, 0xFFE5E5EA, 10, 0, 0));
            thumb.setClipToOutline(true);
            ImageView iv = new ImageView(activity);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bmp = PhotoStore.decodeFilePreview(pf, 360);
            if (bmp != null) iv.setImageBitmap(bmp);
            thumb.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            photoRow.addView(thumb, new LinearLayout.LayoutParams(Ui.dp(activity, 76), Ui.dp(activity, 76)));

            LinearLayout cap = new LinearLayout(activity);
            cap.setOrientation(VERTICAL);
            cap.setPadding(Ui.dp(activity, 11), 0, 0, 0);
            cap.addView(Ui.tv(activity, "备注图片", 13f, Ui.TEXT, true));
            TextView cap2 = Ui.tv(activity, "点击查看大图", 11.5f, Ui.BLUE, true);
            cap2.setPadding(0, Ui.dp(activity, 4), 0, 0);
            cap.addView(cap2);
            photoRow.addView(cap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            photoRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openReturnPhoto(rec); }
            });
            card.addView(photoRow, Ui.lpMatchWrap());
        }

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, Ui.dp(activity, 6), 0, 0);
        TextView detail = Ui.tv(activity, "查看详情 ›", 12.5f, Ui.BLUE, true);
        detail.setPadding(0, Ui.dp(activity, 4), Ui.dp(activity, 6), Ui.dp(activity, 4));
        detail.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openReturnDetail(rec); }
        });
        actions.addView(detail, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView edit = Ui.tv(activity, "修改", 12.5f, Ui.BLUE, true);
        edit.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 4), Ui.dp(activity, 6), Ui.dp(activity, 4));
        edit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editDialog(rec); }
        });
        actions.addView(edit);
        TextView del = Ui.tv(activity, "删除", 12.5f, Ui.RED, true);
        del.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 4), Ui.dp(activity, 4), Ui.dp(activity, 4));
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmDelete(rec); }
        });
        actions.addView(del);
        card.addView(actions, Ui.lpMatchWrap());

        // 默认点击卡片空白区域进入查看详情；只有点到「修改」才进入修改回礼记录
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openReturnDetail(rec); }
        });
        return card;
    }

    private void openReturnDetail(ReturnRecord rec) {
        if (rec == null) return;
        String nm = rec.name == null ? "" : rec.name.trim();
        if (nm.isEmpty()) return;
        Intent it = new Intent(activity, ReturnDetailActivity.class);
        it.putExtra("name", nm);
        it.putExtra("showProxy", proxyMode != PROXY_HIDE);
        it.putExtra("onlyProxy", proxyMode == PROXY_ONLY);
        activity.startActivity(it);
    }

    private void openReturnPhoto(ReturnRecord rec) {
        if (rec == null) return;
        File f = store.returnPhotoFile(rec.id);
        if (rec.photo == null || rec.photo.isEmpty() || !f.exists()) {
            Toast.makeText(activity, "这条回礼没有备注图片", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent it = new Intent(activity, PhotoViewerActivity.class);
        it.putExtra("returnId", rec.id);
        it.putExtra("title", "回礼备注图片" + (rec.name == null || rec.name.trim().isEmpty() ? "" : " · " + rec.name.trim()));
        activity.startActivity(it);
    }

    // ======================= Add / edit / delete =======================

    private void addDialog() {
        Ui.showReturnRecordDialog(activity, false, "", null, today(), "", proxyMode == PROXY_ONLY, null,
                new Ui.ReturnPhotoPicker() {
                    @Override public void pickPhoto(Ui.ReturnPhotoSlot slot) { launchReturnPhotoPicker(slot); }
                },
                new Ui.OnReturnRecord() {
                    @Override public void onSave(String name, double amount, String date, String note, boolean proxy, Uri newPhotoUri, boolean removePhoto) {
                        ReturnRecord created = store.addReturnRecordRecord(name, amount, date, note, proxy);
                        if (created == null) {
                            Toast.makeText(activity, "保存失败，请检查姓名与金额", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean photoOk = true;
                        if (newPhotoUri != null) {
                            photoOk = PhotoStore.saveReturnPhoto(activity, store, created.id, newPhotoUri)
                                    && store.markReturnPhoto(created.id);
                        }
                        if (photoOk) {
                            String msg = (proxy ? "已添加代登回礼记录" : "已添加回礼记录") + visibilityHint(proxy);
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(activity, "记录已保存，但备注图片保存失败", Toast.LENGTH_LONG).show();
                        }
                        clearSearchAndFilter();
                        rebuildList();
                        if (onChanged != null) onChanged.run();
                    }
                    @Override public void onDelete() {}
                });
    }

    private void editDialog(final ReturnRecord rec) {
        if (rec == null) return;
        File pf = store.returnPhotoFile(rec.id);
        final boolean hasExisting = rec.photo != null && !rec.photo.isEmpty() && pf.exists();
        Ui.showReturnRecordDialog(activity, true, rec.name, rec.amount, rec.date, rec.note, rec.proxy,
                hasExisting ? pf.getAbsolutePath() : null,
                new Ui.ReturnPhotoPicker() {
                    @Override public void pickPhoto(Ui.ReturnPhotoSlot slot) { launchReturnPhotoPicker(slot); }
                },
                new Ui.OnReturnRecord() {
                    @Override public void onSave(String name, double amount, String date, String note, boolean proxy, Uri newPhotoUri, boolean removePhoto) {
                        if (!store.updateReturnRecord(rec.id, name, amount, date, note, proxy)) {
                            Toast.makeText(activity, "保存失败，请检查姓名与金额", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean photoOk = true;
                        if (newPhotoUri != null) {
                            photoOk = PhotoStore.saveReturnPhoto(activity, store, rec.id, newPhotoUri)
                                    && store.markReturnPhoto(rec.id);
                        } else if (removePhoto) {
                            store.clearReturnPhoto(rec.id);
                        }
                        if (photoOk) {
                            String msg = "回礼记录已修改" + visibilityHint(proxy);
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(activity, "记录已修改，但备注图片保存失败", Toast.LENGTH_LONG).show();
                        }
                        rebuildList();
                        if (onChanged != null) onChanged.run();
                    }
                    @Override public void onDelete() { confirmDelete(rec); }
                });
    }

    private void confirmDelete(final ReturnRecord rec) {
        if (rec == null) return;
        String label = (rec.name == null ? "" : rec.name) + " · "
                + (rec.amount == null ? "金额未填" : Ui.money(rec.amount))
                + (rec.date == null || rec.date.isEmpty() ? "" : " · " + rec.date);
        Ui.showAlert(activity, "删除这条回礼记录？", label + "\n删除后不会影响其他回礼记录，备注图片也会一并删除。", "删除", "取消", new Ui.OnAction() {
            @Override public void run() {
                if (store.deleteReturnRecord(rec.id)) {
                    Toast.makeText(activity, "回礼记录已删除", Toast.LENGTH_SHORT).show();
                    rebuildList();
                    if (onChanged != null) onChanged.run();
                }
            }
        });
    }

    private void launchReturnPhotoPicker(Ui.ReturnPhotoSlot slot) {
        pendingPhotoSlot = slot;
        try {
            activity.startActivityForResult(PhotoStore.galleryImagePickIntent(), REQ_RETURN_PHOTO);
        } catch (Exception e1) {
            try {
                activity.startActivityForResult(PhotoStore.fallbackImagePickIntent(), REQ_RETURN_PHOTO);
            } catch (Exception e2) {
                pendingPhotoSlot = null;
                Ui.showAlert(activity, "无法打开图库", "请确认设备已安装相册 / 图库应用。\n" + e2.getMessage(), "好", null, null);
            }
        }
    }

    private void exportReturns() {
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(new Date());
        it.putExtra(Intent.EXTRA_TITLE, "回礼账本_" + ts + ".xlsx");
        try {
            activity.startActivityForResult(it, REQ_EXPORT);
        } catch (Exception e) {
            Ui.showAlert(activity, "无法导出", String.valueOf(e.getMessage()), "好", null, null);
        }
    }

    private static String today() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private LinearLayout.LayoutParams cardLp(int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(activity, topDp), 0, Ui.dp(activity, bottomDp));
        return lp;
    }
}