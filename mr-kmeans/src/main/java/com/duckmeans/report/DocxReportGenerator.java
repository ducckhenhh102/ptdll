package com.duckmeans.report;

import com.duckmeans.eval.MetricsExporter;
import com.google.gson.Gson;
import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.TableRowAlign;
import org.apache.poi.xwpf.usermodel.VerticalAlign;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFldChar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTHpsMeasure;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTJcTable;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPrGeneral;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTShd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSimpleField;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSpacing;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTString;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTabStop;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTabs;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblCellMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTText;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTrPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STJcTable;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STShd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabJc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabTlc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STVerticalJc;

import javax.imageio.ImageIO;
import javax.xml.namespace.QName;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Generates the comprehensive 5-chapter academic Word report
 * ({@code docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx}) using Apache POI.
 *
 * <p>Formatting follows standard Vietnamese university thesis conventions on A4
 * ({@code 11909 x 16834} twips, {@code 1440} twip margins, {@code Times New Roman},
 * Vietnamese number separators {@code .} for thousands and {@code ,} for decimals,
 * native Word OMML equations in Sections 2.3–2.5, numbered citations {@code [1]–[12]},
 * standard OOXML complex TOC fields with {@code TOC1}/{@code TOC2}/{@code TOC3} styles and
 * right-aligned dot-leader tab stops for {@code MỤC LỤC}, {@code DANH MỤC BẢNG BIỂU},
 * and {@code DANH MỤC HÌNH VẼ}, 9 high-DPI diagrams/charts, and real UI screenshots).
 */
public final class DocxReportGenerator {

    private static final String FONT_FAMILY = "Times New Roman";
    private static final String CODE_FONT = "Consolas";
    private static final int PAGE_WIDTH_TWIPS = 11909;
    private static final int PAGE_HEIGHT_TWIPS = 16834;
    private static final int MARGIN_TWIPS = 1440;
    private static final int CONTENT_WIDTH_TWIPS = PAGE_WIDTH_TWIPS - 2 * MARGIN_TWIPS; // 9029
    private static final int HEADER_FOOTER_TWIPS = 720;
    private static final int FIRST_LINE_INDENT = 284; // ~0.5 cm

    private static final int SZ_CHAPTER = 28; // 14pt
    private static final int SZ_H2 = 26;      // 13pt bold
    private static final int SZ_H3 = 26;      // 13pt bold italic
    private static final int SZ_BODY = 26;    // 13pt
    private static final int SZ_CAPTION = 22; // 11pt
    private static final int SZ_TABLE = 20;   // 10pt
    private static final int SZ_CODE = 19;    // 9.5pt

    private static final String HEADER_BG = "1E3A8A";
    private static final String ZEBRA_BG = "F8FAFC";
    private static final String CODE_BG = "F1F5F9";
    private static final String BORDER_HEX = "CBD5E1";

    private static final String STYLE_TOC_HEADING = "TOCHeading";
    private static final String STYLE_TOC1 = "TOC1";
    private static final String STYLE_TOC2 = "TOC2";
    private static final String STYLE_TOC3 = "TOC3";
    private static final String STYLE_TOC4 = "TOC4";
    private static final String STYLE_CAPTION_TABLE = "CaptionTable";
    private static final String STYLE_CAPTION_FIGURE = "CaptionFigure";

    private static final int FULL_ELIGIBLE_THRESHOLD = 335000;
    private static final long FULL_WRITTEN_TAGS = 1035128L;
    private static final long SAMPLE_50K_TAGS = 154379L;

    private static final Gson GSON = new Gson();
    private static final DecimalFormatSymbols VI_SYMBOLS = createViSymbols();

    private DocxReportGenerator() {
    }

