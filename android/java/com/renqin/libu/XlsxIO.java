package com.renqin.libu;

import com.renqin.libu.LedgerData.Detail;
import com.renqin.libu.LedgerData.PageInfo;
import com.renqin.libu.LedgerData.PendingItem;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Minimal OOXML (.xlsx) reader and writer, pure Java (no third-party library).
 * Supports the ledger workbook schema and tolerant custom imports.
 */
public class XlsxIO {

    private static final String STYLES_XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
            + "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.00\"/></numFmts>"
            + "<fonts count=\"3\">"
            + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
            + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
            + "<font><sz val=\"11\"/><color rgb=\"FF555555\"/><name val=\"Calibri\"/></font>"
            + "</fonts>"
            + "<fills count=\"4\">"
            + "<fill><patternFill patternType=\"none\"/></fill>"
            + "<fill><patternFill patternType=\"gray125\"/></fill>"
            + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF2F6FED\"/><bgColor indexed=\"64\"/></patternFill></fill>"
            + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFFFF4D6\"/><bgColor indexed=\"64\"/></patternFill></fill>"
            + "</fills>"
            + "<borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border>"
            + "<border><left style=\"thin\"><color rgb=\"FFD0D0D0\"/></left><right style=\"thin\"><color rgb=\"FFD0D0D0\"/></right><top style=\"thin\"><color rgb=\"FFD0D0D0\"/></top><bottom style=\"thin\"><color rgb=\"FFD0D0D0\"/></bottom><diagonal/></border></borders>"
            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
            + "<cellXfs count=\"8\">"
            + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyFont=\"1\" applyBorder=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
            + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>"
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>"
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\"/>"
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\"/>"
            + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
            + "</cellXfs>"
            + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
            + "</styleSheet>";

    public static class ImportResult {
        public LedgerData data;
        public Map<String, Boolean> status = new HashMap<>();
        /** Legacy 「回礼明细」 rows read from old workbooks; merged into the global return ledger. */
        public List<ReturnRecord> legacyReturns = new ArrayList<>();
    }

    // ======================= READER =======================

