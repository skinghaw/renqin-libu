package com.renqin.libu;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 人亲礼簿 — Apple HIG-style Android ledger app (v2: multi-ledger, search, filters, A–Z index). */
public class MainActivity extends Activity {
    private static final int REQ_IMPORT = 1001;
    private static final int REQ_EXPORT = 1002;
    private static final int REQ_PICK_IMAGE = 1003;
    private static final int REQ_PICK_PHOTOS = 1004;
    private static final int REQ_PICK_PHOTO_ZIP = 1005;

    private AppStore store;

    // Root bottom navigation
    private int rootTab = 0; // 0 账本, 1 我的
    private FrameLayout contentHost;
    private LinearLayout ledgerView, mineContent, bottomNav;
    private ScrollView mineScroll;
    private GlyphView navBookIcon, navUserIcon;
    private TextView navBookLabel, navUserLabel;

    // Ledger tab controls
    private TextView tvDocName, tvTopStatus, btnImport, btnEdit, btnMore, tvRenameDoc;
    private LinearLayout topActionBar, ledgerBody, emptyLedgerPanel, tabWrap;
    private int ledgerMode = 0; // 0 礼金账本, 1 回礼账本
    private Ui.Segmented modeSeg;
    private FrameLayout returnsHost;
    private ReturnsPanel returnsPanel;
    private Ui.Segmented tabSeg, sortSeg;
    private LinearLayout sortArea, pendingChipsArea, filterSummaryRow, searchFilterRow, searchBox;
    private GlyphView searchIcon;
    private EditText etSearch;
    private TextView btnClearSearch, btnFilter, tvFilterSummary, btnClearFilter;
    private FrameLayout content, detailWrap;
    private ListView lvDetail, lvPages, lvSurnames, lvPending;
    private AlphaIndexBar alphaBar;
    private DetailAdapter detailAdapter;
    private PageAdapter pageAdapter;
    private SurnameAdapter surnameAdapter;
    private PendingAdapter pendingAdapter;

    private SummaryView sumDetail, sumPages, sumSurnames, sumPending;
    private TextView tvSortInfo;
    private TextView[] pendingChips = new TextView[4];

    private List<LedgerData.Detail> detailList = new ArrayList<>();
    private List<AggregatePerson> aggregatePeople = new ArrayList<>();
    private List<LedgerData.PageInfo> pageList = new ArrayList<>();
    private List<LedgerData.SurnameStat> surnameList = new ArrayList<>();
    private List<PendingRow> pendingRows = new ArrayList<>();

    private int tab = 0; // 0 明细 1 分页 2 姓氏 3 待确认
    private boolean editMode = false;
    private boolean sortByPage = false;
    private int pendingFilter = 0; // 0 全部 1 待确认 2 已确认 3 整页