    private static DecimalFormatSymbols createViSymbols() {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.ROOT);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        return s;
    }

    private static String fmtInt(long value) {
        DecimalFormat df = new DecimalFormat("#,##0", VI_SYMBOLS);
        return df.format(value);
    }

    private static String fmtDec(double value, int decimals) {
        StringBuilder pat = new StringBuilder("#,##0");
        if (decimals > 0) {
            pat.append('.');
            for (int i = 0; i < decimals; i++) {
                pat.append('0');
            }
        }
        DecimalFormat df = new DecimalFormat(pat.toString(), VI_SYMBOLS);
        return df.format(value);
    }

    private static String fmtSignedDec(double value, int decimals) {
        String formatted = fmtDec(Math.abs(value), decimals);
        return (value >= 0.0 ? "+" : "-") + formatted;
    }

    private static String fmtSci(double value) {
        String raw = String.format(Locale.ROOT, "%.2e", value);
        return raw.replace('.', ',');
    }

    private static String fmtSciPretty(double value) {
        if (value == 0.0) {
            return "0";
        }
        String raw = String.format(Locale.ROOT, "%.2e", value);
        int eIdx = raw.indexOf('e');
        if (eIdx < 0) {
            return raw.replace('.', ',');
        }
        String mantissa = raw.substring(0, eIdx).replace('.', ',');
        int exp = Integer.parseInt(raw.substring(eIdx + 1));
        return mantissa + " × 10" + toSuperscript(exp);
    }

    private static String toSuperscript(int n) {
        String s = Integer.toString(n);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '-': sb.append('⁻'); break;
                case '0': sb.append('⁰'); break;
                case '1': sb.append('¹'); break;
                case '2': sb.append('²'); break;
                case '3': sb.append('³'); break;
                case '4': sb.append('⁴'); break;
                case '5': sb.append('⁵'); break;
                case '6': sb.append('⁶'); break;
                case '7': sb.append('⁷'); break;
                case '8': sb.append('⁸'); break;
                case '9': sb.append('⁹'); break;
                default: sb.append(ch); break;
            }
        }
        return sb.toString();
    }

    /**
     * Builds the complete academic Word report at {@code outDocx} from {@code webDataDir},
     * {@code chartsDir}, and optional {@code screenshotsDir}.
     */
    public static void generate(Path webDataDir,
                                Path chartsDir,
                                Path screenshotsDir,
                                Path outDocx) throws IOException {
        Objects.requireNonNull(webDataDir, "webDataDir must not be null");
        Objects.requireNonNull(chartsDir, "chartsDir must not be null");
        Objects.requireNonNull(outDocx, "outDocx must not be null");

        MetricsExporter.SummaryData summary = readJsonOptional(
                webDataDir.resolve("summary.json"), MetricsExporter.SummaryData.class);
        MetricsExporter.KSweepData kSweep = readJsonOptional(
                webDataDir.resolve("k_sweep.json"), MetricsExporter.KSweepData.class);
        MetricsExporter.ClustersData clusters = readJsonOptional(
                webDataDir.resolve("clusters.json"), MetricsExporter.ClustersData.class);
        MetricsExporter.HeatmapData heatmap = readJsonOptional(
                webDataDir.resolve("heatmap.json"), MetricsExporter.HeatmapData.class);
        MetricsExporter.BenchmarksData benchmarks = readJsonOptional(
                webDataDir.resolve("benchmarks.json"), MetricsExporter.BenchmarksData.class);

        if (outDocx.getParent() != null) {
            Files.createDirectories(outDocx.getParent());
        }

        try (XWPFDocument doc = new XWPFDocument()) {
            configureA4Page(doc);
            registerDocumentStyles(doc);
            configureHeaderAndFooter(doc);
            doc.enforceUpdateFields();

            writeCoverPage(doc, summary);
            writeFrontMatter(doc, summary, kSweep, clusters, benchmarks, screenshotsDir);

            writeChapter1(doc, summary);
            writeChapter2(doc, summary, chartsDir);
            writeChapter3(doc, summary, heatmap, chartsDir);
            writeChapter4(doc, summary, kSweep, clusters, heatmap, benchmarks, chartsDir, screenshotsDir);
            writeChapter5(doc, summary, benchmarks);
            writeReferencesAndAppendix(doc, summary, benchmarks);

            try (OutputStream out = Files.newOutputStream(outDocx)) {
                doc.write(out);
            }
        }
    }

    private static boolean isFullDataset(int sampleSize) {
        return sampleSize >= FULL_ELIGIBLE_THRESHOLD;
    }

    private static String datasetLabelShort(int sampleSize) {
        if (isFullDataset(sampleSize)) {
            return "toàn bộ " + fmtInt(sampleSize) + " câu hỏi hợp lệ";
        }
        return "mẫu chuẩn " + fmtInt(sampleSize) + " câu hỏi";
    }

    private static String headingExp1(int sampleSize) {
        if (isFullDataset(sampleSize)) {
            return "4.2. Thí nghiệm 1 — Khảo sát số cụm K (K-Sweep trên toàn bộ " + fmtInt(sampleSize) + " câu hỏi)";
        }
        return "4.2. Thí nghiệm 1 — Khảo sát số cụm K (K-Sweep trên " + fmtInt(sampleSize) + " câu hỏi)";
    }

    private static String headingExp4(int kSelected) {
        return "4.5. Thí nghiệm 4 — Diễn giải định tính " + kSelected + " cụm chủ đề & Hậu kiểm Tags.csv";
    }

    private static String captionTable43(int sampleSize) {
        if (isFullDataset(sampleSize)) {
            return "Bảng 4.3: Kết quả thực nghiệm khảo sát số cụm K ∈ {8, 10, 12, 15} trên toàn bộ " + fmtInt(sampleSize) + " câu hỏi hợp lệ.";
        }
        return "Bảng 4.3: Kết quả thực nghiệm khảo sát số cụm K ∈ {8, 10, 12, 15} trên tập chuẩn " + fmtInt(sampleSize) + " câu hỏi.";
    }

    private static String captionTable44(int kSelected) {
        return "Bảng 4.4: Đối chiếu bộ đếm Hadoop Counters giữa 3 chế độ Shuffle (basic, combiner, inmapper) tại K* = " + kSelected + ".";
    }

    private static String captionTable47(int kSelected) {
        return "Bảng 4.7: Hồ sơ diễn giải chi tiết " + kSelected + " cụm chủ đề (từ khóa tâm cụm TF-IDF và Top Tags hậu kiểm).";
    }

    private static void configureA4Page(XWPFDocument doc) {
        CTSectPr sectPr = doc.getDocument().getBody().isSetSectPr()
                ? doc.getDocument().getBody().getSectPr()
                : doc.getDocument().getBody().addNewSectPr();
        CTPageSz pgSz = sectPr.isSetPgSz() ? sectPr.getPgSz() : sectPr.addNewPgSz();
        pgSz.setW(BigInteger.valueOf(PAGE_WIDTH_TWIPS));
        pgSz.setH(BigInteger.valueOf(PAGE_HEIGHT_TWIPS));

        CTPageMar pgMar = sectPr.isSetPgMar() ? sectPr.getPgMar() : sectPr.addNewPgMar();
        pgMar.setTop(BigInteger.valueOf(MARGIN_TWIPS));
        pgMar.setBottom(BigInteger.valueOf(MARGIN_TWIPS));
        pgMar.setLeft(BigInteger.valueOf(MARGIN_TWIPS));
        pgMar.setRight(BigInteger.valueOf(MARGIN_TWIPS));
        pgMar.setHeader(BigInteger.valueOf(HEADER_FOOTER_TWIPS));
        pgMar.setFooter(BigInteger.valueOf(HEADER_FOOTER_TWIPS));
    }

    private static void registerDocumentStyles(XWPFDocument doc) {
        XWPFStyles styles = doc.createStyles();
        addParagraphStyle(styles, "Normal", "Normal", -1, SZ_BODY, false, false, "111827");
        addParagraphStyle(styles, "Heading1", "heading 1", 0, SZ_CHAPTER, true, false, "1E3A8A");
        addParagraphStyle(styles, "Heading2", "heading 2", 1, SZ_H2, true, false, "0F172A");
        addParagraphStyle(styles, "Heading3", "heading 3", 2, SZ_H3, true, true, "1E293B");
        addParagraphStyle(styles, STYLE_TOC_HEADING, "TOC Heading", -1, SZ_CHAPTER, true, false, "1E3A8A");
        addParagraphStyle(styles, STYLE_CAPTION_TABLE, STYLE_CAPTION_TABLE, -1, SZ_CAPTION, true, true, "1E293B");
        addParagraphStyle(styles, STYLE_CAPTION_FIGURE, STYLE_CAPTION_FIGURE, -1, SZ_CAPTION, false, true, "334155");

        addTocStyle(styles, STYLE_TOC1, "toc 1", 0, SZ_BODY, true, false, "0F172A", 90, 40, 276);
        addTocStyle(styles, STYLE_TOC2, "toc 2", 320, 24, false, false, "1E293B", 30, 30, 276);
        addTocStyle(styles, STYLE_TOC3, "toc 3", 640, 22, false, true, "334155", 20, 20, 276);
        addTocStyle(styles, STYLE_TOC4, "toc 4", 0, 22, false, false, "1E293B", 16, 16, 252);
    }

    private static void addParagraphStyle(XWPFStyles styles,
                                          String styleId,
                                          String name,
                                          int outlineLevel,
                                          int szHalfPts,
                                          boolean bold,
                                          boolean italic,
                                          String colorHex) {
        CTStyle ctStyle = CTStyle.Factory.newInstance();
        ctStyle.setType(STStyleType.PARAGRAPH);
        ctStyle.setStyleId(styleId);

        CTString styleName = CTString.Factory.newInstance();
        styleName.setVal(name);
        ctStyle.setName(styleName);

        if (outlineLevel >= 0) {
            CTPPrGeneral pPr = ctStyle.addNewPPr();
            CTDecimalNumber lvl = pPr.addNewOutlineLvl();
            lvl.setVal(BigInteger.valueOf(outlineLevel));
        }

        CTRPr rPr = ctStyle.addNewRPr();
        CTFonts fonts = rPr.addNewRFonts();
        fonts.setAscii(FONT_FAMILY);
        fonts.setHAnsi(FONT_FAMILY);
        fonts.setCs(FONT_FAMILY);
        fonts.setEastAsia(FONT_FAMILY);
        rPr.addNewSz().setVal(BigInteger.valueOf(szHalfPts));
        rPr.addNewSzCs().setVal(BigInteger.valueOf(szHalfPts));
        if (bold) {
            rPr.addNewB();
        }
        if (italic) {
            rPr.addNewI();
        }
        rPr.addNewColor().setVal(colorHex);

        styles.addStyle(new XWPFStyle(ctStyle));
    }

    private static void addTocStyle(XWPFStyles styles,
                                    String styleId,
                                    String name,
                                    int leftIndentTwips,
                                    int szHalfPts,
                                    boolean bold,
                                    boolean italic,
                                    String colorHex,
                                    int spacingBefore,
                                    int spacingAfter,
                                    int lineSpacingTwips) {
        CTStyle ctStyle = CTStyle.Factory.newInstance();
        ctStyle.setType(STStyleType.PARAGRAPH);
        ctStyle.setStyleId(styleId);

        CTString styleName = CTString.Factory.newInstance();
        styleName.setVal(name);
        ctStyle.setName(styleName);

        CTPPrGeneral pPr = ctStyle.addNewPPr();
        if (leftIndentTwips > 0) {
            pPr.addNewInd().setLeft(BigInteger.valueOf(leftIndentTwips));
        }
        CTSpacing sp = pPr.addNewSpacing();
        sp.setBefore(BigInteger.valueOf(spacingBefore));
        sp.setAfter(BigInteger.valueOf(spacingAfter));
        sp.setLine(BigInteger.valueOf(lineSpacingTwips));

        CTTabs tabs = pPr.addNewTabs();
        CTTabStop tab = tabs.addNewTab();
        tab.setVal(STTabJc.RIGHT);
        tab.setLeader(STTabTlc.DOT);
        tab.setPos(BigInteger.valueOf(CONTENT_WIDTH_TWIPS));

        CTRPr rPr = ctStyle.addNewRPr();
        CTFonts fonts = rPr.addNewRFonts();
        fonts.setAscii(FONT_FAMILY);
        fonts.setHAnsi(FONT_FAMILY);
        fonts.setCs(FONT_FAMILY);
        fonts.setEastAsia(FONT_FAMILY);
        rPr.addNewSz().setVal(BigInteger.valueOf(szHalfPts));
        rPr.addNewSzCs().setVal(BigInteger.valueOf(szHalfPts));
        if (bold) {
            rPr.addNewB();
        }
        if (italic) {
            rPr.addNewI();
        }
        rPr.addNewColor().setVal(colorHex);

        styles.addStyle(new XWPFStyle(ctStyle));
    }

    private static void configureHeaderAndFooter(XWPFDocument doc) {
        CTSectPr sectPr = doc.getDocument().getBody().getSectPr();
        sectPr.addNewTitlePg();
        XWPFHeaderFooterPolicy policy = new XWPFHeaderFooterPolicy(doc, sectPr);

        XWPFHeader header = policy.createHeader(XWPFHeaderFooterPolicy.DEFAULT);
        XWPFParagraph hp = header.createParagraph();
        hp.setAlignment(ParagraphAlignment.RIGHT);
        XWPFRun hr = hp.createRun();
        applyFont(hr, 18, false, true, "64748B");
        hr.setText("Đồ án Big Data — Phân cụm chủ đề câu hỏi lập trình bằng Hadoop MapReduce Java & Spherical K-Means");

        XWPFFooter footer = policy.createFooter(XWPFHeaderFooterPolicy.DEFAULT);
        XWPFParagraph fp = footer.createParagraph();
        fp.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun fr1 = fp.createRun();
        applyFont(fr1, 20, false, false, "475569");
        fr1.setText("Trang ");
        CTSimpleField pageField = fp.getCTP().addNewFldSimple();
        pageField.setInstr("PAGE");
    }

    // ==================== COVER PAGE ====================

    private static void writeCoverPage(XWPFDocument doc, MetricsExporter.SummaryData summary) {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XWPFTable frame = doc.createTable(1, 1);
        frame.setTableAlignment(TableRowAlign.CENTER);
        CTTbl ctTbl = frame.getCTTbl();
        CTTblPr tblPr = ctTbl.getTblPr() != null ? ctTbl.getTblPr() : ctTbl.addNewTblPr();
        CTTblWidth tblW = tblPr.isSetTblW() ? tblPr.getTblW() : tblPr.addNewTblW();
        tblW.setType(STTblWidth.DXA);
        tblW.setW(BigInteger.valueOf(CONTENT_WIDTH_TWIPS));

        CTTblBorders borders = tblPr.isSetTblBorders() ? tblPr.getTblBorders() : tblPr.addNewTblBorders();
        setCoverBorder(borders.isSetTop() ? borders.getTop() : borders.addNewTop());
        setCoverBorder(borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom());
        setCoverBorder(borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft());
        setCoverBorder(borders.isSetRight() ? borders.getRight() : borders.addNewRight());

        CTTblCellMar cellMar = tblPr.isSetTblCellMar() ? tblPr.getTblCellMar() : tblPr.addNewTblCellMar();
        setMargin(cellMar.isSetTop() ? cellMar.getTop() : cellMar.addNewTop(), 360);
        setMargin(cellMar.isSetBottom() ? cellMar.getBottom() : cellMar.addNewBottom(), 360);
        setMargin(cellMar.isSetLeft() ? cellMar.getLeft() : cellMar.addNewLeft(), 420);
        setMargin(cellMar.isSetRight() ? cellMar.getRight() : cellMar.addNewRight(), 420);

        XWPFTableCell cell = frame.getRow(0).getCell(0);
        styleCellWidthOnly(cell, CONTENT_WIDTH_TWIPS);

        addCellCentered(cell, true, "BỘ GIÁO DỤC VÀ ĐÀO TẠO", 26, true, false, "0F172A", 60);
        addCellCentered(cell, false, "TRƯỜNG ĐẠI HỌC [ĐIỀN TÊN TRƯỜNG]", 26, true, false, "0F172A", 60);
        addCellCentered(cell, false, "KHOA CÔNG NGHỆ THÔNG TIN", 24, true, false, "334155", 160);
        addCellCentered(cell, false, "━━━━━━━━━━━━━━━ ◆ ━━━━━━━━━━━━━━━", 22, false, false, "1E3A8A", 340);

        addCellCentered(cell, false, "BÁO CÁO ĐỒ ÁN MÔN HỌC", 32, true, false, "1E3A8A", 120);
        addCellCentered(cell, false, "PHÂN TÍCH DỮ LIỆU LỚN (BIG DATA)", 30, true, false, "1E3A8A", 340);

        addCellCentered(cell, false, "ĐỀ TÀI:", 24, true, true, "475569", 100);
        addCellCentered(cell, false,
                "ÁP DỤNG MÔ HÌNH MAPREDUCE VÀO\nTHUẬT TOÁN K\u2011MEANS ĐỂ PHÂN CỤM CHỦ ĐỀ\nCÁC CÂU HỎI LẬP TRÌNH",
                30, true, false, "0F172A", 200);
        addCellCentered(cell, false,
                "(Hướng triển khai cá nhân: Hadoop MapReduce thuần Java, In-Mapper Combining,\nSpherical K-Means, SequenceFile & Web Demo Javalin)",
                24, false, true, "334155", 400);

        addCellLeftInfo(cell, "Giảng viên hướng dẫn:", "[Điền họ tên Giảng viên hướng dẫn]");
        addCellLeftInfo(cell, "Sinh viên thực hiện:", "Nguyễn Quang Đức (Thành viên 4 — TV4)");
        addCellLeftInfo(cell, "Mã sinh viên / Lớp:", "[Điền Mã sinh viên — Lớp]");
        addCellLeftInfo(cell, "Bộ dữ liệu & Giấy phép:", "StackSample (Kaggle / Stack Overflow, CC BY-SA 3.0)");
        String scopeDesc = isFullDataset(sampleSize)
                ? "Toàn bộ " + fmtInt(sampleSize) + " câu hỏi hợp lệ (" + yearRange + ", Score ≥ 1, seed = " + seed + ", K* = " + kSelected + ")"
                : fmtInt(sampleSize) + " câu hỏi (" + yearRange + ", seed = " + seed + ", K* = " + kSelected + ", Zero Tag Leakage)";
        addCellLeftInfo(cell, "Quy mô thực nghiệm:", scopeDesc);
        addCellLeftInfo(cell, "Mã nguồn độc lập:", "https://github.com/ducckhenhh102/ptdll");

        addCellCentered(cell, false, "", 20, false, false, "0F172A", 320);
        addCellCentered(cell, false, "Hà Nội, năm 2026", 26, true, false, "0F172A", 60);
    }

    // ==================== FRONT MATTER & STANDARD WORD TOC ====================

    private static final class TocEntry {
        final int level;
        final String text;

        TocEntry(int level, String text) {
            this.level = level;
            this.text = text;
        }
    }

    private static void writeFrontMatter(XWPFDocument doc,
                                         MetricsExporter.SummaryData summary,
                                         MetricsExporter.KSweepData kSweep,
                                         MetricsExporter.ClustersData clusters,
                                         MetricsExporter.BenchmarksData benchmarks,
                                         Path screenshotsDir) throws IOException {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int kSelected = summary != null ? summary.getKSelected() : 15;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;

        // 1. Lời cam đoan
        addFrontHeadingIncludedInToc(doc, "LỜI CAM ĐOAN");
        addBody(doc, "Tôi tên là Nguyễn Quang Đức (Thành viên 4 — TV4), cam đoan toàn bộ nội dung báo cáo đồ án môn học Phân tích Dữ liệu lớn (Big Data) với đề tài “Áp dụng mô hình MapReduce vào thuật toán K-means để phân cụm chủ đề các câu hỏi lập trình” và hệ thống mã nguồn đi kèm (MR-KMeans) là kết quả nghiên cứu, thiết kế, cài đặt và thực nghiệm độc lập của cá nhân tôi.");
        addBody(doc, "Tôi khẳng định đã tuân thủ bốn nguyên tắc liêm chính học thuật của đồ án:");
        addBullet(doc, "Xây dựng kho lưu trữ mã nguồn độc lập (https://github.com/ducckhenhh102/ptdll) theo kiến trúc Hadoop MapReduce thuần Java 8 và Web Demo Javalin 4.6.8, không sao chép mã nguồn, cấu hình hay lời văn báo cáo từ bất kỳ thành viên nào khác.");
        addBullet(doc, "Tự thiết kế quy trình xử lý dữ liệu StackSample giai đoạn " + yearRange + " trên " + datasetLabelShort(sampleSize)
                + " với hạt giống tái lập seed = " + seed + ", tuân thủ trích dẫn nguồn Stack Overflow / Kaggle [1] và giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0) [2].");
        addBullet(doc, "Đảm bảo nguyên tắc không rò rỉ nhãn (Zero Tag Leakage): dữ liệu thẻ Tags.csv không tham gia vào giai đoạn tiền xử lý văn bản, xây dựng từ điển TF-IDF hay huấn luyện tâm cụm K-Means, mà chỉ được nối hậu kiểm ở Stage 5 (TagJoinEvalJob) sau khi phân cụm kết thúc.");
        addBullet(doc, "Mọi số liệu định lượng, bộ đếm Hadoop TaskCounter, biểu đồ 300 DPI, log kiểm tra cụm và ảnh chụp giao diện HDFS NameNode, YARN ResourceManager, Web Demo trong báo cáo đều xuất phát trực tiếp từ các lượt chạy thực nghiệm trên cụm Apache Hadoop 3.3.6.");

        // 2. Lời cảm ơn
        addFrontHeadingIncludedInToc(doc, "LỜI CẢM ƠN");
        addBody(doc, "Trước hết, tôi xin gửi lời cảm ơn chân thành đến Giảng viên hướng dẫn bộ môn Phân tích Dữ liệu lớn (Big Data), người đã định hướng đề tài, truyền đạt nền tảng lý thuyết về hệ sinh thái Apache Hadoop, mô hình lập trình phân tán MapReduce và đặt ra các yêu cầu thực nghiệm chặt chẽ giúp tôi rèn luyện năng lực thiết kế hệ thống độc lập.");
        addBody(doc, "Tôi cũng xin cảm ơn cộng đồng nguồn mở Apache Software Foundation (Hadoop, Commons CSV, POI), Javalin, JFreeChart và nền tảng Stack Overflow / Kaggle đã cung cấp công cụ và tập dữ liệu mở phục vụ nghiên cứu học thuật. Do giới hạn về điều kiện phần cứng thử nghiệm trên một máy cá nhân, đồ án khó tránh khỏi những điểm còn có thể cải thiện; tôi rất mong nhận được ý kiến đóng góp từ thầy/cô để tiếp tục hoàn thiện hệ thống.");

        // 3. Mục lục chuẩn Microsoft Word (OOXML Complex Field + TOC1/TOC2/TOC3 + Dot Leaders)
        addTocPageHeading(doc, "MỤC LỤC");
        List<TocEntry> tocEntries = buildCanonicalTocEntries(sampleSize, kSelected, clusters);
        addComplexTocField(doc, " TOC \\o \"1-3\" \\h \\z \\u ", tocEntries);

        // 4. Danh mục Từ viết tắt
        addFrontHeadingIncludedInToc(doc, "DANH MỤC TỪ VIẾT TẮT");
        addTableCaption(doc, "Bảng 0.1: Danh mục các thuật ngữ và từ viết tắt sử dụng trong báo cáo.");
        addStyledTable(doc,
                Arrays.asList("Từ viết tắt", "Thuật ngữ tiếng Anh đầy đủ", "Giải nghĩa tiếng Việt"),
                Arrays.asList(
                        Arrays.asList("AM", "ApplicationMaster", "Tiến trình điều phối vòng đời từng Job MapReduce trên YARN"),
                        Arrays.asList("API", "Application Programming Interface", "Giao diện lập trình ứng dụng"),
                        Arrays.asList("ARI", "Adjusted Rand Index", "Chỉ số Rand hiệu chỉnh (đánh giá phân cụm ngoài)"),
                        Arrays.asList("CSV / TSV", "Comma / Tab-Separated Values", "Định dạng văn bản phân tách bằng dấu phẩy / ký tự Tab"),
                        Arrays.asList("DBI", "Davies-Bouldin Index", "Chỉ số Davies-Bouldin (đánh giá phân cụm nội bộ)"),
                        Arrays.asList("DF / IDF", "Document / Inverse Document Frequency", "Tần suất tài liệu / Nghịch đảo tần suất tài liệu"),
                        Arrays.asList("EDA", "Exploratory Data Analysis", "Phân tích khám phá dữ liệu"),
                        Arrays.asList("HDFS", "Hadoop Distributed File System", "Hệ thống tệp phân tán của Apache Hadoop"),
                        Arrays.asList("JSON", "JavaScript Object Notation", "Định dạng trao đổi dữ liệu có cấu trúc nhẹ"),
                        Arrays.asList("JVM", "Java Virtual Machine", "Máy ảo Java"),
                        Arrays.asList("L2 Norm", "Euclidean (L2) Vector Normalization", "Chuẩn hóa vector về độ dài đơn vị bằng 1"),
                        Arrays.asList("MiB", "Mebibyte (1.048.576 bytes)", "Đơn vị nhị phân 2²⁰ byte dùng để báo cáo dung lượng dữ liệu"),
                        Arrays.asList("MR", "MapReduce", "Mô hình lập trình xử lý dữ liệu phân tán Map–Shuffle–Reduce"),
                        Arrays.asList("NMI", "Normalized Mutual Information", "Thông tin tương hỗ chuẩn hóa"),
                        Arrays.asList("OOM", "Out Of Memory", "Lỗi tràn bộ nhớ heap của JVM"),
                        Arrays.asList("REST", "Representational State Transfer", "Kiến trúc dịch vụ web phi trạng thái qua HTTP"),
                        Arrays.asList("TF-IDF", "Term Frequency – Inverse Document Frequency", "Trọng số biểu diễn tầm quan trọng của thuật ngữ trong văn bản"),
                        Arrays.asList("VInt", "Variable-Length Integer Encoding", "Mã hóa số nguyên độ dài biến thiên tiết kiệm byte"),
                        Arrays.asList("YARN", "Yet Another Resource Negotiator", "Trình quản lý và cấp phát tài nguyên cụm Hadoop")
                ),
                new int[]{1600, 3400, 4029});

        // 5. Danh mục Bảng biểu (sử dụng TOC4 gọn để gom 19 bảng trọn trên 1 trang)
        addFrontHeadingIncludedInToc(doc, "DANH MỤC BẢNG BIỂU");
        List<TocEntry> tableEntries = buildCanonicalTableEntries(sampleSize, kSelected, kSweep, clusters, benchmarks);
        addComplexTocField(doc, " TOC \\h \\z \\t \"" + STYLE_CAPTION_TABLE + ",4\" ", tableEntries);

        // 6. Danh mục Hình vẽ
        addFrontHeadingIncludedInToc(doc, "DANH MỤC HÌNH VẼ");
        List<TocEntry> figureEntries = buildCanonicalFigureEntries(kSelected, sampleSize, screenshotsDir);
        addComplexTocField(doc, " TOC \\h \\z \\t \"" + STYLE_CAPTION_FIGURE + ",4\" ", figureEntries);
    }

    private static List<TocEntry> buildCanonicalTocEntries(int sampleSize,
                                                           int kSelected,
                                                           MetricsExporter.ClustersData clusters) {
        List<TocEntry> entries = new ArrayList<>();
        entries.add(new TocEntry(1, "LỜI CAM ĐOAN"));
        entries.add(new TocEntry(1, "LỜI CẢM ƠN"));
        entries.add(new TocEntry(1, "DANH MỤC TỪ VIẾT TẮT"));
        entries.add(new TocEntry(1, "DANH MỤC BẢNG BIỂU"));
        entries.add(new TocEntry(1, "DANH MỤC HÌNH VẼ"));

        entries.add(new TocEntry(1, "CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI"));
        entries.add(new TocEntry(2, "1.1. Đặt vấn đề và động lực nghiên cứu"));
        entries.add(new TocEntry(2, "1.2. Mục tiêu của đề tài"));
        entries.add(new TocEntry(2, "1.3. Đối tượng và phạm vi nghiên cứu"));
        entries.add(new TocEntry(3, "1.3.1. Phạm vi dữ liệu (StackSample – Kaggle)"));
        entries.add(new TocEntry(3, "1.3.2. Phạm vi công nghệ (Java 8, Apache Hadoop 3.3.6 và Javalin 4.6.8)"));
        entries.add(new TocEntry(3, "1.3.3. Phạm vi môi trường thử nghiệm (Docker cụm Hadoop trên máy cá nhân)"));
        entries.add(new TocEntry(2, "1.4. Điểm khác biệt của hướng tiếp cận cá nhân"));
        entries.add(new TocEntry(2, "1.5. Bố cục báo cáo"));

        entries.add(new TocEntry(1, "CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ"));
        entries.add(new TocEntry(2, "2.1. Hệ sinh thái Apache Hadoop 3.3.6 (HDFS và YARN)"));
        entries.add(new TocEntry(3, "2.1.1. Kiến trúc lưu trữ phân tán HDFS"));
        entries.add(new TocEntry(3, "2.1.2. Kiến trúc quản lý tài nguyên YARN và vòng đời Job MapReduce"));
        entries.add(new TocEntry(2, "2.2. Mô hình MapReduce và Tối ưu hóa pha Shuffle cho K-Means"));
        entries.add(new TocEntry(3, "2.2.1. Cơ chế InputSplit, bộ đệm vòng và nút cổ chai pha Shuffle"));
        entries.add(new TocEntry(3, "2.2.2. Chế độ cơ bản (No-Combiner / basic)"));
        entries.add(new TocEntry(3, "2.2.3. Bộ gom cục bộ chuẩn (Standard Combiner / combiner)"));
        entries.add(new TocEntry(3, "2.2.4. Tích lũy ngay trong Mapper (In-Mapper Combining / inmapper)"));
        entries.add(new TocEntry(3, "2.2.5. SequenceFile, Custom Writable và DistributedCache"));
        entries.add(new TocEntry(2, "2.3. Biểu diễn văn bản kỹ thuật, Sublinear TF-IDF và Chuẩn hóa L2"));
        entries.add(new TocEntry(2, "2.4. Thuật toán Spherical K-Means và Biến thể Khởi tạo K-Means++"));
        entries.add(new TocEntry(2, "2.5. Các phương pháp và độ đo đánh giá chất lượng phân cụm"));
        entries.add(new TocEntry(3, "2.5.1. Nhóm chỉ số nội bộ (Không sử dụng nhãn)"));
        entries.add(new TocEntry(3, "2.5.2. Nhóm chỉ số hậu kiểm ngoài (Zero Tag Leakage trên Single-Label Proxy)"));

        entries.add(new TocEntry(1, "CHƯƠNG 3: KHẢO SÁT DỮ LIỆU VÀ THIẾT KẾ HỆ THỐNG"));
        entries.add(new TocEntry(2, "3.1. Tổng quan bộ dữ liệu StackSample và điều kiện bản quyền"));
        entries.add(new TocEntry(2, "3.2. Phân tích khám phá dữ liệu (EDA) và các thách thức kỹ thuật"));
        entries.add(new TocEntry(3, "3.2.1. Thống kê phễu lọc dữ liệu thực tế từ 1,26 triệu câu hỏi"));
        entries.add(new TocEntry(3, "3.2.2. Năm thách thức kỹ thuật dữ liệu và giải pháp xử lý"));
        entries.add(new TocEntry(2, "3.3. Thiết kế kiến trúc đường ống 6 giai đoạn và phân vùng HDFS"));
        entries.add(new TocEntry(2, "3.4. Thiết kế Custom Writable, chống cụm rỗng và bảo đảm Zero Tag Leakage"));
        entries.add(new TocEntry(2, "3.5. Tổ chức mã nguồn đa module Maven và chiến lược kiểm thử tự động"));
        entries.add(new TocEntry(2, "3.6. Kiến trúc Web Demo Javalin 4.6.8 và Live Predictor"));

        entries.add(new TocEntry(1, "CHƯƠNG 4: CÀI ĐẶT THỰC NGHIỆM, KẾT QUẢ VÀ ĐÁNH GIÁ"));
        entries.add(new TocEntry(2, "4.1. Môi trường triển khai Docker Hadoop 3.3.6 và kiểm thử tự động"));
        entries.add(new TocEntry(2, headingExp1(sampleSize)));
        entries.add(new TocEntry(2, "4.3. Thí nghiệm 2 — Tối ưu pha Shuffle trong MapReduce (Hadoop Counters)"));
        entries.add(new TocEntry(2, "4.4. Thí nghiệm 3 — So sánh khởi tạo Random Init và Biến thể K-Means++"));
        entries.add(new TocEntry(2, headingExp4(kSelected)));
        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            entries.add(new TocEntry(3, "4.5.1. Danh sách câu hỏi lập trình tiêu biểu gần tâm cụm nhất"));
        }
        entries.add(new TocEntry(3, "4.5.2. Phân tích phân bố thẻ hậu kiểm và hiện tượng đa nhãn"));
        entries.add(new TocEntry(2, "4.6. Minh chứng vận hành thực tế trên Hadoop Web UI & Web Demo Javalin"));
        entries.add(new TocEntry(3, "4.6.1. Kiểm chứng kịch bản demo rút gọn (5.000 câu hỏi)"));

        entries.add(new TocEntry(1, "CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN"));
        entries.add(new TocEntry(2, "5.1. Tổng kết những kết quả đã đạt được"));
        entries.add(new TocEntry(2, "5.2. Hạn chế và khó khăn còn tồn tại"));
        entries.add(new TocEntry(2, "5.3. Hướng phát triển trong tương lai"));

        entries.add(new TocEntry(1, "TÀI LIỆU THAM KHẢO"));
        entries.add(new TocEntry(1, "PHỤ LỤC: HƯỚNG DẪN TÁI LẬP THỰC NGHIỆM VÀ KỊCH BẢN DEMO"));
        entries.add(new TocEntry(2, "Phụ lục A: Cấu trúc kho mã nguồn độc lập (MR-KMeans)"));
        entries.add(new TocEntry(2, "Phụ lục B: Lệnh tái lập toàn bộ quá trình biên dịch, thực nghiệm và xuất báo cáo"));
        entries.add(new TocEntry(2, "Phụ lục C: Kịch bản trình diễn bảo vệ đồ án (7 phút)"));
        return entries;
    }

    private static List<TocEntry> buildCanonicalTableEntries(int sampleSize,
                                                             int kSelected,
                                                             MetricsExporter.KSweepData kSweep,
                                                             MetricsExporter.ClustersData clusters,
                                                             MetricsExporter.BenchmarksData benchmarks) {
        List<TocEntry> entries = new ArrayList<>();
        entries.add(new TocEntry(2, "Bảng 0.1: Danh mục các thuật ngữ và từ viết tắt sử dụng trong báo cáo."));
        entries.add(new TocEntry(2, "Bảng 1.1: Đối chiếu điểm khác biệt kiến trúc của đồ án cá nhân (TV4) so với hướng tham chiếu."));
        entries.add(new TocEntry(2, "Bảng 2.1: So sánh lý thuyết độ phức tạp và chi phí truyền thông của 3 cơ chế MapReduce K-Means."));
        entries.add(new TocEntry(2, "Bảng 2.2: Tổng hợp 7 độ đo đánh giá chất lượng phân cụm (nội bộ và hậu kiểm ngoài)."));
        entries.add(new TocEntry(2, "Bảng 3.1: Cấu trúc và quy mô vật lý các tệp dữ liệu gốc trong bộ StackSample."));
        entries.add(new TocEntry(2, "Bảng 3.2: Thống kê phễu lọc và chuẩn hóa dữ liệu thực tế từ 1.264.216 câu hỏi gốc."));
        entries.add(new TocEntry(2, "Bảng 3.3: Bảng ánh xạ bảo toàn 14 thuật ngữ lập trình chứa ký tự đặc biệt trong TextPreprocessor."));
        entries.add(new TocEntry(2, "Bảng 3.4: Phân định vai trò xử lý cục bộ và xử lý phân tán MapReduce qua 6 giai đoạn."));
        entries.add(new TocEntry(2, "Bảng 3.5: Quy ước cấu trúc thư mục HDFS (/duckmeans/) và định dạng lưu trữ tương ứng."));
        entries.add(new TocEntry(2, "Bảng 3.6: Kết quả kiểm thử tự động JUnit 5 trên 9 lớp kiểm thử (27 bài kiểm thử theo Maven Surefire)."));
        entries.add(new TocEntry(2, "Bảng 3.7: Đặc tả 6 điểm cuối REST API của ứng dụng Web Demo Javalin 4.6.8."));
        entries.add(new TocEntry(2, "Bảng 4.1: Cấu hình phần cứng máy thử nghiệm, phiên bản phần mềm và tham số tài nguyên YARN/MapReduce."));
        entries.add(new TocEntry(2, "Bảng 4.2: Kiến trúc 5 container Docker triển khai cụm Hadoop 3.3.6 và Web Demo."));
        if (kSweep != null && kSweep.getCandidates() != null && !kSweep.getCandidates().isEmpty()) {
            entries.add(new TocEntry(2, captionTable43(sampleSize)));
        }
        if (benchmarks != null && benchmarks.getShuffleComparison() != null && !benchmarks.getShuffleComparison().isEmpty()) {
            entries.add(new TocEntry(2, captionTable44(kSelected)));
        }
        if (benchmarks != null && benchmarks.getInitComparison() != null && !benchmarks.getInitComparison().isEmpty()) {
            entries.add(new TocEntry(2, "Bảng 4.5: So sánh tổng hợp hiệu quả hội tụ và chất lượng phân cụm giữa Random Init và Biến thể K-Means++."));
            entries.add(new TocEntry(2, "Bảng 4.6: Diễn biến tổng khoảng cách cosine đầu vòng và MaxShift qua các mốc vòng lặp (Random Init vs Biến thể K-Means++)."));
        }
        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            entries.add(new TocEntry(2, captionTable47(clusters.getK())));
            entries.add(new TocEntry(2, "Bảng 4.8: Danh sách các câu hỏi lập trình tiêu biểu gần tâm cụm nhất cho từng chủ đề."));
        }
        return entries;
    }

    private static List<TocEntry> buildCanonicalFigureEntries(int kSelected,
                                                              int sampleSize,
                                                              Path screenshotsDir) throws IOException {
        List<TocEntry> entries = new ArrayList<>();
        entries.add(new TocEntry(2, "Hình 2.1: Sơ đồ kiến trúc tổng quan Cụm Apache Hadoop 3.3.6 (HDFS và YARN trên Docker)."));
        entries.add(new TocEntry(2, "Hình 2.2: So sánh luồng dữ liệu pha Shuffle giữa 3 kiến trúc MapReduce K-Means (basic, combiner, inmapper)."));
        entries.add(new TocEntry(2, "Hình 3.1: Biểu đồ phân tích khám phá dữ liệu (EDA) — Phễu lọc mẫu và tần suất Top-12 thẻ Tags."));
        entries.add(new TocEntry(2, "Hình 3.2: Sơ đồ đường ống xử lý dữ liệu End-to-End 6 giai đoạn với ranh giới Zero Tag Leakage."));
        entries.add(new TocEntry(2, "Hình 4.1: Đồ thị khảo sát số cụm K theo Cosine Inertia (Elbow) và Silhouette Score."));
        entries.add(new TocEntry(2, "Hình 4.2: Biểu đồ đối chiếu Map Output Records và Reduce Shuffle (MiB) giữa 3 chế độ MapReduce."));
        entries.add(new TocEntry(2, "Hình 4.3: Đường cong tổng khoảng cách cosine qua 20 vòng lặp giữa Random Init và Biến thể K-Means++."));
        entries.add(new TocEntry(2, "Hình 4.4: Biểu đồ phân bố kích thước (số lượng câu hỏi) trên từng cụm chủ đề tại K* = " + kSelected + "."));
        entries.add(new TocEntry(2, "Hình 4.5: Ma trận Heatmap phân bố chéo Cụm chủ đề × Top-12 Thẻ Tags (Zero Tag Leakage)."));
        List<Path> shots = listSortedPngs(screenshotsDir);
        int figIdx = 6;
        for (Path shot : shots) {
            entries.add(new TocEntry(2, buildScreenshotCaption(figIdx, shot.getFileName().toString(), sampleSize)));
            figIdx++;
        }
        return entries;
    }

    private static void addComplexTocField(XWPFDocument doc, String instruction, List<TocEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            p.setStyle(STYLE_TOC1);
            addFldChar(p, STFldCharType.BEGIN, true);
            addInstrText(p, instruction);
            addFldChar(p, STFldCharType.SEPARATE, false);
            addFldChar(p, STFldCharType.END, false);
            return;
        }

        for (int i = 0; i < entries.size(); i++) {
            TocEntry entry = entries.get(i);
            XWPFParagraph p = doc.createParagraph();
            configureTocParagraphStyle(p, entry.level);

            if (i == 0) {
                addFldChar(p, STFldCharType.BEGIN, true);
                addInstrText(p, instruction);
                addFldChar(p, STFldCharType.SEPARATE, false);
            }

            XWPFRun textRun = p.createRun();
            if (entry.level == 1) {
                applyFont(textRun, SZ_BODY, true, false, "0F172A");
            } else if (entry.level == 2) {
                applyFont(textRun, 24, false, false, "1E293B");
            } else {
                applyFont(textRun, 22, false, true, "334155");
            }
            textRun.setText(entry.text);

            XWPFRun tabRun = p.createRun();
            applyFont(tabRun, 22, false, false, "64748B");
            tabRun.addTab();

            XWPFRun pagePlaceholder = p.createRun();
            applyFont(pagePlaceholder, entry.level == 1 ? SZ_BODY : 24, entry.level == 1, false, "475569");
            pagePlaceholder.setText("...");

            if (i == entries.size() - 1) {
                addFldChar(p, STFldCharType.END, false);
            }
        }
    }

    private static void configureTocParagraphStyle(XWPFParagraph p, int level) {
        if (level == 1) {
            p.setStyle(STYLE_TOC1);
            p.setSpacingBefore(90);
            p.setSpacingAfter(40);
        } else if (level == 2) {
            p.setStyle(STYLE_TOC2);
            p.setIndentationLeft(320);
            p.setSpacingBefore(30);
            p.setSpacingAfter(30);
        } else {
            p.setStyle(STYLE_TOC3);
            p.setIndentationLeft(640);
            p.setSpacingBefore(20);
            p.setSpacingAfter(20);
        }
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBetween(1.15);

        CTPPr pPr = p.getCTP().isSetPPr() ? p.getCTP().getPPr() : p.getCTP().addNewPPr();
        CTTabs tabs = pPr.isSetTabs() ? pPr.getTabs() : pPr.addNewTabs();
        CTTabStop tab = tabs.addNewTab();
        tab.setVal(STTabJc.RIGHT);
        tab.setLeader(STTabTlc.DOT);
        tab.setPos(BigInteger.valueOf(CONTENT_WIDTH_TWIPS));
    }

    private static void addFldChar(XWPFParagraph p, STFldCharType.Enum type, boolean dirty) {
        CTR r = p.getCTP().addNewR();
        CTFldChar fldChar = r.addNewFldChar();
        fldChar.setFldCharType(type);
        if (dirty) {
            fldChar.setDirty(Boolean.TRUE);
        }
    }

    private static void addInstrText(XWPFParagraph p, String instruction) {
        CTR r = p.getCTP().addNewR();
        CTText text = r.addNewInstrText();
        text.setStringValue(instruction);
        try (XmlCursor cursor = text.newCursor()) {
            cursor.toFirstContentToken();
            cursor.insertAttributeWithValue(
                    new QName("http://www.w3.org/XML/1998/namespace", "space"),
                    "preserve");
        }
    }

    // ==================== CHAPTER 1 ====================

    private static void writeChapter1(XWPFDocument doc, MetricsExporter.SummaryData summary) {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 335443;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;
        int vocabSize = summary != null ? summary.getVocabSize() : 15000;
        int kSelected = summary != null ? summary.getKSelected() : 15;

        addChapterTitle(doc, "CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI", true);

        addH2(doc, "1.1. Đặt vấn đề và động lực nghiên cứu");
        addBody(doc, "Các nền tảng hỏi-đáp kỹ thuật quy mô lớn như Stack Overflow lưu trữ hàng triệu câu hỏi trải rộng trên nhiều ngôn ngữ lập trình, framework web, ứng dụng di động, cơ sở dữ liệu và hệ điều hành. Trên Stack Overflow, người đặt câu hỏi tự gắn từ một đến năm thẻ chủ đề (Tag) cho mỗi bài đăng.");
        addBody(doc, "Cơ chế gắn thẻ thủ công gặp ba vấn đề phổ biến: người mới học dễ gắn thiếu thẻ cốt lõi hoặc chọn thẻ quá chung chung; cùng một bài toán kỹ thuật nhưng các tác giả mô tả bằng tập thẻ khác nhau; và nhiều câu hỏi giao thoa đồng thời nhiều tầng công nghệ (ví dụ truy vấn MySQL viết bằng PHP hiển thị qua HTML/jQuery/AJAX). Do đó, bài toán gom nhóm câu hỏi dựa thuần túy trên văn bản nội dung (Title và Body) bằng học máy không giám sát hỗ trợ gợi ý thẻ, thống kê xu hướng công nghệ và định tuyến câu hỏi.");
        addBody(doc, "Khi quy mô kho câu hỏi đạt " + fmtInt(sampleSize) + " câu sau lọc (tương đương " + fmtInt(evalDocs)
                + " vector TF-IDF " + fmtInt(vocabSize) + " chiều đưa vào phân cụm, xuất phát từ tệp questions.tsv dung lượng 521,12 MiB), việc tính toán lặp bằng mô hình phân tán MapReduce trên Apache Hadoop (HDFS và YARN) cho phép phân mảnh dữ liệu theo InputSplit, tính song song khoảng cách từ tài liệu đến tâm cụm ở pha Map và cộng dồn tâm cụm mới ở pha Reduce. Trọng tâm kỹ thuật của đồ án là kiểm chứng cách thiết kế pha Shuffle trong MapReduce K-Means để giảm lượng bản ghi và dung lượng truyền thông qua mạng.");

        addH2(doc, "1.2. Mục tiêu của đề tài");
        addBody(doc, "Đề tài xây dựng hệ thống phân cụm chủ đề câu hỏi lập trình độc lập bằng ngôn ngữ Java (MR-KMeans), vận hành trên Apache Hadoop 3.3.6 với "
                + datasetLabelShort(sampleSize) + " giai đoạn " + yearRange + " (seed = " + seed
                + ", từ điển V = " + fmtInt(vocabSize) + " thuật ngữ Unigram + Bigram, K* = " + kSelected + "). Bốn mục tiêu cụ thể gồm:");
        addBullet(doc, "Cài đặt trọn vẹn đường ống xử lý bằng Hadoop MapReduce API thuần Java (org.apache.hadoop.mapreduce), từ tiền xử lý văn bản, đếm DF, tính Sublinear TF-IDF L2, khởi tạo tâm cụm, chạy lặp Spherical K-Means đến nối hậu kiểm, kết hợp Custom Writable (VInt delta-encoding), SequenceFile nhị phân và DistributedCache.");
        addBullet(doc, "Đo đạc định lượng hiệu quả tối ưu pha Shuffle giữa ba chế độ MapReduce (No-Combiner, Standard Combiner và In-Mapper Combining) thông qua Hadoop TaskCounter (Map Output Records, Map Output Bytes, Reduce Shuffle Bytes và thời gian chạy), đồng thời kiểm tra mức sai khác giữa các tâm cụm hội tụ.");
        addBullet(doc, "Tuân thủ kỷ luật không rò rỉ nhãn (Zero Tag Leakage) trong huấn luyện: tách biệt hoàn toàn Tags.csv khỏi pha tiền xử lý, TF-IDF và K-Means; đánh giá kết quả bằng 3 chỉ số nội bộ (Cosine Inertia, Silhouette, Davies-Bouldin), 4 chỉ số hậu kiểm ngoài (Purity, NMI, ARI, V-Measure) và đối chiếu định tính với hồ sơ từng cụm.");
        addBullet(doc, "Xây dựng ứng dụng Web Demo bằng Java (Javalin 4.6.8, JAR 5,68 MiB, Chart.js đóng gói offline) tái sử dụng cùng lớp TextPreprocessor để trực quan hóa kết quả và phân loại câu hỏi mới theo thời gian thực.");

        addH2(doc, "1.3. Đối tượng và phạm vi nghiên cứu");
        addH3(doc, "1.3.1. Phạm vi dữ liệu (StackSample – Kaggle)");
        String samplingClause = isFullDataset(sampleSize)
                ? "giữ lại toàn bộ " + fmtInt(sampleSize) + " câu hỏi hợp lệ (năm 2013: 95.614; 2014: 83.825; 2015: 91.769; 2016: 64.327) kèm 1.035.128 dòng thẻ hậu kiểm từ Tags.csv."
                : "lấy mẫu phân tầng đều theo 4 năm với tổng " + fmtInt(sampleSize) + " câu hỏi và hạt giống seed = " + seed + ".";
        addBody(doc, "Nghiên cứu khai thác bộ dữ liệu công khai StackSample: 10% of Stack Overflow Q&A trên Kaggle [1] (bản trích xuất ngày 13/10/2016 gồm 10% câu hỏi có Id chia hết cho 10, giấy phép CC BY-SA 3.0 [2]). Hệ thống sử dụng Questions.csv (1.264.216 câu hỏi, ~1,79 GiB) làm nguồn văn bản duy nhất cho huấn luyện và Tags.csv (3.750.994 dòng, ~62,44 MiB) cho bước hậu kiểm; tệp Answers.csv không nằm trong phạm vi nghiên cứu. Dữ liệu được lọc theo giai đoạn "
                + yearRange + ", trạng thái còn mở (ClosedDate rỗng hoặc 'NA'), điểm Score ≥ 1, và " + samplingClause);

        addH3(doc, "1.3.2. Phạm vi công nghệ (Java 8, Apache Hadoop 3.3.6 và Javalin 4.6.8)");
        addBody(doc, "Toàn bộ mã nguồn biên dịch trên Java 8 (khớp JVM mặc định của image chính thức apache/hadoop:3.3.6 [5]) và tổ chức bằng Maven đa module gồm 2 module: mr-kmeans (6 giai đoạn MapReduce, MetricsExporter, ChartExporter và DocxReportGenerator) và web-demo (ứng dụng Javalin 4.6.8 [11] kèm giao diện HTML/CSS/JS và Chart.js 4.4.3 cục bộ). Hệ thống không sử dụng Apache Spark hay Python/Hadoop Streaming.");

        addH3(doc, "1.3.3. Phạm vi môi trường thử nghiệm (Docker cụm Hadoop trên máy cá nhân)");
        addBody(doc, "Cụm Apache Hadoop 3.3.6 chạy bằng Docker Compose trên một máy Windows (15,9 GB RAM) gồm 4 container Hadoop (namenode, datanode, resourcemanager, nodemanager với giới hạn 4.096 MB RAM / 4 vCPU) và 1 container web-demo. Cấu hình Pseudo-Distributed trên một máy dùng để xác minh kiến trúc phân tán (phân mảnh HDFS blocks, lập lịch YARN Container, DistributedCache và bộ đếm Shuffle Counters), không đại diện cho mức tăng tốc wall-clock của cụm nhiều máy chủ vật lý.");

        addH2(doc, "1.4. Điểm khác biệt của hướng tiếp cận cá nhân");
        addBody(doc, "Mỗi thành viên trong nhóm triển khai một hướng tiếp cận độc lập trên cùng đề tài chung. Hệ thống của thành viên TV4 (Nguyễn Quang Đức) khác biệt về ngôn ngữ, định dạng lưu trữ nhị phân, chế độ tối ưu MapReduce, phạm vi dữ liệu và giao diện trình diễn so với hướng Python/Spark tham chiếu (Bảng 1.1):");

        addTableCaption(doc, "Bảng 1.1: Đối chiếu điểm khác biệt kiến trúc của đồ án cá nhân (TV4) so với hướng tham chiếu.");
        String dataScopeRow = isFullDataset(sampleSize)
                ? "Toàn bộ 335.535 câu hỏi hợp lệ 2013–2016 (Score ≥ 1, ClosedDate = NA, seed = 2026) + demo rút gọn 5.000 câu"
                : "Lấy mẫu phân tầng 4 năm 2013–2016 (" + fmtInt(sampleSize) + " câu, Score ≥ 1, seed = 2026) + demo rút gọn 5.000 câu";
        addStyledTable(doc,
                Arrays.asList("Tiêu chí kỹ thuật", "Hướng tham chiếu (TV1)", "Hướng triển khai độc lập của TV4 (MR-KMeans)"),
                Arrays.asList(
                        Arrays.asList("Ngôn ngữ & API MapReduce", "Hadoop Streaming (Python) + đối chứng Spark MLlib", "100% Hadoop MapReduce thuần Java 8 (org.apache.hadoop.mapreduce)"),
                        Arrays.asList("Định dạng dữ liệu trung gian", "Parquet + TSV văn bản thưa", "Custom SparseVectorWritable (VInt delta-encoding) + SequenceFile nhị phân"),
                        Arrays.asList("Tối ưu Shuffle MapReduce", "Combiner chuẩn trên Hadoop Streaming", "Đối chiếu 3 chế độ: No-Combiner, Standard Combiner và In-Mapper Combining"),
                        Arrays.asList("Phạm vi lọc & Quy mô dữ liệu", "Uniform 2008–2016, seed = 42", dataScopeRow),
                        Arrays.asList("Tiền xử lý & Biểu diễn văn bản", "TF-IDF Unigram, bỏ toàn bộ <pre><code>", "TF-IDF Unigram + Bigram (75/25), bảo toàn 14 thuật ngữ (c++, c#, .net...) & inline <code> ≤ 40 ký tự"),
                        Arrays.asList("Thuật toán & Khởi tạo", "Spherical K-Means (Cosine)", "Spherical K-Means đối chiếu Random Init và biến thể K-Means++ theo bình phương khoảng cách cosine"),
                        Arrays.asList("Trực quan hóa & Trình diễn", "Biểu đồ tĩnh matplotlib/seaborn (Python)", "Web Demo Javalin 4.6.8 (Chart.js offline + Live Predictor), JFreeChart 300 DPI & Apache POI")
                ),
                new int[]{2200, 2800, 4029});

        addH2(doc, "1.5. Bố cục báo cáo");
        addBody(doc, "Báo cáo gồm 5 chương: Chương 1 trình bày tổng quan, mục tiêu, phạm vi và điểm khác biệt của đồ án; Chương 2 hệ thống hóa cơ sở lý thuyết về Hadoop HDFS/YARN, ba cơ chế pha Shuffle trong MapReduce, biểu diễn Sublinear TF-IDF L2, Spherical K-Means cùng biến thể khởi tạo K-Means++ và 7 độ đo đánh giá; Chương 3 trình bày kết quả khảo sát dữ liệu StackSample và thiết kế chi tiết 6 giai đoạn của hệ thống; Chương 4 báo cáo hạ tầng triển khai, kiểm thử tự động và kết quả 4 thí nghiệm kèm minh chứng vận hành; Chương 5 tổng kết kết quả, hạn chế và hướng phát triển.");
    }

    // ==================== CHAPTER 2 ====================

    private static void writeChapter2(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      Path chartsDir) throws IOException {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 335443;
        int kSelected = summary != null ? summary.getKSelected() : 15;

        addChapterTitle(doc, "CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ", true);

        addH2(doc, "2.1. Hệ sinh thái Apache Hadoop 3.3.6 (HDFS và YARN)");
        addH3(doc, "2.1.1. Kiến trúc lưu trữ phân tán HDFS");
        addBody(doc, "HDFS (Hadoop Distributed File System) là hệ thống tệp phân tán theo mô hình chủ–tớ (Master–Worker), tối ưu cho đọc tuần tự dữ liệu lớn theo mô hình ghi một lần, đọc nhiều lần [4], [5]. Hai thành phần chính của HDFS gồm:");
        addBullet(doc, "NameNode (nút chủ): Lưu cây không gian tên (namespace), quyền truy cập và bảng ánh xạ tệp sang danh sách block trên các DataNode trong bộ nhớ RAM (kết hợp EditLog và FsImage trên đĩa). Trong hệ thống MR-KMeans, toàn bộ dữ liệu nằm dưới nhánh /duckmeans/ trên NameNode (cổng RPC nội bộ 9000, Web UI 9870).");
        addBullet(doc, "DataNode (nút thợ): Lưu vật lý các khối dữ liệu (block mặc định 128 MiB) và gửi tín hiệu Heartbeat cùng Block Report về NameNode. Với tệp questions.tsv dung lượng 521,12 MiB (tương ứng " + fmtInt(sampleSize) + " câu sau lọc), HDFS tự động chia thành nhiều block để các tác vụ Map đọc song song. Trên cụm thử nghiệm 1 nút Docker, hệ số nhân bản dfs.replication được đặt bằng 1.");

        addH3(doc, "2.1.2. Kiến trúc quản lý tài nguyên YARN và vòng đời Job MapReduce");
        addBody(doc, "YARN (Yet Another Resource Negotiator) tách quản lý tài nguyên phần cứng khỏi điều phối ứng dụng MapReduce thông qua ba thực thể [4], [5]: ResourceManager (phân bổ tài nguyên toàn cụm theo Capacity Scheduler, Web UI 8088), NodeManager (khởi tạo và giám sát RAM/vCPU của các Container JVM trên từng nút thợ) và ApplicationMaster (MRAppMaster — thương lượng Container cho từng tác vụ Map/Reduce, xử lý thử lại khi lỗi và gom bộ đếm Hadoop Counters về Client).");
        addBody(doc, "Một Job MapReduce trên YARN trải qua 5 bước: (1) Client tính danh sách InputSplit và đẩy gói tài nguyên Job (JAR, job.xml, tệp DistributedCache) lên staging; (2) ResourceManager cấp phát Container cho MRAppMaster; (3) MRAppMaster xin Container cho từng MapTask tương ứng mỗi InputSplit; (4) MapTask chạy song song và đẩy dữ liệu trung gian qua pha Shuffle/Sort tới ReduceTask; (5) ReduceTask ghi kết quả ra HDFS và giải phóng tài nguyên.");

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.DIAGRAM_HDFS_YARN),
                "Hình 2.1: Sơ đồ kiến trúc tổng quan Cụm Apache Hadoop 3.3.6 (HDFS và YARN trên Docker).");

        addH2(doc, "2.2. Mô hình MapReduce và Tối ưu hóa pha Shuffle cho K-Means");
        addH3(doc, "2.2.1. Cơ chế InputSplit, bộ đệm vòng và nút cổ chai pha Shuffle");
        addBody(doc, "Mô hình lập trình MapReduce [3] phân rã xử lý phân tán thành hai hàm Map và Reduce nối với nhau qua pha Shuffle & Sort. Khi cài đặt K-Means lặp trên MapReduce, mỗi vòng lặp là một Job: trên tập "
                + fmtInt(sampleSize) + " câu sau lọc (sinh ra " + fmtInt(evalDocs)
                + " vector hợp lệ lưu trong 4 tệp SequenceFile với tổng dung lượng 62,62 MiB), pha Map chia thành S = 4 InputSplit đọc song song từ HDFS, tính khoảng cách cosine tới K tâm cụm hiện hành và phát cặp (clusterId, tổng_cục_bộ); pha Shuffle gom bản ghi theo clusterId; pha Reduce cộng dồn tọa độ và chuẩn hóa L2 để cập nhật K tâm mới.");
        addBody(doc, "Bên trong mỗi MapTask, các cặp khóa–giá trị phát ra từ hàm map() đi qua bộ đệm vòng trong RAM (io.sort.mb), sau đó được sắp xếp theo (partition, key), ghi tràn (spill) và trộn (merge) ra đĩa cục bộ để ReduceTask tải về qua HTTP [4]. Do mỗi vòng lặp có thể phát ra O(N) vector thưa (với độ dài trung bình L̄ chiều khác 0), chi phí tuần tự hóa và truyền tải pha Shuffle trở thành nút cổ chai chính. Đồ án cài đặt và so sánh trực tiếp ba cơ chế pha Shuffle:");

        addH3(doc, "2.2.2. Chế độ cơ bản (No-Combiner / basic)");
        addBody(doc, "Trong chế độ basic, hàm map() của KMeansBasicMapper sau khi tìm cụm gần nhất bestK sẽ gọi trực tiếp context.write(bestK, ClusterPartialSumWritable(1, docVector)) cho từng tài liệu. Với N = "
                + fmtInt(evalDocs) + " vector đưa vào K-Means (từ " + fmtInt(sampleSize) + " câu sau lọc) qua T = 20 vòng lặp, tổng cộng đúng "
                + fmtInt(evalDocs) + " × 20 = " + fmtInt((long) evalDocs * 20L)
                + " bản ghi vector thưa bị tuần tự hóa ra Map Output và đẩy qua pha Shuffle tới Reducer, khớp với số liệu đo thực tế ở Bảng 4.4.");

        addH3(doc, "2.2.3. Bộ gom cục bộ chuẩn (Standard Combiner / combiner)");
        addBody(doc, "Cơ chế Combiner chuẩn (KMeansCombiner) hoạt động như một mini-Reducer cục bộ trên nút Mapper trong pha spill/merge trước khi truyền dữ liệu qua mạng [4]. Nhờ tính chất kết hợp và giao hoán của phép cộng vector và phép đếm (count₁ + count₂, sum₁ + sum₂), KMeansCombiner nén các bản ghi cùng khóa clusterId thành một đối tượng ClusterPartialSumWritable duy nhất trên mỗi phân mảnh. Cách này giảm mạnh Reduce Shuffle Bytes, nhưng Mapper vẫn phải phát toàn bộ N bản ghi trung gian vào bộ đệm sắp xếp (Map Output Records và Map Output Bytes giữ nguyên như basic).");

        addH3(doc, "2.2.4. Tích lũy ngay trong Mapper (In-Mapper Combining / inmapper)");
        addBody(doc, "Mẫu thiết kế In-Mapper Combining [6] loại bỏ bước phát và sắp xếp N bản ghi trung gian bằng cách tích lũy ngay trong RAM của từng MapTask. Vì K (8–15) và V (15.000) đều nhỏ và biết trước, mảng tích lũy double[K][V] cùng mảng đếm long[K] chỉ tốn khoảng "
                + kSelected + " × 15.000 × 8 byte ≈ " + fmtDec((kSelected * 15000.0 * 8.0) / (1024.0 * 1024.0), 2)
                + " MiB RAM — nằm gọn trong giới hạn heap -Xmx768m của container Map. Trong hàm map(), mỗi vector tài liệu được cộng trực tiếp vào dòng sums[bestK] mà không gọi context.write(). Khi đọc xong toàn bộ InputSplit tại phương thức cleanup(), Mapper mới nén các dòng có counts[k] > 0 thành vector thưa và phát tối đa K bản ghi.");
        addBodyRich(doc, "Với In-Mapper Combining, mỗi tác vụ Map phát tối đa một bản ghi cho mỗi cụm có dữ liệu. Do đó, trong một vòng lặp với S phân mảnh đầu vào và K cụm, số bản ghi Map Output không vượt quá S × K. Dung lượng dữ liệu trung gian còn phụ thuộc vào số phần tử khác 0 trung bình của mỗi vector tổng, ký hiệu là V_{nz}. Với cách lưu vector thưa, dung lượng này có độ phức tạp O(S × K × V_{nz}). Trong thí nghiệm với 4 phân mảnh, 15 cụm và 20 vòng lặp, số bản ghi tối đa là 4 × 15 × 20 = 1.200, trùng với số bản ghi đo được ở Bảng 4.4.");

        addTableCaption(doc, "Bảng 2.1: So sánh lý thuyết độ phức tạp và chi phí truyền thông của 3 cơ chế MapReduce K-Means.");
        addStyledTable(doc,
                Arrays.asList("Tiêu chí phân tích (mỗi vòng lặp)", "basic (No-Combiner)", "combiner (Standard)", "inmapper (In-Mapper Combining)"),
                Arrays.asList(
                        Arrays.asList("Số bản ghi Map Output", "N (mọi vector đầu vào)", "N (trước khi Combine)", "≤ S × K (tối đa K / InputSplit)"),
                        Arrays.asList("Chi phí tuần tự hóa & sắp xếp Map", "O(N · L̄)", "O(N · L̄) + bước Combiner", "O(S × K × V_{nz})"),
                        Arrays.asList("Lưu lượng Reduce Shuffle", "O(N · L̄)", "O(S × K × V_{nz})", "O(S × K × V_{nz})"),
                        Arrays.asList("Bộ nhớ RAM phụ thêm trong Mapper", "O(K · V) cho centroids", "O(K · V) cho centroids", "O(2 · K · V) (~3,43 MiB với K=15)"),
                        Arrays.asList("Độ sai lệch tổng vector lý thuyết", "Chuẩn đối chiếu", "Tương đương trong sai số dấu phẩy động", "Tương đương trong sai số dấu phẩy động")
                ),
                new int[]{2300, 2100, 2250, 2379},
                TableKeepMode.KEEP_ALL);

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.DIAGRAM_SHUFFLE_MODES),
                "Hình 2.2: So sánh luồng dữ liệu pha Shuffle giữa 3 kiến trúc MapReduce K-Means (basic, combiner, inmapper).");

        addCodeBox(doc, "Mã giả 2.1: Thuật toán MapReduce Iterative Spherical K-Means với In-Mapper Combining",
                Arrays.asList(
                        "class KMeansInMapper extends Mapper<IntWritable, SparseVectorWritable, IntWritable, ClusterPartialSumWritable>:",
                        "  method setup(context):",
                        "    centroids[K][V] <- LoadCentroidsFromDistributedCache(\"centroids.tsv\")",
                        "    sums[K][V]      <- zeros(K, V);   counts[K] <- zeros(K)",
                        "  method map(docId, docVec, context):",
                        "    bestK <- argmax_{k in 0..K-1} DotProduct(docVec, centroids[k])",
                        "    bestDist <- max(0.0, 1.0 - DotProduct(docVec, centroids[bestK]))",
                        "    IncrementCounter(DOCS_PROCESSED, 1);  IncrementCounter(SSE_SCALED, round(bestDist * 1e6))",
                        "    for (idx, val) in docVec:  sums[bestK][idx] += val",
                        "    counts[bestK] += 1",
                        "  method cleanup(context):",
                        "    for k in 0..K-1 where counts[k] > 0:",
                        "      emit(k, ClusterPartialSumWritable(counts[k], ToSparse(sums[k])))",
                        "",
                        "class KMeansReducer extends Reducer<IntWritable, ClusterPartialSumWritable, IntWritable, Text>:",
                        "  method reduce(clusterId, partialSums, context):",
                        "    totalSum[V] <- zeros(V);  totalCount <- 0",
                        "    for ps in partialSums:",
                        "      totalCount += ps.count;  AddSparseToDense(totalSum, ps.sumVector)",
                        "    if totalCount > 0 and L2Norm(totalSum) > 0:",
                        "      newCentroid <- L2Normalize(totalSum)   // Spherical K-Means unit vector",
                        "      emit(clusterId, FormatSparseText(newCentroid))"
                ));

        addH3(doc, "2.2.5. SequenceFile, Custom Writable và DistributedCache");
        addBody(doc, "Để tránh phân tích chuỗi văn bản lặp lại qua 20 vòng K-Means, toàn bộ ma trận vector tài liệu được lưu dưới dạng tệp nhị phân SequenceFile<IntWritable, SparseVectorWritable> [4]. Giao diện org.apache.hadoop.io.Writable giúp kiểm soát cấu trúc byte tuần tự hóa, tái sử dụng đối tượng để giảm áp lực thu gom rác (GC) và hỗ trợ phân mảnh tự nhiên trên HDFS. Danh sách K tâm cụm có dung lượng nhỏ được phân phát qua DistributedCache (job.addCacheFile) để mỗi Mapper nạp cục bộ trong phương thức setup().");

        addH2(doc, "2.3. Biểu diễn văn bản kỹ thuật, Sublinear TF-IDF và Chuẩn hóa L2");
        addBody(doc, "Trong mô hình không gian vector [7], mỗi câu hỏi d được ánh xạ thành vector thưa V = 15.000 chiều gồm từ đơn (Unigram) và cụm hai từ liên tiếp (Bigram như spring_boot, android_studio, visual_studio, sql_server). Nhằm hạn chế việc một từ lặp lại quá nhiều trong thân bài dài chi phối trọng số, hệ thống sử dụng Sublinear TF-IDF kết hợp làm mịn IDF và chuẩn hóa đơn vị L2:");

        // OMML Equation 2.1: Sublinear TF & IDF
        addOmmlEquation(doc,
                ommlSub(ommlRun("tf"), ommlRun("sub")) + ommlRun("(t, d) = 1 + ln(")
                        + ommlSub(ommlRun("tf"), ommlRun("t,d")) + ommlRun("),   ")
                        + ommlRun("idf(t) = ln")
                        + ommlDelim("(", ")", ommlFrac(ommlRun("N + 1"), ommlSub(ommlRun("df"), ommlRun("t")) + ommlRun(" + 1"))));

        // OMML Equation 2.2: TF-IDF weight & L2 normalization
        addOmmlEquation(doc,
                ommlRun("w(t, d) = ") + ommlSub(ommlRun("tf"), ommlRun("sub")) + ommlRun("(t, d) · idf(t),   ")
                        + ommlSub(ommlRun("v"), ommlRun("d")) + ommlRun(" = ")
                        + ommlFrac(
                        ommlSub(ommlRun("w"), ommlRun("d")),
                        ommlSqrt(ommlNary("∑", ommlRun("t"), "", ommlSup(ommlRun("w(t, d)"), ommlRun("2"))))));

        addBodyRich(doc, "Trong đó tf_{t,d} là tần suất có trọng số của thuật ngữ t trong câu hỏi d (thuật ngữ trong Tiêu đề Title được nhân hệ số ×2 so với tối đa 200 token đầu của Thân bài Body), df_{t} là số tài liệu chứa thuật ngữ t (lọc giữ minDf ≤ df_{t} ≤ 0,5 × N), còn N là tổng số câu hỏi hợp lệ. Phép chuẩn hóa đơn vị L2 (‖v_{d}‖_{2} = 1) loại bỏ chênh lệch độ dài văn bản, đưa mọi tài liệu về siêu cầu đơn vị V chiều.");

        addH2(doc, "2.4. Thuật toán Spherical K-Means và Biến thể Khởi tạo K-Means++");
        addBodyRich(doc, "Với văn bản thưa chiều cao (V = 15.000), khoảng cách cosine đo sự khác biệt theo góc giữa hai vector từ vựng. Khi cả vector tài liệu x và vector tâm cụm c_{k} đều chuẩn hóa đơn vị L2 (‖x‖_{2} = ‖c_{k}‖_{2} = 1), bình phương khoảng cách Euclid bằng đúng hai lần khoảng cách cosine [10]:");

        // OMML Equation 2.3: Euclidean squared = 2 * Cosine distance
        addOmmlEquation(doc,
                ommlSubSup(ommlRun("‖x − ") + ommlSub(ommlRun("c"), ommlRun("k")) + ommlRun("‖"), ommlRun("2"), ommlRun("2"))
                        + ommlRun(" = ")
                        + ommlSubSup(ommlRun("‖x‖"), ommlRun("2"), ommlRun("2"))
                        + ommlRun(" + ")
                        + ommlSubSup(ommlRun("‖") + ommlSub(ommlRun("c"), ommlRun("k")) + ommlRun("‖"), ommlRun("2"), ommlRun("2"))
                        + ommlRun(" − 2(x · ") + ommlSub(ommlRun("c"), ommlRun("k")) + ommlRun(") = 2")
                        + ommlDelim("(", ")", ommlRun("1 − x · ") + ommlSub(ommlRun("c"), ommlRun("k")))
                        + ommlRun(" = 2 · ") + ommlSub(ommlRun("d"), ommlRun("cos")) + ommlRun("(x, ") + ommlSub(ommlRun("c"), ommlRun("k")) + ommlRun(")"));

        addBody(doc, "Thuật toán Spherical K-Means [10] cực tiểu hóa hàm mục tiêu tổng khoảng cách cosine (Cosine Inertia) J thông qua lặp hai bước — gán cụm gần nhất theo tích vô hướng và cập nhật tâm cụm chuẩn hóa L2:");

        // OMML Equation 2.4: Cosine Inertia & Spherical Centroid Update
        addOmmlEquation(doc,
                ommlRun("J = ")
                        + ommlNary("∑", ommlRun("i = 1"), ommlRun("N"),
                        ommlDelim("(", ")", ommlRun("1 − ") + ommlSub(ommlRun("x"), ommlRun("i")) + ommlRun(" · ") + ommlSub(ommlRun("c"), ommlRun("a(i)"))))
                        + ommlRun(",   ")
                        + ommlSubSup(ommlRun("c"), ommlRun("k"), ommlRun("(t)")) + ommlRun(" = ")
                        + ommlFrac(
                        ommlNary("∑", ommlRun("a(i) = k"), "", ommlSub(ommlRun("x"), ommlRun("i"))),
                        ommlSub(ommlRun("‖") + ommlNary("∑", ommlRun("a(i) = k"), "", ommlSub(ommlRun("x"), ommlRun("i"))) + ommlRun("‖"), ommlRun("2"))));

        addBodyRich(doc, "Chu trình dừng khi độ dịch chuyển cực đại của tâm cụm Δ_{max}^{(t)} = max_{k} (1 − c_{k}^{(t)} · c_{k}^{(t−1)}) < tol (10^{-4}) hoặc khi đạt giới hạn maxIter = 20 vòng lặp.");
        addBody(doc, "Về khởi tạo tâm cụm, bên cạnh lấy mẫu ngẫu nhiên đều (Random Init), đồ án cài đặt một biến thể khởi tạo K-Means++ trong lớp CentroidInitTool (dòng 157): chọn tập mẫu đại diện tối đa 10.000 vector bằng Reservoir Sampling (seed = 2026), chọn tâm đầu tiên ngẫu nhiên, sau đó chọn tuần tự các tâm tiếp theo theo phân phối tỷ lệ với bình phương khoảng cách cosine gần nhất tới tập tâm C đã chọn:");

        // OMML Equation 2.5: Squared-cosine-distance sampling variant
        addOmmlEquation(doc,
                ommlSub(ommlRun("d"), ommlRun("cos")) + ommlRun("(x, C) = ")
                        + ommlSub(ommlRun("min"), ommlRun("c ∈ C")) + ommlRun(" (1 − x · c),   ")
                        + ommlRun("P(x) = ")
                        + ommlFrac(
                        ommlSubSup(ommlRun("d"), ommlRun("cos"), ommlRun("2")) + ommlRun("(x, C)"),
                        ommlNary("∑", ommlRun("x' ∈ S"), "", ommlSubSup(ommlRun("d"), ommlRun("cos"), ommlRun("2")) + ommlRun("(x', C)"))));

        addBodyRich(doc, "Cần phân biệt rõ điểm khác biệt toán học của biến thể này so với thuật toán K-Means++ kinh điển của Arthur và Vassilvitskii [8]: trên siêu cầu đơn vị, bình phương khoảng cách Euclid ‖x − c‖_{2}^{2} bằng 2 · d_{cos}(x, c) (tuyến tính theo d_{cos}), trong khi CentroidInitTool dùng trọng số d_{cos}(x, C)^{2} (tương đương bậc bốn của khoảng cách Euclid) trên tập mẫu tối đa 10.000 vector. Vì vậy, cận xấp xỉ kỳ vọng O(log K) của Arthur và Vassilvitskii [8] không tự động áp dụng cho biến thể lấy mẫu theo bình phương khoảng cách cosine cài đặt trong đồ án.");

        addH2(doc, "2.5. Các phương pháp và độ đo đánh giá chất lượng phân cụm");
        addH3(doc, "2.5.1. Nhóm chỉ số nội bộ (Không sử dụng nhãn)");
        addBulletRich(doc, "Cosine Inertia (Tổng khoảng cách cosine): Giá trị tối ưu toàn cục của hàm mục tiêu J không tăng khi số cụm K tăng. Trong thực nghiệm, giá trị J thu được còn phụ thuộc vào cách khởi tạo tâm cụm và điều kiện dừng. Biểu đồ J theo K (Elbow) giúp quan sát mức giảm độ phân tán nội cụm khi tăng K và hỗ trợ lựa chọn số cụm.");
        addBulletRich(doc, "Silhouette Score (khoảng cách cosine): Với mỗi điểm i, gọi a(i) là khoảng cách cosine trung bình từ i tới các điểm cùng cụm và b(i) là khoảng cách trung bình nhỏ nhất từ i tới một cụm khác. Do độ phức tạp O(N^{2}), hệ thống tính Silhouette trên mẫu phân tầng 5.000 điểm (seed = 2026).");
        addBulletRich(doc, "Davies–Bouldin Index (DBI): Với mỗi cụm i, hệ thống lần lượt xét các cụm j khác i và tính tỷ số giữa tổng độ phân tán nội cụm của hai cụm (S_{i} + S_{j}) và khoảng cách giữa hai tâm (M_{i,j} = 1 − c_{i} · c_{j}). Chỉ số Davies–Bouldin là trung bình của các tỷ số lớn nhất tìm được cho từng cụm i. Giá trị DBI càng nhỏ cho thấy các cụm có xu hướng tập trung hơn và tách biệt tốt hơn.");

        // OMML Equation 2.6: Silhouette & Davies-Bouldin
        addOmmlEquation(doc,
                ommlRun("s(i) = ")
                        + ommlFrac(ommlRun("b(i) − a(i)"), ommlRun("max(a(i), b(i))"))
                        + ommlRun(",   DBI = ")
                        + ommlFrac(ommlRun("1"), ommlRun("K"))
                        + ommlNary("∑", ommlRun("i = 1"), ommlRun("K"),
                        ommlSub(ommlRun("max"), ommlRun("j ≠ i"))
                                + ommlDelim("(", ")", ommlFrac(ommlSub(ommlRun("S"), ommlRun("i")) + ommlRun(" + ") + ommlSub(ommlRun("S"), ommlRun("j")), ommlSub(ommlRun("M"), ommlRun("i,j"))))));

        addH3(doc, "2.5.2. Nhóm chỉ số hậu kiểm ngoài (Zero Tag Leakage trên Single-Label Proxy)");
        addBody(doc, "Vì câu hỏi Stack Overflow mang từ 1 đến 5 thẻ đa nhãn trong khi K-Means gán cứng một cụm duy nhất, hệ thống xây dựng tập đối chiếu đơn nhãn (Single-Label Proxy) ở bước hậu kiểm: chọn Top-12 thẻ phổ biến nhất của tập dữ liệu và lọc các câu hỏi mang đúng 1 thẻ trong Top-12 (các câu mang 0 thẻ hoặc ≥ 2 thẻ Top-12 vẫn được thống kê đầy đủ trong Heatmap và hồ sơ Top Tags của cụm). Các công thức Purity, NMI và V-Measure [7], [12] được định nghĩa như sau:");

        // OMML Equation 2.7: Purity, NMI & V-Measure
        addOmmlEquation(doc,
                ommlRun("Purity = ") + ommlFrac(ommlRun("1"), ommlSub(ommlRun("N"), ommlRun("p")))
                        + ommlNary("∑", ommlRun("k"), "", ommlSub(ommlRun("max"), ommlRun("j")) + ommlRun("|") + ommlSub(ommlRun("C"), ommlRun("k")) + ommlRun(" ∩ ") + ommlSub(ommlRun("L"), ommlRun("j")) + ommlRun("|"))
                        + ommlRun(",   NMI = ")
                        + ommlFrac(ommlRun("2 · I(C; L)"), ommlRun("H(C) + H(L)"))
                        + ommlRun(" = V = ")
                        + ommlFrac(ommlRun("2 · h · c"), ommlRun("h + c")));

        addBody(doc, "Lưu ý toán học: Khi chuẩn hóa NMI theo trung bình cộng (H(C) + H(L))/2, biểu thức NMI tương đương đại số với V-Measure (trung bình điều hòa giữa tính đồng nhất h = 1 − H(L|C)/H(L) và tính đầy đủ c = 1 − H(C|L)/H(C)) [12]. Báo cáo giữ cả hai cột ở Bảng 4.3 để thuận tiện đối chiếu với tài liệu chuẩn và ghi chú rõ nguyên nhân hai giá trị trùng khớp.");

        addTableCaption(doc, "Bảng 2.2: Tổng hợp 7 độ đo đánh giá chất lượng phân cụm (nội bộ và hậu kiểm ngoài).");
        addStyledTable(doc,
                Arrays.asList("Độ đo", "Nhóm", "Miền giá trị & Chiều tốt", "Ý nghĩa đánh giá"),
                Arrays.asList(
                        Arrays.asList("Cosine Inertia (J)", "Nội bộ", "[0, N], nhỏ hơn tốt hơn ↓", "Tổng khoảng cách cosine từ từng vector tới tâm cụm được gán."),
                        Arrays.asList("Silhouette Score", "Nội bộ", "[-1, 1], lớn hơn tốt hơn ↑", "Độ gắn kết nội cụm so với cụm lân cận gần nhất (mẫu phân tầng 5.000 vector)."),
                        Arrays.asList("Davies-Bouldin (DBI)", "Nội bộ", "[0, +∞), nhỏ hơn tốt hơn ↓", "Tỷ lệ trung bình giữa độ rộng cụm và khoảng cách liên tâm gần nhất."),
                        Arrays.asList("Purity", "Hậu kiểm ngoài", "[0, 1], lớn hơn tốt hơn ↑", "Tỷ lệ câu hỏi thuộc nhãn chủ đạo lớn nhất trong từng cụm trên tập Proxy."),
                        Arrays.asList("NMI", "Hậu kiểm ngoài", "[0, 1], lớn hơn tốt hơn ↑", "Thông tin tương hỗ chuẩn hóa theo trung bình cộng entropy H(C) và H(L)."),
                        Arrays.asList("ARI", "Hậu kiểm ngoài", "[-1, 1], lớn hơn tốt hơn ↑", "Mức độ đồng thuận cặp điểm giữa phân cụm và nhãn sau khi hiệu chỉnh ngẫu nhiên."),
                        Arrays.asList("V-Measure", "Hậu kiểm ngoài", "[0, 1], lớn hơn tốt hơn ↑", "Trung bình điều hòa giữa Homogeneity và Completeness (trùng NMI chuẩn hóa trung bình cộng [12]).")
                ),
                new int[]{1700, 1300, 1900, 4129});
    }

    // ==================== CHAPTER 3 ====================

    private static void writeChapter3(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      MetricsExporter.HeatmapData heatmap,
                                      Path chartsDir) throws IOException {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 335443;
        int proxyDocs = summary != null ? summary.getSingleLabelProxyCount() : 161313;
        int kSelected = summary != null ? summary.getKSelected() : 15;
        boolean full = isFullDataset(sampleSize);
        long writtenTags = full ? FULL_WRITTEN_TAGS : SAMPLE_50K_TAGS;
        double avgTagsPerQ = (double) writtenTags / Math.max(1, sampleSize);
        double keptPct = 100.0 * evalDocs / Math.max(1, sampleSize);
        double proxyPct = 100.0 * proxyDocs / Math.max(1, evalDocs);

        addChapterTitle(doc, "CHƯƠNG 3: KHẢO SÁT DỮ LIỆU VÀ THIẾT KẾ HỆ THỐNG", true);

        addH2(doc, "3.1. Tổng quan bộ dữ liệu StackSample và điều kiện bản quyền");
        addBody(doc, "Bộ dữ liệu thực nghiệm là StackSample: 10% of Stack Overflow Q&A trên Kaggle [1] (trích xuất từ cơ sở dữ liệu công khai của Stack Overflow tính đến ngày 13/10/2016). Việc xử lý và công bố kết quả tuân thủ giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0) [2] kèm trích dẫn nguồn dữ liệu.");

        addTableCaption(doc, "Bảng 3.1: Cấu trúc và quy mô vật lý các tệp dữ liệu gốc trong bộ StackSample.");
        addStyledTable(doc,
                Arrays.asList("Tệp dữ liệu gốc", "Số bản ghi gốc", "Dung lượng đĩa", "Các trường dữ liệu & Vai trò trong hệ thống"),
                Arrays.asList(
                        Arrays.asList("Questions.csv", "1.264.216 câu hỏi", "1.923.682.009 byte (1,79 GiB)",
                                "Id, OwnerUserId, CreationDate, ClosedDate, Score, Title, Body — Nguồn văn bản duy nhất phục vụ TF-IDF và K-Means."),
                        Arrays.asList("Tags.csv", "3.750.994 dòng", "65.475.836 byte (62,44 MiB)",
                                "Id, Tag — Quan hệ nhiều–nhiều (1–5 thẻ/câu). Không tham gia huấn luyện; chỉ dùng ở Stage 5 (TagJoinEvalJob) để hậu kiểm."),
                        Arrays.asList("Answers.csv (không dùng)", "~2.014.516 câu trả lời", "~1,61 GB (trên Kaggle)",
                                "Không đưa vào đặc trưng phân cụm câu hỏi theo phạm vi đã xác định.")
                ),
                new int[]{1900, 1750, 2150, 3229});

        addH2(doc, "3.2. Phân tích khám phá dữ liệu (EDA) và các thách thức kỹ thuật");
        addH3(doc, "3.2.1. Thống kê phễu lọc dữ liệu thực tế từ 1,26 triệu câu hỏi");
        addBody(doc, "Khi chạy PrepareDataTool quét một lượt (single-pass streaming) tệp Questions.csv và Tags.csv, hệ thống ghi nhận số lượng bản ghi qua từng giai đoạn lọc và chuẩn hóa như ở Bảng 3.2 và Hình 3.1:");

        addTableCaption(doc, "Bảng 3.2: Thống kê phễu lọc và chuẩn hóa dữ liệu thực tế từ 1.264.216 câu hỏi gốc.");
        String step3Desc = full
                ? "Giữ toàn bộ câu hỏi hợp lệ 2013–2016 (2013: 95.614; 2014: 83.825; 2015: 91.769; 2016: 64.327); tệp questions.tsv đạt 521,12 MiB UTF-8."
                : "Phân bổ đều " + fmtInt(sampleSize / 4) + " câu/năm cho cả 4 năm 2013, 2014, 2015, 2016 (seed = 2026).";
        addStyledTable(doc,
                Arrays.asList("Bước xử lý dữ liệu", "Số lượng bản ghi", "Tỷ lệ / Chi tiết kỹ thuật thực tế"),
                Arrays.asList(
                        Arrays.asList("1. Dữ liệu Questions.csv gốc (2008–2016)", "1.264.216 câu hỏi", "100% tập đầu vào (mã hóa ISO-8859-1, CSV đa dòng, 1,79 GiB)."),
                        Arrays.asList("2. Lọc 2013–2016, ClosedDate = 'NA', Score ≥ 1", "335.535 câu hỏi", "26,54% tập gốc; loại câu hỏi giai đoạn 2008–2012, câu đã đóng và Score ≤ 0."),
                        Arrays.asList(full ? "3. Tập đầu vào HDFS (Full 100% hợp lệ 2013–2016)" : "3. Lấy mẫu phân tầng (Stratified Sampling, seed=2026)",
                                fmtInt(sampleSize) + " câu hỏi", step3Desc),
                        Arrays.asList("4. Khớp dòng thẻ hậu kiểm từ Tags.csv (3.750.994 dòng)",
                                fmtInt(writtenTags) + " dòng thẻ",
                                "Trung bình " + fmtDec(avgTagsPerQ, 2) + " thẻ/câu hỏi (tệp tags.csv sau lọc đạt 17,59 MiB)."),
                        Arrays.asList("5. Vector hợp lệ đưa vào K-Means (Stage 2)",
                                fmtInt(evalDocs) + " vector L2",
                                fmtDec(keptPct, 2) + "% giữ lại (loại " + fmtInt(Math.max(0, sampleSize - evalDocs)) + " câu có < 5 token có nghĩa sau lọc HTML/code/stopword)."),
                        Arrays.asList("6. Tập hậu kiểm Single-Label Proxy (Top-12 Tags)",
                                fmtInt(proxyDocs) + " câu hỏi",
                                fmtDec(proxyPct, 2) + "% tập vector mang đúng 1 thẻ trong Top-12 để tính Purity/NMI/ARI/V-Measure.")
                ),
                new int[]{3200, 1800, 4029});

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_EDA_STACKSAMPLE),
                "Hình 3.1: Biểu đồ phân tích khám phá dữ liệu (EDA) — Phễu lọc mẫu và tần suất Top-12 thẻ Tags.");

        addH3(doc, "3.2.2. Năm thách thức kỹ thuật dữ liệu và giải pháp xử lý");
        addBody(doc, "Dữ liệu hỏi-đáp lập trình chứa nhiều nhiễu đặc thù so với văn bản thông thường. Hệ thống xử lý 5 thách thức sau:");
        addBullet(doc, "Mã hóa ISO-8859-1 và CSV đa dòng: Cột Body chứa nhiều ký tự xuống dòng \\n trong chuỗi ngoặc kép và ký tự Latin-1 dễ làm đứt bản ghi nếu đọc trực tiếp bằng TextInputFormat. PrepareDataTool sử dụng Apache Commons CSV đọc luồng ISO-8859-1, thay \\t, \\r, \\n bằng khoảng trắng đơn và xuất questions.tsv UTF-8 chuẩn đúng 1 dòng/câu hỏi.");
        addBullet(doc, "Khối mã nguồn dài, log lỗi và thẻ HTML: TextPreprocessor loại bỏ các khối <pre>...</pre> và URL, nhưng giữ lại nội dung thẻ <code> inline ngắn (≤ 40 ký tự) chứa tên hàm, câu lệnh hoặc kiểu dữ liệu (như HashMap, SELECT, @Autowired). Quá trình gỡ thẻ HTML thực hiện trước bước giải mã HTML entities (&lt;, &gt;, &amp;) để không xóa nhầm kiểu generic như List<String>.");
        addBullet(doc, "Thuật ngữ lập trình chứa ký tự đặc biệt: Nếu xóa dấu câu trước khi tách từ, c++ và c# đều biến thành ký tự c. Hệ thống áp dụng 14 quy tắc ánh xạ biên an toàn (xếp quy tắc dài hơn trước) ngay sau bước chuyển chữ thường (Bảng 3.3).");
        addBullet(doc, "Từ nhiễu diễn đàn Q&A và chênh lệch độ dài Title/Body: Các từ phổ biến trên diễn đàn (question, help, problem, error, code, using, thanks, please) được đưa vào danh sách stop words bổ sung. Đặc trưng đầu vào ghép Title (trọng số ×2) với tối đa 200 token đầu của Body, cân bằng tối đa 75% Unigram và tối thiểu 25% Bigram trong Top-15.000 từ điển theo DF.");
        addBullet(doc, "Bản chất đa nhãn: Trung bình mỗi câu hỏi mang " + fmtDec(avgTagsPerQ, 2) + " thẻ ("
                + fmtInt(writtenTags) + " thẻ / " + fmtInt(sampleSize)
                + " câu). Hệ thống giữ toàn bộ thẻ khi xây dựng Heatmap và đồng thời dùng tập Single-Label Proxy ("
                + fmtInt(proxyDocs) + " câu) để tính các chỉ số ngoài đơn nhãn.");

        addTableCaption(doc, "Bảng 3.3: Bảng ánh xạ bảo toàn 14 thuật ngữ lập trình chứa ký tự đặc biệt trong TextPreprocessor.");
        addStyledTable(doc,
                Arrays.asList("Thuật ngữ gốc", "Token chuẩn hóa", "Thuật ngữ gốc", "Token chuẩn hóa"),
                Arrays.asList(
                        Arrays.asList("c++", "cpp_lang", "c#", "csharp_lang"),
                        Arrays.asList("f#", "fsharp_lang", "asp.net", "aspnet_fw"),
                        Arrays.asList(".net", "dotnet_fw", "node.js", "nodejs_rt"),
                        Arrays.asList("react.js", "reactjs_fw", "angular.js", "angularjs_fw"),
                        Arrays.asList("vue.js", "vuejs_fw", "objective-c", "objectivec_lang"),
                        Arrays.asList("pl/sql", "plsql_lang", "t-sql", "tsql_lang"),
                        Arrays.asList("utf-8", "utf8_enc", "tcp/ip", "tcpip_net")
                ),
                new int[]{2250, 2265, 2250, 2264});

        addH2(doc, "3.3. Thiết kế kiến trúc đường ống 6 giai đoạn và phân vùng HDFS");
        addBody(doc, "Hệ thống tổ chức theo kiến trúc hai module (mr-kmeans và web-demo) chạy qua 6 giai đoạn nối tiếp, tách bạch giữa tác vụ cục bộ (chuẩn hóa CSV đa dòng, khởi tạo mẫu tâm, phục vụ Web Demo) và tác vụ phân tán MapReduce trên YARN (tiền xử lý, đếm DF, vector hóa TF-IDF, lặp K-Means, gán cụm và Reduce-side Join Tags.csv).");

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.DIAGRAM_PIPELINE_E2E),
                "Hình 3.2: Sơ đồ đường ống xử lý dữ liệu End-to-End 6 giai đoạn với ranh giới Zero Tag Leakage.");

        addTableCaption(doc, "Bảng 3.4: Phân định vai trò xử lý cục bộ và xử lý phân tán MapReduce qua 6 giai đoạn.");
        addStyledTable(doc,
                Arrays.asList("Giai đoạn", "Lớp / MapReduce Job", "Chế độ chạy", "Chức năng & Kỹ thuật chính"),
                Arrays.asList(
                        Arrays.asList("Stage 1", "PrepareDataTool", "Cục bộ (Java CLI)",
                                "Đọc stream Questions.csv (ISO-8859-1) & Tags.csv bằng Commons CSV, lọc 2013–2016 / ClosedDate=NA / Score≥1 → questions.tsv & tags.csv."),
                        Arrays.asList("Stage 2a", "CleanAndDfJob", "Phân tán YARN (Map + Reduce)",
                                "Làm sạch HTML/code, sinh Unigram+Bigram (Title×2), MultipleOutputs tách cleaned/docs, In-Mapper DF + lọc [minDf, 0,5×N] → Top-15.000 vocab.tsv."),
                        Arrays.asList("Stage 2b", "TfIdfVectorizeJob", "Phân tán YARN (Map-only)",
                                "Nạp vocab.tsv qua DistributedCache, tính Sublinear TF-IDF & chuẩn hóa L2 → SequenceFile<IntWritable, SparseVectorWritable>."),
                        Arrays.asList("Stage 3", "CentroidInitTool", "Client đọc HDFS",
                                "Lấy mẫu tối đa 10.000 vector (seed=2026) từ SequenceFile, khởi tạo K tâm theo random hoặc biến thể K-Means++ → iter_0/centroids.tsv."),
                        Arrays.asList("Stage 4", "KMeansDriver (3 mode)", "Phân tán YARN (Lặp Map–Reduce)",
                                "Phân phát centroids qua DistributedCache, hỗ trợ basic / combiner / inmapper, chống cụm rỗng, xuất iter_N & metrics_iter.json."),
                        Arrays.asList("Stage 5", "ClusterAssignJob + TagJoinEvalJob + MetricsExporter", "Phân tán YARN + Tổng hợp",
                                "Map-only gán cụm cuối; Reduce-side Join (MultipleInputs) với tags.csv (Zero Tag Leakage); tính 7 chỉ số đánh giá & xuất JSON web-data/."),
                        Arrays.asList("Stage 6", "WebDemoApp + ChartExporter + DocxReportGenerator", "Container Javalin & Builder",
                                "Hiển thị Dashboard 4 tab + Live Predictor; xuất 9 biểu đồ/sơ đồ 300 DPI và sinh báo cáo Word .docx.")
                ),
                new int[]{1100, 2100, 1700, 4129});

        addTableCaption(doc, "Bảng 3.5: Quy ước cấu trúc thư mục HDFS (/duckmeans/) và định dạng lưu trữ tương ứng.");
        addStyledTable(doc,
                Arrays.asList("Đường dẫn HDFS", "Định dạng tệp", "Schema / Nội dung lưu trữ"),
                Arrays.asList(
                        Arrays.asList("/duckmeans/raw/questions.tsv", "UTF-8 TSV (1 dòng/câu)",
                                full ? "id \\t year \\t score \\t title_clean_ws \\t body_clean_ws (335.535 dòng, 521,12 MiB)"
                                        : "id \\t year \\t score \\t title_clean_ws \\t body_clean_ws (" + fmtInt(sampleSize) + " dòng)"),
                        Arrays.asList("/duckmeans/raw/tags.csv", "UTF-8 CSV (có tiêu đề)",
                                "Id,Tag (" + fmtInt(writtenTags) + " dòng thẻ hậu kiểm; 17,59 MiB; cô lập tới Stage 5)"),
                        Arrays.asList("/duckmeans/cleaned/docs/", "UTF-8 Text (MultipleOutputs)",
                                "Văn bản đã làm sạch: docId \\t term1:tf1,term2:tf2,... (loại câu < 5 token; 315,8 MiB)."),
                        Arrays.asList("/duckmeans/cleaned/df_tmp/", "UTF-8 Text (MapReduce)",
                                "Dữ liệu trung gian dùng để tính tần suất tài liệu (DF) cho bộ lọc từ điển (98,6 MiB; cùng docs/ tạo tổng 414,4 MiB của /duckmeans/cleaned/)."),
                        Arrays.asList("/duckmeans/vocab/vocab.tsv", "UTF-8 TSV (15.000 dòng)", "term \\t termId (0..14999) \\t df \\t idf (533,8 KiB)"),
                        Arrays.asList("/duckmeans/vectors/", "Binary SequenceFile",
                                full ? "Key: IntWritable (docId), Value: SparseVectorWritable (62,62 MiB, 4 tệp part-m / 4 InputSplit)"
                                        : "Key: IntWritable (docId), Value: SparseVectorWritable (L2-normalized)"),
                        Arrays.asList("/duckmeans/runs/", "Thư mục cha các lượt chạy",
                                "Tổng dung lượng 1,1 GiB của tất cả các lượt chạy khảo sát K và đối chiếu Shuffle/khởi tạo."),
                        Arrays.asList("/duckmeans/runs/<runId>/", "TSV + JSON + Text",
                                "Kết quả một lượt chạy: centroids/, assign/, tag_counts/, eval/ (clusters.json, heatmap.json, summary.json) và metrics_iter.json (ví dụ phase2_k15_inmapper/ chiếm 122,5 MiB: assign/ 7,2 MiB, centroids/ 101,6 MiB, tag_counts/ 13,7 MiB, eval/ 65,8 KiB, metrics_iter.json 6,4 KiB)."),
                        Arrays.asList("/duckmeans/live/", "HDFS riêng cho Demo rút gọn", "Vùng chạy riêng demo 5.000 câu (25,1 MiB), tách biệt khỏi kết quả chính.")
                ),
                new int[]{2700, 2000, 4329});

        addH2(doc, "3.4. Thiết kế Custom Writable, chống cụm rỗng và bảo đảm Zero Tag Leakage");
        addBodyRich(doc, "Hai lớp tuần tự hóa nhị phân tự định nghĩa trong package com.duckmeans.model là SparseVectorWritable và ClusterPartialSumWritable. Thay vì lưu mảng đặc 15.000 float (60.000 byte/tài liệu), SparseVectorWritable chỉ lưu hai mảng song song cho các chiều khác 0 (int[] indices tăng dần và float[] values) cùng mã hóa VInt delta-encoding (delta_{i} = indices[i] − indices[i−1]). Với toàn bộ "
                + fmtInt(evalDocs) + " vector hợp lệ, dung lượng lưu trữ trên HDFS chỉ chiếm 62,62 MiB SequenceFile (trung bình ~196 byte/tài liệu thay vì 60.000 byte mảng đặc).");

        addCodeBox(doc, "Minh họa 3.1: Cấu trúc tuần tự hóa nhị phân của SparseVectorWritable & ClusterPartialSumWritable",
                Arrays.asList(
                        "SparseVectorWritable { indices = [12, 45, 310, 1024], values = [0.60f, 0.50f, 0.45f, 0.43f] }",
                        "  -> Ghi VInt(length = 4)",
                        "  -> Ghi delta indices bằng VInt:  12 (1B),  45-12=33 (1B),  310-45=265 (2B),  1024-310=714 (2B)",
                        "  -> Ghi mảng values (4 × 4B float = 16B)  ==>  Tổng 23 byte (thay vì 60.000 byte mảng đặc)",
                        "",
                        "ClusterPartialSumWritable { long count, SparseVectorWritable sumVector }",
                        "  -> Ghi VLong(count) + sumVector.write(out)  (dùng chung cho Basic, Combiner và In-Mapper)"
                ));

        addBodyRich(doc, "Cơ chế chống cụm rỗng và kỷ luật Zero Tag Leakage: Nếu tại vòng t một cụm k không nhận được điểm nào từ Reducer, KMeansDriver giữ lại tâm cụm c_{k}^{(t−1)} của vòng trước (chuẩn hóa L2) để duy trì đủ K cụm đầu ra. Về tách biệt nhãn, các package com.duckmeans.text, com.duckmeans.tfidf và com.duckmeans.kmeans không nhận tham số đường dẫn hay đọc Tags.csv; chỉ sau khi KMeansDriver kết thúc, ClusterAssignJob xuất (docId, clusterId, cosineSim) và TagJoinEvalJob mới dùng MultipleInputs nối Reduce-side với /duckmeans/raw/tags.csv.");

        addH2(doc, "3.5. Tổ chức mã nguồn đa module Maven và chiến lược kiểm thử tự động");
        addBody(doc, "Dự án quản lý bằng Maven đa module (parent pom.xml thống nhất Java 8 và UTF-8) gồm 2 module mr-kmeans và web-demo. Đối chiếu báo cáo Maven Surefire trên cả hai module, hệ thống có 9 lớp kiểm thử với tổng cộng 27 bài kiểm thử JUnit 5 (24 bài trong mr-kmeans và 3 bài trong web-demo); cả 9 lớp ghi nhận 0 lỗi, 0 thất bại và 0 bài bị bỏ qua (Bảng 3.6):");

        addTableCaption(doc, "Bảng 3.6: Kết quả kiểm thử tự động JUnit 5 trên 9 lớp kiểm thử (27 bài kiểm thử theo Maven Surefire).");
        addStyledTable(doc,
                Arrays.asList("Module", "Lớp kiểm thử (JUnit 5)", "Số bài", "Phạm vi kiểm chứng"),
                Arrays.asList(
                        Arrays.asList("mr-kmeans", "SanityTest", "1", "Kiểm tra môi trường JVM và nạp phụ thuộc cơ bản."),
                        Arrays.asList("mr-kmeans", "PrepareDataToolTest", "5", "Đọc ISO-8859-1, CSV đa dòng, lọc năm/Score/ClosedDate và lấy mẫu phân tầng."),
                        Arrays.asList("mr-kmeans", "TextPreprocessorTest", "6", "Lọc HTML, giữ inline <code> ≤ 40 ký tự, 14 thuật ngữ đặc thù, Title×2, Unigram+Bigram."),
                        Arrays.asList("mr-kmeans", "WritableTest", "3", "Round-trip VInt delta-encoding cho SparseVectorWritable và ClusterPartialSumWritable."),
                        Arrays.asList("mr-kmeans", "TfIdfPipelineTest", "2", "Chạy LocalJobRunner xác minh CleanAndDfJob, MultipleOutputs, lọc DF và chuẩn L2."),
                        Arrays.asList("mr-kmeans", "KMeansDriverTest", "3", "Đối chiếu 3 chế độ basic/combiner/inmapper trên LocalJobRunner và cơ chế chống cụm rỗng."),
                        Arrays.asList("mr-kmeans", "MetricsExporterTest", "2", "Xác minh ClusterAssignJob, Reduce-side Join Tags.csv, Single-Label Proxy và 7 độ đo."),
                        Arrays.asList("mr-kmeans", "ReportGeneratorTest", "2", "Kiểm tra xuất 9 PNG 300 DPI, chuẩn A4, 3 trường OOXML TOC và CLI PipelineMain."),
                        Arrays.asList("web-demo", "WebDemoAppTest", "3", "Kiểm thử HTTP trên 6 REST API của Javalin, gồm cả kịch bản dự đoán và no_match."),
                        Arrays.asList("Tổng cộng", "9 lớp kiểm thử", "27", "27/27 đạt (0 lỗi, 0 thất bại, 0 bài bị bỏ qua).")
                ),
                new int[]{1300, 2200, 900, 4629});

        addH2(doc, "3.6. Kiến trúc Web Demo Javalin 4.6.8 và Live Predictor");
        addBody(doc, "Module web-demo xây dựng bằng Javalin 4.6.8 trên Java 8 [11] (tệp shaded JAR 5,68 MiB sau khi loại trừ Hadoop, Apache POI và JFreeChart; giới hạn RAM -Xmx256m). Kịch bản khởi động container sao chép JAR sang /tmp/web-demo-1.0.0.jar kèm cờ -Dsun.zip.disableMemoryMapping=true để tránh lỗi SIGBUS khi ghi đè volume. Lớp PredictorService nạp sẵn vocab.tsv, centroids_final.tsv và clusters.json, tái sử dụng trực tiếp TextPreprocessor từ mr-kmeans để đồng nhất phép biến đổi TF-IDF L2. Giao diện đóng gói cục bộ Chart.js 4.4.3 (/vendor/chart.umd.min.js) nhằm hoạt động không cần Internet.");

        addTableCaption(doc, "Bảng 3.7: Đặc tả 6 điểm cuối REST API của ứng dụng Web Demo Javalin 4.6.8.");
        addStyledTable(doc,
                Arrays.asList("Phương thức & Đường dẫn", "Nguồn dữ liệu", "Chức năng phục vụ giao diện Web Demo"),
                Arrays.asList(
                        Arrays.asList("GET /api/overview", "summary.json",
                                "Trả về thông số thực nghiệm (" + fmtInt(sampleSize) + " câu hỏi, 2013–2016, seed=2026), K* = " + kSelected + " và KPI tổng hợp."),
                        Arrays.asList("GET /api/k-sweep", "k_sweep.json", "Cung cấp dữ liệu vẽ biểu đồ Elbow (Cosine Inertia) và Silhouette/Purity/NMI/ARI theo K."),
                        Arrays.asList("GET /api/clusters", "clusters.json",
                                "Trả về hồ sơ " + kSelected + " cụm: tên tiếng Việt, Top-15 từ khóa, Top-10 Tags và Top-5 câu hỏi đại diện."),
                        Arrays.asList("GET /api/heatmap", "heatmap.json", "Trả về ma trận tần suất thô và chuẩn hóa theo hàng Cụm × Top-12 Tags."),
                        Arrays.asList("GET /api/benchmarks", "benchmarks.json", "Trả về bộ đếm Hadoop Counters của 3 chế độ Shuffle và lịch sử 20 vòng Random vs Biến thể K-Means++."),
                        Arrays.asList("POST /api/predict", "vocab.tsv + centroids_final.tsv + clusters.json", "Nhận {title, body}, vector hóa TF-IDF L2, trả về cụm dự đoán, Top-3 độ tương đồng cosine, Top-10 từ khóa khớp và 3 câu hỏi đại diện của cụm dự đoán (xử lý no_match nếu không khớp từ điển).")
                ),
                new int[]{2300, 2100, 4629});
    }

    // ==================== CHAPTER 4 ====================

    private static void writeChapter4(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      MetricsExporter.KSweepData kSweep,
                                      MetricsExporter.ClustersData clusters,
                                      MetricsExporter.HeatmapData heatmap,
                                      MetricsExporter.BenchmarksData benchmarks,
                                      Path chartsDir,
                                      Path screenshotsDir) throws IOException {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 335443;
        int kSelected = summary != null ? summary.getKSelected() : 15;
        int vocabSize = summary != null ? summary.getVocabSize() : 15000;
        long seed = summary != null ? summary.getSeed() : 2026L;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        boolean full = isFullDataset(sampleSize);

        addChapterTitle(doc, "CHƯƠNG 4: CÀI ĐẶT THỰC NGHIỆM, KẾT QUẢ VÀ ĐÁNH GIÁ", true);

        addH2(doc, "4.1. Môi trường triển khai Docker Hadoop 3.3.6 và kiểm thử tự động");
        addBody(doc, "Mã nguồn được biên dịch bằng Docker Maven 3.9 + OpenJDK 8 (maven:3.9-eclipse-temurin-8) và đạt 27/27 bài kiểm thử trên 9 lớp JUnit 5 (Bảng 3.6). Hai nhịp thực nghiệm chính chạy trên cụm Apache Hadoop 3.3.6 gồm 4 container Docker (namenode, datanode, resourcemanager, nodemanager) và 1 container web-demo. Biến môi trường HADOOP_CLIENT_OPTS cấu hình -Xmx2560m cho bước tổng hợp cục bộ MetricsExporter trên "
                + fmtInt(evalDocs) + " vector, trong khi các container YARN giữ mức -Xmx768m.");

        addTableCaption(doc, "Bảng 4.1: Cấu hình phần cứng máy thử nghiệm, phiên bản phần mềm và tham số tài nguyên YARN/MapReduce.");
        addStyledTable(doc,
                Arrays.asList("Hạng mục cấu hình", "Thông số thực tế triển khai"),
                Arrays.asList(
                        Arrays.asList("Máy chủ vật lý (Host)", "Windows OS, 15,9 GB RAM vật lý, Docker Engine 29.10.1"),
                        Arrays.asList("Ngôn ngữ & Build Tool", "Java 8 (Eclipse Temurin 8), Apache Maven 3.9 (2 module: mr-kmeans, web-demo)"),
                        Arrays.asList("Nền tảng Big Data", "Apache Hadoop 3.3.6 (HDFS + YARN + MapReduce v2) [5]"),
                        Arrays.asList("Thư viện Java chính", "Apache Commons CSV 1.10.0, Gson 2.10.1, Javalin 4.6.8, JFreeChart 1.5.4, Apache POI 5.2.5, JUnit 5.10.2"),
                        Arrays.asList("Tài nguyên NodeManager", "yarn.nodemanager.resource.memory-mb = 4.096 MB, cpu-vcores = 4, vmem-check-enabled = false"),
                        Arrays.asList("Tài nguyên Map / Reduce / AM / Client", "map.memory = 1.024 MB (-Xmx768m), reduce.memory = 1.024 MB (-Xmx768m), AM = 512 MB (-Xmx384m), Client = -Xmx2560m"),
                        Arrays.asList("Tham số mô hình chính",
                                fmtInt(sampleSize) + " câu sau lọc (" + fmtInt(evalDocs) + " vector, " + yearRange + ", seed = " + seed
                                        + "), V = " + fmtInt(vocabSize) + " (minDf = 5, maxDf = 50%), tol = 10⁻⁴, maxIter = 20")
                ),
                new int[]{2900, 6129});

        addTableCaption(doc, "Bảng 4.2: Kiến trúc 5 container Docker triển khai cụm Hadoop 3.3.6 và Web Demo.");
        addStyledTable(doc,
                Arrays.asList("Container / Dịch vụ", "Image Docker", "Tài nguyên & Cổng giao tiếp", "Vai trò vận hành"),
                Arrays.asList(
                        Arrays.asList("duckmeans-namenode", "apache/hadoop:3.3.6", "Web UI :9870, RPC nội bộ :9000", "Quản lý không gian tên HDFS (/duckmeans/) và siêu dữ liệu block."),
                        Arrays.asList("duckmeans-datanode", "apache/hadoop:3.3.6", "Volume datanode_data (rep = 1)", "Lưu trữ các khối SequenceFile vector và dữ liệu trung gian trên HDFS."),
                        Arrays.asList("duckmeans-resourcemanager", "apache/hadoop:3.3.6", "YARN UI :8088 (host :18088)",
                                full ? "Điều phối Capacity Scheduler và quản lý 180 ứng dụng YARN." : "Điều phối Capacity Scheduler và quản lý các ứng dụng YARN."),
                        Arrays.asList("duckmeans-nodemanager", "apache/hadoop:3.3.6", "4.096 MB RAM, 4 vCPU", "Thực thi các container ApplicationMaster, Map và Reduce."),
                        Arrays.asList("duckmeans-web-demo", "eclipse-temurin:8-jre", "Web UI :8080 (host :18080, -Xmx256m)", "Phục vụ Dashboard 4 tab, Chart.js offline và Live Predictor.")
                ),
                new int[]{2100, 1850, 2250, 2829});

        // Experiment 1: K-Sweep
        addH2(doc, headingExp1(sampleSize));
        String phase1Intro = full
                ? "Ở Nhịp 1 (run_phase1_ksweep.ps1 -SampleSize 2000000), hệ thống trích lọc toàn bộ " + fmtInt(sampleSize)
                + " câu hỏi hợp lệ giai đoạn " + yearRange + " (521,12 MiB questions.tsv) và 1.035.128 dòng thẻ hậu kiểm, đưa lên HDFS và chạy chuỗi MapReduce TF-IDF sinh ra "
                + fmtInt(evalDocs) + " vector L2 lưu trong 62,62 MiB SequenceFile (4 InputSplit HDFS, V = " + fmtInt(vocabSize)
                + "). Tiếp theo, hệ thống khảo sát K ∈ {8, 10, 12, 15} với cấu hình thống nhất (biến thể K-Means++, chế độ In-Mapper Combining, tol = 10⁻⁴, maxIter = 20). Nhịp 1 thực thi 94 Job MapReduce trong 36 phút 41 giây."
                : "Ở Nhịp 1 (run_phase1_ksweep.ps1), sau khi chuẩn hóa " + fmtInt(sampleSize) + " câu hỏi và chạy chuỗi MapReduce TF-IDF sinh ra "
                + fmtInt(evalDocs) + " vector L2 (V = " + fmtInt(vocabSize) + "), hệ thống khảo sát K ∈ {8, 10, 12, 15} bằng biến thể K-Means++ và chế độ In-Mapper Combining (tol = 10⁻⁴, maxIter = 20).";
        addBody(doc, phase1Intro);

        if (kSweep != null && kSweep.getCandidates() != null && !kSweep.getCandidates().isEmpty()) {
            addTableCaption(doc, captionTable43(sampleSize));
            List<List<String>> rows = new ArrayList<>();
            for (MetricsExporter.KSweepCandidate c : kSweep.getCandidates()) {
                rows.add(Arrays.asList(
                        c.getK() == kSelected ? (c.getK() + " ★") : Integer.toString(c.getK()),
                        Integer.toString(c.getIterations()),
                        c.isConverged() ? "Có" : "MaxIter",
                        fmtDec(c.getCosineInertia(), 2),
                        fmtDec(c.getSilhouette(), 4),
                        fmtDec(c.getDaviesBouldin(), 4),
                        fmtDec(c.getPurity(), 4),
                        fmtDec(c.getNmi(), 4),
                        fmtDec(c.getAri(), 4),
                        fmtDec(c.getVMeasure(), 4),
                        fmtDec(c.getDurationMs() / 1000.0, 1) + "s"
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("K", "Vòng", "Trạng thái", "Inertia ↓", "Silhouette ↑", "DBI ↓", "Purity ↑", "NMI ↑", "ARI ↑", "V-Meas. ↑", "T.gian"),
                    rows,
                    new int[]{560, 560, 780, 980, 960, 820, 860, 820, 820, 920, 949},
                    TableKeepMode.KEEP_ALL);

            if (summary != null) {
                addBody(doc, "Nhận xét lựa chọn số cụm: Trong bốn giá trị K được khảo sát (8, 10, 12 và 15), K = " + kSelected
                        + " đạt Silhouette cao nhất (" + fmtDec(summary.getSilhouette(), 4)
                        + ") và Davies–Bouldin thấp nhất (" + fmtDec(summary.getDaviesBouldin(), 4)
                        + "). Tuy nhiên, giá trị Silhouette trên mẫu phân tầng 5.000 vector vẫn gần 0, cho thấy mức tách biệt giữa các cụm theo khoảng cách cosine còn yếu và còn sự chồng lấn. Cả bốn cấu hình đều dừng ở giới hạn 20 vòng trước khi đạt ngưỡng hội tụ tol = 10⁻⁴. Vì vậy, nghiên cứu chọn K = "
                        + kSelected + " cho các thí nghiệm tiếp theo trong phạm vi khảo sát này; cần thử thêm các giá trị K lớn hơn và lặp lại với nhiều lần khởi tạo để đánh giá độ ổn định của lựa chọn.");
                addBody(doc, "Vai trò của Tags.csv khi chốt K và quan hệ NMI – V-Measure: Báo cáo tự động ksweep_summary.md đề xuất K = " + kSelected
                        + " dựa hoàn toàn trên chỉ số nội bộ Silhouette (không dùng nhãn). Trên tập hậu kiểm Single-Label Proxy gồm "
                        + fmtInt(summary.getSingleLabelProxyCount()) + " câu hỏi (trong tổng số " + fmtInt(summary.getTotalEvaluatedDocs())
                        + " vector đánh giá), K = " + kSelected + " cũng ghi nhận Purity = " + fmtDec(summary.getPurity(), 4)
                        + ", NMI = " + fmtDec(summary.getNmi(), 4) + ", ARI = " + fmtDec(summary.getAri(), 4)
                        + " và V-Measure = " + fmtDec(summary.getVMeasure(), 4)
                        + ". Cần lưu ý minh bạch rằng mặc dù Tags.csv không tham gia huấn luyện tâm cụm, việc tham khảo đồng thời các chỉ số ngoài khi đối chiếu các ứng viên K có thể ảnh hưởng tới quyết định chọn mô hình. Ngoài ra, hai cột NMI và V-Measure có giá trị trùng nhau ở cả bốn hàng vì NMI sử dụng chuẩn hóa trung bình cộng entropy theo công thức ở Mục 2.5.2 [12].");
            }
        }

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_K_SWEEP),
                "Hình 4.1: Đồ thị khảo sát số cụm K theo Cosine Inertia (Elbow) và Silhouette Score.");

        // Experiment 2: Shuffle Benchmark
        addH2(doc, "4.3. Thí nghiệm 2 — Tối ưu pha Shuffle trong MapReduce (Hadoop Counters)");
        addBody(doc, "Thí nghiệm 2 cố định cùng một tệp tâm cụm khởi tạo iter_0/centroids.tsv tại K* = " + kSelected
                + " (seed = " + seed + ") và chạy lần lượt ba chế độ MapReduce: basic (No-Combiner), combiner (Standard Combiner) và inmapper (In-Mapper Combining) qua 20 vòng lặp. Nhịp 2 thực thi 86 Job MapReduce trên YARN trong 30 phút 33 giây. Bảng 4.4 tổng hợp các bộ đếm TaskCounter trích xuất trực tiếp từ benchmarks.json; đơn vị MiB được tính bằng số byte chia cho 1.048.576.");

        if (benchmarks != null && benchmarks.getShuffleComparison() != null && !benchmarks.getShuffleComparison().isEmpty()) {
            addTableCaption(doc, captionTable44(kSelected));
            List<List<String>> rows = new ArrayList<>();
            MetricsExporter.ShuffleBenchmarkEntry basicEntry = null;
            MetricsExporter.ShuffleBenchmarkEntry combEntry = null;
            MetricsExporter.ShuffleBenchmarkEntry inmapperEntry = null;
            double maxDiff = 0.0;
            for (MetricsExporter.ShuffleBenchmarkEntry e : benchmarks.getShuffleComparison()) {
                if ("basic".equalsIgnoreCase(e.getMode())) {
                    basicEntry = e;
                } else if ("combiner".equalsIgnoreCase(e.getMode())) {
                    combEntry = e;
                } else if ("inmapper".equalsIgnoreCase(e.getMode())) {
                    inmapperEntry = e;
                }
                maxDiff = Math.max(maxDiff, Math.abs(e.getMaxCentroidCosineDiff()));
                rows.add(Arrays.asList(
                        e.getMode(),
                        Integer.toString(e.getIterations()),
                        fmtInt(e.getTotalMapOutputRecords()),
                        fmtDec(e.getTotalMapOutputBytes() / (1024.0 * 1024.0), 2) + " MiB",
                        fmtDec(e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0), 2) + " MiB",
                        fmtInt(e.getTotalCombineInputRecords()) + " / " + fmtInt(e.getTotalCombineOutputRecords()),
                        fmtDec(e.getTotalDurationMs() / 1000.0, 1) + "s",
                        fmtSci(e.getMaxCentroidCosineDiff())
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("Chế độ", "Vòng", "Map Out Recs", "Map Out (MiB)", "Reduce Shuffle", "Combine In / Out", "T.gian", "Sai khác tâm"),
                    rows,
                    new int[]{940, 520, 1220, 1220, 1240, 1580, 880, 1429},
                    TableKeepMode.KEEP_ALL);

            if (basicEntry != null && inmapperEntry != null && basicEntry.getTotalMapOutputRecords() > 0) {
                double recRed = 100.0 * (1.0 - (double) inmapperEntry.getTotalMapOutputRecords() / basicEntry.getTotalMapOutputRecords());
                double mapByteRed = basicEntry.getTotalMapOutputBytes() > 0
                        ? 100.0 * (1.0 - (double) inmapperEntry.getTotalMapOutputBytes() / basicEntry.getTotalMapOutputBytes())
                        : 0.0;
                double shufRed = basicEntry.getTotalReduceShuffleBytes() > 0
                        ? 100.0 * (1.0 - (double) inmapperEntry.getTotalReduceShuffleBytes() / basicEntry.getTotalReduceShuffleBytes())
                        : 0.0;
                long splitsPerIter = Math.max(1L, Math.round(
                        (double) inmapperEntry.getTotalMapOutputRecords() / Math.max(1L, (long) kSelected * inmapperEntry.getIterations())));
                double basicSec = basicEntry.getTotalDurationMs() / 1000.0;
                double inmapperSec = inmapperEntry.getTotalDurationMs() / 1000.0;
                double timeSavedPct = basicEntry.getTotalDurationMs() > 0
                        ? 100.0 * (double) (basicEntry.getTotalDurationMs() - inmapperEntry.getTotalDurationMs()) / basicEntry.getTotalDurationMs()
                        : 0.0;

                addBody(doc, "Trong " + inmapperEntry.getIterations() + " vòng lặp tại K = " + kSelected
                        + " (" + fmtInt(basicEntry.getTotalMapInputRecords()) + " lượt đọc Map Input trên " + splitsPerIter
                        + " InputSplit/vòng), cả Standard Combiner và In-Mapper Combining đều giảm " + fmtDec(shufRed, 2)
                        + "% số byte Reduce Shuffle so với basic (từ " + fmtDec(basicEntry.getTotalReduceShuffleBytes() / (1024.0 * 1024.0), 2)
                        + " MiB xuống " + fmtDec(inmapperEntry.getTotalReduceShuffleBytes() / (1024.0 * 1024.0), 2)
                        + " MiB). Riêng In-Mapper Combining giảm số bản ghi Mapper phát ra " + fmtDec(recRed, 2)
                        + "% (từ " + fmtInt(basicEntry.getTotalMapOutputRecords()) + " xuống " + fmtInt(inmapperEntry.getTotalMapOutputRecords())
                        + " bản ghi, đúng " + splitsPerIter + " × " + kSelected + " × " + inmapperEntry.getIterations()
                        + ") và giảm " + fmtDec(mapByteRed, 2) + "% Map Output Bytes (từ "
                        + fmtDec(basicEntry.getTotalMapOutputBytes() / (1024.0 * 1024.0), 2) + " MiB xuống "
                        + fmtDec(inmapperEntry.getTotalMapOutputBytes() / (1024.0 * 1024.0), 2)
                        + " MiB) nhờ tích lũy tổng vector trong RAM trước khi ghi.");

                String combClause = combEntry != null
                        ? "Ở chế độ combiner, Mapper vẫn phát toàn bộ " + fmtInt(combEntry.getTotalMapOutputRecords())
                        + " bản ghi (" + fmtDec(combEntry.getTotalMapOutputBytes() / (1024.0 * 1024.0), 2)
                        + " MiB) rồi mới nén xuống " + fmtInt(combEntry.getTotalCombineOutputRecords())
                        + " bản ghi ở pha Combine (thời gian chạy " + fmtDec(combEntry.getTotalDurationMs() / 1000.0, 1) + " giây). "
                        : "";
                addBody(doc, combClause + "Trong lần đo trên một máy, thời gian chạy giảm từ " + fmtDec(basicSec, 1)
                        + " xuống " + fmtDec(inmapperSec, 1) + " giây, tương ứng " + fmtDec(timeSavedPct, 2)
                        + "% (trung bình " + fmtDec(inmapperSec / Math.max(1, inmapperEntry.getIterations()), 1)
                        + " giây cho mỗi vòng lặp ở chế độ inmapper). Sai khác cosine lớn nhất giữa các tâm cuối của ba chế độ xấp xỉ "
                        + fmtSciPretty(maxDiff)
                        + ". Giới hạn của phép đo hiện tại là bộ đếm mới ghi nhận Map Output Bytes, Reduce Shuffle Bytes và tổng thời gian toàn vòng chứ chưa đo tách riêng số byte ghi đĩa cục bộ hay thời gian khởi tạo JVM; để đánh giá mức tăng tốc thực tế trên cụm nhiều máy, cần đo lặp lại ở các quy mô cụm khác nhau.");
            }
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_SHUFFLE_COUNTERS),
                "Hình 4.2: Biểu đồ đối chiếu Map Output Records và Reduce Shuffle (MiB) giữa 3 chế độ MapReduce.");

        // Experiment 3: Init Benchmark
        addH2(doc, "4.4. Thí nghiệm 3 — So sánh khởi tạo Random Init và Biến thể K-Means++");
        addBody(doc, "Thí nghiệm 3 so sánh hai phương pháp khởi tạo tâm cụm (Random Init và biến thể K-Means++ lấy mẫu theo bình phương khoảng cách cosine trên tập mẫu tối đa 10.000 vector trong CentroidInitTool) với cùng seed = "
                + seed + ", K* = " + kSelected + " và chế độ inmapper qua 20 vòng lặp MapReduce trên " + fmtInt(evalDocs) + " vector.");

        if (benchmarks != null && benchmarks.getInitComparison() != null && !benchmarks.getInitComparison().isEmpty()) {
            addTableCaption(doc, "Bảng 4.5: So sánh tổng hợp hiệu quả hội tụ và chất lượng phân cụm giữa Random Init và Biến thể K-Means++.");
            List<List<String>> rows = new ArrayList<>();
            MetricsExporter.InitBenchmarkEntry randEntry = null;
            MetricsExporter.InitBenchmarkEntry kppEntry = null;
            for (MetricsExporter.InitBenchmarkEntry e : benchmarks.getInitComparison()) {
                if ("random".equalsIgnoreCase(e.getInitMethod())) {
                    randEntry = e;
                } else if ("kmeans++".equalsIgnoreCase(e.getInitMethod())) {
                    kppEntry = e;
                }
                double lastShift = getLastShift(e);
                rows.add(Arrays.asList(
                        "kmeans++".equalsIgnoreCase(e.getInitMethod()) ? "kmeans++ (biến thể)" : e.getInitMethod(),
                        Integer.toString(e.getIterations()),
                        e.isConverged() ? "Có" : "MaxIter",
                        fmtDec(e.getFinalInertia(), 2),
                        fmtSci(lastShift),
                        fmtDec(e.getPurity(), 4),
                        fmtDec(e.getNmi(), 4),
                        fmtDec(e.getDurationMs() / 1000.0, 1) + "s"
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("Khởi tạo", "Vòng", "Trạng thái", "Cosine Inertia ↓", "MaxShift cuối ↓", "Purity ↑", "NMI ↑", "T.gian"),
                    rows,
                    new int[]{1420, 620, 880, 1380, 1340, 1060, 1060, 1269},
                    TableKeepMode.KEEP_ALL);

            if (randEntry != null && kppEntry != null) {
                writeInitMilestoneTable(doc, randEntry, kppEntry);

                double randLastShift = getLastShift(randEntry);
                double kppLastShift = getLastShift(kppEntry);
                double kppLastCounterSse = getLastSse(kppEntry);
                double randLastCounterSse = getLastSse(randEntry);

                addBody(doc, "Ghi chú đối chiếu Bảng 4.5 và Bảng 4.6: Trong quá trình lặp, KMeansInMapper cộng dồn khoảng cách cosine từ từng vector tới tâm đầu vòng vào bộ đếm SSE_SCALED (có làm tròn ở mức 10⁻⁶), tạo ra giá trị vòng 20 là "
                        + fmtDec(kppLastCounterSse, 2) + " cho biến thể K-Means++ và " + fmtDec(randLastCounterSse, 2)
                        + " cho Random Init. Sau khi kết thúc vòng 20, bước đánh giá MetricsExporter gán lại toàn bộ vector theo bộ tâm cuối đã cập nhật và tính lại tổng khoảng cách cosine (Cosine Inertia), cho kết quả lần lượt là "
                        + fmtDec(kppEntry.getFinalInertia(), 2) + " và " + fmtDec(randEntry.getFinalInertia(), 2) + ".");

                if (kppEntry.getFinalInertia() <= randEntry.getFinalInertia()) {
                    double inertiaGain = randEntry.getFinalInertia() - kppEntry.getFinalInertia();
                    double purityGainPct = (kppEntry.getPurity() - randEntry.getPurity()) * 100.0;
                    addBody(doc, "Với seed = " + seed + ", biến thể K-Means++ đạt Cosine Inertia cuối thấp hơn "
                            + fmtDec(inertiaGain, 2) + " đơn vị (" + fmtDec(kppEntry.getFinalInertia(), 2)
                            + " so với " + fmtDec(randEntry.getFinalInertia(), 2)
                            + ") và Purity chênh lệch " + fmtSignedDec(purityGainPct, 2)
                            + " điểm phần trăm (" + fmtDec(kppEntry.getPurity(), 4) + " so với " + fmtDec(randEntry.getPurity(), 4)
                            + "), MaxShift cuối " + fmtSci(kppLastShift) + " so với " + fmtSci(randLastShift)
                            + ". Cần lặp lại thí nghiệm trên nhiều hạt giống độc lập để đánh giá độ ổn định.");
                } else {
                    double inertiaDiff = kppEntry.getFinalInertia() - randEntry.getFinalInertia();
                    double purityDiffPct = (randEntry.getPurity() - kppEntry.getPurity()) * 100.0;
                    double nmiDiff = randEntry.getNmi() - kppEntry.getNmi();
                    addBody(doc, "Với seed = " + seed + ", Random Init đạt Cosine Inertia cuối thấp hơn "
                            + fmtDec(inertiaDiff, 2) + " đơn vị (" + fmtDec(randEntry.getFinalInertia(), 2)
                            + " so với " + fmtDec(kppEntry.getFinalInertia(), 2)
                            + "), Purity cao hơn " + fmtDec(purityDiffPct, 2) + " điểm phần trăm ("
                            + fmtDec(randEntry.getPurity(), 4) + " so với " + fmtDec(kppEntry.getPurity(), 4)
                            + "), NMI cao hơn " + fmtDec(nmiDiff, 4) + " ("
                            + fmtDec(randEntry.getNmi(), 4) + " so với " + fmtDec(kppEntry.getNmi(), 4)
                            + ") và MaxShift cuối nhỏ hơn (" + fmtSci(randLastShift) + " so với " + fmtSci(kppLastShift)
                            + ") so với biến thể K-Means++. Cả hai cấu hình đều dừng sau 20 vòng trước khi đạt ngưỡng tol = 10⁻⁴ với thời gian chạy gần tương đương ("
                            + fmtDec(randEntry.getDurationMs() / 1000.0, 1) + " giây so với "
                            + fmtDec(kppEntry.getDurationMs() / 1000.0, 1) + " giây).");
                    addBodyRich(doc, "Giới hạn diễn giải: Một lần chạy duy nhất tại seed = " + seed
                            + " chưa đủ để kết luận phương pháp nào ổn định hơn hoặc xác định chắc chắn nguyên nhân chênh lệch. Ngoài ra, như đã nêu ở Mục 2.4, CentroidInitTool dùng trọng số bình phương khoảng cách cosine trên tập mẫu tối đa 10.000 vector — một biến thể có thể tăng xác suất chọn các điểm xa trung tâm so với trọng số tuyến tính theo d_{cos}. Để kiểm chứng giả thuyết về ảnh hưởng của điểm ngoại lai, cần phân tích trực tiếp các tâm khởi tạo.");
                    addBody(doc, "Lý do giữ cấu hình chính cho phần phân tích cụm và Web Demo: Dù với seed = " + seed
                            + " Random Init đạt Cosine Inertia thấp hơn đồng thời có Purity và NMI cao hơn biến thể K-Means++, nghiên cứu vẫn sử dụng biến thể K-Means++ cho phần phân tích "
                            + kSelected + " cụm và Web Demo để giữ cùng cấu hình với thí nghiệm khảo sát K và so sánh các chiến lược Shuffle. Để đánh giá độ ổn định của hai phương pháp khởi tạo, cần lặp lại thí nghiệm với nhiều seed độc lập và so sánh giá trị trung bình cùng độ lệch chuẩn của các chỉ số.");
                }
            }
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_INIT_CONVERGENCE),
                "Hình 4.3: Đường cong tổng khoảng cách cosine qua 20 vòng lặp giữa Random Init và Biến thể K-Means++.");

        // Experiment 4: Qualitative Cluster Profiles & Heatmap
        addH2(doc, headingExp4(kSelected));
        addBody(doc, "Sau khi kết thúc 20 vòng lặp tại K* = " + kSelected
                + ", ClusterAssignJob (Map-only) gán cụm cuối cho toàn bộ " + fmtInt(evalDocs)
                + " vector hợp lệ và TagJoinEvalJob (Reduce-side Join với Tags.csv) tổng hợp phân bố thẻ hậu kiểm. Bảng 4.7 trình bày hồ sơ "
                + kSelected + " cụm chủ đề cùng tên diễn giải tiếng Việt đặt theo từ khóa TF-IDF và Top Tags hậu kiểm.");

        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            addTableCaption(doc, captionTable47(clusters.getK()));
            List<List<String>> profileRows = new ArrayList<>();
            List<List<String>> repRows = new ArrayList<>();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                profileRows.add(Arrays.asList(
                        "C" + cp.getClusterId(),
                        cp.getLabel(),
                        fmtInt(cp.getSize()) + " (" + fmtDec(cp.getPercentage(), 2) + "%)",
                        formatKeywords(cp.getTopKeywords(), 8),
                        formatTags(cp.getTopTags(), 6)
                ));
                if (cp.getRepresentativeQuestions() != null && !cp.getRepresentativeQuestions().isEmpty()) {
                    int repTake = Math.min(2, cp.getRepresentativeQuestions().size());
                    for (int r = 0; r < repTake; r++) {
                        MetricsExporter.RepresentativeQuestion rq = cp.getRepresentativeQuestions().get(r);
                        String tagsStr = rq.getTags() != null && !rq.getTags().isEmpty()
                                ? String.join(", ", rq.getTags()) : "(không thẻ)";
                        repRows.add(Arrays.asList(
                                "C" + cp.getClusterId(),
                                Integer.toString(rq.getId()),
                                Integer.toString(rq.getYear()),
                                fmtDec(rq.getCosineSim(), 4),
                                rq.getTitle(),
                                tagsStr
                        ));
                    }
                }
            }
            addStyledTable(doc,
                    Arrays.asList("Cụm", "Tên chủ đề diễn giải", "Quy mô", "Top-8 từ khóa tâm cụm (TF-IDF)", "Top-6 Tags hậu kiểm thực tế"),
                    profileRows,
                    new int[]{640, 2150, 1280, 2580, 2379});

            if (!repRows.isEmpty()) {
                addH3(doc, "4.5.1. Danh sách câu hỏi lập trình tiêu biểu gần tâm cụm nhất");
                addBody(doc, "Bảng 4.8 liệt kê 2 câu hỏi có độ tương đồng cosine cao nhất tới tâm cụm của từng chủ đề trong "
                        + clusters.getClusters().size() + " cụm (tổng " + repRows.size()
                        + " câu hỏi) kèm bộ thẻ gốc từ Tags.csv để kiểm tra độ nhất quán ngữ nghĩa:");
                addTableCaption(doc, "Bảng 4.8: Danh sách các câu hỏi lập trình tiêu biểu gần tâm cụm nhất cho từng chủ đề.");
                addStyledTable(doc,
                        Arrays.asList("Cụm", "ID", "Năm", "Cosine", "Tiêu đề câu hỏi tiêu biểu", "Tags thực tế (Tags.csv)"),
                        repRows,
                        new int[]{640, 940, 680, 920, 3889, 1960},
                        TableKeepMode.KEEP_PAIRS);
            }
        }

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_CLUSTER_SIZES),
                "Hình 4.4: Biểu đồ phân bố kích thước (số lượng câu hỏi) trên từng cụm chủ đề tại K* = " + kSelected + ".");
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_HEATMAP),
                "Hình 4.5: Ma trận Heatmap phân bố chéo Cụm chủ đề × Top-12 Thẻ Tags (Zero Tag Leakage).");

        if (heatmap != null && heatmap.getTags() != null && !heatmap.getTags().isEmpty()) {
            writeDynamicQualitativeAnalysis(doc, summary, clusters, heatmap);
        }

        // Screenshots & Live Demo Verification
        addH2(doc, "4.6. Minh chứng vận hành thực tế trên Hadoop Web UI & Web Demo Javalin");
        List<Path> screenshots = listSortedPngs(screenshotsDir);
        if (screenshots.isEmpty()) {
            addBody(doc, "(Chưa có ảnh chụp màn hình trong thư mục output/screenshots.)");
        } else {
            addBody(doc, "Các hình ảnh từ Hình 4.6 đến Hình 4.9 ghi nhận trực tiếp giao diện HDFS NameNode, YARN ResourceManager và Web Demo Javalin sau khi hoàn tất thực nghiệm. Vì khung ảnh chụp giao diện web không hiển thị đồng thời cột FinalStatus ở bên phải bảng YARN hay thống kê dung lượng/số block của HDFS, Minh họa 4.1 đính kèm kết quả trích xuất trực tiếp từ các lệnh kiểm tra cụm (hdfs dfsadmin -report, hdfs dfs -du -h, yarn application -list và kiểm tra log container):");
            int figIdx = 6;
            for (Path shot : screenshots) {
                String caption = buildScreenshotCaption(figIdx, shot.getFileName().toString(), sampleSize);
                embedChartIfExists(doc, shot, caption);
                figIdx++;
            }
            if (full) {
                addCodeBox(doc, "Minh họa 4.1: Log kiểm tra dung lượng HDFS, trạng thái cuối 180 ứng dụng YARN và kiểm tra lỗi OOM",
                        Arrays.asList(
                                "$ docker exec duckmeans-namenode hdfs dfsadmin -report",
                                "  Live datanodes (1): Hostname: datanode",
                                "  DFS Used: 2385715200 (2.22 GB) | Num of Blocks: 1524 | Missing blocks: 0 | Corrupt replicas: 0",
                                "",
                                "$ docker exec duckmeans-namenode hdfs dfs -du -h /duckmeans",
                                "  538.7 M  /duckmeans/raw     (questions.tsv: 521.12 MiB, tags.csv: 17.59 MiB)",
                                "  414.4 M  /duckmeans/cleaned (docs: 315.8 M, df_tmp: 98.6 M) | 533.8 K  /duckmeans/vocab",
                                "   62.6 M  /duckmeans/vectors (4 SequenceFile parts: part-m-00000..00003)",
                                "    1.1 G  /duckmeans/runs    |  25.1 M  /duckmeans/live",
                                "",
                                "$ docker exec duckmeans-resourcemanager yarn application -list -appStates ALL",
                                "  Total number of applications: 180  -->  Final-State breakdown: SUCCEEDED = 180, FAILED = 0, KILLED = 0",
                                "",
                                "$ docker logs duckmeans-nodemanager & duckmeans-resourcemanager (lọc OutOfMemoryError / Container killed)",
                                "  NodeManager OOM/killed matches: 0 | ResourceManager OOM/FAILED matches: 0"
                        ));
            }
        }

        addH3(doc, "4.6.1. Kiểm chứng kịch bản demo rút gọn (5.000 câu hỏi)");
        addBody(doc, "Để trình diễn chạy thật MapReduce ngay trên lớp mà không ảnh hưởng dữ liệu mô hình chính ("
                + fmtInt(sampleSize) + " câu, K = " + kSelected + ", " + fmtInt(vocabSize)
                + " đặc trưng, 20 vòng), hệ thống cung cấp kịch bản scripts/run_live_demo.ps1 với cấu hình rút gọn: 5.000 câu hỏi (1.250 câu/năm giai đoạn 2013–2016, sinh 4.999 vector hợp lệ), K = 10, 8.000 đặc trưng và 8 vòng lặp (chế độ inmapper). Kết quả chạy thử nghiệm hoàn tất trong 341,4 giây (~5 phút 41 giây) và xuất ra thư mục riêng output/live-demo-data/ (HDFS /duckmeans/live/), đạt Cosine Inertia = 4.239,69, Silhouette = 0,0065, Purity = 0,3572 và NMI = 0,2022. Do thời lượng ~5 phút 41 giây, khi bảo vệ trong khung 7 phút nên khởi chạy kịch bản này ngay phút đầu tiên ở nền song song với phần trình bày kiến trúc.");
    }

    private static void writeInitMilestoneTable(XWPFDocument doc,
                                                MetricsExporter.InitBenchmarkEntry randEntry,
                                                MetricsExporter.InitBenchmarkEntry kppEntry) {
        Map<Integer, MetricsExporter.SseHistoryPoint> randMap = new LinkedHashMap<>();
        if (randEntry.getSseHistory() != null) {
            for (MetricsExporter.SseHistoryPoint p : randEntry.getSseHistory()) {
                randMap.put(p.getIteration(), p);
            }
        }
        Map<Integer, MetricsExporter.SseHistoryPoint> kppMap = new LinkedHashMap<>();
        if (kppEntry.getSseHistory() != null) {
            for (MetricsExporter.SseHistoryPoint p : kppEntry.getSseHistory()) {
                kppMap.put(p.getIteration(), p);
            }
        }
        int maxIter = Math.max(
                randEntry.getSseHistory() != null ? randEntry.getSseHistory().size() : 0,
                kppEntry.getSseHistory() != null ? kppEntry.getSseHistory().size() : 0);
        if (maxIter == 0) {
            return;
        }
        List<Integer> milestones = new ArrayList<>();
        if (maxIter >= 15) {
            for (int m : new int[]{1, 2, 5, 10, 15, maxIter}) {
                if (m <= maxIter && !milestones.contains(m)) {
                    milestones.add(m);
                }
            }
        } else {
            for (int m = 1; m <= maxIter; m++) {
                milestones.add(m);
            }
        }

        List<List<String>> rows = new ArrayList<>();
        for (int it : milestones) {
            MetricsExporter.SseHistoryPoint rp = randMap.get(it);
            MetricsExporter.SseHistoryPoint kp = kppMap.get(it);
            String rSse = rp != null ? fmtDec(rp.getSse(), 2) : "—";
            String rShift = rp != null ? fmtSci(rp.getMaxShift()) : "—";
            String kSse = kp != null ? fmtDec(kp.getSse(), 2) : "—";
            String kShift = kp != null ? fmtSci(kp.getMaxShift()) : "—";
            String diffStr = (rp != null && kp != null)
                    ? fmtSignedDec(kp.getSse() - rp.getSse(), 2)
                    : "—";
            rows.add(Arrays.asList("Vòng " + it, rSse, rShift, kSse, kShift, diffStr));
        }

        addTableCaption(doc, "Bảng 4.6: Diễn biến tổng khoảng cách cosine đầu vòng và MaxShift qua các mốc vòng lặp (Random Init vs Biến thể K-Means++).");
        addStyledTable(doc,
                Arrays.asList("Mốc vòng", "Random (đầu vòng)", "Random MaxShift", "K-Means++ (đầu vòng)", "K-Means++ MaxShift", "Chênh lệch (K++ − Rand)"),
                rows,
                new int[]{1100, 1550, 1550, 1550, 1550, 1729},
                TableKeepMode.KEEP_ALL);
    }

    private static void writeDynamicQualitativeAnalysis(XWPFDocument doc,
                                                        MetricsExporter.SummaryData summary,
                                                        MetricsExporter.ClustersData clusters,
                                                        MetricsExporter.HeatmapData heatmap) {
        addH3(doc, "4.5.2. Phân tích phân bố thẻ hậu kiểm và hiện tượng đa nhãn");
        addBody(doc, "Đối chiếu Bảng 4.7, Bảng 4.8 và Hình 4.5 cho phép đánh giá mức độ tập trung chủ đề của từng cụm theo dữ liệu thẻ hậu kiểm Tags.csv. Cần phân biệt rõ hai tỷ lệ khác nhau: tỷ lệ lượt gắn thẻ trong tổng số lượt gắn thẻ thuộc Top-12 của cụm (giá trị hiển thị theo hàng trên Heatmap) và tỷ lệ câu hỏi thực tế trong cụm có mang thẻ đó (số câu gắn thẻ chia cho tổng kích thước cụm):");

        List<String> tags = heatmap.getTags();
        int[][] matrix = heatmap.getMatrix();
        double[][] norm = heatmap.getRowNormalized();
        List<String> labels = heatmap.getClusterLabels();
        List<Integer> cIds = heatmap.getClusterIds();

        Map<Integer, Integer> clusterSizeById = new LinkedHashMap<>();
        if (clusters != null && clusters.getClusters() != null) {
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                clusterSizeById.put(cp.getClusterId(), cp.getSize());
            }
        }

        if (norm != null && matrix != null && tags != null && labels != null && cIds != null) {
            List<int[]> bestPerRow = new ArrayList<>();
            for (int r = 0; r < norm.length; r++) {
                int bestCol = 0;
                double bestVal = -1.0;
                for (int c = 0; c < norm[r].length; c++) {
                    if (norm[r][c] > bestVal) {
                        bestVal = norm[r][c];
                        bestCol = c;
                    }
                }
                bestPerRow.add(new int[]{r, bestCol});
            }
            bestPerRow.sort((a, b) -> Double.compare(norm[b[0]][b[1]], norm[a[0]][a[1]]));

            StringBuilder topPureSb = new StringBuilder("Nhóm cụm có mức tập trung thẻ chủ đạo cao nhất: ");
            int take = Math.min(4, bestPerRow.size());
            for (int i = 0; i < take; i++) {
                int r = bestPerRow.get(i)[0];
                int col = bestPerRow.get(i)[1];
                int cid = cIds.get(r);
                int tagCnt = matrix[r][col];
                int rowSum = 0;
                for (int v : matrix[r]) {
                    rowSum += v;
                }
                Integer cSize = clusterSizeById.get(cid);
                if (i > 0) topPureSb.append("; ");
                if (cSize != null && cSize > 0) {
                    double docPct = 100.0 * tagCnt / cSize;
                    topPureSb.append("C").append(cid).append(" (").append(labels.get(r))
                            .append("): thẻ ").append(tags.get(col)).append(" đạt ")
                            .append(fmtInt(tagCnt)).append("/").append(fmtInt(rowSum))
                            .append(" = ").append(fmtDec(norm[r][col] * 100.0, 1))
                            .append("% lượt gắn thẻ thuộc Top-12, tương ứng ")
                            .append(fmtInt(tagCnt)).append("/").append(fmtInt(cSize))
                            .append(" = ").append(fmtDec(docPct, 1)).append("% số câu hỏi của cụm");
                } else {
                    topPureSb.append("C").append(cid).append(" (").append(labels.get(r))
                            .append("): thẻ ").append(tags.get(col)).append(" đạt ")
                            .append(fmtDec(norm[r][col] * 100.0, 1)).append("% lượt gắn thẻ Top-12");
                }
            }
            topPureSb.append(".");
            addBullet(doc, topPureSb.toString());
        }

        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            MetricsExporter.ClusterProfile largest = Collections.max(clusters.getClusters(),
                    Comparator.comparingInt(MetricsExporter.ClusterProfile::getSize));
            MetricsExporter.ClusterProfile smallest = Collections.min(clusters.getClusters(),
                    Comparator.comparingInt(MetricsExporter.ClusterProfile::getSize));
            addBullet(doc, "Chênh lệch kích thước giữa các cụm: Cụm lớn nhất là C" + largest.getClusterId()
                    + " (" + largest.getLabel() + ") gồm " + fmtInt(largest.getSize()) + " câu hỏi ("
                    + fmtDec(largest.getPercentage(), 2) + "%) chứa nhiều câu hỏi lập trình tổng quát đa ngôn ngữ, trong khi cụm nhỏ nhất là C"
                    + smallest.getClusterId() + " (" + smallest.getLabel() + ") gồm "
                    + fmtInt(smallest.getSize()) + " câu hỏi (" + fmtDec(smallest.getPercentage(), 2) + "%).");

            StringBuilder specialFound = new StringBuilder();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                if (cp.getTopKeywords() == null) continue;
                for (MetricsExporter.KeywordWeight kw : cp.getTopKeywords()) {
                    if ("cpp_lang".equals(kw.getTerm()) || "csharp_lang".equals(kw.getTerm())
                            || "dotnet_fw".equals(kw.getTerm()) || "aspnet_fw".equals(kw.getTerm())) {
                        if (specialFound.length() > 0) specialFound.append(", ");
                        specialFound.append("token ").append(kw.getTerm()).append(" trong C")
                                .append(cp.getClusterId()).append(" (").append(cp.getLabel()).append(")");
                        break;
                    }
                }
            }
            if (specialFound.length() > 0) {
                addBullet(doc, "Tác động của 14 quy tắc bảo toàn thuật ngữ đặc biệt: Các token ánh xạ như "
                        + specialFound + " nằm trong nhóm từ khóa trọng số TF-IDF cao nhất của tâm cụm, cho thấy việc bảo toàn ký tự đặc biệt trước bước loại dấu câu giữ lại tín hiệu phân biệt ngôn ngữ.");
            }

            List<String> multiExamples = new ArrayList<>();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                if (cp.getRepresentativeQuestions() == null) continue;
                for (MetricsExporter.RepresentativeQuestion rq : cp.getRepresentativeQuestions()) {
                    if (rq.getTags() != null && rq.getTags().size() >= 3) {
                        multiExamples.add("ID " + rq.getId() + " (“" + rq.getTitle() + "” tại C" + cp.getClusterId()
                                + ", mang " + rq.getTags().size() + " thẻ [" + String.join(", ", rq.getTags()) + "])");
                        break;
                    }
                }
                if (multiExamples.size() >= 2) break;
            }
            double purityVal = summary != null ? summary.getPurity() : 0.3997;
            String exClause = !multiExamples.isEmpty()
                    ? " — ví dụ " + String.join(" hay ", multiExamples)
                    : "";
            addBullet(doc, "Ảnh hưởng của bản chất đa nhãn: Nhiều câu hỏi mang đồng thời 3–5 thẻ giao thoa nhiều tầng công nghệ"
                    + exClause + ". Do K-Means gán cứng mỗi câu hỏi vào một cụm duy nhất, các thẻ công nghệ dùng chung như javascript, html, css hay php phân tán trên nhiều cụm trong Hình 4.5 và là một nguyên nhân khiến chỉ số Purity đơn nhãn đạt mức "
                    + fmtDec(purityVal, 4) + ".");
        }
    }

    // ==================== CHAPTER 5 ====================

    private static void writeChapter5(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      MetricsExporter.BenchmarksData benchmarks) {
        addChapterTitle(doc, "CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN", true);

        int sampleSize = summary != null ? summary.getSampleSize() : 335535;

        addH2(doc, "5.1. Tổng kết những kết quả đã đạt được");
        addBody(doc, "Đồ án đã hoàn thành việc thiết kế, cài đặt, kiểm thử tự động (27/27 bài trên 9 lớp JUnit 5) và thực nghiệm hệ thống phân cụm chủ đề câu hỏi lập trình StackSample bằng Hadoop MapReduce thuần Java trên Apache Hadoop 3.3.6 (HDFS + YARN), đi kèm ứng dụng Web Demo Javalin 4.6.8.");

        if (summary != null) {
            String convClause = summary.isConverged()
                    ? "hội tụ sau " + summary.getIterations() + " vòng lặp"
                    : "dừng ở giới hạn " + summary.getIterations() + " vòng lặp trước khi đạt ngưỡng tol = 10⁻⁴ (MaxShift cuối = "
                    + fmtSci(getKppLastShiftOrDefault(benchmarks)) + ")";
            addBody(doc, "Trên " + datasetLabelShort(sampleSize) + " (" + summary.getYearRange()
                    + ", seed = " + summary.getSeed() + ", " + fmtInt(summary.getTotalEvaluatedDocs())
                    + " vector L2, V = " + fmtInt(summary.getVocabSize())
                    + "), cấu hình biến thể K-Means++ kết hợp In-Mapper Combining tại K* = " + summary.getKSelected()
                    + " " + convClause + ", đạt Cosine Inertia = " + fmtDec(summary.getCosineInertia(), 2)
                    + ", Silhouette = " + fmtDec(summary.getSilhouette(), 4)
                    + ", Davies-Bouldin = " + fmtDec(summary.getDaviesBouldin(), 4)
                    + "; trên tập hậu kiểm Single-Label Proxy gồm " + fmtInt(summary.getSingleLabelProxyCount())
                    + " câu hỏi đạt Purity = " + fmtDec(summary.getPurity(), 4)
                    + ", NMI = " + fmtDec(summary.getNmi(), 4)
                    + ", ARI = " + fmtDec(summary.getAri(), 4)
                    + " và V-Measure = " + fmtDec(summary.getVMeasure(), 4) + ".");
        }

        if (benchmarks != null && benchmarks.getShuffleComparison() != null && !benchmarks.getShuffleComparison().isEmpty()) {
            MetricsExporter.ShuffleBenchmarkEntry basicE = null;
            MetricsExporter.ShuffleBenchmarkEntry inmapE = null;
            double maxDiff = 0.0;
            for (MetricsExporter.ShuffleBenchmarkEntry e : benchmarks.getShuffleComparison()) {
                if ("basic".equalsIgnoreCase(e.getMode())) basicE = e;
                if ("inmapper".equalsIgnoreCase(e.getMode())) inmapE = e;
                maxDiff = Math.max(maxDiff, Math.abs(e.getMaxCentroidCosineDiff()));
            }
            if (basicE != null && inmapE != null && basicE.getTotalMapOutputRecords() > 0) {
                double recRed = 100.0 * (1.0 - (double) inmapE.getTotalMapOutputRecords() / basicE.getTotalMapOutputRecords());
                double mapByteRed = 100.0 * (1.0 - (double) inmapE.getTotalMapOutputBytes() / Math.max(1L, basicE.getTotalMapOutputBytes()));
                double shufRed = 100.0 * (1.0 - (double) inmapE.getTotalReduceShuffleBytes() / Math.max(1L, basicE.getTotalReduceShuffleBytes()));
                double savedPct = basicE.getTotalDurationMs() > 0
                        ? 100.0 * (double) (basicE.getTotalDurationMs() - inmapE.getTotalDurationMs()) / basicE.getTotalDurationMs()
                        : 0.0;
                addBody(doc, "Kết quả đo bộ đếm Hadoop Counters chứng minh rõ tác dụng của In-Mapper Combining kết hợp SequenceFile và SparseVectorWritable: giảm "
                        + fmtDec(recRed, 2) + "% số bản ghi Map Output, giảm " + fmtDec(mapByteRed, 2)
                        + "% Map Output Bytes và giảm " + fmtDec(shufRed, 2)
                        + "% Reduce Shuffle Bytes so với chế độ basic (giảm thời gian chạy " + fmtDec(savedPct, 2)
                        + "% trong lần đo trên một máy), trong khi sai khác cosine lớn nhất giữa các tâm cuối của ba chế độ xấp xỉ "
                        + fmtSciPretty(maxDiff) + ".");
            }
        }

        addH2(doc, "5.2. Hạn chế và khó khăn còn tồn tại");
        addBullet(doc, "Mức tách biệt theo khoảng cách cosine còn yếu và giới hạn phân cụm cứng: Giá trị Silhouette trên mẫu phân tầng 5.000 vector gần 0 ("
                + fmtDec(summary != null ? summary.getSilhouette() : 0.0074, 4)
                + ") cho thấy các cụm còn chồng lấn đáng kể trong không gian TF-IDF 15.000 chiều. Ngoài ra, K-Means gán cứng một cụm duy nhất nên chưa biểu diễn được bản chất đa nhãn của các câu hỏi kết hợp nhiều công nghệ.");
        addBullet(doc, "Giới hạn một hạt giống khởi tạo và chưa hội tụ ở 20 vòng: Cả Random Init và biến thể K-Means++ đều dừng ở giới hạn 20 vòng trước ngưỡng tol = 10⁻⁴, và phép so sánh mới thực hiện trên một hạt giống (seed = 2026) nên chưa đủ cơ sở kết luận về độ ổn định giữa hai phương pháp khởi tạo cũng như lựa chọn K lớn hơn 15.");
        addBullet(doc, "Giới hạn môi trường thử nghiệm một máy (Pseudo-Distributed): Toàn bộ 4 container Hadoop chia sẻ tài nguyên của một máy Windows 15,9 GB RAM; do đó chưa đo được mức tăng tốc theo số nút vật lý và chưa tách đo riêng chi phí I/O đĩa hay thời gian khởi tạo JVM.");
        addBullet(doc, "Giới hạn ngữ nghĩa của mô hình túi từ TF-IDF: Biểu diễn Unigram + Bigram phụ thuộc vào trùng khớp từ vựng tường minh và chưa nắm bắt được quan hệ đồng nghĩa ngữ cảnh giữa các khái niệm lập trình.");

        addH2(doc, "5.3. Hướng phát triển trong tương lai");
        addBullet(doc, "Mở rộng thí nghiệm trên cụm Hadoop nhiều máy chủ vật lý và toàn bộ 1,26 triệu câu hỏi (2008–2016): Đo lặp lại trên nhiều quy mô cụm để đánh giá đường cong tăng tốc (Speedup) và độ co giãn (Scalability).");
        addBulletRich(doc, "Đánh giá đa hạt giống và thử nghiệm K-Means|| [9] cùng các giá trị K lớn hơn: Lặp lại khởi tạo với nhiều seed, so sánh trực tiếp trọng số tuyến tính d_{cos} với d_{cos}^{2} và phân tích tâm ban đầu để kiểm định độ ổn định nghiệm.");
        addBullet(doc, "Áp dụng mô hình phân cụm mềm hoặc mô hình chủ đề (LDA / Fuzzy C-Means): Cho phép mỗi câu hỏi mang phân phối xác suất trên nhiều chủ đề, phù hợp hơn với dữ liệu đa nhãn 1–5 thẻ của Stack Overflow.");
        addBullet(doc, "Kết hợp biểu diễn vector nhúng ngữ nghĩa (CodeBERT / Sentence Embeddings) và tính năng gợi ý thẻ: Nén không gian đặc trưng dày đặc hơn nhằm cải thiện độ tách biệt cụm và hỗ trợ gợi ý tự động Top-5 thẻ Stack Overflow trên Web Demo.");
    }

    // ==================== REFERENCES & APPENDIX ====================

    private static void writeReferencesAndAppendix(XWPFDocument doc,
                                                   MetricsExporter.SummaryData summary,
                                                   MetricsExporter.BenchmarksData benchmarks) {
        addChapterTitle(doc, "TÀI LIỆU THAM KHẢO", true);
        addRef(doc, "[1] Stack Overflow & Kaggle (2016). StackSample: 10% of Stack Overflow Q&A. https://www.kaggle.com/datasets/stackoverflow/stacksample");
        addRef(doc, "[2] Creative Commons. Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0) Legal Code. https://creativecommons.org/licenses/by-sa/3.0/");
        addRef(doc, "[3] Dean, J., & Ghemawat, S. (2004/2008). MapReduce: Simplified Data Processing on Large Clusters. Proceedings of OSDI '04 / Communications of the ACM, 51(1), 107–113.");
        addRef(doc, "[4] White, T. (2015). Hadoop: The Definitive Guide (4th Edition) — Storage and Analysis at Internet Scale. O'Reilly Media.");
        addRef(doc, "[5] Apache Software Foundation (2023). Apache Hadoop 3.3.6 Official Documentation — HDFS Architecture, YARN & MapReduce Tutorial. https://hadoop.apache.org/docs/r3.3.6/");
        addRef(doc, "[6] Lin, J., & Dyer, C. (2010). Data-Intensive Text Processing with MapReduce (Chapter 3: MapReduce Algorithm Design — In-Mapper Combining). Morgan & Claypool Publishers.");
        addRef(doc, "[7] Manning, C. D., Raghavan, P., & Schütze, H. (2008). Introduction to Information Retrieval (Chapter 6: Scoring, Term Weighting and TF-IDF; Chapter 16: Flat Clustering). Cambridge University Press. https://nlp.stanford.edu/IR-book/");
        addRef(doc, "[8] Arthur, D., & Vassilvitskii, S. (2007). k-means++: The Advantages of Careful Seeding. Proceedings of the 18th Annual ACM-SIAM Symposium on Discrete Algorithms (SODA), 1027–1035. https://theory.stanford.edu/~sergei/papers/kMeansPP-soda.pdf");
        addRef(doc, "[9] Bahmani, B., Moseley, B., Vattani, A., Kumar, R., & Vassilvitskii, S. (2012). Scalable K-Means++. Proceedings of the VLDB Endowment, 5(7), 622–633.");
        addRef(doc, "[10] Dhillon, I. S., & Modha, D. S. (2001). Concept Decompositions for Large Sparse Text Data Using Clustering (Spherical K-Means). Machine Learning, 42(1), 143–175.");
        addRef(doc, "[11] Javalin Framework, JFreeChart & Apache POI Documentation. https://javalin.io/ — https://www.jfree.org/jfreechart/ — https://poi.apache.org/");
        addRef(doc, "[12] Pedregosa, F., et al. (scikit-learn Documentation). normalized_mutual_info_score — Equivalence with V-Measure under arithmetic averaging. https://scikit-learn.org/stable/modules/generated/sklearn.metrics.normalized_mutual_info_score.html");

        addChapterTitle(doc, "PHỤ LỤC: HƯỚNG DẪN TÁI LẬP THỰC NGHIỆM VÀ KỊCH BẢN DEMO", true);
        int kSelected = summary != null ? summary.getKSelected() : 15;
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        boolean full = isFullDataset(sampleSize);

        double shufRedPct = 95.07;
        if (benchmarks != null && benchmarks.getShuffleComparison() != null) {
            long bShuf = 0, iShuf = 0;
            for (MetricsExporter.ShuffleBenchmarkEntry e : benchmarks.getShuffleComparison()) {
                if ("basic".equalsIgnoreCase(e.getMode())) bShuf = e.getTotalReduceShuffleBytes();
                if ("inmapper".equalsIgnoreCase(e.getMode())) iShuf = e.getTotalReduceShuffleBytes();
            }
            if (bShuf > 0 && iShuf > 0) {
                shufRedPct = 100.0 * (1.0 - (double) iShuf / bShuf);
            }
        }

        addH2(doc, "Phụ lục A: Cấu trúc kho mã nguồn độc lập (MR-KMeans)");
        addCodeBox(doc, "Cấu trúc dự án đa module Maven (https://github.com/ducckhenhh102/ptdll)",
                Arrays.asList(
                        "d:/bigdata/",
                        "├── pom.xml                           # Parent POM (Java 8, quản lý 2 module)",
                        "├── mr-kmeans/                        # Module 1: Hadoop MapReduce Java thuần (8 lớp, 24 tests)",
                        "│   └── src/main/java/com/duckmeans/",
                        "│       ├── prep/PrepareDataTool.java # Đọc ISO-8859-1 Multi-line CSV & lọc/lấy mẫu 2013–2016",
                        "│       ├── text/TextPreprocessor.java# Làm sạch HTML/code, 14 thuật ngữ đặc thù, Unigram+Bigram",
                        "│       ├── model/                    # SparseVectorWritable (VInt delta), ClusterPartialSumWritable",
                        "│       ├── tfidf/                    # CleanAndDfJob, TfIdfVectorizeJob (SequenceFile L2)",
                        "│       ├── kmeans/                   # CentroidInitTool, KMeansDriver (basic/combiner/inmapper)",
                        "│       ├── eval/                     # ClusterAssignJob, TagJoinEvalJob, MetricsExporter",
                        "│       ├── report/                   # ChartExporter (9 PNG 300 DPI), DocxReportGenerator",
                        "│       └── cli/PipelineMain.java     # Giao diện dòng lệnh hợp nhất (9 lệnh con)",
                        "├── web-demo/                         # Module 2: Web Demo Javalin 4.6.8 (5,68 MiB JAR, 1 lớp, 3 tests)",
                        "│   └── src/main/resources/public/    # index.html, style.css, app.js, vendor/chart.umd.min.js",
                        "├── docker/                           # docker-compose.yml & cấu hình core/hdfs/yarn/mapred-site.xml",
                        "├── scripts/                          # build.ps1, run_phase1_ksweep.ps1, run_phase2_benchmarks.ps1,",
                        "│                                     # run_live_demo.ps1, generate_report.ps1",
                        "└── docs/report/                      # Bao_cao_BigData_MapReduce_KMeans_Java.docx"
                ));

        addH2(doc, "Phụ lục B: Lệnh tái lập toàn bộ quá trình biên dịch, thực nghiệm và xuất báo cáo");
        addBody(doc, "Yêu cầu trên máy Windows gồm Docker Desktop đang chạy và hai tệp gốc Questions.csv, Tags.csv đặt trong data/raw/ (không cần cài JDK hoặc Maven cục bộ). Lưu ý: nếu chỉnh sửa thủ công trang bìa trực tiếp trong Word, hãy lưu bản nộp sang tên tệp riêng vì generate_report.ps1 mặc định ghi đè đúng đường dẫn docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx:");
        addBullet(doc, "Bước 1 — Biên dịch 2 module Maven và chạy 27 bài kiểm thử JUnit 5: powershell -ExecutionPolicy Bypass -File .\\scripts\\build.ps1");
        String phase1Cmd = full
                ? "Bước 2 — Chạy Nhịp 1 trên toàn bộ 335.535 câu hỏi hợp lệ 2013–2016 (MapReduce TF-IDF và khảo sát K ∈ {8, 10, 12, 15}): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_phase1_ksweep.ps1 -SampleSize 2000000"
                : "Bước 2 — Chạy Nhịp 1 (chuẩn bị " + fmtInt(sampleSize) + " câu hỏi phân tầng, MapReduce TF-IDF và khảo sát K ∈ {8, 10, 12, 15}): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_phase1_ksweep.ps1 -SampleSize " + sampleSize;
        addBullet(doc, phase1Cmd);
        addBullet(doc, "Bước 3 — Kiểm tra output/phase1_ksweep/ksweep_summary.md, chốt K* = " + kSelected + " và tên chủ đề tiếng Việt trong output/cluster_labels.json.");
        addBullet(doc, "Bước 4 — Chạy Nhịp 2 (đối chiếu 3 chế độ Shuffle, Random vs Biến thể K-Means++, khởi chạy Web Demo Javalin và xuất 9 ảnh PNG 300 DPI): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_phase2_benchmarks.ps1 -K "
                + kSelected + " -SampleSize " + sampleSize);
        addBullet(doc, "Bước 5 — Xuất báo cáo Word 5 chương kèm cập nhật Mục lục tự động: powershell -ExecutionPolicy Bypass -File .\\scripts\\generate_report.ps1");
        addBullet(doc, "Bước 6 — Chạy kịch bản demo rút gọn (5.000 câu, K = 10, 8.000 đặc trưng, 8 vòng, không ghi đè kết quả chính): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_live_demo.ps1");

        addH2(doc, "Phụ lục C: Kịch bản trình diễn bảo vệ đồ án (7 phút)");
        addBullet(doc, "Phút 0–1 (Khởi chạy demo rút gọn ở nền): Kích hoạt ngay lệnh .\\scripts\\run_live_demo.ps1 (thời lượng ~5 phút 41 giây) để các Job MapReduce 5.000 câu chạy thật trên YARN song song với phần trình bày.");
        addBullet(doc, "Phút 1–3 (Hạ tầng HDFS & YARN): Mở NameNode UI (http://localhost:9870) chỉ nhánh /duckmeans/ và mở YARN ResourceManager UI (http://localhost:18088) theo dõi các Job demo đang chạy cùng lịch sử 180 ứng dụng trước đó.");
        addBullet(doc, "Phút 3–5 (Phân tích kết quả mô hình chính trên Web Demo): Mở http://localhost:18080, trình bày Tab 1 (Khảo sát K* = "
                + kSelected + " trên " + fmtInt(sampleSize) + " câu hỏi), Tab 2 (hồ sơ " + kSelected
                + " cụm & Heatmap hậu kiểm Tags.csv), Tab 3 (trọng tâm đối chiếu 3 chế độ Shuffle giảm "
                + fmtDec(shufRedPct, 2) + "% Shuffle Bytes và khác biệt Map Output Records).");
        addBullet(doc, "Phút 5–7 (Live Predictor & kết quả demo rút gọn): Chuyển sang Tab 4 thử dự đoán trực tiếp một câu hỏi lập trình mới (hiển thị Top-3 cụm gần nhất, từ khóa TF-IDF khớp và 3 câu hỏi đại diện của cụm dự đoán), sau đó quay lại terminal/YARN xác nhận kịch bản demo 5.000 câu đã hoàn tất SUCCEEDED.");
    }

    // ==================== OMML EQUATION BUILDERS ====================

    private static void addOmmlEquation(XWPFDocument doc, String ommlInnerXml) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(80);
        p.setSpacingAfter(100);
        String fullOmml = "<m:oMathPara xmlns:m=\"http://schemas.openxmlformats.org/officeDocument/2006/math\" "
                + "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<m:oMath>" + ommlInnerXml + "</m:oMath>"
                + "</m:oMathPara>";
        try {
            XmlObject ommlObj = XmlObject.Factory.parse(fullOmml);
            try (XmlCursor src = ommlObj.newCursor();
                 XmlCursor dst = p.getCTP().newCursor()) {
                src.toFirstChild();
                dst.toEndToken();
                src.copyXml(dst);
            }
        } catch (XmlException ex) {
            throw new IllegalStateException("Failed to build OMML equation XML", ex);
        }
    }

    private static String ommlRun(String text) {
        return "<m:r><w:rPr><w:rFonts w:ascii=\"Cambria Math\" w:hAnsi=\"Cambria Math\"/>"
                + "<w:sz w:val=\"26\"/><w:szCs w:val=\"26\"/></w:rPr><m:t>"
                + escapeXml(text) + "</m:t></m:r>";
    }

    private static String ommlFrac(String numXml, String denXml) {
        return "<m:f><m:num>" + numXml + "</m:num><m:den>" + denXml + "</m:den></m:f>";
    }

    private static String ommlSqrt(String radXml) {
        return "<m:rad><m:radPr><m:degHide m:val=\"1\"/></m:radPr><m:deg/><m:e>" + radXml + "</m:e></m:rad>";
    }

    private static String ommlSub(String baseXml, String subXml) {
        return "<m:sSub><m:e>" + baseXml + "</m:e><m:sub>" + subXml + "</m:sub></m:sSub>";
    }

    private static String ommlSup(String baseXml, String supXml) {
        return "<m:sSup><m:e>" + baseXml + "</m:e><m:sup>" + supXml + "</m:sup></m:sSup>";
    }

    private static String ommlSubSup(String baseXml, String subXml, String supXml) {
        return "<m:sSubSup><m:e>" + baseXml + "</m:e><m:sub>" + subXml + "</m:sub><m:sup>" + supXml + "</m:sup></m:sSubSup>";
    }

    private static String ommlDelim(String begChr, String endChr, String innerXml) {
        return "<m:d><m:dPr><m:begChr m:val=\"" + escapeXml(begChr) + "\"/><m:endChr m:val=\"" + escapeXml(endChr)
                + "\"/></m:dPr><m:e>" + innerXml + "</m:e></m:d>";
    }

    private static String ommlNary(String opChr, String subXml, String supXml, String exprXml) {
        StringBuilder sb = new StringBuilder();
        sb.append("<m:nary><m:naryPr><m:chr m:val=\"").append(escapeXml(opChr)).append("\"/>");
        if (subXml == null || subXml.isEmpty()) {
            sb.append("<m:subHide m:val=\"1\"/>");
        }
        if (supXml == null || supXml.isEmpty()) {
            sb.append("<m:supHide m:val=\"1\"/>");
        }
        sb.append("</m:naryPr>");
        sb.append("<m:sub>").append(subXml != null ? subXml : "").append("</m:sub>");
        sb.append("<m:sup>").append(supXml != null ? supXml : "").append("</m:sup>");
        sb.append("<m:e>").append(exprXml).append("</m:e></m:nary>");
        return sb.toString();
    }

    private static String escapeXml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    // ==================== FORMATTING HELPERS ====================

    private static void addTocPageHeading(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle(STYLE_TOC_HEADING);
        p.setPageBreak(true);
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(120);
        p.setSpacingAfter(220);
        p.setKeepNext(true);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_CHAPTER, true, false, "1E3A8A");
        r.setText(text);
    }

    private static void addFrontHeadingIncludedInToc(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Heading1");
        p.setPageBreak(true);
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(120);
        p.setSpacingAfter(220);
        p.setKeepNext(true);
        setOutlineLevel(p, 0);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_CHAPTER, true, false, "1E3A8A");
        r.setText(text);
    }

    private static void addChapterTitle(XWPFDocument doc, String text, boolean pageBreakBefore) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Heading1");
        p.setPageBreak(pageBreakBefore);
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBefore(200);
        p.setSpacingAfter(180);
        p.setKeepNext(true);
        setOutlineLevel(p, 0);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_CHAPTER, true, false, "1E3A8A");
        r.setText(text);
    }

    private static void addH2(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Heading2");
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBefore(200);
        p.setSpacingAfter(110);
        p.setKeepNext(true);
        setOutlineLevel(p, 1);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_H2, true, false, "0F172A");
        r.setText(text);
    }

    private static void addH3(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Heading3");
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBefore(150);
        p.setSpacingAfter(90);
        p.setKeepNext(true);
        setOutlineLevel(p, 2);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_H3, true, true, "1E293B");
        r.setText(text);
    }

    private static void addBody(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Normal");
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setFirstLineIndent(FIRST_LINE_INDENT);
        p.setSpacingBefore(0);
        p.setSpacingAfter(120);
        p.setSpacingBetween(1.3);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_BODY, false, false, "111827");
        r.setText(text);
    }

    private static void addBodyRich(XWPFDocument doc, String markup) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Normal");
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setFirstLineIndent(FIRST_LINE_INDENT);
        p.setSpacingBefore(0);
        p.setSpacingAfter(120);
        p.setSpacingBetween(1.3);
        appendFormattedRuns(p, markup, SZ_BODY, false, false, "111827");
    }

    private static void addBullet(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Normal");
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setIndentationLeft(450);
        p.setIndentationHanging(220);
        p.setSpacingBefore(0);
        p.setSpacingAfter(90);
        p.setSpacingBetween(1.25);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_BODY, false, false, "111827");
        r.setText("•  " + text);
    }

    private static void addBulletRich(XWPFDocument doc, String markup) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Normal");
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setIndentationLeft(450);
        p.setIndentationHanging(220);
        p.setSpacingBefore(0);
        p.setSpacingAfter(90);
        p.setSpacingBetween(1.25);
        appendFormattedRuns(p, "•  " + markup, SZ_BODY, false, false, "111827");
    }

    /**
     * Renders inline {@code _{sub}} and {@code ^{sup}} tokens as real Word
     * {@link VerticalAlign#SUBSCRIPT} and {@link VerticalAlign#SUPERSCRIPT} runs.
     */
    private static void appendFormattedRuns(XWPFParagraph p,
                                            String markup,
                                            int szHalfPts,
                                            boolean bold,
                                            boolean italic,
                                            String hexColor) {
        if (markup == null || markup.isEmpty()) {
            return;
        }
        StringBuilder plain = new StringBuilder();
        int i = 0;
        int len = markup.length();
        while (i < len) {
            char ch = markup.charAt(i);
            if ((ch == '_' || ch == '^') && i + 1 < len && markup.charAt(i + 1) == '{') {
                int close = markup.indexOf('}', i + 2);
                if (close > i + 2) {
                    if (plain.length() > 0) {
                        XWPFRun r = p.createRun();
                        applyFont(r, szHalfPts, bold, italic, hexColor);
                        r.setText(plain.toString());
                        plain.setLength(0);
                    }
                    String scriptText = markup.substring(i + 2, close);
                    XWPFRun sr = p.createRun();
                    applyFont(sr, szHalfPts, bold, italic, hexColor);
                    sr.setSubscript(ch == '_' ? VerticalAlign.SUBSCRIPT : VerticalAlign.SUPERSCRIPT);
                    sr.setText(scriptText);
                    i = close + 1;
                    continue;
                }
            }
            plain.append(ch);
            i++;
        }
        if (plain.length() > 0) {
            XWPFRun r = p.createRun();
            applyFont(r, szHalfPts, bold, italic, hexColor);
            r.setText(plain.toString());
        }
    }

    private static void addRef(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Normal");
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setIndentationLeft(420);
        p.setIndentationHanging(420);
        p.setSpacingBefore(0);
        p.setSpacingAfter(90);
        p.setSpacingBetween(1.25);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_BODY, false, false, "111827");
        r.setText(text);
    }

    private static void addTableCaption(XWPFDocument doc, String caption) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle(STYLE_CAPTION_TABLE);
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(140);
        p.setSpacingAfter(60);
        p.setKeepNext(true);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_CAPTION, true, true, "1E293B");
        r.setText(caption);
    }

    private static void addCodeBoxTitle(XWPFDocument doc, String title) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Normal");
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(140);
        p.setSpacingAfter(60);
        p.setKeepNext(true);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_CAPTION, true, true, "1E293B");
        r.setText(title);
    }

    private static void addCodeBox(XWPFDocument doc, String title, List<String> lines) {
        addCodeBoxTitle(doc, title);
        XWPFTable box = doc.createTable(1, 1);
        box.setTableAlignment(TableRowAlign.CENTER);
        CTTbl ctTbl = box.getCTTbl();
        CTTblPr tblPr = ctTbl.getTblPr() != null ? ctTbl.getTblPr() : ctTbl.addNewTblPr();
        CTTblWidth tblW = tblPr.isSetTblW() ? tblPr.getTblW() : tblPr.addNewTblW();
        tblW.setType(STTblWidth.DXA);
        tblW.setW(BigInteger.valueOf(CONTENT_WIDTH_TWIPS));

        CTTblBorders borders = tblPr.isSetTblBorders() ? tblPr.getTblBorders() : tblPr.addNewTblBorders();
        setBorder(borders.isSetTop() ? borders.getTop() : borders.addNewTop());
        setBorder(borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom());
        setBorder(borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft());
        setBorder(borders.isSetRight() ? borders.getRight() : borders.addNewRight());

        CTTblCellMar cellMar = tblPr.isSetTblCellMar() ? tblPr.getTblCellMar() : tblPr.addNewTblCellMar();
        setMargin(cellMar.isSetTop() ? cellMar.getTop() : cellMar.addNewTop(), 100);
        setMargin(cellMar.isSetBottom() ? cellMar.getBottom() : cellMar.addNewBottom(), 100);
        setMargin(cellMar.isSetLeft() ? cellMar.getLeft() : cellMar.addNewLeft(), 160);
        setMargin(cellMar.isSetRight() ? cellMar.getRight() : cellMar.addNewRight(), 160);

        XWPFTableRow row = box.getRow(0);
        CTTrPr trPr = row.getCtRow().isSetTrPr() ? row.getCtRow().getTrPr() : row.getCtRow().addNewTrPr();
        trPr.addNewCantSplit();

        XWPFTableCell cell = row.getCell(0);
        styleCell(cell, CONTENT_WIDTH_TWIPS, CODE_BG);

        for (int i = 0; i < lines.size(); i++) {
            XWPFParagraph p = (i == 0) ? cell.getParagraphArray(0) : cell.addParagraph();
            p.setAlignment(ParagraphAlignment.LEFT);
            p.setSpacingBefore(0);
            p.setSpacingAfter(20);
            p.setSpacingBetween(1.05);
            XWPFRun r = p.createRun();
            applyCustomFont(r, CODE_FONT, SZ_CODE, false, false, "0F172A");
            r.setText(lines.get(i));
        }

        XWPFParagraph spacer = doc.createParagraph();
        spacer.setSpacingBefore(0);
        spacer.setSpacingAfter(100);
    }

    private static void addCellCentered(XWPFTableCell cell,
                                        boolean reuseFirstPara,
                                        String text,
                                        int szHalfPts,
                                        boolean bold,
                                        boolean italic,
                                        String hexColor,
                                        int spacingAfter) {
        String[] parts = text.split("\n", -1);
        for (int i = 0; i < parts.length; i++) {
            XWPFParagraph p = (reuseFirstPara && i == 0) ? cell.getParagraphArray(0) : cell.addParagraph();
            p.setAlignment(ParagraphAlignment.CENTER);
            p.setSpacingBefore(40);
            p.setSpacingAfter(i == parts.length - 1 ? spacingAfter : 40);
            XWPFRun r = p.createRun();
            applyFont(r, szHalfPts, bold, italic, hexColor);
            r.setText(parts[i]);
        }
    }

    private static void addCellLeftInfo(XWPFTableCell cell, String label, String value) {
        XWPFParagraph p = cell.addParagraph();
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setIndentationLeft(420);
        p.setSpacingBefore(40);
        p.setSpacingAfter(80);
        p.setSpacingBetween(1.2);
        XWPFRun r1 = p.createRun();
        applyFont(r1, 24, true, false, "1E3A8A");
        r1.setText(label + " ");
        XWPFRun r2 = p.createRun();
        applyFont(r2, 24, false, false, "0F172A");
        r2.setText(value);
    }

    private static void applyFont(XWPFRun run,
                                  int szHalfPts,
                                  boolean bold,
                                  boolean italic,
                                  String hexColor) {
        applyCustomFont(run, FONT_FAMILY, szHalfPts, bold, italic, hexColor);
    }

    private static void applyCustomFont(XWPFRun run,
                                        String fontFamily,
                                        int szHalfPts,
                                        boolean bold,
                                        boolean italic,
                                        String hexColor) {
        run.setFontFamily(fontFamily);
        run.setBold(bold);
        run.setItalic(italic);
        if (hexColor != null) {
            run.setColor(hexColor);
        }

        CTRPr rPr = run.getCTR().isSetRPr() ? run.getCTR().getRPr() : run.getCTR().addNewRPr();
        CTFonts fonts = rPr.sizeOfRFontsArray() > 0 ? rPr.getRFontsArray(0) : rPr.addNewRFonts();
        fonts.setAscii(fontFamily);
        fonts.setHAnsi(fontFamily);
        fonts.setCs(fontFamily);
        fonts.setEastAsia(fontFamily);

        CTHpsMeasure sz = rPr.sizeOfSzArray() > 0 ? rPr.getSzArray(0) : rPr.addNewSz();
        sz.setVal(BigInteger.valueOf(szHalfPts));
        CTHpsMeasure szCs = rPr.sizeOfSzCsArray() > 0 ? rPr.getSzCsArray(0) : rPr.addNewSzCs();
        szCs.setVal(BigInteger.valueOf(szHalfPts));
    }

    private static void setOutlineLevel(XWPFParagraph p, int level) {
        CTPPr pPr = p.getCTP().isSetPPr() ? p.getCTP().getPPr() : p.getCTP().addNewPPr();
        CTDecimalNumber lvl = pPr.isSetOutlineLvl() ? pPr.getOutlineLvl() : pPr.addNewOutlineLvl();
        lvl.setVal(BigInteger.valueOf(level));
    }

    private enum TableKeepMode {
        DEFAULT,
        KEEP_ALL,
        KEEP_PAIRS
    }

    private static void addStyledTable(XWPFDocument doc,
                                       List<String> headers,
                                       List<List<String>> rows,
                                       int[] colWidthsTwips) {
        addStyledTable(doc, headers, rows, colWidthsTwips, TableKeepMode.DEFAULT);
    }

    private static void addStyledTable(XWPFDocument doc,
                                       List<String> headers,
                                       List<List<String>> rows,
                                       int[] colWidthsTwips,
                                       TableKeepMode keepMode) {
        XWPFTable table = doc.createTable(1 + rows.size(), headers.size());
        table.setTableAlignment(TableRowAlign.CENTER);

        CTTbl ctTbl = table.getCTTbl();
        CTTblPr tblPr = ctTbl.getTblPr() != null ? ctTbl.getTblPr() : ctTbl.addNewTblPr();

        CTTblWidth tblW = tblPr.isSetTblW() ? tblPr.getTblW() : tblPr.addNewTblW();
        tblW.setType(STTblWidth.DXA);
        int totalW = 0;
        for (int w : colWidthsTwips) {
            totalW += w;
        }
        tblW.setW(BigInteger.valueOf(totalW));

        CTJcTable jc = tblPr.isSetJc() ? tblPr.getJc() : tblPr.addNewJc();
        jc.setVal(STJcTable.CENTER);

        CTTblBorders borders = tblPr.isSetTblBorders() ? tblPr.getTblBorders() : tblPr.addNewTblBorders();
        setBorder(borders.isSetTop() ? borders.getTop() : borders.addNewTop());
        setBorder(borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom());
        setBorder(borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft());
        setBorder(borders.isSetRight() ? borders.getRight() : borders.addNewRight());
        setBorder(borders.isSetInsideH() ? borders.getInsideH() : borders.addNewInsideH());
        setBorder(borders.isSetInsideV() ? borders.getInsideV() : borders.addNewInsideV());

        int vPad = (keepMode == TableKeepMode.KEEP_ALL || keepMode == TableKeepMode.KEEP_PAIRS) ? 55 : 70;
        CTTblCellMar cellMar = tblPr.isSetTblCellMar() ? tblPr.getTblCellMar() : tblPr.addNewTblCellMar();
        setMargin(cellMar.isSetTop() ? cellMar.getTop() : cellMar.addNewTop(), vPad);
        setMargin(cellMar.isSetBottom() ? cellMar.getBottom() : cellMar.addNewBottom(), vPad);
        setMargin(cellMar.isSetLeft() ? cellMar.getLeft() : cellMar.addNewLeft(), 95);
        setMargin(cellMar.isSetRight() ? cellMar.getRight() : cellMar.addNewRight(), 95);

        XWPFTableRow headerRow = table.getRow(0);
        CTTrPr hTrPr = headerRow.getCtRow().isSetTrPr() ? headerRow.getCtRow().getTrPr() : headerRow.getCtRow().addNewTrPr();
        hTrPr.addNewTblHeader();
        hTrPr.addNewCantSplit();

        for (int c = 0; c < headers.size(); c++) {
            XWPFTableCell cell = headerRow.getCell(c);
            styleCell(cell, colWidthsTwips[c], HEADER_BG);
            XWPFParagraph p = cell.getParagraphArray(0);
            p.setAlignment(ParagraphAlignment.CENTER);
            p.setSpacingBefore(0);
            p.setSpacingAfter(0);
            if (!rows.isEmpty()) {
                p.setKeepNext(true);
            }
            XWPFRun r = p.createRun();
            applyFont(r, SZ_TABLE, true, false, "FFFFFF");
            r.setText(headers.get(c));
        }

        for (int rIdx = 0; rIdx < rows.size(); rIdx++) {
            List<String> rowData = rows.get(rIdx);
            XWPFTableRow row = table.getRow(rIdx + 1);
            CTTrPr trPr = row.getCtRow().isSetTrPr() ? row.getCtRow().getTrPr() : row.getCtRow().addNewTrPr();
            trPr.addNewCantSplit();
            String bg = (rIdx % 2 == 1) ? ZEBRA_BG : "FFFFFF";

            boolean keepWithNextRow = false;
            if (keepMode == TableKeepMode.KEEP_ALL && rIdx < rows.size() - 1) {
                keepWithNextRow = true;
            } else if (keepMode == TableKeepMode.KEEP_PAIRS && (rIdx % 2 == 0) && rIdx < rows.size() - 1) {
                keepWithNextRow = true;
            }

            for (int c = 0; c < headers.size(); c++) {
                XWPFTableCell cell = row.getCell(c);
                styleCell(cell, colWidthsTwips[c], bg);
                XWPFParagraph p = cell.getParagraphArray(0);
                p.setAlignment(ParagraphAlignment.LEFT);
                p.setSpacingBefore(0);
                p.setSpacingAfter(0);
                if (keepWithNextRow) {
                    p.setKeepNext(true);
                }
                String cellVal = c < rowData.size() ? rowData.get(c) : "";
                if (cellVal.contains("_{") || cellVal.contains("^{")) {
                    appendFormattedRuns(p, cellVal, SZ_TABLE, false, false, "0F172A");
                } else {
                    XWPFRun r = p.createRun();
                    applyFont(r, SZ_TABLE, false, false, "0F172A");
                    r.setText(cellVal);
                }
            }
        }

        XWPFParagraph spacer = doc.createParagraph();
        spacer.setSpacingBefore(0);
        spacer.setSpacingAfter(100);
    }

    private static void styleCellWidthOnly(XWPFTableCell cell, int widthTwips) {
        CTTc ctTc = cell.getCTTc();
        CTTcPr tcPr = ctTc.isSetTcPr() ? ctTc.getTcPr() : ctTc.addNewTcPr();
        CTTblWidth w = tcPr.isSetTcW() ? tcPr.getTcW() : tcPr.addNewTcW();
        w.setType(STTblWidth.DXA);
        w.setW(BigInteger.valueOf(widthTwips));
    }

    private static void styleCell(XWPFTableCell cell, int widthTwips, String hexBg) {
        CTTc ctTc = cell.getCTTc();
        CTTcPr tcPr = ctTc.isSetTcPr() ? ctTc.getTcPr() : ctTc.addNewTcPr();
        CTTblWidth w = tcPr.isSetTcW() ? tcPr.getTcW() : tcPr.addNewTcW();
        w.setType(STTblWidth.DXA);
        w.setW(BigInteger.valueOf(widthTwips));
        if (tcPr.isSetVMerge()) {
            tcPr.getVMerge().setVal(STMerge.RESTART);
        }
        (tcPr.isSetVAlign() ? tcPr.getVAlign() : tcPr.addNewVAlign()).setVal(STVerticalJc.CENTER);

        CTShd shd = tcPr.isSetShd() ? tcPr.getShd() : tcPr.addNewShd();
        shd.setVal(STShd.CLEAR);
        shd.setColor("auto");
        shd.setFill(hexBg);
    }

    private static void setCoverBorder(CTBorder border) {
        border.setVal(STBorder.DOUBLE);
        border.setSz(BigInteger.valueOf(12));
        border.setSpace(BigInteger.ZERO);
        border.setColor("1E3A8A");
    }

    private static void setBorder(CTBorder border) {
        border.setVal(STBorder.SINGLE);
        border.setSz(BigInteger.valueOf(4));
        border.setSpace(BigInteger.ZERO);
        border.setColor(BORDER_HEX);
    }

    private static void setMargin(CTTblWidth margin, int dxa) {
        margin.setType(STTblWidth.DXA);
        margin.setW(BigInteger.valueOf(dxa));
    }

    private static void embedChartIfExists(XWPFDocument doc, Path imgPath, String caption) throws IOException {
        if (imgPath == null || !Files.isRegularFile(imgPath)) {
            return;
        }
        BufferedImage img = ImageIO.read(imgPath.toFile());
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
            return;
        }

        double maxWidthPt = 445.0;
        double maxHeightPt = 315.0;
        double ratio = (double) img.getHeight() / img.getWidth();
        double widthPt = maxWidthPt;
        double heightPt = widthPt * ratio;
        if (heightPt > maxHeightPt) {
            heightPt = maxHeightPt;
            widthPt = heightPt / ratio;
        }

        XWPFParagraph imgPara = doc.createParagraph();
        imgPara.setAlignment(ParagraphAlignment.CENTER);
        imgPara.setSpacingBefore(110);
        imgPara.setSpacingAfter(40);
        imgPara.setKeepNext(true);
        XWPFRun imgRun = imgPara.createRun();

        try (InputStream in = Files.newInputStream(imgPath)) {
            imgRun.addPicture(
                    in,
                    PictureType.PNG,
                    imgPath.getFileName().toString(),
                    Units.toEMU(widthPt),
                    Units.toEMU(heightPt)
            );
        } catch (InvalidFormatException ex) {
            throw new IOException("Invalid PNG image: " + imgPath, ex);
        }

        XWPFParagraph capPara = doc.createParagraph();
        capPara.setStyle(STYLE_CAPTION_FIGURE);
        capPara.setAlignment(ParagraphAlignment.CENTER);
        capPara.setSpacingBefore(0);
        capPara.setSpacingAfter(150);
        XWPFRun capRun = capPara.createRun();
        applyFont(capRun, SZ_CAPTION, false, true, "334155");
        capRun.setText(caption);
    }

    private static String buildScreenshotCaption(int figIdx, String fileName, int sampleSize) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.contains("namenode")) {
            return "Hình 4." + figIdx + ": Giao diện HDFS NameNode Web UI (localhost:9870) hiển thị cây thư mục /duckmeans trên cụm Hadoop 3.3.6.";
        }
        if (lower.contains("yarn") || lower.contains("resourcemanager")) {
            return "Hình 4." + figIdx + ": Giao diện YARN ResourceManager Web UI hiển thị 180 ứng dụng đã nộp và 180 ứng dụng đã hoàn tất.";
        }
        if (lower.contains("overview")) {
            return "Hình 4." + figIdx + ": Giao diện Web Demo Javalin (MR-KMeans) — Tab Tổng quan & Khảo sát số cụm K trên "
                    + datasetLabelShort(sampleSize) + ".";
        }
        if (lower.contains("predictor")) {
            return "Hình 4." + figIdx + ": Giao diện Web Demo Javalin (MR-KMeans) — Tab Dự đoán trực tiếp (Live Predictor) phân cụm câu hỏi Spring Boot mới.";
        }
        return "Hình 4." + figIdx + ": Minh chứng giao diện vận hành thực tế của hệ thống (" + fileName + ").";
    }

    private static double getLastShift(MetricsExporter.InitBenchmarkEntry entry) {
        if (entry == null || entry.getSseHistory() == null || entry.getSseHistory().isEmpty()) {
            return 0.0;
        }
        return entry.getSseHistory().get(entry.getSseHistory().size() - 1).getMaxShift();
    }

    private static double getLastSse(MetricsExporter.InitBenchmarkEntry entry) {
        if (entry == null || entry.getSseHistory() == null || entry.getSseHistory().isEmpty()) {
            return 0.0;
        }
        return entry.getSseHistory().get(entry.getSseHistory().size() - 1).getSse();
    }

    private static double getKppLastShiftOrDefault(MetricsExporter.BenchmarksData benchmarks) {
        if (benchmarks != null && benchmarks.getInitComparison() != null) {
            for (MetricsExporter.InitBenchmarkEntry e : benchmarks.getInitComparison()) {
                if ("kmeans++".equalsIgnoreCase(e.getInitMethod())) {
                    double s = getLastShift(e);
                    if (s > 0.0) {
                        return s;
                    }
                }
            }
        }
        return 1.74e-3;
    }

    private static List<Path> listSortedPngs(Path dir) throws IOException {
        if (dir == null || !Files.isDirectory(dir)) {
            return Collections.emptyList();
        }
        List<Path> pngs = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .forEach(pngs::add);
        }
        return pngs;
    }

    private static String formatKeywords(List<MetricsExporter.KeywordWeight> keywords, int limit) {
        if (keywords == null || keywords.isEmpty()) {
            return "";
        }
        int take = Math.min(limit, keywords.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < take; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(keywords.get(i).getTerm());
        }
        return sb.toString();
    }

    private static String formatTags(List<MetricsExporter.TagCount> tags, int limit) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        int take = Math.min(limit, tags.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < take; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            MetricsExporter.TagCount tc = tags.get(i);
            sb.append(tc.getTag()).append(" (").append(fmtInt(tc.getCount())).append(")");
        }
        return sb.toString();
    }

    private static <T> T readJsonOptional(Path file, Class<T> clazz) throws IOException {
        if (file == null || !Files.isRegularFile(file)) {
            return null;
        }
        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return GSON.fromJson(json, clazz);
    }
}