    public static ImportResult read(InputStream in) throws Exception {
        Map<String, List<List<String>>> sheets = readWorkbook(in);
        if (sheets.isEmpty()) throw new IOException("这个 xlsx 没有可读取的工作表");

        String detailSheetName = pickSheet(sheets, "礼金明细", new String[]{"明细", "礼金"});
        if (detailSheetName == null) detailSheetName = sheets.keySet().iterator().next();
        List<List<String>> detailRows = sheets.get(detailSheetName);

        HeaderInfo hi = findDetailHeader(detailRows);
        if (hi == null) throw new IOException("未找到「姓名」表头，请确认 xlsx 至少包含姓名与礼金列");
        Map<String, Integer> c = hi.cols;

        LedgerData data = new LedgerData();
        ImportResult result = new ImportResult();
        result.data = data;
        Set<String> usedIds = new HashSet<>();
        Map<String, Integer> autoCol = new HashMap<>();
        Map<String, String> pendingIssueByDetail = new HashMap<>();
        Map<String, Boolean> pendingStatusByKey = new HashMap<>();
        Map<String, PendingItem> pendingItems = new LinkedHashMap<>();
        boolean hasPendingSheet = false;

        // optional pending sheet first (to get issue text by page/col)
        String pendingSheetName = pickSheet(sheets, "待确认清单", new String[]{"待确认", "清单"});
        if (pendingSheetName != null && !pendingSheetName.equals(detailSheetName)) {
            List<List<String>> pr = sheets.get(pendingSheetName);
            HeaderInfo phi = findPendingHeader(pr);
            if (phi != null) {
                hasPendingSheet = true;
                Map<String, Integer> pc = phi.cols;
                for (int r = phi.row + 1; r < pr.size(); r++) {
                    List<String> row = pr.get(r);
                    String typ = cell(row, pc.get("type")).trim();
                    String page = LedgerData.normalizePage(cell(row, pc.get("page")).trim());
                    Integer col = parseIntOrNull(cell(row, pc.get("col")).trim());
                    String name = cell(row, pc.get("name")).trim();
                    if (typ.isEmpty() && name.isEmpty() && page.isEmpty()) continue;
                    if (typ.equals("合计") || name.equals("合计")) continue;
                    boolean isPage = typ.contains("整页") || col == null && (name.isEmpty() || name.equals("—") || name.equals("-"));
                    Double amount = parseAmount(cell(row, pc.get("amount")));
                    String issue = cell(row, pc.get("issue")).trim();
                    String origNote = cell(row, pc.get("origNote")).trim();
                    String photo = cell(row, pc.get("photo")).trim();
                    String reply = cell(row, pc.get("reply")).trim();
                    String statusText = cell(row, pc.get("status")).trim();
                    Boolean st = parseStatus(statusText, reply);
                    PendingItem item = new PendingItem();
                    item.type = isPage ? "page" : "detail";
                    item.page = page;
                    item.col = isPage ? null : col;
                    item.name = isPage ? "" : name;
                    item.amount = isPage ? null : amount;
                    item.issue = issue;
                    item.origNote = origNote;
                    item.photo = photo;
                    if (isPage) {
                        item.id = "page:" + page;
                        if (st != null) pendingStatusByKey.put(item.id, st);
                        pendingItems.put(item.id, item);
                    } else if (col != null) {
                        item.id = "detail:" + page + ":" + col;
                        pendingIssueByDetail.put(page + ":" + col, issue);
                        if (st != null) pendingStatusByKey.put(page + ":" + col, st);
                        pendingItems.put(item.id, item);
                    }
                }
            }
        }

        // details
        Map<String, Boolean> explicitDetailStatus = new HashMap<>();
        for (int r = hi.row + 1; r < detailRows.size(); r++) {
            List<String> row = detailRows.get(r);
            if (isEmptyRow(row)) continue;
            String first = cell(row, 0).trim();
            String name = cell(row, c.get("name")).trim();
            String seqRaw = cell(row, c.get("seq")).trim();
            if (first.contains("合计") || seqRaw.contains("合计") || name.equals("合计")) continue;
            if (name.startsWith("=\"共") || name.startsWith("共 ") && name.endsWith("条")) continue;
            Double amount = parseAmount(cell(row, c.get("amount")));
            if (name.isEmpty() && amount == null) continue;
            if (name.isEmpty()) name = "（未填姓名）";
            String surname = cell(row, c.get("surname")).trim();
            if (surname.isEmpty()) surname = LedgerData.guessSurname(name);
            String pageRaw = cell(row, c.get("page")).trim();
            String page = pageRaw.isEmpty() ? "p01" : LedgerData.normalizePage(pageRaw);
            Integer col = parseIntOrNull(cell(row, c.get("col")).trim());
            if (col == null || col <= 0) {
                int next = autoCol.containsKey(page) ? autoCol.get(page) + 1 : 1;
                col = next; autoCol.put(page, next);
            }
            String id = page + ":" + col;
            while (usedIds.contains(id)) { col = col + 1; id = page + ":" + col; }
            usedIds.add(id);
            Detail d = new Detail();
            d.id = id;
            d.seq = parseIntOrNull(seqRaw) != null ? parseIntOrNull(seqRaw) : data.details.size() + 1;
            d.surname = surname; d.name = name; d.amount = amount;
            d.note = cell(row, c.get("note")).trim();
            d.uncertain = cell(row, c.get("uncertain")).trim();
            d.pendingIssue = pendingIssueByDetail.containsKey(id) ? pendingIssueByDetail.get(id) : d.uncertain;
            d.page = page; d.col = col;
            d.photo = cell(row, c.get("photo")).trim();
            if (d.photo.endsWith(".0")) d.photo = d.photo.substring(0, d.photo.length() - 2);
            data.details.add(d);
            Boolean st = null;
            String statusText = cell(row, c.get("status")).trim();
            if (!statusText.isEmpty()) st = parseStatus(statusText, "");
            if (st == null && pendingStatusByKey.containsKey(id)) st = pendingStatusByKey.get(id);
            if (st != null) explicitDetailStatus.put(id, st);
            // Per-person return columns from old exports are ignored: returns live in the independent return ledger.
        }
        if (data.details.isEmpty()) throw new IOException("没有读取到明细数据，请检查 xlsx 的「礼金明细」或表头是否包含姓名/礼金");

        // optional 「回礼明细」 sheet (multi-entry return gifts written by this App)
        String returnSheetName = pickSheet(sheets, "回礼明细", new String[]{"回礼明细"});
        if (returnSheetName != null && !returnSheetName.equals(detailSheetName)) {
            parseReturnRecordsSheet(sheets.get(returnSheetName), data, result.legacyReturns);
        }

        // pages sheet
        String pagesSheetName = pickSheet(sheets, "分页核对", new String[]{"分页"});
        if (pagesSheetName != null && !pagesSheetName.equals(detailSheetName)) {
            List<List<String>> prs = sheets.get(pagesSheetName);
            HeaderInfo phi = findPageHeader(prs);
            if (phi != null) {
                Map<String, Integer> pc = phi.cols;
                for (int r = phi.row + 1; r < prs.size(); r++) {
                    List<String> row = prs.get(r);
                    String pg = cell(row, pc.get("page")).trim();
                    if (pg.isEmpty() || pg.contains("合计")) continue;
                    PageInfo p = new PageInfo();
                    p.page = LedgerData.normalizePage(pg);
                    p.photo = cell(row, pc.get("photo")).trim();
                    p.manualSubtotal = parseAmount(cell(row, pc.get("manual")));
                    p.footer = cell(row, pc.get("footer")).trim();
                    p.note = cell(row, pc.get("note")).trim();
                    data.pages.add(p);
                }
            }
        }

        // surname pinyin hints (to keep A→Z pinyin sorting after import)
        String surnameSheetName = pickSheet(sheets, "姓氏汇总", new String[]{"姓氏汇总", "姓氏"});
        if (surnameSheetName != null && !surnameSheetName.equals(detailSheetName)) {
            List<List<String>> srs = sheets.get(surnameSheetName);
            for (int r = 0; r < Math.min(6, srs.size()); r++) {
                List<String> row = srs.get(r);
                int sc = -1, pc = -1;
                for (int cc = 0; cc < row.size(); cc++) {
                    String h = normHeader(cell(row, cc));
                    if (h.equals("姓氏")) sc = cc;
                    if (h.equals("拼音")) pc = cc;
                }
                if (sc < 0 || pc < 0) continue;
                for (int rr = r + 1; rr < srs.size(); rr++) {
                    List<String> sr = srs.get(rr);
                    String sn = cell(sr, sc).trim();
                    String py = cell(sr, pc).trim();
                    if (sn.isEmpty() || sn.equals("合计")) continue;
                    if (!py.isEmpty()) data.pinyinHints.put(sn, py);
                }
                break;
            }
        }

        // pending items from pending sheet (or synthesized)
        for (PendingItem it : pendingItems.values()) data.pending.add(it);
        for (Detail d : data.details) {
            if (d.pendingIssue != null && !d.pendingIssue.isEmpty()) {
                String pid = "detail:" + d.page + ":" + d.col;
                if (!pendingItems.containsKey(pid)) {
                    PendingItem p = new PendingItem();
                    p.id = pid; p.type = "detail"; p.page = d.page; p.col = d.col;
                    p.name = d.name; p.amount = d.amount; p.issue = d.pendingIssue;
                    p.origNote = d.note; p.photo = d.photo;
                    data.pending.add(p);
                }
            }
        }

        data.recompute();

        // if no pending sheet, synthesize page-level mismatches after recompute
        if (!hasPendingSheet) {
            boolean added = false;
            for (PageInfo p : data.pages) {
                if (p.manualSubtotal != null && Math.abs(p.diff) >= 0.01) {
                    String pid = "page:" + p.page;
                    boolean exists = false;
                    for (PendingItem it : data.pending) if (pid.equals(it.id)) { exists = true; break; }
                    if (!exists) {
                        PendingItem it = new PendingItem();
                        it.id = pid; it.type = "page"; it.page = p.page; it.photo = p.photo;
                        it.issue = "明细合计与手写小计不一致，差额 " + formatSigned(p.diff);
                        data.pending.add(it); added = true;
                    }
                }
            }
            if (added) data.recompute();
        }

        // default statuses: every detail and page item starts as 待确认 (false)
        // unless the workbook explicitly contains a 核验状态 value (e.g. re-importing an App export).
        for (Detail d : data.details) {
            Boolean st = explicitDetailStatus.get(d.id);
            result.status.put(d.id, st != null && st);
        }
        for (PendingItem it : data.pending) {
            if ("page".equals(it.type)) {
                Boolean st = pendingStatusByKey.get(it.id);
                result.status.put(it.id, st != null && st);
            }
        }
        result.data = data;
        return result;
    }