    // Search / filter state
    private String searchQuery = "";
    private Set<String> filterSurnames = new LinkedHashSet<>();
    private Set<String> filterPages = new LinkedHashSet<>();
    private String letterFilter = null; // A-Z or #
    private boolean ignoreSearchChange = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        buildUi();
        showRootTab(0, true);
    }

    @Override protected void onResume() {
        super.onResume();
        if (store == null) return;
        if (rootTab == 1) refreshMine();
        else refreshAll();
    }

    @Override public void onBackPressed() {
        if (rootTab == 1) { showRootTab(0, false); return; }
        if (ledgerMode == 1) {
            ledgerMode = 0;
            if (modeSeg != null) modeSeg.setSelected(0, false);
            refreshAll();
            return;
        }
        super.onBackPressed();
    }

    // ======================= Root UI =======================

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        contentHost = new FrameLayout(this);
        ledgerView = buildLedgerView();
        mineScroll = new ScrollView(this);
        mineScroll.setBackgroundColor(Ui.BG);
        mineScroll.setFillViewport(true);
        mineScroll.setVerticalScrollBarEnabled(false);
        mineContent = new LinearLayout(this);
        mineContent.setOrientation(LinearLayout.VERTICAL);
        mineContent.setPadding(0, 0, 0, Ui.dp(this, 30));
        mineScroll.addView(mineContent);
        contentHost.addView(ledgerView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        contentHost.addView(mineScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(contentHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(buildBottomNav(), Ui.lpMatchWrap());
        setContentView(root);
    }

    private LinearLayout buildBottomNav() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(Ui.CARD);
        View topLine = new View(this);
        topLine.setBackgroundColor(Ui.SEPARATOR);
        wrap.addView(topLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));

        LinearLayout bookItem = new LinearLayout(this);
        bookItem.setOrientation(LinearLayout.VERTICAL);
        bookItem.setGravity(Gravity.CENTER);
        bookItem.setClickable(true);
        navBookIcon = new GlyphView(this);
        navBookIcon.setType(GlyphView.BOOK);
        bookItem.addView(navBookIcon, new LinearLayout.LayoutParams(Ui.dp(this, 25), Ui.dp(this, 25)));
        navBookLabel = Ui.tv(this, "账本", 10.5f, Ui.BLUE, true);
        navBookLabel.setGravity(Gravity.CENTER);
        navBookLabel.setPadding(0, Ui.dp(this, 2), 0, 0);
        bookItem.addView(navBookLabel);
        bookItem.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showRootTab(0, false); }
        });
        row.addView(bookItem, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout userItem = new LinearLayout(this);
        userItem.setOrientation(LinearLayout.VERTICAL);
        userItem.setGravity(Gravity.CENTER);
        userItem.setClickable(true);
        navUserIcon = new GlyphView(this);
        navUserIcon.setType(GlyphView.USER);
        userItem.addView(navUserIcon, new LinearLayout.LayoutParams(Ui.dp(this, 25), Ui.dp(this, 25)));
        navUserLabel = Ui.tv(this, "我的", 10.5f, Ui.SECONDARY, false);
        navUserLabel.setGravity(Gravity.CENTER);
        navUserLabel.setPadding(0, Ui.dp(this, 2), 0, 0);
        userItem.addView(navUserLabel);
        userItem.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showRootTab(1, false); }
        });
        row.addView(userItem, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        wrap.addView(row, Ui.lpMatchWrap());
        bottomNav = wrap;
        return wrap;
    }

    private void updateBottomNav() {
        boolean book = rootTab == 0;
        int active = Ui.BLUE, inactive = 0xFF8E8E93;
        navBookIcon.setTint(book ? active : inactive);
        navBookLabel.setTextColor(book ? active : inactive);
        navBookLabel.setTypeface(Typeface.create("sans-serif", book ? Typeface.BOLD : Typeface.NORMAL));
        navUserIcon.setTint(book ? inactive : active);
        navUserLabel.setTextColor(book ? inactive : active);
        navUserLabel.setTypeface(Typeface.create("sans-serif", book ? Typeface.NORMAL : Typeface.BOLD));
    }

    private void showRootTab(int idx, boolean force) {
        if (!force && rootTab == idx) return;
        rootTab = idx;
        ledgerView.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        mineScroll.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        updateBottomNav();
        if (idx == 1) refreshMine();
        else refreshAll();
    }

    // ======================= Ledger tab construction =======================

    private LinearLayout buildLedgerView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        // top action row
        topActionBar = new LinearLayout(this);
        topActionBar.setOrientation(LinearLayout.HORIZONTAL);
        topActionBar.setGravity(Gravity.CENTER_VERTICAL);
        topActionBar.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 8), 0);
        tvTopStatus = Ui.tv(this, "● 本地保存", 12f, Ui.GREEN_TEXT, false);
        tvTopStatus.setSingleLine(true);
        tvTopStatus.setEllipsize(TextUtils.TruncateAt.END);
        topActionBar.addView(tvTopStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnImport = navButton("导入");
        btnImport.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showImportMenu(); } });
        topActionBar.addView(btnImport);
        btnEdit = navButton("编辑");
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                editMode = !editMode;
                refreshAll();
            }
        });
        topActionBar.addView(btnEdit);
        btnMore = navButton("···");
        btnMore.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20f);
        btnMore.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 5));
        btnMore.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { moreSheet(); } });
        topActionBar.addView(btnMore);
        root.addView(topActionBar, Ui.lpMatchWrap());

        // large title row
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), 0);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34));
        ilp.rightMargin = Ui.dp(this, 9);
        titleRow.addView(icon, ilp);
        TextView title = Ui.tv(this, "人亲礼簿", 32f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        titleRow.addView(title);
        root.addView(titleRow, Ui.lpMatchWrap());

        // 礼金账本 / 回礼账本 switch inside the 账本 tab
        LinearLayout modeWrap = new LinearLayout(this);
        modeWrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 5), Ui.dp(this, 16), Ui.dp(this, 6));
        modeSeg = new Ui.Segmented(this, new String[]{"礼金账本", "回礼账本"}, 0, new Ui.OnSegSelect() {
            @Override public void onSelect(int index) {
                if (ledgerMode == index) return;
                ledgerMode = index;
                hideKeyboard();
                refreshAll();
                if (ledgerMode == 1 && returnsPanel != null) returnsPanel.reload();
            }
        });
        modeWrap.addView(modeSeg.view, Ui.lpMatchWrap());
        root.addView(modeWrap, Ui.lpMatchWrap());

        ledgerBody = new LinearLayout(this);
        ledgerBody.setOrientation(LinearLayout.VERTICAL);
        root.addView(ledgerBody, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        returnsHost = new FrameLayout(this);
        returnsHost.setVisibility(View.GONE);
        returnsPanel = new ReturnsPanel(this, store, false, null, new Runnable() {
            @Override public void run() { refreshMine(); }
        });
        returnsHost.addView(returnsPanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(returnsHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // document name row
        LinearLayout docRow = new LinearLayout(this);
        docRow.setOrientation(LinearLayout.HORIZONTAL);
        docRow.setGravity(Gravity.CENTER_VERTICAL);
        docRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 3), Ui.dp(this, 16), Ui.dp(this, 10));
        tvDocName = Ui.tv(this, "", 13.5f, Ui.SECONDARY, false);
        tvDocName.setSingleLine(true);
        tvDocName.setEllipsize(TextUtils.TruncateAt.END);
        tvDocName.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { renameDoc(); } });
        docRow.addView(tvDocName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView rename = Ui.tv(this, "重命名", 12.5f, Ui.BLUE, true);
        this.tvRenameDoc = rename;
        rename.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        rename.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { renameDoc(); } });
        docRow.addView(rename);
        ledgerBody.addView(docRow, Ui.lpMatchWrap());

        // main tab segmented control
        LinearLayout tabWrap = new LinearLayout(this);
        this.tabWrap = tabWrap;
        tabWrap.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        tabSeg = new Ui.Segmented(this, new String[]{"礼金明细", "分页核对", "姓氏汇总", "待确认清单"}, 0,
                new Ui.OnSegSelect() {
                    @Override public void onSelect(int index) {
                        tab = index;
                        refreshAll();
                    }
                });
        tabWrap.addView(tabSeg.view, Ui.lpMatchWrap());
        ledgerBody.addView(tabWrap, Ui.lpMatchWrap());

        // sort row (detail & pending)
        sortArea = new LinearLayout(this);
        sortArea.setOrientation(LinearLayout.HORIZONTAL);
        sortArea.setGravity(Gravity.CENTER_VERTICAL);
        sortArea.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        sortSeg = new Ui.Segmented(this, new String[]{"按姓氏", "按页码"}, 0, new Ui.OnSegSelect() {
            @Override public void onSelect(int index) {
                sortByPage = (index == 1);
                if (sortByPage) {
                    letterFilter = null;
                    alphaBar.setActiveLetter(null);
                }
                refreshAll();
            }
        });
        LinearLayout.LayoutParams sglp = new LinearLayout.LayoutParams(Ui.dp(this, 174), ViewGroup.LayoutParams.WRAP_CONTENT);
        sortArea.addView(sortSeg.view, sglp);
        tvSortInfo = Ui.tv(this, "", 12f, Ui.SECONDARY, false);
        tvSortInfo.setGravity(Gravity.END);
        tvSortInfo.setSingleLine(true);
        LinearLayout.LayoutParams silp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        silp.leftMargin = Ui.dp(this, 10);
        sortArea.addView(tvSortInfo, silp);
        ledgerBody.addView(sortArea, Ui.lpMatchWrap());

        // search + filter row (明细 / 待确认)
        searchFilterRow = new LinearLayout(this);
        searchFilterRow.setOrientation(LinearLayout.HORIZONTAL);
        searchFilterRow.setGravity(Gravity.CENTER_VERTICAL);
        searchFilterRow.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 7));

        searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(Ui.roundRect(this, Ui.CARD, 12, 0x1A000000, 0.5f));
        searchBox.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 8), 0);
        searchBox.setClickable(true);
        searchIcon = new GlyphView(this);
        searchIcon.setType(GlyphView.SEARCH);
        searchIcon.setTint(Ui.SECONDARY);
        searchBox.addView(searchIcon, new LinearLayout.LayoutParams(Ui.dp(this, 17), Ui.dp(this, 17)));
        etSearch = new EditText(this);
        etSearch.setHint("搜索姓名");
        etSearch.setSingleLine(true);
        etSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        etSearch.setBackground(null);
        etSearch.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f);
        etSearch.setTextColor(Ui.TEXT);
        etSearch.setHintTextColor(Ui.TERTIARY);
        etSearch.setPadding(Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (ignoreSearchChange) return;
                searchQuery = s == null ? "" : s.toString().trim();
                refreshAll();
            }
        });
        etSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                hideKeyboard();
                return true;
            }
        });
        searchBox.addView(etSearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnClearSearch = Ui.tv(this, "✕", 13.5f, Ui.SECONDARY, true);
        btnClearSearch.setGravity(Gravity.CENTER);
        btnClearSearch.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
        btnClearSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setSearchText(""); }
        });
        searchBox.addView(btnClearSearch);
        searchBox.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { focusSearch(); }
        });
        searchIcon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { focusSearch(); }
        });
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f);
        searchFilterRow.addView(searchBox, sblp);

        btnFilter = Ui.tv(this, "筛选", 13.5f, Ui.BLUE, true);
        btnFilter.setGravity(Gravity.CENTER);
        btnFilter.setPadding(Ui.dp(this, 13), Ui.dp(this, 9), Ui.dp(this, 13), Ui.dp(this, 9));
        btnFilter.setBackground(Ui.ripple(this, Ui.roundRect(this, 0xFFEAF3FF, 12, 0, 0), 0x22007AFF));
        LinearLayout.LayoutParams fblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fblp.leftMargin = Ui.dp(this, 8);
        btnFilter.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openFilterDialog(); }
        });
        searchFilterRow.addView(btnFilter, fblp);
        ledgerBody.addView(searchFilterRow, Ui.lpMatchWrap());

        // active filter summary
        filterSummaryRow = new LinearLayout(this);
        filterSummaryRow.setOrientation(LinearLayout.HORIZONTAL);
        filterSummaryRow.setGravity(Gravity.CENTER_VERTICAL);
        filterSummaryRow.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        tvFilterSummary = Ui.tv(this, "", 12f, Ui.BLUE, false);
        tvFilterSummary.setSingleLine(true);
        tvFilterSummary.setEllipsize(TextUtils.TruncateAt.END);
        tvFilterSummary.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openFilterDialog(); }
        });
        filterSummaryRow.addView(tvFilterSummary, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnClearFilter = Ui.tv(this, "清除筛选", 12.5f, Ui.BLUE, true);
        btnClearFilter.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), 0, Ui.dp(this, 3));
        btnClearFilter.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { clearAllFilters(); }
        });
        filterSummaryRow.addView(btnClearFilter);
        ledgerBody.addView(filterSummaryRow, Ui.lpMatchWrap());

        // pending filter chips
        pendingChipsArea = new LinearLayout(this);
        pendingChipsArea.setOrientation(LinearLayout.VERTICAL);
        pendingChipsArea.setPadding(0, 0, 0, Ui.dp(this, 2));
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 4));
        String[] flabels = {"全部", "待确认", "已确认", "整页"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView chip = Ui.tv(this, flabels[i], 12.5f, Ui.SECONDARY, false);
            chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 7);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pendingFilter = idx; refreshAll(); }
            });
            pendingChips[i] = chip;
            chipsRow.addView(chip, lp);
        }
        hsv.addView(chipsRow);
        pendingChipsArea.addView(hsv);
        ledgerBody.addView(pendingChipsArea, Ui.lpMatchWrap());

        // content lists
        content = new FrameLayout(this);

        detailWrap = new FrameLayout(this);
        lvDetail = makeListView();
        lvDetail.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 30), Ui.dp(this, 28));
        lvPages = makeListView();
        lvSurnames = makeListView();
        lvPending = makeListView();

        sumDetail = makeSummaryView();
        sumPages = makeSummaryView();
        sumSurnames = makeSummaryView();
        sumPending = makeSummaryView();
        lvDetail.addHeaderView(sumDetail.root, null, false);
        lvPages.addHeaderView(sumPages.root, null, false);
        lvSurnames.addHeaderView(sumSurnames.root, null, false);
        lvPending.addHeaderView(sumPending.root, null, false);

        detailAdapter = new DetailAdapter();
        pageAdapter = new PageAdapter();
        surnameAdapter = new SurnameAdapter();
        pendingAdapter = new PendingAdapter();
        lvDetail.setAdapter(detailAdapter);
        lvPages.setAdapter(pageAdapter);
        lvSurnames.setAdapter(surnameAdapter);
        lvPending.setAdapter(pendingAdapter);

        detailWrap.addView(lvDetail, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        alphaBar = new AlphaIndexBar(this);
        FrameLayout.LayoutParams albp = new FrameLayout.LayoutParams(Ui.dp(this, 26), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        albp.topMargin = Ui.dp(this, 6);
        albp.bottomMargin = Ui.dp(this, 28);
        alphaBar.setLayoutParams(albp);
        alphaBar.setOnLetterListener(new AlphaIndexBar.OnLetterListener() {
            @Override public void onLetter(String letter) {
                if (letter == null) return;
                if (sortByPage) {
                    sortByPage = false;
                    sortSeg.setSelected(0, false);
                }
                if (!letter.equals(letterFilter)) {
                    letterFilter = letter;
                    refreshAll();
                    lvDetail.post(new Runnable() { @Override public void run() { lvDetail.setSelection(0); } });
                } else {
                    alphaBar.setActiveLetter(letter);
                }
            }
            @Override public void onRelease() { }
        });
        detailWrap.addView(alphaBar);

        content.addView(detailWrap, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(lvPages, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(lvSurnames, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(lvPending, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        ledgerBody.addView(content, clp);

        // empty state when there is no ledger yet (v2.2: no bundled default data)
        emptyLedgerPanel = buildEmptyLedgerPanel();
        emptyLedgerPanel.setVisibility(View.GONE);
        root.addView(emptyLedgerPanel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private LinearLayout buildEmptyLedgerPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(this, 26), Ui.dp(this, 28), Ui.dp(this, 26), Ui.dp(this, 20));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        box.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76)));
        TextView t = Ui.tv(this, "还没有账本", 23f, Ui.TEXT, true);
        t.setPadding(0, Ui.dp(this, 14), 0, 0);
        box.addView(t);
        TextView d = Ui.tv(this, "App 不再内置默认账本，数据需要你手动导入。\n可以导入本地 xlsx 表格，或用「图片识别」按账本顺序添加页照片：第 1 张自动绑定 P1，第 2 张绑定 P2……页内姓名、礼金、备注都会绑定到该页照片。", 13.5f, Ui.SECONDARY, false);
        d.setGravity(Gravity.CENTER);
        d.setLineSpacing(Ui.dp(this, 4), 1f);
        d.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 18));
        box.addView(d);

        TextView b1 = primaryButton("导入本地表格（xlsx）", Ui.BLUE);
        b1.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openImport(); } });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        l1.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 8));
        box.addView(b1, l1);

        TextView b2 = primaryButton("图片识别 · 按 P1、P2… 导入照片", Ui.BLUE);
        b2.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startImageImportFlow(); } });
        box.addView(b2, l1);

        TextView b3 = Ui.tv(this, "去「我的」手动创建空账本", 14.5f, Ui.BLUE, true);
        b3.setGravity(Gravity.CENTER);
        b3.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        b3.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showRootTab(1, true); } });
        box.addView(b3, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private TextView primaryButton(String text, int color) {
        TextView b = Ui.tv(this, text, 15f, 0xFFFFFFFF, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ripple(this, Ui.roundRect(this, color, 12, 0, 0), 0x33FFFFFF));
        return b;
    }

    private TextView navButton(String text) {
        TextView t = Ui.tv(this, text, 15.5f, Ui.BLUE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        return t;
    }

    private ListView makeListView() {
        ListView lv = new ListView(this);
        lv.setBackgroundColor(Ui.BG);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setClipToPadding(false);
        lv.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 28));
        lv.setVerticalScrollBarEnabled(false);
        lv.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        return lv;
    }

    private static class SummaryView {
        LinearLayout root;
        TextView title, big, sub;
    }

    private SummaryView makeSummaryView() {
        SummaryView s = new SummaryView();
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
        s.title = Ui.tv(this, "", 12.5f, Ui.SECONDARY, false);
        card.addView(s.title);
        s.big = Ui.tv(this, "", 27f, Ui.TEXT, true);
        s.big.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        card.addView(s.big);
        s.sub = Ui.tv(this, "", 12.5f, Ui.SECONDARY, false);
        s.sub.setLineSpacing(Ui.dp(this, 2.5f), 1f);
        card.addView(s.sub);
        outer.addView(card, Ui.lpMatchWrap());
        s.root = outer;
        return s;
    }

    private LinearLayout cardOuter() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return outer;
    }

    private LinearLayout rowCard(int fill, int strokeColor, float strokeDp) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        c.setBackground(Ui.ripple(this, Ui.roundRect(this, fill, 14, strokeColor, strokeDp), 0x10000000));
        return c;
    }

    private View buildEmptyRow(String text) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 22));
        TextView t = Ui.tv(this, text, 14f, Ui.SECONDARY, false);
        t.setGravity(Gravity.CENTER);
        outer.addView(t, Ui.lpMatchWrap());
        return outer;
    }

    // ======================= Helpers: search/filter/letters =======================

    private boolean hasActiveFilter() {
        return !filterSurnames.isEmpty() || !filterPages.isEmpty() || letterFilter != null;
    }

    private boolean hasActiveQuery() {
        return hasActiveFilter() || (searchQuery != null && !searchQuery.isEmpty());
    }

    private String initialOf(String surname) {
        String py = store.data.pinyinOf(surname);
        if (py != null) py = py.trim().toLowerCase(Locale.ROOT);
        if (py == null || py.isEmpty()) return "#";
        char c = py.charAt(0);
        if (c >= 'a' && c <= 'z') return String.valueOf(Character.toUpperCase(c));
        return "#";
    }

    private boolean matchesFilterNoSearch(LedgerData.Detail d) {
        if (!filterSurnames.isEmpty() && !filterSurnames.contains(d.surname)) return false;
        if (!filterPages.isEmpty() && !filterPages.contains(d.page)) return false;
        if (letterFilter != null && !letterFilter.equals(initialOf(d.surname))) return false;
        return true;
    }

    private boolean matchesSearch(LedgerData.Detail d, String q) {
        if (q == null || q.isEmpty()) return true;
        String lq = q.toLowerCase(Locale.ROOT);
        if (d.name != null && d.name.toLowerCase(Locale.ROOT).contains(lq)) return true;
        if (d.surname != null && d.surname.toLowerCase(Locale.ROOT).contains(lq)) return true;
        String py = store.data.pinyinOf(d.surname);
        return py != null && !py.isEmpty() && py.contains(lq);
    }

    private void setSearchText(String text) {
        ignoreSearchChange = true;
        etSearch.setText(text == null ? "" : text);
        ignoreSearchChange = false;
        searchQuery = text == null ? "" : text.trim();
        refreshAll();
    }

    private void focusSearch() {
        if (etSearch == null) return;
        etSearch.requestFocus();
        etSearch.setSelection(etSearch.getText().length());
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
    }

    private void openFilterDialog() {
        if (store.aggregateMode) {
            Set<String> set = new LinkedHashSet<>();
            for (AppStore.AggregateEntry e : store.getAllDetailEntries()) {
                if (e.detail != null && e.detail.surname != null && !e.detail.surname.trim().isEmpty()) {
                    set.add(e.detail.surname.trim());
                }
            }
            List<String> surnames = new ArrayList<>(set);
            Collections.sort(surnames, new Comparator<String>() {
                @Override public int compare(String a, String b) {
                    String pa = store.data.pinyinOf(a);
                    String pb = store.data.pinyinOf(b);
                    int c = (pa == null ? "" : pa).compareToIgnoreCase(pb == null ? "" : pb);
                    return c != 0 ? c : a.compareTo(b);
                }
            });
            Ui.showFilterDialog(this, surnames, new ArrayList<String>(), filterSurnames, filterPages, false,
                    new Ui.OnFilterApply() {
                @Override public void onApply(Set<String> surnames, Set<String> pages) {
                    filterSurnames.clear(); filterSurnames.addAll(surnames);
                    filterPages.clear();
                    refreshAll();
                }
            });
            return;
        }
        List<String> surnames = new ArrayList<>();
        for (LedgerData.SurnameStat s : store.data.surnames) surnames.add(s.surname);
        List<String> pages = new ArrayList<>();
        for (LedgerData.PageInfo p : store.data.pages) pages.add(p.page);
        Ui.showFilterDialog(this, surnames, pages, filterSurnames, filterPages, new Ui.OnFilterApply() {
            @Override public void onApply(Set<String> surnames, Set<String> pages) {
                filterSurnames.clear(); filterSurnames.addAll(surnames);
                filterPages.clear(); filterPages.addAll(pages);
                refreshAll();
            }
        });
    }

    private void clearAllFilters() {
        filterSurnames.clear();
        filterPages.clear();
        letterFilter = null;
        alphaBar.setActiveLetter(null);
        refreshAll();
    }

    private void resetLedgerViewState() {
        editMode = false;
        pendingFilter = 0;
        sortByPage = false;
        filterSurnames.clear();
        filterPages.clear();
        letterFilter = null;
        if (alphaBar != null) alphaBar.setActiveLetter(null);
        if (etSearch != null) {
            ignoreSearchChange = true;
            etSearch.setText("");
            ignoreSearchChange = false;
        }
        searchQuery = "";
    }

    // ======================= Refresh ledger tab =======================

    private void refreshAll() {
        if (store == null || tvDocName == null) return;
        if (ledgerMode == 1) {
            topActionBar.setVisibility(View.GONE);
            ledgerBody.setVisibility(View.GONE);
            emptyLedgerPanel.setVisibility(View.GONE);
            returnsHost.setVisibility(View.VISIBLE);
            modeSeg.setSelected(1, false);
            if (returnsPanel != null) returnsPanel.reload();
            refreshMine();
            return;
        }
        returnsHost.setVisibility(View.GONE);
        topActionBar.setVisibility(View.VISIBLE);
        if (modeSeg != null) modeSeg.setSelected(0, false);
        if (!store.hasLedger() || store.getActiveLedger() == null) {
            tvDocName.setText("还没有账本 · 请先导入或创建");
            tvTopStatus.setText("● 本地保存");
            tvTopStatus.setTextColor(Ui.GREEN_TEXT);
            ledgerBody.setVisibility(View.GONE);
            emptyLedgerPanel.setVisibility(View.VISIBLE);
            btnEdit.setVisibility(View.GONE);
            btnMore.setVisibility(View.GONE);
            refreshMine();
            return;
        }
        ledgerBody.setVisibility(View.VISIBLE);
        emptyLedgerPanel.setVisibility(View.GONE);
        btnImport.setVisibility(View.VISIBLE);
        btnEdit.setVisibility(View.VISIBLE);
        btnMore.setVisibility(View.VISIBLE);
        if (store.aggregateMode) {
            refreshAggregateView();
            refreshMine();
            return;
        }
        if (tabWrap != null) tabWrap.setVisibility(View.VISIBLE);
        if (sortSeg != null) sortSeg.view.setVisibility(View.VISIBLE);
        if (tvRenameDoc != null) tvRenameDoc.setVisibility(View.VISIBLE);
        LedgerData data = store.data;
        tvDocName.setText("账本：" + store.docName);
        btnEdit.setText(editMode ? "完成" : "编辑");
        btnEdit.setTextColor(editMode ? Ui.BRAND : Ui.BLUE);
        if (editMode) {
            tvTopStatus.setText("编辑模式 · 点人名修改");
            tvTopStatus.setTextColor(Ui.BRAND);
        } else {
            tvTopStatus.setText("● 本地保存");
            tvTopStatus.setTextColor(Ui.GREEN_TEXT);
        }

        boolean showSort = (tab == 0 || tab == 3);
        boolean showSearchRow = (tab == 0 || tab == 3);
        boolean showFilterSummary = hasActiveFilter();
        sortArea.setVisibility(showSort ? View.VISIBLE : View.GONE);
        searchFilterRow.setVisibility(showSearchRow ? View.VISIBLE : View.GONE);
        searchBox.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        btnFilter.setVisibility((tab == 0 || tab == 3) ? View.VISIBLE : View.GONE);
        filterSummaryRow.setVisibility(showFilterSummary ? View.VISIBLE : View.GONE);
        pendingChipsArea.setVisibility(tab == 3 ? View.VISIBLE : View.GONE);
        detailWrap.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        lvPages.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        lvSurnames.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        lvPending.setVisibility(tab == 3 ? View.VISIBLE : View.GONE);
        alphaBar.setVisibility(View.VISIBLE);
        tabSeg.setSelected(tab, false);
        sortSeg.setSelected(sortByPage ? 1 : 0, false);

        btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
        searchIcon.setTint(searchQuery.isEmpty() ? Ui.SECONDARY : Ui.BLUE);
        if (showFilterSummary) {
            StringBuilder fs = new StringBuilder("已筛选：");
            if (!filterSurnames.isEmpty()) {
                fs.append("姓氏 ");
                int k = 0;
                for (String s : filterSurnames) {
                    if (k > 0) fs.append("、");
                    if (k < 4) fs.append(s);
                    k++;
                }
                if (k > 4) fs.append(" 等").append(k).append("个");
                fs.append("  ");
            }
            if (!filterPages.isEmpty()) {
                fs.append("页码 ");
                int k = 0;
                for (String p : filterPages) {
                    if (k > 0) fs.append("、");
                    if (k < 5) fs.append(p);
                    k++;
                }
                if (k > 5) fs.append(" 等").append(k).append("页");
                fs.append("  ");
            }
            if (letterFilter != null) fs.append("首字母 ").append(letterFilter);
            tvFilterSummary.setText(fs.toString().trim());
        }

        // available letters for index bar
        Set<String> avail = new HashSet<>();
        for (LedgerData.Detail d : data.details) avail.add(initialOf(d.surname));
        alphaBar.setAvailableLetters(avail);
        alphaBar.setActiveLetter(sortByPage ? null : letterFilter);

        List<LedgerData.Detail> sortedAll = sortByPage ? data.sortedByPage() : data.sortedBySurname();
        List<LedgerData.Detail> filteredNoSearch = new ArrayList<>();
        for (LedgerData.Detail d : sortedAll) if (matchesFilterNoSearch(d)) filteredNoSearch.add(d);

        detailList = new ArrayList<>();
        for (LedgerData.Detail d : filteredNoSearch) if (matchesSearch(d, searchQuery)) detailList.add(d);

        // Pages list (filtered by page selection; and by surname/letter if those yield matches)
        pageList = new ArrayList<>();
        Set<String> matchedPages = new HashSet<>();
        for (LedgerData.Detail d : filteredNoSearch) matchedPages.add(d.page);
        for (LedgerData.PageInfo p : data.pages) {
            if (!filterPages.isEmpty() && !filterPages.contains(p.page)) continue;
            if ((!filterSurnames.isEmpty() || letterFilter != null) && !matchedPages.contains(p.page)) continue;
            pageList.add(p);
        }

        // Surname list
        if (hasActiveFilter()) {
            surnameList = buildFilteredSurnameStats(filteredNoSearch);
        } else {
            surnameList = new ArrayList<>(data.surnames);
        }

        int detailPending = 0;
        for (LedgerData.Detail d : data.details) if (!store.isConfirmed(d.id)) detailPending++;
        int detailConfirmed = data.details.size() - detailPending;
        int pagePending = 0, pageTotal = 0;
        for (LedgerData.PendingItem p : data.pending) {
            if ("page".equals(p.type)) {
                pageTotal++;
                if (!store.isConfirmed(p.id)) pagePending++;
            }
        }
        int totalPendingAll = detailPending + pagePending;
        int totalConfirmedAll = detailConfirmed + (pageTotal - pagePending);
        int allCount = data.details.size() + pageTotal;

        // summaries
        double total = data.totalAmount();
        double shownTotal = 0;
        for (LedgerData.Detail d : detailList) if (d.amount != null) shownTotal += d.amount;
        shownTotal = LedgerData.round2(shownTotal);
        if (hasActiveQuery()) {
            sumDetail.title.setText("筛选结果 · " + detailList.size() + " 笔" + (searchQuery.isEmpty() ? "" : " · 搜索「" + searchQuery + "」"));
            sumDetail.big.setText(Ui.totalMoney(shownTotal, store.privacyMode));
            sumDetail.sub.setText("账本总额 " + Ui.totalMoney(total, store.privacyMode) + " · 共 " + data.details.size() + " 笔 · 已确认 " + detailConfirmed + " · 待确认 " + detailPending);
        } else {
            sumDetail.title.setText(sortByPage ? "礼金总额 · 当前按页码排列" : "礼金总额 · 当前按姓氏排列");
            sumDetail.big.setText(Ui.totalMoney(total, store.privacyMode));
            sumDetail.sub.setText("共 " + data.details.size() + " 笔 · 已确认 " + detailConfirmed + " 笔 · 待确认 " + detailPending + " 笔");
        }

        int mismatch = 0;
        for (LedgerData.PageInfo p : data.pages) if (p.manualSubtotal != null && Math.abs(p.diff) >= 0.01) mismatch++;
        sumPages.title.setText("分页核对 · 当前显示 " + pageList.size() + " / " + data.pages.size() + " 页");
        sumPages.big.setText(data.pages.size() + " 页");
        sumPages.sub.setText("✓ 一致 " + (data.pages.size() - mismatch) + " 页 · ⚠ 差额 " + mismatch + " 页 · 整页待确认 " + pagePending + " 项");

        sumSurnames.title.setText("姓氏汇总 · 当前显示 " + surnameList.size() + " 个姓氏");
        double surnameTotal = 0;
        for (LedgerData.SurnameStat s : surnameList) surnameTotal += s.total;
        sumSurnames.big.setText(surnameList.size() + " 个姓氏");
        sumSurnames.sub.setText("共 " + data.details.size() + " 笔 · 账本合计 " + Ui.totalMoney(total, store.privacyMode) + " · 按拼音 A→Z");

        sumPending.title.setText("核验进度 · 点击人名逐个确认");
        sumPending.big.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 23f);
        sumPending.big.setText("已确认 " + totalConfirmedAll + " · 待确认 " + totalPendingAll);
        sumPending.sub.setText("全部人名默认待确认（黄色）；逐一点击确认后变为已确认（白色）。\n蓝色为操作提示，整页核对同样可切换状态。");

        int shownPending = 0, shownConfirmed = 0;
        for (LedgerData.Detail d : filteredNoSearch) {
            if (store.isConfirmed(d.id)) shownConfirmed++; else shownPending++;
        }
        tvSortInfo.setText(tab == 3
                ? (hasActiveFilter() ? "筛选后 " + filteredNoSearch.size() + " 人" : "待确认 " + detailPending + " 人")
                : ("显示 " + detailList.size() + " / " + data.details.size() + " 笔"));

        // pending rows
        List<PendingRow> pr = new ArrayList<>();
        if (pendingFilter == 3) {
            // only page items below
        } else {
            for (LedgerData.Detail d : filteredNoSearch) {
                boolean conf = store.isConfirmed(d.id);
                if (pendingFilter == 0 || (pendingFilter == 1 && !conf) || (pendingFilter == 2 && conf)) {
                    pr.add(PendingRow.detail(d));
                }
            }
        }
        List<LedgerData.PendingItem> pItems = new ArrayList<>();
        if (filterSurnames.isEmpty() && letterFilter == null) {
            for (LedgerData.PendingItem p : data.pending) {
                if (!"page".equals(p.type)) continue;
                if (!filterPages.isEmpty() && !filterPages.contains(p.page)) continue;
                boolean conf = store.isConfirmed(p.id);
                if (pendingFilter == 3 || pendingFilter == 0) pItems.add(p);
                else if (pendingFilter == 1 && !conf) pItems.add(p);
                else if (pendingFilter == 2 && conf) pItems.add(p);
            }
        }
        if (!pItems.isEmpty()) {
            pr.add(PendingRow.section("整页核对 · " + pItems.size() + " 项"));
            for (LedgerData.PendingItem p : pItems) pr.add(PendingRow.page(p));
        }
        if (pr.isEmpty()) pr.add(PendingRow.empty());
        pendingRows = pr;

        updatePendingChips(allCount, totalPendingAll, totalConfirmedAll, pageTotal);
        detailAdapter.notifyDataSetChanged();
        pageAdapter.notifyDataSetChanged();
        surnameAdapter.notifyDataSetChanged();
        pendingAdapter.notifyDataSetChanged();
        refreshMine();
    }

    /** 合计账本 mode: merged gift detail statistics across every ledger (surname-only filtering). */
    private void refreshAggregateView() {
        tab = 0;
        editMode = false;
        sortByPage = false;
        filterPages.clear();

        btnImport.setVisibility(View.VISIBLE);
        btnEdit.setVisibility(View.GONE);
        btnMore.setVisibility(View.GONE);
        tvDocName.setText("合计账本 · 共 " + store.ledgers.size() + " 个账本");
        if (tvRenameDoc != null) tvRenameDoc.setVisibility(View.GONE);
        tvTopStatus.setText("● 合计模式 · 本地保存");
        tvTopStatus.setTextColor(Ui.BRAND);
        if (tabWrap != null) tabWrap.setVisibility(View.GONE);
        sortArea.setVisibility(View.VISIBLE);
        if (sortSeg != null) sortSeg.view.setVisibility(View.GONE);
        searchFilterRow.setVisibility(View.VISIBLE);
        searchBox.setVisibility(View.VISIBLE);
        btnFilter.setVisibility(View.VISIBLE);
        pendingChipsArea.setVisibility(View.GONE);
        detailWrap.setVisibility(View.VISIBLE);
        lvPages.setVisibility(View.GONE);
        lvSurnames.setVisibility(View.GONE);
        lvPending.setVisibility(View.GONE);
        alphaBar.setVisibility(View.VISIBLE);
        btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
        searchIcon.setTint(searchQuery.isEmpty() ? Ui.SECONDARY : Ui.BLUE);

        boolean showFilterSummary = hasActiveFilter();
        filterSummaryRow.setVisibility(showFilterSummary ? View.VISIBLE : View.GONE);
        if (showFilterSummary) {
            StringBuilder fs = new StringBuilder("已筛选：");
            if (!filterSurnames.isEmpty()) {
                fs.append("姓氏 ");
                int k = 0;
                for (String s : filterSurnames) {
                    if (k > 0) fs.append("、");
                    if (k < 4) fs.append(s);
                    k++;
                }
                if (k > 4) fs.append(" 等").append(k).append("个");
                fs.append("  ");
            }
            if (letterFilter != null) fs.append("首字母 ").append(letterFilter);
            tvFilterSummary.setText(fs.toString().trim());
        }

        List<AppStore.AggregateEntry> all = store.getAllDetailEntries();
        final Collator coll = Collator.getInstance(Locale.CHINA);
        Collections.sort(all, new Comparator<AppStore.AggregateEntry>() {
            @Override public int compare(AppStore.AggregateEntry ea, AppStore.AggregateEntry eb) {
                LedgerData.Detail a = ea.detail, b = eb.detail;
                String sa = a.surname == null ? "" : a.surname;
                String sb = b.surname == null ? "" : b.surname;
                String pa = store.data.pinyinOf(sa);
                String pb = store.data.pinyinOf(sb);
                int cs = (pa == null ? "" : pa).compareToIgnoreCase(pb == null ? "" : pb);
                if (cs != 0) return cs;
                int csn = sa.compareTo(sb);
                if (csn != 0) return csn;
                String na = a.name == null ? "" : a.name;
                String nb = b.name == null ? "" : b.name;
                int c = coll.compare(na, nb);
                if (c != 0) return c;
                int li = Integer.compare(store.ledgers.indexOf(ea.ledger), store.ledgers.indexOf(eb.ledger));
                if (li != 0) return li;
                int p = Integer.compare(LedgerData.pageNumber(a.page), LedgerData.pageNumber(b.page));
                return p != 0 ? p : Integer.compare(a.col, b.col);
            }
        });

        LinkedHashMap<String, AggregatePerson> groups = new LinkedHashMap<>();
        Set<String> avail = new HashSet<>();
        double totalAmount = 0;
        int confirmedAll = 0;
        for (AppStore.AggregateEntry e : all) {
            LedgerData.Detail d = e.detail;
            String nm = d.name == null ? "" : d.name.trim();
            if (nm.isEmpty()) nm = "（未命名）";
            AggregatePerson p = groups.get(nm);
            if (p == null) {
                p = new AggregatePerson();
                p.name = nm;
                p.surname = d.surname == null || d.surname.trim().isEmpty()
                        ? LedgerData.guessSurname(nm) : d.surname.trim();
                groups.put(nm, p);
            }
            p.entries.add(e);
            if (d.amount != null) {
                p.total += d.amount;
                p.hasAmount = true;
                totalAmount += d.amount;
            }
            if (store.isConfirmedIn(e.ledgerId, d.id)) confirmedAll++;
            avail.add(initialOf(p.surname));
        }

        aggregatePeople = new ArrayList<>();
        for (AggregatePerson p : groups.values()) {
            p.total = LedgerData.round2(p.total);
            Set<String> lids = new HashSet<>();
            for (AppStore.AggregateEntry e : p.entries) lids.add(e.ledgerId);
            p.ledgerCount = lids.size();
            aggregatePeople.add(p);
        }
        totalAmount = LedgerData.round2(totalAmount);
        int totalRecords = all.size();
        int totalPending = totalRecords - confirmedAll;

        alphaBar.setAvailableLetters(avail);
        alphaBar.setActiveLetter(letterFilter);

        List<AggregatePerson> filtered = new ArrayList<>();
        int shownRecords = 0;
        double shownTotal = 0;
        for (AggregatePerson p : aggregatePeople) {
            if (!matchesAggregatePerson(p, searchQuery)) continue;
            filtered.add(p);
            shownRecords += p.entries.size();
            shownTotal += p.total;
        }
        shownTotal = LedgerData.round2(shownTotal);
        aggregatePeople = filtered;

        if (hasActiveQuery()) {
            sumDetail.title.setText("筛选结果 · " + aggregatePeople.size() + " 人 / " + shownRecords + " 笔"
                    + (searchQuery.isEmpty() ? "" : " · 搜索「" + searchQuery + "」"));
            sumDetail.big.setText(Ui.totalMoney(shownTotal, store.privacyMode));
            sumDetail.sub.setText("全部账本合计 " + Ui.totalMoney(totalAmount, store.privacyMode)
                    + " · " + store.ledgers.size() + " 个账本 · 共 " + totalRecords + " 笔");
        } else {
            sumDetail.title.setText("合计礼金总额 · 共 " + store.ledgers.size() + " 个账本");
            sumDetail.big.setText(Ui.totalMoney(totalAmount, store.privacyMode));
            sumDetail.sub.setText("共 " + aggregatePeople.size() + " 人 / " + totalRecords + " 笔 · 已确认 "
                    + confirmedAll + " 笔 · 待确认 " + totalPending + " 笔");
        }
        tvSortInfo.setText("显示 " + aggregatePeople.size() + " 人 / " + shownRecords + " 笔 · 按姓氏");
        detailAdapter.notifyDataSetChanged();
    }

    private boolean matchesAggregatePerson(AggregatePerson p, String q) {
        if (!filterSurnames.isEmpty() && !filterSurnames.contains(p.surname)) return false;
        if (letterFilter != null && !letterFilter.equals(initialOf(p.surname))) return false;
        if (q == null || q.isEmpty()) return true;
        String lq = q.toLowerCase(Locale.ROOT);
        if (p.name != null && p.name.toLowerCase(Locale.ROOT).contains(lq)) return true;
        if (p.surname != null && p.surname.toLowerCase(Locale.ROOT).contains(lq)) return true;
        String py = store.data.pinyinOf(p.surname);
        return py != null && py.contains(lq);
    }

    private View buildAggregatePersonRow(final AggregatePerson p) {
        LinearLayout outer = cardOuter();
        boolean allConfirmed = true;
        boolean hasPending = false;
        for (AppStore.AggregateEntry e : p.entries) {
            if (store.isConfirmedIn(e.ledgerId, e.detail.id)) {
                // confirmed
            } else {
                allConfirmed = false;
                hasPending = true;
            }
        }
        LinearLayout card = rowCard(Ui.CARD, 0, 0);
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.roundRect(this, hasPending ? 0xFFE0A800 : Ui.GREEN, 4, 0, 0));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8));
        dlp.rightMargin = Ui.dp(this, 7);
        row1.addView(dot, dlp);
        TextView name = Ui.tv(this, p.name, 17f, Ui.TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        row1.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amt = Ui.tv(this, p.hasAmount ? Ui.money(p.total) : "金额未填", 17f,
                p.hasAmount ? Ui.BRAND : Ui.ORANGE, true);
        row1.addView(amt);
        card.addView(row1, Ui.lpMatchWrap());

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = Ui.dp(this, 5);
        StringBuilder meta = new StringBuilder();
        meta.append("共 ").append(p.entries.size()).append(" 笔 · ").append(p.ledgerCount).append(" 个账本");
        LinkedHashSet<String> lnames = new LinkedHashSet<>();
        for (AppStore.AggregateEntry e : p.entries) lnames.add(e.ledgerName);
        if (!lnames.isEmpty()) {
            meta.append(" · ");
            int k = 0;
            for (String s : lnames) {
                if (k > 0) meta.append(" / ");
                meta.append(s);
                k++;
            }
        }
        TextView mt = Ui.tv(this, meta.toString(), 12f, allConfirmed ? Ui.SECONDARY : Ui.YELLOW_TEXT, false);
        mt.setSingleLine(true);
        mt.setEllipsize(TextUtils.TruncateAt.END);
        row2.addView(mt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row2, r2lp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openAggregateDetail(p.name); }
        });
        name.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openAggregateDetail(p.name); }
        });
        outer.addView(card, Ui.lpMatchWrap());
        return outer;
    }

    private List<LedgerData.SurnameStat> buildFilteredSurnameStats(List<LedgerData.Detail> list) {
        Map<String, List<LedgerData.Detail>> groups = new LinkedHashMap<>();
        for (LedgerData.Detail d : list) {
            if (!groups.containsKey(d.surname)) groups.put(d.surname, new ArrayList<LedgerData.Detail>());
            groups.get(d.surname).add(d);
        }
        double grand = 0;
        for (LedgerData.Detail d : list) if (d.amount != null) grand += d.amount;
        List<LedgerData.SurnameStat> stats = new ArrayList<>();
        for (Map.Entry<String, List<LedgerData.Detail>> e : groups.entrySet()) {
            LedgerData.SurnameStat st = new LedgerData.SurnameStat();
            st.surname = e.getKey();
            st.pinyin = store.data.pinyinOf(st.surname);
            st.count = e.getValue().size();
            double sum = 0; int pend = 0;
            for (LedgerData.Detail d : e.getValue()) {
                if (d.amount != null) sum += d.amount;
                if (d.uncertain != null && !d.uncertain.trim().isEmpty()) pend++;
            }
            st.total = LedgerData.round2(sum);
            st.pending = pend;
            st.percent = grand == 0 ? 0 : sum / grand;
            stats.add(st);
        }
        java.util.Collections.sort(stats, new java.util.Comparator<LedgerData.SurnameStat>() {
            @Override public int compare(LedgerData.SurnameStat a, LedgerData.SurnameStat b) {
                int c = a.pinyin.compareToIgnoreCase(b.pinyin);
                return c != 0 ? c : a.surname.compareTo(b.surname);
            }
        });
        return stats;
    }

    private void updatePendingChips(int all, int pending, int confirmed, int pages) {
        String[] labels = {"全部 " + all, "待确认 " + pending, "已确认 " + confirmed, "整页 " + pages};
        for (int i = 0; i < pendingChips.length; i++) {
            TextView c = pendingChips[i];
            c.setText(labels[i]);
            boolean sel = pendingFilter == i;
            c.setTextColor(sel ? Color.WHITE : Ui.SECONDARY);
            c.setTypeface(Typeface.create("sans-serif", sel ? Typeface.BOLD : Typeface.NORMAL));
            c.setBackground(Ui.roundRect(this, sel ? Ui.BLUE : Ui.CARD, 16, sel ? 0 : 0x1A000000, 0.5f));
        }
    }

    // ======================= Row builders =======================

    private View buildDetailRow(final LedgerData.Detail d) {
        LinearLayout outer = cardOuter();
        boolean pendingFlag = !store.isConfirmed(d.id);
        LinearLayout card = rowCard(Ui.CARD, 0, 0);
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.roundRect(this, pendingFlag ? 0xFFE0A800 : Ui.GREEN, 4, 0, 0));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8));
        dlp.rightMargin = Ui.dp(this, 7);
        row1.addView(dot, dlp);
        final TextView name = Ui.tv(this, editMode ? (d.name + "  ✎") : d.name, 17f, editMode ? Ui.BRAND : Ui.TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        row1.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amt = Ui.tv(this, d.amount == null ? "金额未填" : Ui.money(d.amount), 17f, d.amount == null ? Ui.ORANGE : Ui.BRAND, true);
        row1.addView(amt);
        card.addView(row1, Ui.lpMatchWrap());

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = Ui.dp(this, 5);
        String baseMeta = d.page + " · 第" + d.col + "列 · " + (store.isConfirmed(d.id) ? "已确认" : "待确认");
        TextView meta = Ui.tv(this, baseMeta, 12f, store.isConfirmed(d.id) ? Ui.SECONDARY : Ui.YELLOW_TEXT, false);
        meta.setSingleLine(true);
        row2.addView(meta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        String snippet = d.note == null ? "" : d.note.trim();
        if (!snippet.isEmpty()) {
            TextView sp = Ui.tv(this, " · " + snippet, 12f, Ui.TERTIARY, false);
            sp.setSingleLine(true);
            sp.setEllipsize(TextUtils.TruncateAt.END);
            row2.addView(sp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        card.addView(row2, r2lp);

        View.OnClickListener click = new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (editMode) editDetail(d);
                else openDetail(d.id);
            }
        };
        name.setOnClickListener(click);
        card.setOnClickListener(click);
        outer.addView(card, Ui.lpMatchWrap());
        return outer;
    }

    private static class PendingRow {
        static final int KIND_DETAIL = 0, KIND_SECTION = 1, KIND_PAGE = 2, KIND_EMPTY = 3;
        int kind;
        LedgerData.Detail detail;
        LedgerData.PendingItem pageItem;
        String sectionText;
        static PendingRow detail(LedgerData.Detail d) { PendingRow r = new PendingRow(); r.kind = KIND_DETAIL; r.detail = d; return r; }
        static PendingRow section(String s) { PendingRow r = new PendingRow(); r.kind = KIND_SECTION; r.sectionText = s; return r; }
        static PendingRow page(LedgerData.PendingItem p) { PendingRow r = new PendingRow(); r.kind = KIND_PAGE; r.pageItem = p; return r; }
        static PendingRow empty() { PendingRow r = new PendingRow(); r.kind = KIND_EMPTY; return r; }
    }

    private View buildPendingRow(PendingRow row) {
        if (row.kind == PendingRow.KIND_EMPTY) return buildEmptyRow("没有符合当前条件的待确认记录");
        if (row.kind == PendingRow.KIND_SECTION) {
            LinearLayout outer = cardOuter();
            TextView t = Ui.tv(this, row.sectionText, 13f, Ui.SECONDARY, true);
            t.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), 0, Ui.dp(this, 2));
            outer.addView(t);
            return outer;
        }
        if (row.kind == PendingRow.KIND_PAGE) {
            final LedgerData.PendingItem p = row.pageItem;
            final boolean conf = store.isConfirmed(p.id);
            LinearLayout outer = cardOuter();
            LinearLayout card = rowCard(conf ? Ui.CARD : Ui.YELLOW_BG, conf ? 0 : Ui.YELLOW_BORDER, conf ? 0 : 0.8f);
            LinearLayout r1 = new LinearLayout(this);
            r1.setOrientation(LinearLayout.HORIZONTAL);
            r1.setGravity(Gravity.CENTER_VERTICAL);
            TextView title = Ui.tv(this, "整页核对 · " + p.page.toUpperCase(Locale.ROOT), 16f, conf ? Ui.TEXT : Ui.YELLOW_TEXT, true);
            r1.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r1.addView(Ui.statusPill(this, conf));
            card.addView(r1, Ui.lpMatchWrap());
            TextView issue = Ui.tv(this, p.issue == null ? "" : p.issue, 13f, conf ? Ui.SECONDARY : Ui.YELLOW_TEXT, false);
            issue.setLineSpacing(Ui.dp(this, 2.5f), 1f);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = Ui.dp(this, 6);
            card.addView(issue, ilp);
            LinearLayout r3 = new LinearLayout(this);
            r3.setOrientation(LinearLayout.HORIZONTAL);
            r3.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams r3lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            r3lp.topMargin = Ui.dp(this, 8);
            TextView meta = Ui.tv(this, "照片 " + p.photo + " · 点击卡片切换确认状态", 11.5f, Ui.TERTIARY, false);
            r3.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView view = Ui.tv(this, "查看本页照片 ›", 12.5f, Ui.BLUE, true);
            view.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, Ui.dp(this, 4));
            view.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openPagePhoto(p.page, p.photo); }
            });
            r3.addView(view);
            card.addView(r3, r3lp);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { statusSheetPage(p); }
            });
            outer.addView(card, Ui.lpMatchWrap());
            return outer;
        }

        final LedgerData.Detail d = row.detail;
        final boolean conf = store.isConfirmed(d.id);
        LinearLayout outer = cardOuter();
        LinearLayout card = rowCard(conf ? Ui.CARD : Ui.YELLOW_BG, conf ? 0 : Ui.YELLOW_BORDER, conf ? 0 : 0.8f);
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        final TextView name = Ui.tv(this, d.name, 17f, conf ? Ui.TEXT : Ui.YELLOW_TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        r1.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amt = Ui.tv(this, d.amount == null ? "未填" : Ui.money(d.amount), 16.5f, Ui.BRAND, true);
        r1.addView(amt);
        card.addView(r1, Ui.lpMatchWrap());

        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = Ui.dp(this, 7);
        r2.addView(Ui.statusPill(this, conf));
        String issueText = conf ? (d.page + " · 第" + d.col + "列 · 已确认")
                : (d.page + " · 第" + d.col + "列 · " + (d.pendingIssue == null || d.pendingIssue.isEmpty() ? d.uncertain : d.pendingIssue));
        TextView issue = Ui.tv(this, issueText, 12f, conf ? Ui.SECONDARY : Ui.YELLOW_TEXT, false);
        issue.setSingleLine(true);
        issue.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams iplp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        iplp.leftMargin = Ui.dp(this, 8);
        r2.addView(issue, iplp);
        TextView detailTv = Ui.tv(this, "详情 ›", 12.5f, Ui.BLUE, true);
        detailTv.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), 0, Ui.dp(this, 3));
        detailTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openDetail(d.id); }
        });
        r2.addView(detailTv);
        card.addView(r2, r2lp);

        View.OnClickListener menuClick = new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (editMode) editDetail(d); else statusSheet(d);
            }
        };
        name.setOnClickListener(menuClick);
        card.setOnClickListener(menuClick);
        outer.addView(card, Ui.lpMatchWrap());
        return outer;
    }

    private View buildPageRow(final LedgerData.PageInfo p) {
        LinearLayout outer = cardOuter();
        LinearLayout card = rowCard(Ui.CARD, 0, 0);
        boolean mismatch = p.manualSubtotal != null && Math.abs(p.diff) >= 0.01;
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        TextView pg = Ui.tv(this, p.page.toUpperCase(Locale.ROOT), 18f, Ui.TEXT, true);
        r1.addView(pg);
        TextView photo = Ui.tv(this, "  照片 " + p.photo, 12f, Ui.TERTIARY, false);
        r1.addView(photo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pill = Ui.tv(this, mismatch ? ("⚠ 差 " + signed(p.diff)) : "✓ 一致", 11.5f, mismatch ? Ui.YELLOW_TEXT : Ui.GREEN_TEXT, true);
        pill.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
        pill.setBackground(Ui.roundRect(this, mismatch ? Ui.YELLOW_BG_STRONG : Ui.GREEN_BG, 20, mismatch ? Ui.YELLOW_BORDER : 0x3334C759, 0.6f));
        r1.addView(pill);
        card.addView(r1, Ui.lpMatchWrap());

        TextView line = Ui.tv(this, "明细 " + p.detailCount + " 笔 · " + Ui.totalMoney(p.detailTotal, store.privacyMode) + "    手写小计 " + (p.manualSubtotal == null ? "—" : Ui.totalMoney(p.manualSubtotal, store.privacyMode)), 13f, Ui.TEXT, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 6);
        card.addView(line, llp);
        if (p.footer != null && !p.footer.isEmpty()) {
            TextView ft = Ui.tv(this, "页脚：" + p.footer, 12f, Ui.SECONDARY, false);
            ft.setSingleLine(true);
            ft.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = Ui.dp(this, 4);
            card.addView(ft, flp);
        }
        if (p.pageIssue != null && !p.pageIssue.isEmpty()) {
            TextView iss = Ui.tv(this, "整页待核对：" + p.pageIssue, 12f, Ui.YELLOW_TEXT, false);
            iss.setMaxLines(2);
            iss.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = Ui.dp(this, 5);
            card.addView(iss, flp);
        }
        if (p.note != null && !p.note.isEmpty()) {
            TextView note = Ui.tv(this, p.note, 12f, Ui.TERTIARY, false);
            note.setSingleLine(true);
            note.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.topMargin = Ui.dp(this, 4);
            card.addView(note, nlp);
        }
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPagePhoto(p.page, p.photo); }
        });
        outer.addView(card, Ui.lpMatchWrap());
        return outer;
    }

    private View buildSurnameRow(final LedgerData.SurnameStat s) {
        LinearLayout outer = cardOuter();
        LinearLayout card = rowCard(Ui.CARD, 0, 0);
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        TextView sn = Ui.tv(this, s.surname, 21f, Ui.TEXT, true);
        r1.addView(sn);
        TextView py = Ui.tv(this, "  " + (s.pinyin == null ? "" : s.pinyin), 12f, Ui.TERTIARY, false);
        r1.addView(py, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amt = Ui.tv(this, Ui.totalMoney(s.total, store.privacyMode), 17f, Ui.BRAND, true);
        r1.addView(amt);
        card.addView(r1, Ui.lpMatchWrap());

        BarView bar = new BarView(this);
        bar.setRatio((float) s.percent);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 5));
        blp.topMargin = Ui.dp(this, 9);
        card.addView(bar, blp);

        String sub = s.count + " 笔 · 占比 " + String.format(Locale.ROOT, "%.2f%%", s.percent * 100);
        if (s.pending > 0) sub += " · 原表疑字 " + s.pending + " 笔";
        TextView st = Ui.tv(this, sub, 12f, Ui.SECONDARY, false);
        st.setPadding(0, Ui.dp(this, 7), 0, 0);
        card.addView(st);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                filterSurnames.clear();
                filterSurnames.add(s.surname);
                filterPages.clear();
                letterFilter = null;
                tab = 0;
                sortByPage = false;
                refreshAll();
            }
        });
        outer.addView(card, Ui.lpMatchWrap());
        return outer;
    }

    private static String signed(double v) {
        String s = new java.text.DecimalFormat("0.##").format(Math.abs(v));
        return (v >= 0 ? "+" : "-") + s;
    }

    /** Small rounded progress bar for surname share. */
    private static class BarView extends View {
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float ratio = 0;
        BarView(android.content.Context c) {
            super(c);
            bg.setColor(0xFFE5E5EA);
            fg.setColor(Ui.BLUE);
        }
        void setRatio(float r) { ratio = Math.max(0f, Math.min(1f, r)); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float h = getHeight(), w = getWidth();
            float r = h / 2f;
            canvas.drawRoundRect(new RectF(0, 0, w, h), r, r, bg);
            float fw = Math.max(h, w * ratio);
            if (ratio > 0) canvas.drawRoundRect(new RectF(0, 0, Math.min(w, fw), h), r, r, fg);
        }
    }

    // ======================= Adapters =======================

    /** One person grouped across every ledger for 合计账本 mode. */
    private static class AggregatePerson {
        String name = "";
        String surname = "";
        List<AppStore.AggregateEntry> entries = new ArrayList<>();
        double total = 0;
        boolean hasAmount = false;
        int ledgerCount = 0;
    }

    private class DetailAdapter extends BaseAdapter {
        @Override public int getCount() {
            if (store.aggregateMode) return aggregatePeople.size() + (aggregatePeople.isEmpty() ? 1 : 0);
            return detailList.size() + (detailList.isEmpty() ? 1 : 0);
        }
        @Override public Object getItem(int position) {
            if (store.aggregateMode) return position < aggregatePeople.size() ? aggregatePeople.get(position) : null;
            return position < detailList.size() ? detailList.get(position) : null;
        }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            if (store.aggregateMode) {
                if (aggregatePeople.isEmpty()) return buildEmptyRow("没有符合搜索或筛选条件的合计明细");
                return buildAggregatePersonRow(aggregatePeople.get(position));
            }
            if (detailList.isEmpty()) return buildEmptyRow("没有符合搜索或筛选条件的明细");
            return buildDetailRow(detailList.get(position));
        }
    }

    private class PageAdapter extends BaseAdapter {
        @Override public int getCount() { return pageList.size() + (pageList.isEmpty() ? 1 : 0); }
        @Override public Object getItem(int position) { return position < pageList.size() ? pageList.get(position) : null; }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            if (pageList.isEmpty()) return buildEmptyRow("没有符合筛选条件的页面");
            return buildPageRow(pageList.get(position));
        }
    }

    private class SurnameAdapter extends BaseAdapter {
        @Override public int getCount() { return surnameList.size() + (surnameList.isEmpty() ? 1 : 0); }
        @Override public Object getItem(int position) { return position < surnameList.size() ? surnameList.get(position) : null; }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            if (surnameList.isEmpty()) return buildEmptyRow("没有符合筛选条件的姓氏");
            return buildSurnameRow(surnameList.get(position));
        }
    }

    private class PendingAdapter extends BaseAdapter {
        @Override public int getViewTypeCount() { return 4; }
        @Override public int getItemViewType(int position) { return pendingRows.get(position).kind; }
        @Override public int getCount() { return pendingRows.size(); }
        @Override public Object getItem(int position) { return pendingRows.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            return buildPendingRow(pendingRows.get(position));
        }
    }

    // ======================= 我的 tab =======================

    private void refreshMine() {
        if (mineContent == null || store == null) return;
        mineContent.removeAllViews();

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 6));
        TextView title = Ui.tv(this, "我的", 32f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        header.addView(title);
        TextView sub = Ui.tv(this, "账本切换 · 统计明细 · 回礼数据", 12.5f, Ui.SECONDARY, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        header.addView(sub);
        mineContent.addView(header, Ui.lpMatchWrap());

        boolean hasLedger = store.hasLedger();
        if (!hasLedger) {
            // onboarding: no bundled ledger, create manually or import
            LinearLayout onCard = new LinearLayout(this);
            onCard.setOrientation(LinearLayout.VERTICAL);
            onCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
            onCard.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
            onCard.addView(Ui.tv(this, "还没有礼金账本", 18f, Ui.TEXT, true));
            TextView od = Ui.tv(this, "App 不再内置默认账本。可以在这里手动创建账本并自定义名称，再到「账本」页右上角「导入」本地 xlsx 表格或图片识别导入数据。", 12.5f, Ui.SECONDARY, false);
            od.setLineSpacing(Ui.dp(this, 3), 1f);
            od.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 12));
            onCard.addView(od);
            TextView create = primaryButton("＋ 创建账本", Ui.BLUE);
            create.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { createLedgerDialog(null); } });
            onCard.addView(create, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
            TextView imp = Ui.tv(this, "导入本地 xlsx 为新账本", 14.5f, Ui.BLUE, true);
            imp.setGravity(Gravity.CENTER);
            imp.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 2));
            imp.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openImport(); } });
            onCard.addView(imp, Ui.lpMatchWrap());
            addMineCard(onCard, 4, 8);
        } else {
            // current ledger card
            int curConfirmed = 0;
            for (LedgerData.Detail d : store.data.details) if (store.isConfirmed(d.id)) curConfirmed++;
            int curPending = store.data.details.size() - curConfirmed;
            LinearLayout curCard = new LinearLayout(this);
            curCard.setOrientation(LinearLayout.VERTICAL);
            curCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            curCard.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
            LinearLayout cr1 = new LinearLayout(this);
            cr1.setOrientation(LinearLayout.HORIZONTAL);
            cr1.setGravity(Gravity.CENTER_VERTICAL);
            TextView curLbl = Ui.tv(this, "当前账本", 12.5f, Ui.SECONDARY, false);
            cr1.addView(curLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView curPill = Ui.tv(this, "使用中", 11f, Ui.BLUE, true);
            curPill.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
            curPill.setBackground(Ui.roundRect(this, 0xFFEAF3FF, 20, 0, 0));
            cr1.addView(curPill);
            curCard.addView(cr1, Ui.lpMatchWrap());
            TextView curName = Ui.tv(this, store.docName, 20f, Ui.TEXT, true);
            curName.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 6));
            curCard.addView(curName);
            TextView curMeta = Ui.tv(this, store.data.details.size() + " 条明细 · 合计 " + Ui.totalMoney(store.data.totalAmount(), store.privacyMode)
                    + " · 已确认 " + curConfirmed + " / 待确认 " + curPending, 12f, Ui.SECONDARY, false);
            curCard.addView(curMeta);
            addMineCard(curCard, 4, 8);

            // ledger switch section
            addMineSection("切换账本（" + store.ledgers.size() + "）");
            for (final AppStore.Ledger l : store.ledgers) {
                final boolean active = l.id.equals(store.activeId);
                int conf = 0;
                for (LedgerData.Detail d : l.data.details) {
                    Boolean b = l.status.get(d.id);
                    if (b != null && b) conf++;
                }
                int pend = l.data.details.size() - conf;
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 10));
                card.setBackground(Ui.ripple(this, Ui.roundRect(this, active ? 0xFFF4F8FF : Ui.CARD, 14, active ? 0x33007AFF : 0, active ? 0.8f : 0), 0x10000000));

                LinearLayout r1 = new LinearLayout(this);
                r1.setOrientation(LinearLayout.HORIZONTAL);
                r1.setGravity(Gravity.CENTER_VERTICAL);
                TextView name = Ui.tv(this, l.docName, 16f, Ui.TEXT, true);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                r1.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (active) {
                    TextView pill = Ui.tv(this, "✓ 当前", 11f, Ui.GREEN_TEXT, true);
                    pill.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
                    pill.setBackground(Ui.roundRect(this, Ui.GREEN_BG, 20, 0x3334C759, 0.5f));
                    r1.addView(pill);
                }
                card.addView(r1, Ui.lpMatchWrap());
                TextView meta = Ui.tv(this, l.data.details.size() + " 条 · " + Ui.totalMoney(l.data.totalAmount(), store.privacyMode)
                        + " · 已确认 " + conf + " · 待确认 " + pend, 11.5f, Ui.SECONDARY, false);
                meta.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 7));
                card.addView(meta);

                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                if (!active) {
                    TextView sw = mineLink("切换到此账本", Ui.BLUE, true);
                    sw.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { doSwitchLedger(l.id); }
                    });
                    actions.addView(sw);
                }
                TextView rn = mineLink("重命名", Ui.BLUE, false);
                rn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { renameLedgerDialog(l); }
                });
                actions.addView(rn);
                TextView del = mineLink("删除", Ui.RED, false);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { confirmDeleteLedger(l); }
                });
                actions.addView(del);
                card.addView(actions, Ui.lpMatchWrap());
                if (!active) {
                    card.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { doSwitchLedger(l.id); }
                    });
                }
                addMineCard(card, 4, 4);
            }

            // 合计账本 switch right below 切换账本
            LinearLayout aggWrap = new LinearLayout(this);
            aggWrap.setOrientation(LinearLayout.HORIZONTAL);
            aggWrap.setGravity(Gravity.CENTER_VERTICAL);
            aggWrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
            aggWrap.setBackground(Ui.roundRect(this, store.aggregateMode ? 0xFFF4F8FF : Ui.CARD, 14,
                    store.aggregateMode ? 0x33007AFF : 0, store.aggregateMode ? 0.8f : 0));
            LinearLayout aggLeft = new LinearLayout(this);
            aggLeft.setOrientation(LinearLayout.VERTICAL);
            LinearLayout aggTitleRow = new LinearLayout(this);
            aggTitleRow.setOrientation(LinearLayout.HORIZONTAL);
            aggTitleRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView aggTitle = Ui.tv(this, "使用合计账本", 15.5f, Ui.TEXT, true);
            aggTitleRow.addView(aggTitle);
            if (store.aggregateMode) {
                TextView onPill = Ui.tv(this, "使用中", 10.5f, Ui.BLUE, true);
                onPill.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
                onPill.setBackground(Ui.roundRect(this, 0xFFEAF3FF, 20, 0, 0));
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.leftMargin = Ui.dp(this, 8);
                aggTitleRow.addView(onPill, plp);
            }
            aggLeft.addView(aggTitleRow, Ui.lpMatchWrap());
            TextView aggSub = Ui.tv(this,
                    "开启后，「账本 → 礼金账本」汇总显示全部 " + store.ledgers.size()
                            + " 个账本的礼金明细；点击人名可按来源账本查看礼金、备注、原页照片与回礼记录。此模式下仅按姓氏筛选。",
                    11.5f, Ui.SECONDARY, false);
            aggSub.setLineSpacing(Ui.dp(this, 2), 1f);
            aggSub.setPadding(0, Ui.dp(this, 5), 0, 0);
            aggLeft.addView(aggSub);
            aggWrap.addView(aggLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final IosSwitch aggSwitch = new IosSwitch(this);
            aggSwitch.setChecked(store.aggregateMode);
            aggSwitch.setOnCheckedChangeListener(new IosSwitch.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(boolean checked) { setAggregateMode(checked); }
            });
            LinearLayout.LayoutParams aslp = new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 29));
            aslp.leftMargin = Ui.dp(this, 8);
            aggWrap.addView(aggSwitch, aslp);
            aggWrap.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setAggregateMode(!store.aggregateMode); }
            });
            addMineCard(aggWrap, 6, 4);

            TextView importNew = Ui.tv(this, "＋ 导入本地 xlsx 为新账本", 15f, Ui.BLUE, true);
            importNew.setGravity(Gravity.CENTER);
            importNew.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            importNew.setBackground(Ui.ripple(this, Ui.roundRect(this, 0xFFEAF3FF, 12, 0, 0), 0x22007AFF));
            importNew.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openImport(); } });
            addMineCard(importNew, 6, 4);
        }

        // create ledger button (when a ledger already exists; empty state has its own card above)
        if (hasLedger) {
            TextView createBtn = Ui.tv(this, "＋ 创建账本（可自定义名称）", 14.5f, Ui.BLUE, true);
            createBtn.setGravity(Gravity.CENTER);
            createBtn.setPadding(0, Ui.dp(this, 11), 0, Ui.dp(this, 11));
            createBtn.setBackground(Ui.ripple(this, Ui.roundRect(this, 0xFFFFFFFF, 12, 0x22007AFF, 0.6f), 0x22007AFF));
            createBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { createLedgerDialog(null); } });
            addMineCard(createBtn, 4, 4);
        }

        // statistics section
        addMineSection("统计");
        addMineAction("统计明细", "礼金按账本汇总 · 回礼按日期（本月 / 上月 / 上上月 / 年度，可选年份与月份）", Ui.BLUE, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent it = new Intent(MainActivity.this, StatsActivity.class);
                it.putExtra("tab", 0);
                startActivity(it);
            }
        });

        // standalone return gift ledger section
        addMineSection("回礼账本（独立）");
        final int rc = store.returnRecordCount();
        double rsum = store.returnTotal();
        LinearLayout retCard = new LinearLayout(this);
        retCard.setOrientation(LinearLayout.VERTICAL);
        retCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        retCard.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.CARD, 16, 0, 0), 0x10000000));
        LinearLayout rr1 = new LinearLayout(this);
        rr1.setOrientation(LinearLayout.HORIZONTAL);
        rr1.setGravity(Gravity.CENTER_VERTICAL);
        TextView rt = Ui.tv(this, "回礼记录", 16.5f, Ui.TEXT, true);
        rr1.addView(rt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = Ui.tv(this, "查看 / 修改 ›", 13f, Ui.BLUE, true);
        rr1.addView(go);
        retCard.addView(rr1, Ui.lpMatchWrap());
        TextView rmeta = Ui.tv(this, "共记录 " + rc + " 笔 · 回礼合计 " + Ui.totalMoney(rsum, store.privacyMode) + "\n回礼是不依赖任何礼金账本的独立总账，所有回礼都记在这里；可多次回礼，每次单独记录时间与金额。", 12.5f, Ui.SECONDARY, false);
        rmeta.setLineSpacing(Ui.dp(this, 3), 1f);
        rmeta.setPadding(0, Ui.dp(this, 7), 0, 0);
        retCard.addView(rmeta);
        retCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ReturnsActivity.class));
            }
        });
        addMineCard(retCard, 4, 6);

        // data actions (only when a gift ledger exists)
        if (hasLedger) {
            addMineSection("当前账本数据");
            addMineAction("一键确认", "当前账本全部标记为已确认 · 仅修改确认状态", Ui.GREEN_TEXT, new View.OnClickListener() {
                @Override public void onClick(View v) { confirmOneClickCurrent(); }
            });
            addMineAction("导出当前账本 xlsx", "保存为 Excel 文件（礼金 4 个表 + 说明）", Ui.BLUE, new View.OnClickListener() {
                @Override public void onClick(View v) { openExport(); }
            });
            addMineAction("分享当前账本 xlsx", "通过微信 / QQ / 邮件发送", Ui.BLUE, new View.OnClickListener() {
                @Override public void onClick(View v) { shareExport(); }
            });
            addMineAction("恢复确认", "选择账本重置为待确认 · 仅修改确认状态", Ui.RED, new View.OnClickListener() {
                @Override public void onClick(View v) { chooseRestoreConfirmation(); }
            });
        }
        addMineSection("关于");
        addMineAction("关于人亲礼簿", "版本 " + BuildConfig.VERSION_NAME, Ui.BLUE, new View.OnClickListener() {
            @Override public void onClick(View v) { about(); }
        });

        TextView foot = Ui.tv(this, "所有数据仅保存在本机，不上传网络。", 11.5f, Ui.TERTIARY, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 8));
        mineContent.addView(foot, Ui.lpMatchWrap());

        // low-key privacy mode at the very bottom
        LinearLayout privWrap = new LinearLayout(this);
        privWrap.setOrientation(LinearLayout.VERTICAL);
        privWrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
        privWrap.setBackground(Ui.roundRect(this, 0x99FFFFFF, 14, 0, 0));
        LinearLayout privRow = new LinearLayout(this);
        privRow.setOrientation(LinearLayout.HORIZONTAL);
        privRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout privLeft = new LinearLayout(this);
        privLeft.setOrientation(LinearLayout.VERTICAL);
        TextView privTitle = Ui.tv(this, "隐私模式", 14f, Ui.SECONDARY, false);
        privLeft.addView(privTitle);
        TextView privSub = Ui.tv(this, "隐藏礼金与回礼的所有合计金额", 11f, Ui.TERTIARY, false);
        privSub.setPadding(0, Ui.dp(this, 3), 0, 0);
        privLeft.addView(privSub);
        privRow.addView(privLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final IosSwitch privSwitch = new IosSwitch(this);
        privSwitch.setChecked(store.privacyMode);
        privSwitch.setOnCheckedChangeListener(new IosSwitch.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(boolean checked) { setPrivacyMode(checked); }
        });
        privRow.addView(privSwitch, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 29)));
        privWrap.addView(privRow, Ui.lpMatchWrap());
        privWrap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setPrivacyMode(!store.privacyMode); }
        });
        LinearLayout.LayoutParams pwp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pwp.setMargins(Ui.dp(this, 30), Ui.dp(this, 0), Ui.dp(this, 30), Ui.dp(this, 26));
        mineContent.addView(privWrap, pwp);
    }

    private void createLedgerDialog(final Runnable after) {
        Ui.showInputDialog(this, "创建账本", "输入账本名称，创建后可随时在「我的」重命名。", "我的账本", "账本名称",
                InputType.TYPE_CLASS_TEXT, "创建", new Ui.OnInput() {
                    @Override public void onInput(String text, android.app.Dialog dialog) {
                        AppStore.Ledger l = store.createLedger(text);
                        if (store.aggregateMode) store.setAggregateMode(false);
                        resetLedgerViewState();
                        refreshAll();
                        Toast.makeText(MainActivity.this, "已创建账本「" + l.docName + "」", Toast.LENGTH_SHORT).show();
                        if (after != null) after.run();
                    }
                });
    }

    private void setAggregateMode(boolean on) {
        if (on && !store.hasLedger()) {
            Toast.makeText(this, "请先导入或创建账本，再开启合计账本", Toast.LENGTH_SHORT).show();
            return;
        }
        store.setAggregateMode(on);
        if (on) {
            tab = 0;
            editMode = false;
            sortByPage = false;
            filterPages.clear();
        }
        hideKeyboard();
        final int y = mineScroll == null ? 0 : mineScroll.getScrollY();
        refreshAll();
        if (mineScroll != null) {
            mineScroll.post(new Runnable() {
                @Override public void run() {
                    if (rootTab == 1) mineScroll.scrollTo(0, y);
                }
            });
        }
        Toast.makeText(this, on ? "合计账本已开启：汇总显示全部账本的礼金明细" : "合计账本已关闭：恢复显示当前账本",
                Toast.LENGTH_SHORT).show();
    }

    private void setPrivacyMode(boolean on) {
        store.setPrivacyMode(on);
        final int y = mineScroll == null ? 0 : mineScroll.getScrollY();
        refreshAll();
        if (mineScroll != null) {
            mineScroll.post(new Runnable() {
                @Override public void run() {
                    if (rootTab == 1) mineScroll.scrollTo(0, y);
                }
            });
        }
        Toast.makeText(this, on ? "隐私模式已开启：合计金额已隐藏" : "隐私模式已关闭", Toast.LENGTH_SHORT).show();
    }

    private void addMineCard(View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, topDp), Ui.dp(this, 16), Ui.dp(this, bottomDp));
        mineContent.addView(v, lp);
    }

    private void addMineSection(String title) {
        TextView t = Ui.tv(this, title, 13f, Ui.SECONDARY, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 2));
        mineContent.addView(t, lp);
    }

    private TextView mineLink(String text, int color, boolean bold) {
        TextView t = Ui.tv(this, text, 12.5f, color, bold);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return t;
    }

    private void addMineAction(String title, String sub, int titleColor, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        card.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.CARD, 14, 0, 0), 0x10000000));
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.tv(this, title, 15.5f, titleColor, false);
        left.addView(t);
        TextView s = Ui.tv(this, sub, 11.5f, Ui.TERTIARY, false);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        left.addView(s);
        card.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = Ui.tv(this, "›", 18f, Ui.TERTIARY, false);
        card.addView(arrow);
        card.setOnClickListener(click);
        addMineCard(card, 3, 3);
    }

    private void doSwitchLedger(String id) {
        if (store.switchLedger(id)) {
            if (store.aggregateMode) store.setAggregateMode(false);
            resetLedgerViewState();
            hideKeyboard();
            showRootTab(0, true);
            Toast.makeText(this, "已切换到「" + store.docName + "」", Toast.LENGTH_SHORT).show();
        }
    }

    private void renameLedgerDialog(final AppStore.Ledger l) {
        Ui.showInputDialog(this, "重命名账本", "修改账本名称，不会改变账本数据。", l.docName, "账本名称",
                InputType.TYPE_CLASS_TEXT, "保存", new Ui.OnInput() {
                    @Override public void onInput(String text, android.app.Dialog dialog) {
                        if (store.renameLedger(l.id, text)) {
                            refreshAll();
                            Toast.makeText(MainActivity.this, "账本已重命名", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void confirmDeleteLedger(final AppStore.Ledger l) {
        Ui.showAlert(this, "删除账本？", "将删除「" + l.docName + "」及其中的明细、确认状态与绑定照片，且不能恢复。\n回礼账本独立保存，不受影响。" + (store.ledgers.size() <= 1 ? "\n这是最后一个账本，删除后将回到「还没有账本」状态。" : ""), "删除", "取消",
                new Ui.OnAction() {
                    @Override public void run() {
                        boolean wasActive = l.id.equals(store.activeId);
                        if (store.deleteLedger(l.id)) {
                            if (wasActive) resetLedgerViewState();
                            refreshAll();
                            Toast.makeText(MainActivity.this, "账本已删除", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    // ======================= Actions / dialogs =======================

    private void openAggregateDetail(String name) {
        Intent it = new Intent(this, DetailActivity.class);
        it.putExtra("aggregate", true);
        it.putExtra("personName", name);
        startActivity(it);
    }

    private void openDetail(String id) {
        Intent it = new Intent(this, DetailActivity.class);
        it.putExtra("detailId", id);
        it.putExtra("ledgerId", store.activeId);
        it.putExtra("editMode", editMode);
        startActivity(it);
    }

    private void openPagePhoto(String page, String photo) {
        Intent it = new Intent(this, PhotoViewerActivity.class);
        it.putExtra("ledgerId", store.activeId);
        it.putExtra("page", page);
        it.putExtra("photo", photo);
        boolean user = "user".equals(photo);
        it.putExtra("title", LedgerData.normalizePage(page).toUpperCase(Locale.ROOT) + (user ? " · 本页照片" : " · 照片 " + photo));
        startActivity(it);
    }

    private void renameDoc() {
        if (store.aggregateMode) {
            Toast.makeText(this, "合计账本模式汇总全部账本；请关闭合计账本后再重命名单个账本", Toast.LENGTH_SHORT).show();
            return;
        }
        Ui.showInputDialog(this, "重命名账本", "显示在首页，并写入导出 xlsx 的说明信息。", store.docName, "账本名称",
                InputType.TYPE_CLASS_TEXT, "保存", new Ui.OnInput() {
                    @Override public void onInput(String text, android.app.Dialog dialog) {
                        store.setDocName(text);
                        refreshAll();
                        Toast.makeText(MainActivity.this, "账本已重命名", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void editDetail(final LedgerData.Detail d) {
        String issue = d.pendingIssue != null && !d.pendingIssue.trim().isEmpty() ? d.pendingIssue
                : (d.uncertain == null ? "" : d.uncertain);
        Ui.showDetailEditDialog(this, d.name, d.amount, d.note, issue, new Ui.OnDetailEdit() {
            @Override public void onSave(String name, Double amount, String note, String issue) {
                if (store.updateDetail(d.id, name, amount, note, issue)) {
                    refreshAll();
                    Toast.makeText(MainActivity.this, "已保存：" + name, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this, "保存失败：请检查姓名或金额", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void statusSheet(final LedgerData.Detail d) {
        boolean conf = store.isConfirmed(d.id);
        String issue = d.pendingIssue == null ? "" : d.pendingIssue;
        String sub = d.page + " · 第" + d.col + "列" + (issue.isEmpty() ? "" : " · " + issue);
        Ui.showActionSheet(this, d.name, sub, new String[]{"已确认（白色）", "待确认（黄色）", "查看此人详情"}, conf ? 0 : 1, -1,
                new Ui.OnSheetSelect() {
                    @Override public void onSelect(int index) {
                        if (index == 2) { openDetail(d.id); return; }
                        store.setConfirmed(d.id, index == 0);
                        refreshAll();
                    }
                });
    }

    private void statusSheetPage(final LedgerData.PendingItem p) {
        boolean conf = store.isConfirmed(p.id);
        Ui.showActionSheet(this, "整页核对 · " + p.page.toUpperCase(Locale.ROOT), p.issue, new String[]{"已确认（白色）", "待确认（黄色）", "查看本页照片"}, conf ? 0 : 1, -1,
                new Ui.OnSheetSelect() {
                    @Override public void onSelect(int index) {
                        if (index == 2) { openPagePhoto(p.page, p.photo); return; }
                        store.setConfirmed(p.id, index == 0);
                        refreshAll();
                    }
                });
    }

    private void moreSheet() {
        if (!store.hasLedger()) {
            Ui.showActionSheet(this, "人亲礼簿", "还没有账本 · 请先导入或到「我的」创建", new String[]{"导入本地表格（xlsx）", "图片识别导入", "关于人亲礼簿"}, -1, -1, new Ui.OnSheetSelect() {
                @Override public void onSelect(int index) {
                    if (index == 0) openImport();
                    else if (index == 1) startImageImportFlow();
                    else if (index == 2) about();
                }
            });
            return;
        }
        String[] opts = {"从本地表格导入新账本（xlsx）", "图片识别导入（逐页录入，绑定 P1、P2…）", "批量绑定照片（多选 / ZIP，按 pXX 自动绑定）", "重命名账本", "导出 xlsx 文件", "分享 xlsx 文件", "恢复确认…", "关于人亲礼簿"};
        Ui.showActionSheet(this, "人亲礼簿", "账本：" + store.docName, opts, -1, 6, new Ui.OnSheetSelect() {
            @Override public void onSelect(int index) {
                switch (index) {
                    case 0: openImport(); break;
                    case 1: startImageImportFlow(); break;
                    case 2: startBatchBindFlow(); break;
                    case 3: renameDoc(); break;
                    case 4: openExport(); break;
                    case 5: shareExport(); break;
                    case 6: chooseRestoreConfirmation(); break;
                    case 7: about(); break;
                }
            }
        });
    }

    private static int pageItemCount(AppStore.Ledger l) {
        int pages = 0;
        if (l != null && l.data != null) {
            for (LedgerData.PendingItem p : l.data.pending) if ("page".equals(p.type)) pages++;
        }
        return pages;
    }

    /** 一键确认：当前账本全部明细与整页项置为已确认，只改核验状态。 */
    private void confirmOneClickCurrent() {
        final AppStore.Ledger l = store.getActiveLedger();
        if (l == null || l.data == null) return;
        final String id = l.id;
        final int details = l.data.details.size();
        final int pages = pageItemCount(l);
        Ui.showAlert(this, "一键确认当前账本？",
                "将「" + l.docName + "」的 " + details + " 条明细与 " + pages + " 条整页项全部标记为已确认（白色）。\n\n仅修改确认状态，不会改动回礼记录、金额、姓名、备注等任何其他数据。",
                "一键确认", "取消", new Ui.OnAction() {
                    @Override public void run() {
                        int n = store.confirmAll(id);
                        refreshAll();
                        Toast.makeText(MainActivity.this, "已一键确认 " + n + " 项（仅修改确认状态）", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** 恢复确认：多账本时先选择账本，再将所选账本全部重置为待确认，只改核验状态。 */
    private void chooseRestoreConfirmation() {
        if (store == null || store.ledgers == null || store.ledgers.isEmpty()) return;
        if (store.ledgers.size() == 1) {
            confirmRestoreLedger(store.ledgers.get(0).id);
            return;
        }
        List<String> names = new ArrayList<>();
        int checked = -1;
        for (int i = 0; i < store.ledgers.size(); i++) {
            AppStore.Ledger l = store.ledgers.get(i);
            names.add(l.docName);
            if (l.id.equals(store.activeId)) checked = i;
        }
        Ui.showLedgerPicker(this, "恢复确认", "选择要恢复确认的账本（全部重置为待确认，仅修改确认状态）", names, checked,
                new Ui.OnSheetSelect() {
                    @Override public void onSelect(int index) {
                        if (index >= 0 && index < store.ledgers.size()) {
                            confirmRestoreLedger(store.ledgers.get(index).id);
                        }
                    }
                });
    }

    private void confirmRestoreLedger(final String ledgerId) {
        final AppStore.Ledger l = store.findLedger(ledgerId);
        if (l == null || l.data == null) return;
        final int details = l.data.details.size();
        final int pages = pageItemCount(l);
        Ui.showAlert(this, "恢复确认「" + l.docName + "」？",
                "将该账本的 " + details + " 条明细与 " + pages + " 条整页项全部恢复为待确认（黄色）。\n\n仅修改确认状态，不会改动回礼记录、金额、姓名、备注、账本名称等任何其他数据。",
                "恢复确认", "取消", new Ui.OnAction() {
                    @Override public void run() {
                        int n = store.resetAllConfirmations(ledgerId);
                        refreshAll();
                        Toast.makeText(MainActivity.this, "已恢复为待确认 " + n + " 项（仅修改确认状态）", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void about() {
        Ui.showAlert(this, "人亲礼簿", "版本 " + BuildConfig.VERSION_NAME
                + "\n\n• 新增「使用合计账本」：在「我的 → 切换账本」下方开启后，「账本 → 礼金账本」汇总显示全部账本的礼金明细，仅按姓氏筛选，无按页码筛选\n• 合计模式点击人名进入详情：按来源账本分别显示礼金、该账本备注、账本名灰色标记、账本原页照片、pXX 与原表第几列\n• 人物详情页底部恢复回礼记录区（普通模式与合计模式均显示）：展示回礼次数、时间、金额，可直接添加；记录写入独立回礼账本，并同步「我的 → 回礼记录」与回礼统计\n• 账本页顶部可切换「礼金账本 / 回礼账本」；回礼账本支持顶部搜索、右侧 A–Z 拼音首字母索引\n• 回礼备注可添加图片（相册 / 截图），仅保存在本机，可点击查看大图、更换或移除\n• 不再内置默认账本：数据需手动导入，首次启动为空，可在「我的」创建账本并自定义名称\n• 导入菜单：账本页右上角「导入」→ 本地表格（xlsx）/ 图片识别 / 批量绑定照片\n• 批量绑定照片：先导入带「账本页码」的 xlsx，再多选 48 张照片或选 ZIP（文件名含 p01、p02… 自动匹配；未含页码按文件名顺序补齐），一次性写入本机并绑定到各页\n• 图片识别：按账本顺序绑定照片（第 1 张 P1、第 2 张 P2…），页内姓名、礼金、备注、原表列号与该页照片绑定；每页录入确认后默认待确认（黄色）\n• 回礼为全局独立总账：不计入、不绑定任何礼金账本，可多次回礼并记录时间与金额\n• 统计明细：礼金按账本查看；回礼可按年份、月份多选（如 6/7/8 月）与年度统计；重点日期（本月 / 上月 / 上上月 / 年度）表格在页面最下方\n• 隐私模式移至「我的」页面最底部，开启后隐藏礼金与回礼的所有合计金额\n• 账本与人物详情页均可编辑姓名、金额、备注；同名搜索、A–Z 滑动索引、按姓氏/页码筛选排序\n• 一键确认 / 恢复确认：仅修改确认状态，不影响其他数据\n• 所有数据与照片仅保存在本机，App 不内置任何照片、不上传网络\n\n图标：记事本 + 圆圈 ¥", "好", null, null);
    }

    // ======================= Import / Export =======================

    private void showImportMenu() {
        Ui.showActionSheet(this, "导入账本", "选择导入方式", new String[]{"本地表格（xlsx）", "图片识别（逐页录入，绑定 P1、P2…）", "批量绑定照片（多选 / ZIP，按 pXX 自动绑定）"}, -1, -1, new Ui.OnSheetSelect() {
            @Override public void onSelect(int index) {
                if (index == 0) openImport();
                else if (index == 1) startImageImportFlow();
                else if (index == 2) startBatchBindFlow();
            }
        });
    }

    /** 图片识别导入：没有账本时先引导创建并命名，再选照片；照片自动绑定到当前账本的下一页码并进入本页数据确认页。 */
    private void startImageImportFlow() {
        if (!store.hasLedger()) {
            createLedgerDialog(new Runnable() {
                @Override public void run() { pickImageForCurrentLedger(); }
            });
        } else {
            pickImageForCurrentLedger();
        }
    }

    private void pickImageForCurrentLedger() {
        if (!store.hasLedger()) return;
        String next = store.nextPageForLedger(store.activeId);
        Ui.showAlert(this, "图片识别 · 将绑定为 " + next.toUpperCase(Locale.ROOT),
                "请选择或拍摄「" + store.docName + "」的第 " + LedgerData.pageNumber(next) + " 张账本页照片。\n\n照片会自动保存并绑定为 " + next.toUpperCase(Locale.ROOT) + "；随后在确认页填写/核对该页的姓名、礼金、备注与原表第几列，保存后本页所有明细都绑定这张照片。\n\n后续照片依次绑定 " + String.format(Locale.ROOT, "p%02d", LedgerData.pageNumber(next) + 1) + "…",
                "选择照片", "取消", new Ui.OnAction() {
                    @Override public void run() { pickImage(); }
                });
    }

    private void pickImage() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("image/*");
        try {
            startActivityForResult(it, REQ_PICK_IMAGE);
        } catch (Exception e) {
            Ui.showAlert(this, "无法打开图片选择器", e.getMessage(), "好", null, null);
        }
    }

    // ======================= 批量绑定照片（多选 / ZIP） =======================

    private static class BindPhotoItem {
        String name;
        Uri uri;
        String zipEntry;
        String page;
        BindPhotoItem(String name) { this.name = name; }
    }

    private void startBatchBindFlow() {
        if (!store.hasLedger()) {
            Ui.showAlert(this, "请先导入本地表格", "批量绑定照片需要先有带「账本页码」（p01、p02…）的 xlsx 明细。\n\n请先在「导入 → 本地表格（xlsx）」导入账本，再回来批量绑定照片。", "好", null, null);
            return;
        }
        Ui.showActionSheet(this, "批量绑定照片", "账本「" + store.docName + "」· 建议先导入带页码的 xlsx，再一次选完全部照片",
                new String[]{"多选照片（按文件名 pXX 自动匹配）", "选择照片 ZIP 包（文件名含 pXX）"}, -1, -1, new Ui.OnSheetSelect() {
                    @Override public void onSelect(int index) {
                        if (index == 0) pickPhotos();
                        else if (index == 1) pickPhotoZip();
                    }
                });
    }

    private void pickPhotos() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("image/*");
        it.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(it, REQ_PICK_PHOTOS);
        } catch (Exception e) {
            Ui.showAlert(this, "无法打开图片选择器", e.getMessage(), "好", null, null);
        }
    }

    private void pickPhotoZip() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        it.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        try {
            startActivityForResult(it, REQ_PICK_PHOTO_ZIP);
        } catch (Exception e) {
            Ui.showAlert(this, "无法打开文件选择器", e.getMessage(), "好", null, null);
        }
    }

    /** Parses p01 / p1 / p01_674.jpg / page-1.jpg / 01.jpg into normalized pXX; returns null when ambiguous. */
    private static String pageFromPhotoName(String name) {
        if (name == null) return null;
        String base = name.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        String low = base.toLowerCase(Locale.ROOT);
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:^|[^a-z0-9])p(?:age)?[_\\-\\s]*0*(\\d{1,3})(?![0-9])")
                .matcher(low);
        if (m.find()) {
            try { return String.format(Locale.ROOT, "p%02d", Integer.parseInt(m.group(1))); } catch (Exception ignored) {}
        }
        java.util.regex.Matcher pure = java.util.regex.Pattern.compile("^\\s*0*(\\d{1,2})\\s*$").matcher(low);
        if (pure.matches()) {
            try { return String.format(Locale.ROOT, "p%02d", Integer.parseInt(pure.group(1))); } catch (Exception ignored) {}
        }
        return null;
    }

    private static boolean isImageName(String name) {
        if (name == null) return false;
        String low = name.toLowerCase(Locale.ROOT);
        return low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".png") || low.endsWith(".webp") || low.endsWith(".bmp");
    }

    /** Assigns pXX to each item: filename pXX wins; conflicts/unparsed names fill the next free page in name order. */
    private static void assignPages(List<BindPhotoItem> items) {
        java.util.Collections.sort(items, new java.util.Comparator<BindPhotoItem>() {
            @Override public int compare(BindPhotoItem a, BindPhotoItem b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        Set<String> used = new LinkedHashSet<>();
        List<BindPhotoItem> rest = new ArrayList<>();
        for (BindPhotoItem it : items) {
            String pg = pageFromPhotoName(it.name);
            if (pg != null && !used.contains(pg)) {
                it.page = pg;
                used.add(pg);
            } else {
                rest.add(it);
            }
        }
        int next = 1;
        for (BindPhotoItem it : rest) {
            while (true) {
                String cand = String.format(Locale.ROOT, "p%02d", next++);
                if (!used.contains(cand)) {
                    it.page = cand;
                    used.add(cand);
                    break;
                }
            }
        }
    }

    private void confirmBatchBind(final String ledgerId, final List<BindPhotoItem> items, final Uri zipUri) {
        if (items.isEmpty()) {
            Ui.showAlert(this, "没有可绑定的照片", "没有找到 JPG / PNG / WEBP 图片。", "好", null, null);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("将把 ").append(items.size()).append(" 张照片写入本机并绑定到账本「").append(store.docName).append("」：\n\n");
        int shown = 0;
        for (BindPhotoItem it : items) {
            if (shown >= 6) break;
            sb.append(it.page.toUpperCase(Locale.ROOT)).append("  ←  ").append(it.name).append("\n");
            shown++;
        }
        if (items.size() > shown) sb.append("…… 其余 ").append(items.size() - shown).append(" 张按同样规则绑定\n");
        sb.append("\n规则：文件名里的 p01、p02… 直接对应账本页码；没有页码或重复的，按文件名顺序补到空闲页码。\n")
          .append("只覆盖本机照片文件并绑定页码，不改姓名、礼金、备注、确认状态；照片只保存在本机，不上传网络。");
        Ui.showAlert(this, "确认批量绑定照片？", sb.toString(), "开始绑定", "取消", new Ui.OnAction() {
            @Override public void run() {
                runBatchBind(ledgerId, items, zipUri);
            }
        });
    }

    private void runBatchBind(final String ledgerId, final List<BindPhotoItem> items, final Uri zipUri) {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setTitle("批量绑定照片");
        pd.setMessage("正在保存并绑定 0 / " + items.size());
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable() {
            @Override public void run() {
                int done = 0, ok = 0;
                final List<String> failed = new ArrayList<>();
                final java.util.Map<String, BindPhotoItem> byEntry = new java.util.HashMap<>();
                if (zipUri != null) for (BindPhotoItem it : items) if (it.zipEntry != null) byEntry.put(it.zipEntry, it);
                final java.util.Set<String> processed = new java.util.HashSet<>();
                java.util.zip.ZipInputStream zis = null;
                try {
                    if (zipUri != null) {
                        InputStream zin = getContentResolver().openInputStream(zipUri);
                        if (zin != null) zis = new java.util.zip.ZipInputStream(zin);
                        java.util.zip.ZipEntry ze;
                        while (zis != null && (ze = zis.getNextEntry()) != null) {
                            BindPhotoItem target = byEntry.get(ze.getName());
                            if (target == null) continue;
                            boolean saved = false;
                            try {
                                byte[] data = PhotoStore.readBytes(zis);
                                saved = PhotoStore.savePagePhotoBytes(MainActivity.this, store, ledgerId, target.page, data);
                                if (saved) store.bindPagePhoto(ledgerId, target.page, "user");
                            } catch (Exception e) { saved = false; }
                            processed.add(ze.getName());
                            done++;
                            if (saved) ok++; else failed.add(target.name);
                            final int d = done, o = ok;
                            runOnUiThread(new Runnable() { @Override public void run() {
                                try { pd.setMessage("正在保存并绑定 " + d + " / " + items.size() + "（成功 " + o + "）"); } catch (Exception ignored) {}
                            }});
                        }
                        for (BindPhotoItem it : items) {
                            if (it.zipEntry != null && !processed.contains(it.zipEntry)) failed.add(it.name);
                        }
                        
                    } else {
                        for (final BindPhotoItem it : items) {
                            boolean saved = false;
                            try {
                                if (it.uri != null) {
                                    saved = PhotoStore.savePagePhoto(MainActivity.this, store, ledgerId, it.page, it.uri);
                                    if (saved) store.bindPagePhoto(ledgerId, it.page, "user");
                                }
                            } catch (Exception e) { saved = false; }
                            done++;
                            if (saved) ok++; else failed.add(it.name);
                            final int d = done, o = ok;
                            runOnUiThread(new Runnable() { @Override public void run() {
                                try { pd.setMessage("正在保存并绑定 " + d + " / " + items.size() + "（成功 " + o + "）"); } catch (Exception ignored) {}
                            }});
                        }
                    }
                } catch (Exception e) {
                    // mark unprocessed as failed below
                    for (BindPhotoItem it : items) {
                        String key = zipUri != null ? it.zipEntry : null;
                        if (zipUri == null) { if (!failed.contains(it.name)) failed.add(it.name); }
                        else if (key != null && !processed.contains(key) && !failed.contains(it.name)) failed.add(it.name);
                    }
                } finally {
                    if (zis != null) try { zis.close(); } catch (Exception ignored) {}
                }
                final int okCount = ok;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try { pd.dismiss(); } catch (Exception ignored) {}
                        resetLedgerViewState();
                        refreshAll();
                        StringBuilder msg = new StringBuilder();
                        msg.append("成功绑定 ").append(okCount).append(" / ").append(items.size()).append(" 张照片。\n");
                        if (!failed.isEmpty()) {
                            msg.append("失败 ").append(failed.size()).append(" 张：");
                            for (int i = 0; i < failed.size() && i < 8; i++) { if (i > 0) msg.append("、"); msg.append(failed.get(i)); }
                            if (failed.size() > 8) msg.append(" 等");
                            msg.append("\n请确认这些文件是 JPG / PNG 图片，或重新选择。");
                        } else {
                            msg.append("现在点开任一人名，详情页就会显示对应 pXX 的本页照片；照片只在本机。");
                        }
                        Ui.showAlert(MainActivity.this, "批量绑定完成", msg.toString(), "好", null, null);
                    }
                });
            }
        }).start();
    }

    private void handlePickedPhotos(Intent data) {
        if (!store.hasLedger()) return;
        List<Uri> uris = new ArrayList<>();
        try {
            if (data.getClipData() != null) {
                android.content.ClipData clip = data.getClipData();
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri u = clip.getItemAt(i).getUri();
                    if (u != null) uris.add(u);
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
        } catch (Exception ignored) {}
        if (uris.isEmpty()) return;
        List<BindPhotoItem> items = new ArrayList<>();
        for (Uri u : uris) {
            BindPhotoItem it = new BindPhotoItem(displayName(u));
            it.uri = u;
            items.add(it);
        }
        assignPages(items);
        confirmBatchBind(store.activeId, items, null);
    }

    private void handlePickedPhotoZip(Uri zipUri) {
        if (!store.hasLedger()) return;
        List<BindPhotoItem> items = new ArrayList<>();
        java.util.zip.ZipInputStream zis = null;
        try {
            InputStream zin = getContentResolver().openInputStream(zipUri);
            if (zin == null) throw new Exception("无法读取 ZIP 文件");
            zis = new java.util.zip.ZipInputStream(zin);
            java.util.zip.ZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
                if (ze.isDirectory()) continue;
                String nm = ze.getName();
                if (!isImageName(nm)) continue;
                int slash = nm.lastIndexOf('/');
                String base = slash >= 0 ? nm.substring(slash + 1) : nm;
                BindPhotoItem it = new BindPhotoItem(base);
                it.zipEntry = nm;
                items.add(it);
            }
        } catch (Exception e) {
            Ui.showAlert(this, "无法读取 ZIP", "请选择包含照片的 .zip 压缩包。\n" + e.getMessage(), "好", null, null);
            return;
        } finally {
            if (zis != null) try { zis.close(); } catch (Exception ignored) {}
        }
        assignPages(items);
        confirmBatchBind(store.activeId, items, zipUri);
    }

    private void openImport() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        it.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-excel", "application/octet-stream"});
        try {
            startActivityForResult(it, REQ_IMPORT);
        } catch (Exception e) {
            Ui.showAlert(this, "无法打开文件选择器", e.getMessage(), "好", null, null);
        }
    }

    private String displayName(Uri uri) {
        String name = null;
        Cursor c = null;
        try {
            ContentResolver cr = getContentResolver();
            c = cr.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Exception ignored) {}
        finally { if (c != null) try { c.close(); } catch (Exception ignored) {} }
        if (name == null) name = uri.getLastPathSegment();
        return name == null ? "导入的账本.xlsx" : name;
    }

    private void openExport() {
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(new Date());
        String base = store.docName == null ? "人亲礼簿" : store.docName.replaceAll("[\\\\/:*?\"<>|]", "_");
        it.putExtra(Intent.EXTRA_TITLE, base + "_" + ts + ".xlsx");
        try {
            startActivityForResult(it, REQ_EXPORT);
        } catch (Exception e) {
            Ui.showAlert(this, "无法打开保存位置", e.getMessage(), "好", null, null);
        }
    }

    private void shareExport() {
        try {
            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "人亲礼簿_导出.xlsx");
            FileOutputStream fos = new FileOutputStream(f);
            try { store.exportXlsx(fos); } finally { fos.close(); }
            Uri uri = Uri.parse("content://com.renqin.libu.files/export/" + Uri.encode(f.getName()));
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "人亲礼簿导出数据");
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "发送 xlsx 文件"));
        } catch (Exception e) {
            Ui.showAlert(this, "分享失败", "可改用「导出 xlsx 文件」保存到下载目录。\n" + e.getMessage(), "好", null, null);
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (returnsPanel != null && returnsPanel.onActivityResult(requestCode, resultCode, data)) return;
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_PICK_PHOTOS) {
            handlePickedPhotos(data);
            return;
        }
        if (requestCode == REQ_PICK_PHOTO_ZIP) {
            if (data.getData() != null) handlePickedPhotoZip(data.getData());
            return;
        }
        if (data.getData() == null) return;
        final Uri uri = data.getData();
        if (requestCode == REQ_PICK_IMAGE) {
            if (!store.hasLedger()) return;
            final String ledgerId = store.activeId;
            final String page = store.nextPageForLedger(ledgerId);
            if (!PhotoStore.savePagePhoto(this, store, ledgerId, page, uri)) {
                Ui.showAlert(this, "照片保存失败", "未能读取所选图片，请重新选择 JPG / PNG 图片。", "好", null, null);
                return;
            }
            store.bindPagePhoto(ledgerId, page, "user");
            resetLedgerViewState();
            refreshAll();
            Intent it = new Intent(this, ImageImportActivity.class);
            it.putExtra("ledgerId", ledgerId);
            it.putExtra("page", page);
            startActivity(it);
        } else if (requestCode == REQ_IMPORT) {
            String name = displayName(uri);
            InputStream in = null;
            try {
                in = getContentResolver().openInputStream(uri);
                if (in == null) throw new Exception("无法读取这个文件");
                final int n = store.importXlsx(in, name);
                resetLedgerViewState();
                showRootTab(0, true);
                Ui.showAlert(this, "导入成功", "已新增账本「" + store.docName + "」\n共 " + n + " 条明细，合计 " + Ui.totalMoney(store.data.totalAmount(), store.privacyMode) + "。\n\n所有明细默认待确认（黄色）；可在「我的」中切换账本。", "好", null, null);
            } catch (Exception e) {
                Ui.showAlert(this, "导入失败", "未能读取这个文件，请确认它是标准 .xlsx 且包含「姓名 / 礼金」表头。\n\n" + e.getMessage(), "好", null, null);
            } finally { if (in != null) try { in.close(); } catch (Exception ignored) {} }
        } else if (requestCode == REQ_EXPORT) {
            try {
                OutputStream out = getContentResolver().openOutputStream(uri, "wt");
                if (out == null) throw new Exception("无法写入所选位置");
                try { store.exportXlsx(out); } finally { out.close(); }
                Ui.showAlert(this, "导出成功", "已保存 xlsx（礼金明细、分页核对、姓氏汇总、待确认清单、说明；回礼请到「回礼账本」单独导出）。\n\n可直接把该文件发给我继续修正。", "分享文件", "完成",
                        new Ui.OnAction() { @Override public void run() { shareExport(); } });
            } catch (Exception e) {
                Ui.showAlert(this, "导出失败", "写入 xlsx 时出错：\n" + e.getMessage(), "好", null, null);
            }
        }
    }
}
