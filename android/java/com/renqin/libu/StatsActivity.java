package com.renqin.libu;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Statistics: gift ledgers (gifts only) and the standalone return-gift ledger with date filters. */
public class StatsActivity extends Activity {
    private AppStore store;
    private int tab = 0;
    private int returnYear;
    private boolean wholeYear = false;
    private final Set<Integer> selectedMonths = new LinkedHashSet<>();
    private LinearLayout content;

    private static class Agg {
        int count;
        double sum;
        void add(ReturnRecord r) {
            count++;
            if (r != null && r.amount != null) sum += r.amount;
        }
        double rounded() { return LedgerData.round2(sum); }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        store = AppStore.get(this);
        tab = getIntent().getIntExtra("tab", 0);
        if (tab != 1) tab = 0;
        Calendar now = Calendar.getInstance();
        returnYear = now.get(Calendar.YEAR);
        selectedMonths.add(now.get(Calendar.MONTH) + 1);
        buildUi();
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(this, 40));
        sv.addView(content);
        setContentView(sv);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹ 返回", 16f, Ui.BLUE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        content.addView(top, Ui.lpMatchWrap());

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 8));
        TextView title = Ui.tv(this, "统计明细", 32f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        head.addView(title);
        TextView sub = Ui.tv(this, "礼金按账本汇总 · 回礼独立账本按日期统计", 13f, Ui.SECONDARY, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        head.addView(sub);
        content.addView(head, Ui.lpMatchWrap());

        LinearLayout segWrap = new LinearLayout(this);
        segWrap.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        Ui.Segmented seg = new Ui.Segmented(this, new String[]{"礼金统计", "回礼统计"}, tab, new Ui.OnSegSelect() {
            @Override public void onSelect(int index) {
                tab = index;
                buildUi();
            }
        });
        segWrap.addView(seg.view, Ui.lpMatchWrap());
        content.addView(segWrap, Ui.lpMatchWrap());

        if (store.privacyMode) {
            LinearLayout banner = new LinearLayout(this);
            banner.setOrientation(LinearLayout.VERTICAL);
            banner.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            banner.setBackground(Ui.roundRect(this, Ui.YELLOW_BG, 12, Ui.YELLOW_BORDER, 0.7f));
            TextView b = Ui.tv(this, "隐私已开启，所有合计/总计金额已隐藏（笔数仍显示）", 12.5f, Ui.YELLOW_TEXT, false);
            banner.addView(b);
            addCard(banner, 0, 8);
        }

        if (tab == 0) buildGiftStats();
        else buildReturnStats();
    }

    // ======================= Gift ledger stats =======================

    private void buildGiftStats() {
        List<AppStore.Ledger> ledgers = store.ledgers;
        double allTotal = 0;
        int allDetails = 0, allConfirmed = 0, allPending = 0;
        for (AppStore.Ledger l : ledgers) {
            if (l == null || l.data == null) continue;
            allTotal += l.data.totalAmount();
            allDetails += l.data.details.size();
            int pending = 0;
            for (LedgerData.Detail d : l.data.details) if (!Boolean.TRUE.equals(l.status.get(d.id))) pending++;
            allPending += pending;
            allConfirmed += (l.data.details.size() - pending);
        }
        allTotal = LedgerData.round2(allTotal);

        LinearLayout totalCard = card();
        totalCard.addView(Ui.tv(this, "全部礼金账本", 12.5f, Ui.SECONDARY, false));
        TextView big = Ui.tv(this, Ui.totalMoney(allTotal, store.privacyMode), 29f, Ui.TEXT, true);
        big.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        totalCard.addView(big);
        totalCard.addView(Ui.tv(this, "共 " + ledgers.size() + " 个账本 · " + allDetails + " 条明细 · 已确认 " + allConfirmed + " · 待确认 " + allPending, 12.5f, Ui.SECONDARY, false));
        addCard(totalCard, 4, 8);

        if (ledgers.isEmpty()) {
            LinearLayout empty = card();
            TextView t1 = Ui.tv(this, "还没有礼金账本", 16f, Ui.TEXT, true);
            t1.setGravity(Gravity.CENTER);
            empty.addView(t1);
            TextView t2 = Ui.tv(this, "可到「我的」手动创建账本，或从「账本」页右上角「导入」本地表格 / 图片识别。", 13f, Ui.SECONDARY, false);
            t2.setGravity(Gravity.CENTER);
            t2.setPadding(0, Ui.dp(this, 8), 0, 0);
            empty.addView(t2);
            addCard(empty, 2, 8);
        } else {
            addSection("按账本查看");
            for (final AppStore.Ledger l : ledgers) {
                if (l == null || l.data == null) continue;
                int total = l.data.details.size();
                int pending = 0;
                for (LedgerData.Detail d : l.data.details) if (!Boolean.TRUE.equals(l.status.get(d.id))) pending++;
                int confirmed = total - pending;
                double sum = l.data.totalAmount();
                LinearLayout c = card();
                LinearLayout r1 = new LinearLayout(this);
                r1.setOrientation(LinearLayout.HORIZONTAL);
                r1.setGravity(Gravity.CENTER_VERTICAL);
                TextView nm = Ui.tv(this, l.docName, 16f, Ui.TEXT, true);
                nm.setSingleLine(true);
                r1.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (l.id.equals(store.activeId)) {
                    TextView pill = Ui.tv(this, "当前", 11f, Ui.GREEN_TEXT, true);
                    pill.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
                    pill.setBackground(Ui.roundRect(this, Ui.GREEN_BG, 12, 0, 0));
                    r1.addView(pill);
                }
                c.addView(r1, Ui.lpMatchWrap());
                TextView meta = Ui.tv(this, total + " 条明细 · 已确认 " + confirmed + " · 待确认 " + pending, 12.5f, Ui.SECONDARY, false);
                meta.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
                c.addView(meta);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.addView(Ui.tv(this, "礼金合计", 12.5f, Ui.SECONDARY, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(Ui.tv(this, Ui.totalMoney(sum, store.privacyMode), 21f, Ui.BRAND, true));
                c.addView(row, Ui.lpMatchWrap());
                if (ledgers.size() > 1 && !store.privacyMode && allTotal > 0) {
                    double pct = sum / allTotal;
                    LinearLayout bar = new LinearLayout(this);
                    bar.setBackground(Ui.roundRect(this, Ui.FIELD_BG, 3, 0, 0));
                    bar.setOrientation(LinearLayout.HORIZONTAL);
                    View fill = new View(this);
                    fill.setBackground(Ui.roundRect(this, Ui.BLUE, 3, 0, 0));
                    bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(this, 6), (float) Math.max(0.001, Math.min(1, pct))));
                    if (pct < 1) bar.addView(new View(this), new LinearLayout.LayoutParams(0, Ui.dp(this, 6), (float) (1 - Math.min(1, pct))));
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
                    blp.topMargin = Ui.dp(this, 10);
                    c.addView(bar, blp);
                    TextView p = Ui.tv(this, String.format(Locale.ROOT, "占全部账本 %.1f%%", pct * 100), 11.5f, Ui.SECONDARY, false);
                    p.setPadding(0, Ui.dp(this, 5), 0, 0);
                    c.addView(p);
                }
                addCard(c, 2, 6);
            }
        }

        TextView note = Ui.tv(this, "回礼保存在独立的「回礼账本」中，不计入以上任何礼金账本；\n查看回礼请切换上方「回礼统计」。", 12f, Ui.TERTIARY, false);
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        note.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        content.addView(note, Ui.lpMatchWrap());
    }

    // ======================= Standalone return stats =======================

    private void buildReturnStats() {
        List<ReturnRecord> all = store.getReturnRecords();

        // --- date selection card ---
        LinearLayout picker = card();
        picker.addView(Ui.tv(this, "选择统计日期", 12.5f, Ui.SECONDARY, false));

        LinearLayout yearRow = new LinearLayout(this);
        yearRow.setOrientation(LinearLayout.HORIZONTAL);
        yearRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams yrp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        yrp.topMargin = Ui.dp(this, 8);
        TextView prev = smallBtn("‹");
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { returnYear--; buildUi(); }
        });
        yearRow.addView(prev, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 36)));
        TextView yearTv = Ui.tv(this, returnYear + " 年 ▾", 18f, Ui.TEXT, true);
        yearTv.setGravity(Gravity.CENTER);
        yearTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickYear(); }
        });
        yearRow.addView(yearTv, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        TextView next = smallBtn("›");
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { returnYear++; buildUi(); }
        });
        yearRow.addView(next, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 36)));
        TextView yearMode = pill(wholeYear ? "年度 ✓" : "年度", wholeYear);
        LinearLayout.LayoutParams ymlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36));
        ymlp.leftMargin = Ui.dp(this, 8);
        yearMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                wholeYear = !wholeYear;
                if (!wholeYear && selectedMonths.isEmpty()) selectedMonths.add(Calendar.getInstance().get(Calendar.MONTH) + 1);
                buildUi();
            }
        });
        yearRow.addView(yearMode, ymlp);
        TextView thisMonth = pill("本月", false);
        LinearLayout.LayoutParams tmlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36));
        tmlp.leftMargin = Ui.dp(this, 6);
        thisMonth.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Calendar now = Calendar.getInstance();
                returnYear = now.get(Calendar.YEAR);
                selectedMonths.clear();
                selectedMonths.add(now.get(Calendar.MONTH) + 1);
                wholeYear = false;
                buildUi();
            }
        });
        yearRow.addView(thisMonth, tmlp);
        picker.addView(yearRow, yrp);

        TextView hint = Ui.tv(this, wholeYear ? "当前按年度统计全部 12 个月；点击月份可改为按所选月份统计（可多选）。"
                : "可多选月份（例如 6、7、8 月）；点击「年度」查看全年。", 12f, Ui.TERTIARY, false);
        hint.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        picker.addView(hint);

        // month chips 4 columns x 3 rows
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int row = 0; row < 3; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                final int m = row * 4 + col + 1;
                boolean sel = !wholeYear && selectedMonths.contains(m);
                TextView chip = Ui.tv(this, m + " 月", 13.5f, sel ? 0xFFFFFFFF : Ui.TEXT, sel);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                chip.setBackground(Ui.ripple(this, Ui.roundRect(this, sel ? Ui.BLUE : Ui.FIELD_BG, 10, 0, 0), 0x22000000));
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        wholeYear = false;
                        if (selectedMonths.contains(m)) selectedMonths.remove(m); else selectedMonths.add(m);
                        buildUi();
                    }
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                line.addView(chip, clp);
            }
            grid.addView(line, Ui.lpMatchWrap());
        }
        picker.addView(grid);
        addCard(picker, 4, 8);

        // --- compute selected aggregate ---
        TreeMap<Integer, Agg> byMonth = new TreeMap<>();
        Agg selected = new Agg();
        Agg undated = new Agg();
        for (ReturnRecord r : all) {
            if (r == null) continue;
            int[] ym = parseYearMonth(r.date);
            if (ym == null) {
                undated.add(r);
                continue;
            }
            if (ym[0] != returnYear) continue;
            Agg ma = byMonth.get(ym[1]);
            if (ma == null) { ma = new Agg(); byMonth.put(ym[1], ma); }
            ma.add(r);
            if (wholeYear || selectedMonths.contains(ym[1])) selected.add(r);
        }

        String rangeText;
        if (wholeYear) {
            rangeText = returnYear + " 年度（1–12 月）";
        } else if (selectedMonths.isEmpty()) {
            rangeText = "未选择月份";
        } else {
            List<Integer> ms = new ArrayList<>(selectedMonths);
            Collections.sort(ms);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ms.size(); i++) { if (i > 0) sb.append("、"); sb.append(ms.get(i)); }
            rangeText = returnYear + " 年 " + sb + " 月";
        }

        LinearLayout sumCard = card();
        sumCard.addView(Ui.tv(this, rangeText + " · 回礼统计", 12.5f, Ui.SECONDARY, false));
        TextView big = Ui.tv(this, Ui.totalMoney(selected.rounded(), store.privacyMode), 29f, Ui.BRAND, true);
        big.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        sumCard.addView(big);
        String scope = wholeYear ? "全年" : ("已选 " + selectedMonths.size() + " 个月");
        sumCard.addView(Ui.tv(this, "共 " + selected.count + " 笔回礼 · " + scope, 12.5f, Ui.SECONDARY, false));
        addCard(sumCard, 2, 8);

        // --- selected month breakdown ---
        addSection("所选月份明细");
        LinearLayout detailCard = card();
        List<Integer> showMonths = new ArrayList<>();
        if (wholeYear) {
            for (Integer m : byMonth.keySet()) if (byMonth.get(m).count > 0) showMonths.add(m);
        } else {
            showMonths.addAll(selectedMonths);
            Collections.sort(showMonths);
        }
        if (showMonths.isEmpty()) {
            TextView empty = Ui.tv(this, "所选范围暂无回礼记录", 13.5f, Ui.SECONDARY, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
            detailCard.addView(empty);
        } else {
            boolean first = true;
            for (Integer m : showMonths) {
                Agg a = byMonth.get(m);
                if (a == null) { a = new Agg(); }
                if (!first) detailCard.addView(hline());
                first = false;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
                LinearLayout left = new LinearLayout(this);
                left.setOrientation(LinearLayout.VERTICAL);
                left.addView(Ui.tv(this, returnYear + " 年 " + m + " 月", 14.5f, Ui.TEXT, true));
                left.addView(Ui.tv(this, a.count + " 笔回礼", 11.5f, Ui.SECONDARY, false));
                row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(Ui.tv(this, Ui.totalMoney(a.rounded(), store.privacyMode), 16.5f, Ui.TEXT, true));
                detailCard.addView(row, Ui.lpMatchWrap());
            }
        }
        addCard(detailCard, 0, 8);

        // undated / invalid dates note (not part of month/year stats)
        if (undated.count > 0) {
            LinearLayout und = card();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(Ui.tv(this, "未填日期 / 日期无效", 14f, Ui.YELLOW_TEXT, true));
            left.addView(Ui.tv(this, undated.count + " 笔 · 不计入月份与年度统计", 11.5f, Ui.SECONDARY, false));
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(this, Ui.totalMoney(undated.rounded(), store.privacyMode), 16f, Ui.TEXT, true));
            und.addView(row, Ui.lpMatchWrap());
            addCard(und, 0, 8);
        }

        // --- key dates table at the very bottom ---
        Calendar now = Calendar.getInstance();
        int cy = now.get(Calendar.YEAR), cm = now.get(Calendar.MONTH) + 1;
        int[] pm1 = shiftMonth(cy, cm, -1);
        int[] prev2 = shiftMonth(cy, cm, -2);
        Agg thisAgg = aggregate(all, cy, cm, false);
        Agg lastAgg = aggregate(all, pm1[0], pm1[1], false);
        Agg last2Agg = aggregate(all, prev2[0], prev2[1], false);
        Agg yearAgg = aggregate(all, cy, 0, true);

        addSection("重点日期");
        LinearLayout g1 = new LinearLayout(this);
        g1.setOrientation(LinearLayout.HORIZONTAL);
        g1.addView(keyCard("本月", cy + " 年 " + cm + " 月", thisAgg), keyLp(true));
        g1.addView(keyCard("上月", pm1[0] + " 年 " + pm1[1] + " 月", lastAgg), keyLp(false));
        addCard(g1, 0, 6);
        LinearLayout g2 = new LinearLayout(this);
        g2.setOrientation(LinearLayout.HORIZONTAL);
        g2.addView(keyCard("上上月", prev2[0] + " 年 " + prev2[1] + " 月", last2Agg), keyLp(true));
        g2.addView(keyCard("年度", cy + " 年累计", yearAgg), keyLp(false));
        addCard(g2, 0, 6);

        TextView tip = Ui.tv(this, "重点日期以今天（" + cy + " 年 " + cm + " 月）为基准；回礼为独立账本，与礼金账本无关。", 12f, Ui.TERTIARY, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(this, 20), Ui.dp(this, 6), Ui.dp(this, 20), Ui.dp(this, 8));
        content.addView(tip, Ui.lpMatchWrap());
    }

    private View keyCard(String label, String period, Agg a) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13), Ui.dp(this, 12));
        c.setBackground(Ui.roundRect(this, Ui.CARD, 14, 0, 0));
        c.addView(Ui.tv(this, label, 13f, Ui.BLUE, true));
        TextView per = Ui.tv(this, period, 11.5f, Ui.SECONDARY, false);
        per.setPadding(0, Ui.dp(this, 3), 0, 0);
        c.addView(per);
        TextView amt = Ui.tv(this, Ui.totalMoney(a.rounded(), store.privacyMode), 21f, Ui.TEXT, true);
        amt.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        c.addView(amt);
        c.addView(Ui.tv(this, a.count + " 笔", 11.5f, Ui.SECONDARY, false));
        return c;
    }

    private LinearLayout.LayoutParams keyLp(boolean left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(left ? Ui.dp(this, 16) : Ui.dp(this, 4), 0, left ? Ui.dp(this, 4) : Ui.dp(this, 16), 0);
        return lp;
    }

    private static Agg aggregate(List<ReturnRecord> list, int year, int month, boolean fullYear) {
        Agg a = new Agg();
        for (ReturnRecord r : list) {
            if (r == null) continue;
            int[] ym = parseYearMonth(r.date);
            if (ym == null || ym[0] != year) continue;
            if (!fullYear && ym[1] != month) continue;
            a.add(r);
        }
        return a;
    }

    private void pickYear() {
        final List<Integer> years = new ArrayList<>();
        years.add(returnYear);
        Calendar now = Calendar.getInstance();
        if (!years.contains(now.get(Calendar.YEAR))) years.add(now.get(Calendar.YEAR));
        for (ReturnRecord r : store.getReturnRecords()) {
            int[] ym = parseYearMonth(r.date);
            if (ym != null && !years.contains(ym[0])) years.add(ym[0]);
        }
        Collections.sort(years, Collections.reverseOrder());
        String[] opts = new String[years.size()];
        int checked = -1;
        for (int i = 0; i < years.size(); i++) {
            opts[i] = years.get(i) + " 年";
            if (years.get(i) == returnYear) checked = i;
        }
        Ui.showActionSheet(this, "选择年份", "年度统计会包含所选年份的全部 12 个月", opts, checked, -1, new Ui.OnSheetSelect() {
            @Override public void onSelect(int index) {
                if (index >= 0 && index < years.size()) {
                    returnYear = years.get(index);
                    buildUi();
                }
            }
        });
    }

    private static int[] parseYearMonth(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (!t.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            f.setLenient(false);
            f.parse(t);
            String[] p = t.split("-");
            int y = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]);
            if (m < 1 || m > 12) return null;
            return new int[]{y, m};
        } catch (Exception e) { return null; }
    }

    private static int[] shiftMonth(int y, int m, int delta) {
        int total = y * 12 + (m - 1) + delta;
        int ny = Math.floorDiv(total, 12);
        int nm = Math.floorMod(total, 12) + 1;
        return new int[]{ny, nm};
    }

    // ======================= small UI helpers =======================

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        c.setBackground(Ui.roundRect(this, Ui.CARD, 16, 0, 0));
        return c;
    }

    private void addCard(View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, topDp), Ui.dp(this, 16), Ui.dp(this, bottomDp));
        content.addView(v, lp);
    }

    private void addSection(String text) {
        TextView t = Ui.tv(this, text, 13f, Ui.SECONDARY, true);
        t.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 4));
        content.addView(t, Ui.lpMatchWrap());
    }

    private View hline() {
        View v = new View(this);
        v.setBackgroundColor(Ui.SEPARATOR);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));
        return v;
    }

    private TextView smallBtn(String label) {
        TextView b = Ui.tv(this, label, 20f, Ui.BLUE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ripple(this, Ui.roundRect(this, Ui.FIELD_BG, 10, 0, 0), 0x20000000));
        return b;
    }

    private TextView pill(String label, boolean selected) {
        TextView p = Ui.tv(this, label, 13f, selected ? 0xFFFFFFFF : Ui.BLUE, true);
        p.setGravity(Gravity.CENTER);
        p.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        p.setBackground(Ui.ripple(this, Ui.roundRect(this, selected ? Ui.BLUE : 0xFFEAF3FF, 10, 0, 0), 0x22007AFF));
        return p;
    }
}