    private static HeaderInfo findReturnHeader(List<List<String>> rows) {
        for (int r = 0; r < Math.min(8, rows.size()); r++) {
            List<String> row = rows.get(r);
            HeaderInfo info = new HeaderInfo();
            info.row = r;
            for (int c = 0; c < row.size(); c++) {
                String h = normHeader(cell(row, c));
                if (h.isEmpty()) continue;
                if (info.cols.get("no") == null && h.contains("序号")) info.cols.put("no", c);
                else if (info.cols.get("name") == null && h.equals("姓名")) info.cols.put("name", c);
                else if (info.cols.get("page") == null && h.contains("页码")) info.cols.put("page", c);
                else if (info.cols.get("col") == null && h.contains("列")) info.cols.put("col", c);
                else if (info.cols.get("amount") == null && h.contains("回礼") && h.contains("金额")) info.cols.put("amount", c);
                else if (info.cols.get("date") == null && h.contains("回礼") && h.contains("日期")) info.cols.put("date", c);
            }
            if (info.cols.containsKey("amount") && info.cols.containsKey("date")
                    && (info.cols.containsKey("name") || info.cols.containsKey("page"))) return info;
        }
        return null;
    }

    private static void parseReturnRecordsSheet(List<List<String>> rows, LedgerData data, List<ReturnRecord> out) {
        HeaderInfo hi = findReturnHeader(rows);
        if (hi == null) return;
        Map<String, Integer> c = hi.cols;
        for (int r = hi.row + 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (isEmptyRow(row)) continue;
            String first = cell(row, 0).trim();
            String name = c.containsKey("name") ? cell(row, c.get("name")).trim() : "";
            if (first.contains("合计") || name.equals("合计")) continue;
            String page = c.containsKey("page") ? LedgerData.normalizePage(cell(row, c.get("page")).trim()) : "";
            Integer col = c.containsKey("col") ? parseIntOrNull(cell(row, c.get("col")).trim()) : null;
            if (name.isEmpty() && !page.isEmpty() && col != null) {
                Detail d = data.findDetailByPageCol(page, col);
                if (d != null) name = d.name;
            }
            Double amount = parseAmount(cell(row, c.get("amount")));
            String date = cell(row, c.get("date")).trim();
            if (amount == null && date.isEmpty()) continue;
            out.add(new ReturnRecord("", name, amount, date, ""));
        }
    }

    private static String pickSheet(Map<String, List<List<String>>> sheets, String exact, String[] keywords) {
        if (sheets.containsKey(exact)) return exact;
        for (String name : sheets.keySet()) {
            for (String k : keywords) if (name.contains(k)) return name;
        }
        return null;
    }

    private static class HeaderInfo { int row; Map<String, Integer> cols = new HashMap<>(); }

    private static HeaderInfo findDetailHeader(List<List<String>> rows) {
        for (int r = 0; r < Math.min(10, rows.size()); r++) {
            List<String> row = rows.get(r);
            int nameCol = -1;
            for (int c = 0; c < row.size(); c++) {
                String h = normHeader(cell(row, c));
                if (h.equals("姓名") || h.equals("名字") || h.equals("名称")) { nameCol = c; break; }
            }
            if (nameCol < 0) continue;
            HeaderInfo info = new HeaderInfo(); info.row = r;
            for (int c = 0; c < row.size(); c++) {
                String h = normHeader(cell(row, c));
                if (h.isEmpty()) continue;
                if (info.cols.get("name") == null && (h.equals("姓名") || h.equals("名字") || h.equals("名称"))) info.cols.put("name", c);
                else if (info.cols.get("surname") == null && (h.contains("姓氏") || h.equals("姓"))) info.cols.put("surname", c);
                else if (info.cols.get("seq") == null && h.contains("序号")) info.cols.put("seq", c);
                else if (info.cols.get("returnAmount") == null && h.contains("回礼") && (h.contains("金额") || h.contains("元"))) info.cols.put("returnAmount", c);
                else if (info.cols.get("returnDate") == null && h.contains("回礼") && h.contains("日期")) info.cols.put("returnDate", c);
                else if (info.cols.get("amount") == null && !h.contains("回礼") && (h.contains("礼金") || h.contains("金额"))) info.cols.put("amount", c);
                else if (info.cols.get("uncertain") == null && h.contains("待确认")) info.cols.put("uncertain", c);
                else if (info.cols.get("status") == null && h.contains("核验状态")) info.cols.put("status", c);
                else if (info.cols.get("note") == null && (h.equals("备注") || h.startsWith("备注"))) info.cols.put("note", c);
                else if (info.cols.get("page") == null && h.contains("页码")) info.cols.put("page", c);
                else if (info.cols.get("col") == null && (h.contains("原表列") || h.equals("列") || h.contains("栏位"))) info.cols.put("col", c);
                else if (info.cols.get("photo") == null && h.contains("照片")) info.cols.put("photo", c);
            }
            if (!info.cols.containsKey("amount")) {
                // fallback: first numeric-ish column after name
                for (int c = nameCol + 1; c < row.size(); c++) {
                    String h = normHeader(cell(row, c));
                    if (!h.contains("页码") && !h.contains("列") && !h.contains("照片") && !h.contains("回礼")) { info.cols.put("amount", c); break; }
                }
            }
            return info;
        }
        return null;
    }

    private static HeaderInfo findPendingHeader(List<List<String>> rows) {
        for (int r = 0; r < Math.min(8, rows.size()); r++) {
            List<String> row = rows.get(r);
            boolean hasType = false, hasIssue = false;
            for (String s : row) {
                String h = normHeader(s);
                if (h.equals("类型")) hasType = true;
                if (h.contains("待确认内容") || h.contains("请核对")) hasIssue = true;
            }
            if (!hasType || !hasIssue) continue;
            HeaderInfo info = new HeaderInfo(); info.row = r;
            for (int c = 0; c < row.size(); c++) {
                String h = normHeader(cell(row, c));
                if (h.equals("类型")) info.cols.put("type", c);
                else if (h.contains("页码")) info.cols.put("page", c);
                else if (h.equals("列") || h.contains("原表列")) info.cols.put("col", c);
                else if (h.equals("姓名") || h.contains("姓名")) info.cols.put("name", c);
                else if (h.contains("礼金")) info.cols.put("amount", c);
                else if (h.contains("待确认内容") || h.contains("请核对")) info.cols.put("issue", c);
                else if (h.contains("原备注")) info.cols.put("origNote", c);
                else if (h.contains("照片")) info.cols.put("photo", c);
                else if (h.contains("确认回复") || h.equals("回复")) info.cols.put("reply", c);
                else if (h.contains("核验状态")) info.cols.put("status", c);
            }
            return info;
        }
        return null;
    }

    private static HeaderInfo findPageHeader(List<List<String>> rows) {
        for (int r = 0; r < Math.min(8, rows.size()); r++) {
            List<String> row = rows.get(r);
            boolean hasPage = false;
            for (String s : row) if (normHeader(s).equals("页码")) hasPage = true;
            if (!hasPage) continue;
            HeaderInfo info = new HeaderInfo(); info.row = r;
            for (int c = 0; c < row.size(); c++) {
                String h = normHeader(cell(row, c));
                if (h.equals("页码")) info.cols.put("page", c);
                else if (h.contains("照片")) info.cols.put("photo", c);
                else if (h.contains("手写") && (h.contains("小计") || h.contains("页小计"))) info.cols.put("manual", c);
                else if (h.equals("手写页小计")) info.cols.put("manual", c);
                else if (h.contains("页脚") || h.contains("原文")) info.cols.put("footer", c);
                else if (h.equals("页备注") || h.contains("页备注")) info.cols.put("note", c);
            }
            return info;
        }
        return null;
    }

    private static String normHeader(String s) {
        if (s == null) return "";
        return s.replace("\n", "").replace("\r", "").replace(" ", "").replace("（", "(").replace("）", ")").trim();
    }

    private static Boolean parseStatus(String statusText, String reply) {
        String st = statusText == null ? "" : statusText.trim();
        if (st.contains("已确认") || st.equals("确认") || st.equals("已核验") || st.equals("通过")) return Boolean.TRUE;
        if (st.contains("待核验") || st.contains("未确认") || st.contains("待确认") || st.equals("未核验")) return Boolean.FALSE;
        String rp = reply == null ? "" : reply.trim();
        if (!rp.isEmpty()) {
            if (rp.contains("已确认") || rp.contains("确认无误") || rp.equals("确认") || rp.contains("无误") || rp.equals("对") || rp.equals("正确")) return Boolean.TRUE;
            if (rp.contains("待核验") || rp.contains("未确认") || rp.contains("不对") || rp.contains("错")) return Boolean.FALSE;
        }
        return null;
    }

    private static boolean isEmptyRow(List<String> row) {
        for (String s : row) if (s != null && !s.trim().isEmpty()) return false;
        return true;
    }

    private static String cell(List<String> row, Integer idx) {
        if (row == null || idx == null || idx < 0 || idx >= row.size()) return "";
        String v = row.get(idx);
        return v == null ? "" : v;
    }

    private static Integer parseIntOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        try { return (int) Math.round(Double.parseDouble(t)); } catch (Exception ignored) {}
        Matcher m = Pattern.compile("-?\\d+").matcher(t);
        if (m.find()) { try { return Integer.parseInt(m.group()); } catch (Exception ignored) {} }
        return null;
    }

    private static Double parseAmount(String s) {
        if (s == null) return null;
        String t = s.trim().replace(",", "").replace("，", "").replace("¥", "").replace("￥", "").replace("元", "").replace(" ", "");
        if (t.isEmpty() || t.equals("-") || t.equals("—") || t.equals("□")) return null;
        try { return Double.parseDouble(t); } catch (Exception ignored) {}
        Matcher m = Pattern.compile("-?\\d+(\\.\\d+)?").matcher(t);
        if (m.find()) { try { return Double.parseDouble(m.group()); } catch (Exception ignored) {} }
        return null;
    }

    private static Map<String, List<List<String>>> readWorkbook(InputStream in) throws Exception {
        Map<String, byte[]> entries = new HashMap<>();
        ZipInputStream zis = new ZipInputStream(in);
        byte[] buf = new byte[8192];
        ZipEntry ze;
        while ((ze = zis.getNextEntry()) != null) {
            if (ze.isDirectory()) continue;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            int n;
            while ((n = zis.read(buf)) > 0) bos.write(buf, 0, n);
            entries.put(ze.getName().replace('\\', '/'), bos.toByteArray());
        }
        zis.close();
        Map<String, List<List<String>>> result = new LinkedHashMap<>();

        byte[] wbBytes = entries.get("xl/workbook.xml");
        if (wbBytes == null) throw new IOException("不是有效的 xlsx 文件（缺少 xl/workbook.xml）");
        Document wbDoc = parseXml(wbBytes);
        Map<String, String> rels = new HashMap<>();
        byte[] relBytes = entries.get("xl/_rels/workbook.xml.rels");
        if (relBytes != null) {
            Document rd = parseXml(relBytes);
            NodeList rl = rd.getElementsByTagNameNS("*", "Relationship");
            for (int i = 0; i < rl.getLength(); i++) {
                Element e = (Element) rl.item(i);
                rels.put(e.getAttribute("Id"), e.getAttribute("Target"));
            }
        }
        List<String> shared = new ArrayList<>();
        byte[] ssBytes = entries.get("xl/sharedStrings.xml");
        if (ssBytes != null) {
            Document sd = parseXml(ssBytes);
            NodeList sis = sd.getElementsByTagNameNS("*", "si");
            for (int i = 0; i < sis.getLength(); i++) shared.add(collectText((Element) sis.item(i)));
        }

        NodeList sheets = wbDoc.getElementsByTagNameNS("*", "sheet");
        for (int i = 0; i < sheets.getLength(); i++) {
            Element se = (Element) sheets.item(i);
            String name = se.getAttribute("name");
            String rid = "";
            for (int a = 0; a < se.getAttributes().getLength(); a++) {
                Node at = se.getAttributes().item(a);
                if ("id".equals(at.getLocalName())) { rid = at.getNodeValue(); break; }
            }
            String target = rels.get(rid);
            if (target == null) target = "worksheets/sheet" + (i + 1) + ".xml";
            String path = normalizeZipPath("xl/" + target, entries);
            byte[] sheetBytes = entries.get(path);
            if (sheetBytes == null) continue;
            result.put(name, parseSheet(sheetBytes, shared));
        }
        return result;
    }

    private static String normalizeZipPath(String raw, Map<String, byte[]> entries) {
        String p = raw.replace('\\', '/');
        if (p.startsWith("/")) p = p.substring(1);
        if (entries.containsKey(p)) return p;
        // resolve xl/ + ../worksheets
        try {
            java.net.URI base = new java.net.URI("http://x/xl/");
            String resolved = base.resolve(p.startsWith("xl/") ? p.substring(3) : p).getPath();
            resolved = resolved.substring(1);
            if (entries.containsKey(resolved)) return resolved;
        } catch (Exception ignored) {}
        return p;
    }

    private static Document parseXml(byte[] bytes) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setExpandEntityReferences(false);
        try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception ignored) {}
        DocumentBuilder b = f.newDocumentBuilder();
        return b.parse(new ByteArrayInputStream(bytes));
    }

    private static String collectText(Element el) {
        StringBuilder sb = new StringBuilder();
        NodeList ts = el.getElementsByTagNameNS("*", "t");
        for (int i = 0; i < ts.getLength(); i++) sb.append(ts.item(i).getTextContent());
        return sb.toString();
    }

    private static List<List<String>> parseSheet(byte[] bytes, List<String> shared) throws Exception {
        Document doc = parseXml(bytes);
        List<List<String>> rows = new ArrayList<>();
        NodeList rowNodes = doc.getElementsByTagNameNS("*", "row");
        for (int i = 0; i < rowNodes.getLength(); i++) {
            Element rowEl = (Element) rowNodes.item(i);
            int rowNum = parseIntOrNull(rowEl.getAttribute("r")) != null ? parseIntOrNull(rowEl.getAttribute("r")) : rows.size() + 1;
            while (rows.size() < rowNum) rows.add(new ArrayList<String>());
            List<String> row = rows.get(rowNum - 1);
            NodeList cells = rowEl.getElementsByTagNameNS("*", "c");
            for (int j = 0; j < cells.getLength(); j++) {
                Element ce = (Element) cells.item(j);
                String ref = ce.getAttribute("r");
                int col = colIndexFromRef(ref);
                if (col < 0) col = row.size();
                String t = ce.getAttribute("t");
                String val = "";
                if ("inlineStr".equals(t)) {
                    NodeList is = ce.getElementsByTagNameNS("*", "is");
                    if (is.getLength() > 0) val = collectText((Element) is.item(0));
                } else {
                    NodeList vs = ce.getElementsByTagNameNS("*", "v");
                    if (vs.getLength() > 0) val = vs.item(0).getTextContent();
                    if ("s".equals(t)) {
                        Integer idx = parseIntOrNull(val);
                        if (idx != null && idx >= 0 && idx < shared.size()) val = shared.get(idx);
                    }
                }
                while (row.size() <= col) row.add("");
                row.set(col, val == null ? "" : val);
            }
        }
        return rows;
    }

    private static int colIndexFromRef(String ref) {
        if (ref == null) return -1;
        int col = 0, count = 0;
        for (int i = 0; i < ref.length(); i++) {
            char ch = ref.charAt(i);
            if (ch >= 'A' && ch <= 'Z') { col = col * 26 + (ch - 'A' + 1); count++; }
            else if (ch >= 'a' && ch <= 'z') { col = col * 26 + (ch - 'a' + 1); count++; }
            else break;
        }
        return count == 0 ? -1 : col - 1;
    }

    // ======================= WRITER =======================

    private static class SheetOut { String name; String xml; SheetOut(String n, String x) { name = n; xml = x; } }

    public static void write(LedgerData data, String docName, Map<String, Boolean> status, OutputStream out) throws Exception {
        List<SheetOut> sheets = new ArrayList<>();
        sheets.add(new SheetOut("礼金明细", buildDetailsSheet(data, status)));
        sheets.add(new SheetOut("分页核对", buildPagesSheet(data)));
        sheets.add(new SheetOut("姓氏汇总", buildSurnamesSheet(data)));
        sheets.add(new SheetOut("待确认清单", buildPendingSheet(data, status)));
        sheets.add(new SheetOut("说明", buildInfoSheet(data, docName)));
        writeWorkbook(sheets, out);
    }

    /** Writes the standalone return-gift ledger (not tied to any gift ledger). */
    public static void writeReturns(List<ReturnRecord> returns, OutputStream out) throws Exception {
        List<SheetOut> sheets = new ArrayList<>();
        sheets.add(new SheetOut("回礼明细", buildReturnsSheet(returns)));
        sheets.add(new SheetOut("说明", buildReturnsInfoSheet(returns)));
        writeWorkbook(sheets, out);
    }

    private static void writeWorkbook(List<SheetOut> sheets, OutputStream out) throws Exception {
        ZipOutputStream zos = new ZipOutputStream(out);
        putEntry(zos, "[Content_Types].xml", contentTypesXml(sheets.size()));
        putEntry(zos, "_rels/.rels", rootRelsXml());
        putEntry(zos, "xl/workbook.xml", workbookXml(sheets));
        putEntry(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size()));
        putEntry(zos, "xl/styles.xml", STYLES_XML);
        for (int i = 0; i < sheets.size(); i++) {
            putEntry(zos, "xl/worksheets/sheet" + (i + 1) + ".xml", sheets.get(i).xml);
        }
        zos.finish();
        zos.flush();
    }

    private static void putEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String contentTypesXml(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
          .append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
          .append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
          .append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
          .append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= sheetCount; i++)
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i).append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        sb.append("</Types>");
        return sb.toString();
    }

    private static String rootRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private static String workbookXml(List<SheetOut> sheets) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
        for (int i = 0; i < sheets.size(); i++) {
            sb.append("<sheet name=\"").append(esc(sheets.get(i).name)).append("\" sheetId=\"").append(i + 1).append("\" r:id=\"rId").append(i + 1).append("\"/>");
        }
        sb.append("</sheets></workbook>");
        return sb.toString();
    }

    private static String workbookRelsXml(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("<Relationship Id=\"rId").append(i).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet").append(i).append(".xml\"/>");
        }
        sb.append("<Relationship Id=\"rId").append(sheetCount + 1).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>");
        sb.append("</Relationships>");
        return sb.toString();
    }

    private static String buildDetailsSheet(LedgerData data, Map<String, Boolean> status) {
        StringBuilder sb = sheetStart(new int[]{5, 6, 12, 13, 28, 26, 14, 9, 8, 12, 10});
        String[] headers = {"序号", "姓氏", "姓名", "礼金(元)", "备注", "待确认（疑字/涂改）", "校验", "账本页码", "原表列", "照片编号", "核验状态"};
        rowTitle(sb, 1, "人亲礼簿 · 礼金明细（共 " + data.details.size() + " 条，App 导出）", 11);
        rowHeader(sb, 2, headers);
        List<LedgerData.Detail> sorted = data.sortedBySurname();
        double total = 0;
        int pendingCnt = 0;
        int r = 3;
        for (LedgerData.Detail d : sorted) {
            boolean confirmed = status != null && status.containsKey(d.id) && Boolean.TRUE.equals(status.get(d.id));
            if (!confirmed) pendingCnt++;
            sb.append("<row r=\"").append(r).append("\">");
            numCell(sb, "A" + r, d.seq, 7);
            strCell(sb, "B" + r, d.surname, 7);
            strCell(sb, "C" + r, d.name, 3);
            if (d.amount == null) strCell(sb, "D" + r, "", 2);
            else numCell(sb, "D" + r, d.amount, 2);
            if (d.amount != null) total += d.amount;
            strCell(sb, "E" + r, d.note, 3);
            strCell(sb, "F" + r, d.uncertain, 3);
            String okText = d.amount == null ? "⚠ 金额空白" : (!d.uncertain.isEmpty() ? "⚑ 待确认" : (d.note.contains("涂改") ? "⚠ 涂改改写" : "OK"));
            String formula = "IF(D" + r + "=\"\",\"⚠ 金额空白\",IF(F" + r + "<>\"\",\"⚑ 待确认\",IF(ISNUMBER(SEARCH(\"涂改\",E" + r + ")),\"⚠ 涂改改写\",\"OK\")))";
            formulaStrCell(sb, "G" + r, formula, okText, 7);
            strCell(sb, "H" + r, d.page, 7);
            numCell(sb, "I" + r, d.col, 7);
            strCell(sb, "J" + r, d.photo, 7);
            strCell(sb, "K" + r, confirmed ? "已确认" : "待确认", 7);
            sb.append("</row>");
            r++;
        }
        int totalRow = r;
        sb.append("<row r=\"").append(totalRow).append("\">");
        strCell(sb, "A" + totalRow, "合计", 4);
        strCell(sb, "B" + totalRow, "", 4);
        formulaStrCell(sb, "C" + totalRow, "CONCATENATE(\"共 \",COUNTA(C3:C" + (totalRow - 1) + "),\" 条\")", "共 " + sorted.size() + " 条", 4);
        formulaNumCell(sb, "D" + totalRow, "SUM(D3:D" + (totalRow - 1) + ")", total, 5);
        strCell(sb, "E" + totalRow, "待确认 " + pendingCnt + " 条（含已手动标记）", 4);
        for (int c = 6; c <= 11; c++) strCell(sb, colName(c) + totalRow, "", 4);
        sb.append("</row>");
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildPagesSheet(LedgerData data) {
        StringBuilder sb = sheetStart(new int[]{8, 10, 10, 14, 14, 12, 16, 28, 12, 58});
        String[] headers = {"页码", "照片编号", "明细条数", "明细合计(元)", "手写页小计", "差额(明细-手写)", "校验结论", "手写页脚原文", "待确认项数", "页备注"};
        rowTitle(sb, 1, "分页核对 · 明细合计 vs 手写页小计（App 导出）", 10);
        rowHeader(sb, 2, headers);
        int r = 3, sumCount = 0, sumPending = 0;
        double sumTotal = 0, sumManual = 0;
        for (LedgerData.PageInfo p : data.pages) {
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, p.page, 7);
            strCell(sb, "B" + r, p.photo, 7);
            numCell(sb, "C" + r, p.detailCount, 7);
            numCell(sb, "D" + r, p.detailTotal, 2);
            if (p.manualSubtotal == null) strCell(sb, "E" + r, "", 2); else numCell(sb, "E" + r, p.manualSubtotal, 2);
            numCell(sb, "F" + r, p.diff, 2);
            strCell(sb, "G" + r, Math.abs(p.diff) < 0.01 ? "✓ 一致" : "⚠ 差 " + formatSigned(p.diff), 7);
            strCell(sb, "H" + r, p.footer, 3);
            numCell(sb, "I" + r, p.pendingCount, 7);
            strCell(sb, "J" + r, p.note, 3);
            sb.append("</row>");
            sumCount += p.detailCount; sumTotal += p.detailTotal; sumManual += (p.manualSubtotal == null ? 0 : p.manualSubtotal); sumPending += p.pendingCount;
            r++;
        }
        int tr = r;
        sb.append("<row r=\"").append(tr).append("\">");
        strCell(sb, "A" + tr, "合计", 4);
        strCell(sb, "B" + tr, "", 4);
        formulaNumCell(sb, "C" + tr, "SUM(C3:C" + (tr - 1) + ")", sumCount, 4);
        formulaNumCell(sb, "D" + tr, "SUM(D3:D" + (tr - 1) + ")", sumTotal, 5);
        formulaNumCell(sb, "E" + tr, "SUM(E3:E" + (tr - 1) + ")", sumManual, 5);
        formulaNumCell(sb, "F" + tr, "D" + tr + "-E" + tr, sumTotal - sumManual, 5);
        strCell(sb, "G" + tr, Math.abs(sumTotal - sumManual) < 0.01 ? "✓ 全部一致" : "⚠ 共差 " + formatSigned(sumTotal - sumManual), 4);
        strCell(sb, "H" + tr, "", 4);
        formulaNumCell(sb, "I" + tr, "SUM(I3:I" + (tr - 1) + ")", sumPending, 4);
        strCell(sb, "J" + tr, "差额为“明细逐笔相加 − 手写页小计”", 4);
        sb.append("</row>");
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildSurnamesSheet(LedgerData data) {
        StringBuilder sb = sheetStart(new int[]{10, 12, 10, 14, 12, 14});
        String[] headers = {"姓氏", "拼音", "笔数", "礼金小计(元)", "占比", "待确认笔数"};
        rowTitle(sb, 1, "姓氏汇总 · 笔数 / 礼金小计 / 占比", 6);
        rowHeader(sb, 2, headers);
        int r = 3, sumCnt = 0, sumPend = 0; double sumTotal = 0;
        for (LedgerData.SurnameStat s : data.surnames) {
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, s.surname, 7);
            strCell(sb, "B" + r, s.pinyin, 7);
            numCell(sb, "C" + r, s.count, 7);
            numCell(sb, "D" + r, s.total, 2);
            strCell(sb, "E" + r, String.format(Locale.ROOT, "%.2f%%", s.percent * 100), 7);
            numCell(sb, "F" + r, s.pending, 7);
            sb.append("</row>");
            sumCnt += s.count; sumTotal += s.total; sumPend += s.pending; r++;
        }
        int tr = r;
        sb.append("<row r=\"").append(tr).append("\">");
        strCell(sb, "A" + tr, "合计", 4);
        strCell(sb, "B" + tr, "", 4);
        formulaNumCell(sb, "C" + tr, "SUM(C3:C" + (tr - 1) + ")", sumCnt, 4);
        formulaNumCell(sb, "D" + tr, "SUM(D3:D" + (tr - 1) + ")", sumTotal, 5);
        strCell(sb, "E" + tr, "100.00%", 4);
        formulaNumCell(sb, "F" + tr, "SUM(F3:F" + (tr - 1) + ")", sumPend, 4);
        sb.append("</row>");
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildPendingSheet(LedgerData data, Map<String, Boolean> status) {
        StringBuilder sb = sheetStart(new int[]{8, 8, 8, 14, 12, 40, 30, 10, 18, 11});
        String[] headers = {"类型", "页码", "列", "姓名", "礼金(元)", "待确认内容（请核对）", "原备注", "照片编号", "确认回复（请填写）", "核验状态"};
        int pageCount = 0;
        for (LedgerData.PendingItem it : data.pending) if ("page".equals(it.type)) pageCount++;
        int total = data.details.size() + pageCount;
        rowTitle(sb, 1, "待确认清单 · 共 " + total + " 项（全部明细 + 整页核对，App 导出）", 10);
        rowHeader(sb, 2, headers);
        int r = 3;
        for (LedgerData.Detail d : data.sortedByPage()) {
            boolean confirmed = status != null && Boolean.TRUE.equals(status.get(d.id));
            String issue = d.pendingIssue != null && !d.pendingIssue.trim().isEmpty() ? d.pendingIssue
                    : (d.uncertain == null ? "" : d.uncertain);
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, "明细", 7);
            strCell(sb, "B" + r, d.page, 7);
            numCell(sb, "C" + r, d.col, 7);
            strCell(sb, "D" + r, d.name, 7);
            if (d.amount != null) numCell(sb, "E" + r, d.amount, 2); else strCell(sb, "E" + r, "", 2);
            strCell(sb, "F" + r, issue, 3);
            strCell(sb, "G" + r, d.note, 3);
            strCell(sb, "H" + r, d.photo, 7);
            strCell(sb, "I" + r, "", 7);
            strCell(sb, "J" + r, confirmed ? "已确认" : "待确认", 7);
            sb.append("</row>");
            r++;
        }
        for (LedgerData.PendingItem it : data.pending) {
            if (!"page".equals(it.type)) continue;
            boolean confirmed = status != null && Boolean.TRUE.equals(status.get(it.id));
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, "整页", 7);
            strCell(sb, "B" + r, it.page, 7);
            strCell(sb, "C" + r, "—", 7);
            strCell(sb, "D" + r, "—", 7);
            strCell(sb, "E" + r, "", 2);
            strCell(sb, "F" + r, it.issue, 3);
            strCell(sb, "G" + r, it.origNote, 3);
            strCell(sb, "H" + r, it.photo, 7);
            strCell(sb, "I" + r, "", 7);
            strCell(sb, "J" + r, confirmed ? "已确认" : "待确认", 7);
            sb.append("</row>");
            r++;
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildReturnsSheet(List<ReturnRecord> returns) {
        StringBuilder sb = sheetStart(new int[]{8, 14, 14, 14, 10, 30, 16});
        String[] headers = {"序号", "姓名", "回礼金额(元)", "回礼日期", "代登", "备注", "备注图片"};
        int count = returns == null ? 0 : returns.size();
        rowTitle(sb, 1, "人亲礼簿 · 独立回礼账本（共 " + count + " 笔，App 导出；代登不计入回礼合计）", 7);
        rowHeader(sb, 2, headers);
        int r = 3;
        double total = 0, proxyTotal = 0;
        if (returns != null) {
            for (ReturnRecord rec : returns) {
                if (rec == null) continue;
                sb.append("<row r=\"").append(r).append("\">");
                numCell(sb, "A" + r, r - 2, 7);
                strCell(sb, "B" + r, rec.name == null ? "" : rec.name, 3);
                if (rec.amount != null) {
                    numCell(sb, "C" + r, rec.amount, 2);
                    if (rec.proxy) proxyTotal += rec.amount; else total += rec.amount;
                } else strCell(sb, "C" + r, "", 2);
                strCell(sb, "D" + r, rec.date == null ? "" : rec.date, 7);
                strCell(sb, "E" + r, rec.proxy ? "代登" : "", 3);
                strCell(sb, "F" + r, rec.note == null ? "" : rec.note, 3);
                strCell(sb, "G" + r, rec.photo != null && !rec.photo.trim().isEmpty() ? "有（仅存手机）" : "", 3);
                sb.append("</row>");
                r++;
            }
        }
        String range = "E3:E" + (r - 1);
        String amountRange = "C3:C" + (r - 1);
        int tr = r;
        sb.append("<row r=\"").append(tr).append("\">");
        strCell(sb, "A" + tr, "回礼合计（不含代登）", 4);
        strCell(sb, "B" + tr, "", 4);
        if (r > 3) formulaNumCell(sb, "C" + tr, "SUMIF(" + range + ",\"<>代登\"," + amountRange + ")", total, 5);
        else numCell(sb, "C" + tr, 0, 5);
        strCell(sb, "D" + tr, "", 4);
        strCell(sb, "E" + tr, "", 4);
        strCell(sb, "F" + tr, "", 4);
        strCell(sb, "G" + tr, "", 4);
        sb.append("</row>");
        int pr = tr + 1;
        sb.append("<row r=\"").append(pr).append("\">");
        strCell(sb, "A" + pr, "代登合计（不计入回礼合计）", 4);
        strCell(sb, "B" + pr, "", 4);
        if (r > 3) formulaNumCell(sb, "C" + pr, "SUMIF(" + range + ",\"代登\"," + amountRange + ")", proxyTotal, 5);
        else numCell(sb, "C" + pr, 0, 5);
        strCell(sb, "D" + pr, "", 4);
        strCell(sb, "E" + pr, "", 4);
        strCell(sb, "F" + pr, "", 4);
        strCell(sb, "G" + pr, "", 4);
        sb.append("</row>");
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildInfoSheet(LedgerData data, String docName) {
        StringBuilder sb = sheetStart(new int[]{22, 110});
        rowTitle(sb, 1, "说明 · 数据来源与导出信息", 2);
        int r = 2;
        for (LedgerData.InfoRow ir : data.infoRows) {
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, ir.a, 3);
            strCell(sb, "B" + r, ir.b, 3);
            sb.append("</row>"); r++;
        }
        String[][] extra = {
                {"当前账本名称", docName == null ? "" : docName},
                {"礼金与回礼", "礼金明细为本账本的独立数据；回礼保存在 App 的独立「回礼账本」中，不计入任何礼金账本，请从回礼页面单独导出。"},
                {"核验状态说明", "所有明细默认待确认（黄色）；在 App 待确认清单中逐个点击人名并确认后变为已确认（白色），状态随本文件保存。"}
        };
        for (String[] row : extra) {
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, row[0], 3);
            strCell(sb, "B" + r, row[1], 3);
            sb.append("</row>"); r++;
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildReturnsInfoSheet(List<ReturnRecord> returns) {
        StringBuilder sb = sheetStart(new int[]{22, 100});
        rowTitle(sb, 1, "说明 · 独立回礼账本", 2);
        String[][] extra = {
                {"说明", "本表为 App 的独立回礼账本，所有回礼都记录在这里，不属于任何礼金账本。"},
                {"代登记录", "「代登」列标记为代登的记录不计入回礼合计，单独列在代登合计中；统计明细中的回礼总计同样不含代登。"},
                {"备注图片", "备注图片只保存在手机 App 私有目录，不上传网络，也不嵌入导出的 xlsx；「备注图片」列仅标记是否已添加。"},
                {"记录笔数", String.valueOf(returns == null ? 0 : returns.size())}
        };
        int r = 2;
        for (String[] row : extra) {
            sb.append("<row r=\"").append(r).append("\">");
            strCell(sb, "A" + r, row[0], 3);
            strCell(sb, "B" + r, row[1], 3);
            sb.append("</row>"); r++;
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static StringBuilder sheetStart(int[] widths) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
          .append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"2\" topLeftCell=\"A3\" activePane=\"bottomLeft\" state=\"frozen\"/>")
          .append("<selection pane=\"bottomLeft\" activeCell=\"A3\" sqref=\"A3\"/></sheetView></sheetViews>");
        if (widths != null && widths.length > 0) {
            sb.append("<cols>");
            for (int i = 0; i < widths.length; i++)
                sb.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1).append("\" width=\"").append(widths[i]).append("\" customWidth=\"1\"/>");
            sb.append("</cols>");
        }
        sb.append("<sheetData>");
        return sb;
    }

    private static void rowTitle(StringBuilder sb, int r, String text, int span) {
        sb.append("<row r=\"").append(r).append("\">");
        strCell(sb, "A" + r, text, 0);
        sb.append("</row>");
    }

    private static void rowHeader(StringBuilder sb, int r, String[] headers) {
        sb.append("<row r=\"").append(r).append("\" ht=\"24\" customHeight=\"1\">");
        for (int i = 0; i < headers.length; i++) strCell(sb, colName(i + 1) + r, headers[i], 1);
        sb.append("</row>");
    }

    private static String colName(int idx) { // 1-based
        StringBuilder sb = new StringBuilder();
        int n = idx;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    private static void strCell(StringBuilder sb, String ref, String text, int style) {
        sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\" s=\"").append(style).append("\"><is><t xml:space=\"preserve\">")
          .append(esc(text == null ? "" : text)).append("</t></is></c>");
    }

    private static void numCell(StringBuilder sb, String ref, double value, int style) {
        sb.append("<c r=\"").append(ref).append("\" s=\"").append(style).append("\"><v>").append(fmtNum(value)).append("</v></c>");
    }

    private static void formulaNumCell(StringBuilder sb, String ref, String formula, double cached, int style) {
        sb.append("<c r=\"").append(ref).append("\" s=\"").append(style).append("\"><f>").append(esc(formula)).append("</f><v>").append(fmtNum(cached)).append("</v></c>");
    }

    private static void formulaStrCell(StringBuilder sb, String ref, String formula, String cached, int style) {
        sb.append("<c r=\"").append(ref).append("\" t=\"str\" s=\"").append(style).append("\"><f>").append(esc(formula)).append("</f><v>").append(esc(cached)).append("</v></c>");
    }

    private static String fmtNum(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0";
        if (Math.abs(v - Math.rint(v)) < 1e-9) return String.valueOf((long) Math.rint(v));
        String s = String.format(Locale.ROOT, "%.4f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static String formatSigned(double v) {
        String s = fmtNum(Math.abs(v));
        return (v >= 0 ? "+" : "-") + s;
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&') sb.append("&amp;");
            else if (c == '<') sb.append("&lt;");
            else if (c == '>') sb.append("&gt;");
            else if (c == '"') sb.append("&quot;");
            else if (c == '\'') sb.append("&apos;");
            else if (c == '\t' || c == '\n' || c == '\r' || c >= 0x20) sb.append(c);
        }
        return sb.toString();
    }
}
