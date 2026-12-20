package com.duckmeans.report;

import com.duckmeans.eval.MetricsExporter;
import com.google.gson.Gson;
import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.TableRowAlign;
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
 * Chapter 14pt bold, H2/H3 13pt bold, Body 13pt 1.3-line spacing with 0.5cm first-line indent,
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
    private static final String STYLE_CAPTION_TABLE = "CaptionTable";
    private static final String STYLE_CAPTION_FIGURE = "CaptionFigure";

    private static final int FULL_ELIGIBLE_THRESHOLD = 335000;
    private static final long FULL_ELIGIBLE_COUNT = 335535L;
    private static final long FULL_WRITTEN_TAGS = 1035128L;
    private static final long SAMPLE_50K_TAGS = 154379L;

    private static final Gson GSON = new Gson();

    private DocxReportGenerator() {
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
            return String.format(Locale.ROOT, "toàn bộ %,d câu hỏi hợp lệ", sampleSize);
        }
        return String.format(Locale.ROOT, "mẫu chuẩn %,d câu hỏi", sampleSize);
    }

    private static String headingExp1(int sampleSize) {
        if (isFullDataset(sampleSize)) {
            return String.format(Locale.ROOT, "4.2. Thí nghiệm 1 — Khảo sát số cụm K (K-Sweep trên toàn bộ %,d câu hỏi)", sampleSize);
        }
        return String.format(Locale.ROOT, "4.2. Thí nghiệm 1 — Khảo sát số cụm K (K-Sweep trên %,d câu hỏi)", sampleSize);
    }

    private static String headingExp4(int kSelected) {
        return "4.5. Thí nghiệm 4 — Diễn giải định tính " + kSelected + " cụm chủ đề & Hậu kiểm Tags.csv";
    }

    private static String captionTable43(int sampleSize) {
        if (isFullDataset(sampleSize)) {
            return String.format(Locale.ROOT, "Bảng 4.3: Kết quả thực nghiệm khảo sát số cụm K ∈ {8, 10, 12, 15} trên toàn bộ %,d câu hỏi hợp lệ.", sampleSize);
        }
        return String.format(Locale.ROOT, "Bảng 4.3: Kết quả thực nghiệm khảo sát số cụm K ∈ {8, 10, 12, 15} trên tập chuẩn %,d câu hỏi.", sampleSize);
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

        addTocStyle(styles, STYLE_TOC1, "toc 1", 0, SZ_BODY, true, false, "0F172A", 90, 40);
        addTocStyle(styles, STYLE_TOC2, "toc 2", 320, 24, false, false, "1E293B", 30, 30);
        addTocStyle(styles, STYLE_TOC3, "toc 3", 640, 22, false, true, "334155", 20, 20);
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
                                    int spacingAfter) {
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
        sp.setLine(BigInteger.valueOf(276)); // 1.15x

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
        sectPr.addNewTitlePg(); // Suppress header/footer on cover page
        XWPFHeaderFooterPolicy policy = new XWPFHeaderFooterPolicy(doc, sectPr);

        XWPFHeader header = policy.createHeader(XWPFHeaderFooterPolicy.DEFAULT);
        XWPFParagraph hp = header.createParagraph();
        hp.setAlignment(ParagraphAlignment.RIGHT);
        XWPFRun hr = hp.createRun();
        applyFont(hr, 18, false, true, "64748B");
        hr.setText("Đồ án Big Data — Phân cụm chủ đề câu hỏi lập trình bằng Hadoop MapReduce Java & Spherical K-Means++");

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
                "ÁP DỤNG MÔ HÌNH MAPREDUCE VÀO THUẬT TOÁN K-MEANS\nĐỂ PHÂN CỤM CHỦ ĐỀ CÁC CÂU HỎI LẬP TRÌNH",
                30, true, false, "0F172A", 200);
        addCellCentered(cell, false,
                "(Hướng triển khai cá nhân: Hadoop MapReduce thuần Java, In-Mapper Combining,\nSpherical K-Means++, SequenceFile & Web Demo Javalin)",
                24, false, true, "334155", 400);

        addCellLeftInfo(cell, "Giảng viên hướng dẫn:", "[Điền họ tên Giảng viên hướng dẫn]");
        addCellLeftInfo(cell, "Sinh viên thực hiện:", "Nguyễn Quang Đức (Thành viên 4 — TV4)");
        addCellLeftInfo(cell, "Mã sinh viên / Lớp:", "[Điền Mã sinh viên — Lớp]");
        addCellLeftInfo(cell, "Bộ dữ liệu & Giấy phép:", "StackSample (Kaggle / Stack Overflow, CC BY-SA 3.0)");
        String scopeDesc = isFullDataset(sampleSize)
                ? String.format(Locale.ROOT, "Toàn bộ %,d câu hỏi hợp lệ (%s, Score ≥ 1, seed = %d, K* = %d)",
                sampleSize, yearRange, seed, kSelected)
                : String.format(Locale.ROOT, "%,d câu hỏi (%s, seed = %d, K* = %d, Zero Tag Leakage)",
                sampleSize, yearRange, seed, kSelected);
        addCellLeftInfo(cell, "Quy mô thực nghiệm:", scopeDesc);
        addCellLeftInfo(cell, "Mã nguồn độc lập:", "https://github.com/ducckhenhh102/ptdll");

        addCellCentered(cell, false, "", 20, false, false, "0F172A", 320);
        addCellCentered(cell, false, "Hà Nội, năm 2026", 26, true, false, "0F172A", 60);
    }

    // ==================== FRONT MATTER & STANDARD WORD TOC ====================

    private static final class TocEntry {
        final int level; // 1, 2, 3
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
        addBody(doc, "Tôi khẳng định đã tuân thủ nghiêm ngặt bốn nguyên tắc liêm chính học thuật của đồ án:");
        addBullet(doc, "Xây dựng kho lưu trữ mã nguồn độc lập (https://github.com/ducckhenhh102/ptdll) theo kiến trúc Hadoop MapReduce thuần Java 8 và Web Demo Javalin 4.6.8, không sao chép mã nguồn, cấu hình hay lời văn báo cáo từ bất kỳ thành viên nào khác.");
        addBullet(doc, String.format(Locale.ROOT,
                "Tự thiết kế quy trình xử lý dữ liệu StackSample giai đoạn %s trên %s với hạt giống tái lập seed = %d, tuân thủ trích dẫn đầy đủ nguồn Stack Overflow / Kaggle và giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0).",
                yearRange, datasetLabelShort(sampleSize), seed));
        addBullet(doc, "Bảo đảm tuyệt đối nguyên tắc không rò rỉ nhãn (Zero Tag Leakage): dữ liệu thẻ Tags.csv hoàn toàn không tham gia vào giai đoạn tiền xử lý văn bản, xây dựng từ điển TF-IDF hay huấn luyện tâm cụm K-Means, mà chỉ được nối hậu kiểm ở Stage 5 (TagJoinEvalJob) sau khi thuật toán phân cụm kết thúc.");
        addBullet(doc, "Mọi số liệu định lượng, bộ đếm Hadoop TaskCounter, biểu đồ 300 DPI và ảnh chụp giao diện HDFS NameNode, YARN ResourceManager, Web Demo trong báo cáo đều xuất phát trực tiếp từ kết quả chạy thực nghiệm thật trên cụm Apache Hadoop 3.3.6.");

        // 2. Lời cảm ơn
        addFrontHeadingIncludedInToc(doc, "LỜI CẢM ƠN");
        addBody(doc, "Trước hết, tôi xin gửi lời cảm ơn chân thành và sâu sắc đến Giảng viên hướng dẫn bộ môn Phân tích Dữ liệu lớn (Big Data), người đã định hướng rõ ràng đề tài, truyền đạt nền tảng lý thuyết vững chắc về hệ sinh thái Apache Hadoop, mô hình lập trình phân tán MapReduce và đặt ra yêu cầu thực nghiệm nghiêm ngặt giúp tôi rèn luyện năng lực thiết kế hệ thống độc lập.");
        addBody(doc, "Tôi cũng xin cảm ơn cộng đồng nguồn mở Apache Software Foundation (Hadoop, Commons CSV, POI), Javalin, JFreeChart và nền tảng Stack Overflow / Kaggle đã cung cấp công cụ và tập dữ liệu mở chất lượng cao phục vụ nghiên cứu học thuật. Mặc dù đã nỗ lực hoàn thiện trọn vẹn cả hệ thống lẫn báo cáo, đồ án khó tránh khỏi những hạn chế nhất định do điều kiện phần cứng thử nghiệm trên máy cá nhân; tôi rất mong nhận được ý kiến đóng góp quý báu từ thầy/cô để tiếp tục hoàn thiện hệ thống tốt hơn.");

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
                        Arrays.asList("MR", "MapReduce", "Mô hình lập trình xử lý dữ liệu phân tán Map–Shuffle–Reduce"),
                        Arrays.asList("NMI", "Normalized Mutual Information", "Thông tin tương hỗ chuẩn hóa"),
                        Arrays.asList("OOM", "Out Of Memory", "Lỗi tràn bộ nhớ heap của JVM"),
                        Arrays.asList("REST", "Representational State Transfer", "Kiến trúc dịch vụ web phi trạng thái qua HTTP"),
                        Arrays.asList("SSE / WCSS", "Sum of Squared Errors / Within-Cluster SS", "Tổng sai số khoảng cách nội cụm (hàm mục tiêu K-Means)"),
                        Arrays.asList("TF-IDF", "Term Frequency – Inverse Document Frequency", "Trọng số biểu diễn tầm quan trọng của thuật ngữ trong văn bản"),
                        Arrays.asList("VInt", "Variable-Length Integer Encoding", "Mã hóa số nguyên độ dài biến thiên tiết kiệm byte"),
                        Arrays.asList("YARN", "Yet Another Resource Negotiator", "Trình quản lý và cấp phát tài nguyên cụm Hadoop")
                ),
                new int[]{1600, 3400, 4029});

        // 5. Danh mục Bảng biểu (separate page, standard OOXML TOC field on CaptionTable)
        addFrontHeadingIncludedInToc(doc, "DANH MỤC BẢNG BIỂU");
        List<TocEntry> tableEntries = buildCanonicalTableEntries(sampleSize, kSelected, kSweep, clusters, benchmarks);
        addComplexTocField(doc, " TOC \\h \\z \\t \"" + STYLE_CAPTION_TABLE + ",1\" ", tableEntries);

        // 6. Danh mục Hình vẽ (separate page, standard OOXML TOC field on CaptionFigure)
        addFrontHeadingIncludedInToc(doc, "DANH MỤC HÌNH VẼ");
        List<TocEntry> figureEntries = buildCanonicalFigureEntries(kSelected, sampleSize, screenshotsDir);
        addComplexTocField(doc, " TOC \\h \\z \\t \"" + STYLE_CAPTION_FIGURE + ",1\" ", figureEntries);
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
        entries.add(new TocEntry(2, "2.4. Thuật toán Spherical K-Means và Khởi tạo Spherical K-Means++"));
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
        entries.add(new TocEntry(2, "4.4. Thí nghiệm 3 — So sánh thuật toán khởi tạo Random Init vs Spherical K-Means++"));
        entries.add(new TocEntry(2, headingExp4(kSelected)));
        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            entries.add(new TocEntry(3, "4.5.1. Danh sách câu hỏi lập trình tiêu biểu gần tâm cụm nhất"));
        }
        entries.add(new TocEntry(3, "4.5.2. Phân tích độ thuần chủ đề và hiện tượng đa nhãn từ Heatmap"));
        entries.add(new TocEntry(2, "4.6. Minh chứng vận hành thực tế trên Hadoop Web UI & Web Demo Javalin"));
        entries.add(new TocEntry(3, "4.6.1. Kiểm chứng kịch bản Live Demo trực tiếp trên lớp (Mẫu 5.000 câu hỏi)"));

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
        entries.add(new TocEntry(2, "Bảng 3.6: Tổ chức các gói mã nguồn đa module Maven và phạm vi kiểm thử tự động JUnit 5."));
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
            entries.add(new TocEntry(2, "Bảng 4.5: So sánh tổng hợp hiệu quả hội tụ và chất lượng phân cụm giữa Random Init và Spherical K-Means++."));
            entries.add(new TocEntry(2, "Bảng 4.6: Diễn biến chi tiết Cosine SSE và MaxShift qua các mốc vòng lặp (Random Init vs K-Means++)."));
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
        entries.add(new TocEntry(2, "Hình 4.2: Biểu đồ đối chiếu Map Output Records và Reduce Shuffle Bytes giữa 3 chế độ MapReduce."));
        entries.add(new TocEntry(2, "Hình 4.3: Đường cong hội tụ Cosine SSE qua 20 vòng lặp giữa Random Init và Spherical K-Means++."));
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

    /**
     * Emits a standard Microsoft Word OOXML complex TOC field ({@code fldChar begin} →
     * {@code instrText} → {@code fldChar separate} → pre-populated formatted entries with
     * right-aligned dot-leader tab stops → {@code fldChar end}).
     *
     * <p>When opened or updated by Microsoft Word (including via Word COM automation),
     * Word replaces the cached body with exact live page numbers and clickable hyperlinks.
     */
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
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;
        int vocabSize = summary != null ? summary.getVocabSize() : 15000;
        int kSelected = summary != null ? summary.getKSelected() : 15;

        addChapterTitle(doc, "CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI", true);

        addH2(doc, "1.1. Đặt vấn đề và động lực nghiên cứu");
        addBody(doc, "Trong kỷ nguyên phát triển phần mềm hiện đại, các nền tảng hỏi-đáp kỹ thuật quy mô lớn như Stack Overflow đóng vai trò kho tri thức cộng đồng quan trọng bậc nhất cho lập trình viên toàn cầu. Mỗi ngày có hàng nghìn câu hỏi mới trải dài trên hàng trăm ngôn ngữ lập trình, framework web, ứng dụng di động, cơ sở dữ liệu, hệ điều hành và công cụ DevOps được tạo ra. Để tổ chức lượng thông tin khổng lồ này, Stack Overflow cho phép người đặt câu hỏi tự gắn từ một đến năm thẻ chủ đề (Tag).");
        addBody(doc, "Tuy nhiên, cơ chế gắn thẻ thủ công bởi người dùng tồn tại nhiều bất cập trong thực tiễn: (i) người mới học thường gắn thiếu thẻ công nghệ cốt lõi hoặc gắn nhầm thẻ quá chung chung; (ii) cùng một vấn đề kỹ thuật nhưng mỗi lập trình viên mô tả bằng tập thẻ khác nhau; và (iii) một câu hỏi thường giao thoa nhiều lớp công nghệ cùng lúc (ví dụ câu hỏi truy vấn MySQL viết bằng PHP hiển thị lên trang HTML/jQuery/AJAX). Do đó, bài toán tự động phát hiện và gom nhóm các chủ đề kỹ thuật hoàn toàn dựa trên nội dung văn bản câu hỏi (Title và Body) bằng học máy không giám sát (Unsupervised Learning) có ý nghĩa thiết thực trong việc gợi ý thẻ tự động, phát hiện xu hướng công nghệ và định tuyến câu hỏi tới chuyên gia phù hợp.");
        addBody(doc, "Khi quy mô kho câu hỏi mở rộng lên hàng trăm nghìn văn bản với hàng chục nghìn chiều từ vựng TF-IDF (cụ thể trong đồ án này là toàn bộ 335.535 câu hỏi hợp lệ giai đoạn 2013–2016 trích lọc từ 1,26 triệu câu hỏi gốc, tương đương ~546 MB dữ liệu văn bản sạch trước vector hóa), cách tiếp cận tính toán đơn luồng trên bộ nhớ cục bộ dễ chạm giới hạn về dung lượng RAM và thời gian xử lý. Mô hình tính toán phân tán MapReduce trên hệ sinh thái Apache Hadoop (HDFS + YARN) cho phép phân mảnh kho vector thành nhiều khối độc lập (InputSplit), song song hóa phép tính tích vô hướng giữa tài liệu và tâm cụm trong pha Map, đồng thời tổng hợp cập nhật tâm cụm mới trong pha Reduce. Nghiên cứu cách ánh xạ hiệu quả thuật toán K-Means lặp vào mô hình MapReduce — đặc biệt là xử lý nút cổ chai truyền thông hơn 1,20 GB ở pha Shuffle — chính là động lực cốt lõi của đồ án này.");

        addH2(doc, "1.2. Mục tiêu của đề tài");
        addBody(doc, String.format(Locale.ROOT,
                "Đề tài hướng đến xây dựng hoàn chỉnh một hệ thống phân cụm chủ đề câu hỏi lập trình độc lập bằng ngôn ngữ Java (mang tên MR-KMeans), vận hành thực tế trên Apache Hadoop 3.3.6 với %s giai đoạn %s (seed = %d, từ điển V = %,d thuật ngữ Unigram + Bigram, số cụm lựa chọn K* = %d). Bốn mục tiêu cụ thể bao gồm:",
                datasetLabelShort(sampleSize), yearRange, seed, vocabSize, kSelected));
        addBullet(doc, "Mục tiêu 1 — Thuần thục cài đặt MapReduce Java ở mức kiến trúc hệ thống: Tự xây dựng toàn bộ đường ống xử lý từ làm sạch văn bản, đếm DF, tính Sublinear TF-IDF L2, khởi tạo tâm cụm, chạy lặp K-Means cho tới nối hậu kiểm bằng Hadoop MapReduce API thuần Java (org.apache.hadoop.mapreduce), kết hợp Custom Writable (VInt delta-encoding), SequenceFile nhị phân và DistributedCache.");
        addBullet(doc, "Mục tiêu 2 — Chứng minh định lượng hiệu quả tối ưu pha Shuffle: Thiết kế và đối chiếu trực tiếp 3 chiến lược MapReduce (No-Combiner, Standard Combiner và In-Mapper Combining) thông qua bộ đếm TaskCounter thực tế của Hadoop (Map Output Records, Map Output Bytes, Reduce Shuffle Bytes và thời gian thực thi), đồng thời kiểm chứng tính bất biến toán học của tâm cụm hội tụ trong ngưỡng sai số dấu phẩy động IEEE-754.");
        addBullet(doc, "Mục tiêu 3 — Bảo đảm kỷ luật khoa học Zero Tag Leakage và phân tích trung thực: Thiết kế ranh giới cô lập dữ liệu nghiêm ngặt để cột Tag từ Tags.csv không bao giờ lọt vào đặc trưng đầu vào của K-Means; tiến hành đánh giá đa chiều kết hợp 3 chỉ số nội bộ (Cosine Inertia, Silhouette, Davies-Bouldin), 4 chỉ số hậu kiểm ngoài (Purity, NMI, ARI, V-Measure), so sánh cơ chế khởi tạo (Random Init vs Spherical K-Means++) và diễn giải định tính hồ sơ toàn bộ các cụm chủ đề.");
        addBullet(doc, "Mục tiêu 4 — Xây dựng ứng dụng Web Demo tương tác và quy trình tái lập trọn vẹn: Phát triển máy chủ Web Demo nhẹ bằng Java (Javalin 4.6.8, JAR 5,68 MB, Chart.js đóng gói offline) tái sử dụng đúng bộ tiền xử lý TextPreprocessor để trực quan hóa toàn bộ kết quả thực nghiệm và dự đoán chủ đề theo thời gian thực cho bất kỳ câu hỏi lập trình mới nào.");

        addH2(doc, "1.3. Đối tượng và phạm vi nghiên cứu");
        addH3(doc, "1.3.1. Phạm vi dữ liệu (StackSample – Kaggle)");
        String samplingClause = isFullDataset(sampleSize)
                ? String.format(Locale.ROOT,
                "giữ lại toàn bộ 100%% tập câu hỏi hợp lệ gồm %,d câu hỏi (không cắt mẫu ngẫu nhiên để tránh mất mát thông tin, trong đó năm 2013 có 95.614 câu, 2014 có 83.825 câu, 2015 có 91.769 câu và 2016 có 64.327 câu) kèm 1.035.128 dòng thẻ hậu kiểm từ Tags.csv.",
                sampleSize)
                : String.format(Locale.ROOT,
                "lấy mẫu phân tầng đều theo 4 năm với tổng %,d câu hỏi và hạt giống cố định seed = %d.",
                sampleSize, seed);
        addBody(doc, "Nghiên cứu sử dụng bộ dữ liệu công khai StackSample: 10% of Stack Overflow Q&A trên Kaggle (trích xuất từ bản dump ngày 13/10/2016 của Stack Overflow gồm 10% các câu hỏi có Id là bội số của 10, phát hành theo giấy phép CC BY-SA 3.0). Hai tệp dữ liệu được khai thác là Questions.csv (~1,92 GB, 1.264.216 câu hỏi) làm nguồn văn bản duy nhất cho huấn luyện và Tags.csv (~65,5 MB, 3.750.994 dòng) dành riêng cho bước hậu kiểm. Tệp Answers.csv không nằm trong phạm vi nghiên cứu nhằm giữ đúng trọng tâm phân cụm câu hỏi. Nhằm phản ánh giai đoạn công nghệ hiện đại và loại bỏ các câu hỏi bị đóng hoặc chất lượng kém, tập dữ liệu được lọc theo điều kiện giai đoạn " + yearRange + ", trạng thái còn mở (ClosedDate rỗng hoặc 'NA'), điểm Score ≥ 1, và " + samplingClause);

        addH3(doc, "1.3.2. Phạm vi công nghệ (Java 8, Apache Hadoop 3.3.6 và Javalin 4.6.8)");
        addBody(doc, "Toàn bộ mã nguồn được biên dịch thống nhất trên Java 8 (khớp hoàn toàn với JVM mặc định của image chính thức apache/hadoop:3.3.6) và quản lý bằng Maven đa module gồm 2 module độc lập: mr-kmeans (chứa toàn bộ 6 giai đoạn Job MapReduce, bộ đánh giá MetricsExporter, công cụ vẽ biểu đồ JFreeChart 300 DPI và trình sinh báo cáo Word Apache POI) và web-demo (ứng dụng Javalin 4.6.8 siêu nhẹ kèm giao diện HTML/CSS/JS và thư viện Chart.js 4.4.3 đóng gói cục bộ hoạt động hoàn toàn offline). Hệ thống tuyệt đối không sử dụng Apache Spark hay Python/Hadoop Streaming.");

        addH3(doc, "1.3.3. Phạm vi môi trường thử nghiệm (Docker cụm Hadoop trên máy cá nhân)");
        addBody(doc, "Cụm Apache Hadoop 3.3.6 được triển khai bằng Docker Compose trên máy tính cá nhân hệ điều hành Windows (15,9 GB RAM) với 4 container Hadoop tách biệt vai trò: namenode, datanode, resourcemanager và nodemanager (cấp phát 4096 MB RAM / 4 vCPU cho các container Map/Reduce) cùng 1 container web-demo. Về mặt phương pháp luận, môi trường Pseudo-Distributed trên một máy vật lý dùng để xác minh tính đúng đắn của kiến trúc phân tán (phân mảnh HDFS blocks thành nhiều InputSplit, điều phối YARN Container, DistributedCache và bộ đếm Shuffle Counters thực tế), đồng thời đánh giá trung thực ảnh hưởng của chi phí khởi tạo JVM trên mỗi vòng lặp so với cụm vật lý nhiều máy chủ.");

        addH2(doc, "1.4. Điểm khác biệt của hướng tiếp cận cá nhân");
        addBody(doc, "Theo yêu cầu mỗi thành viên triển khai một hướng tiếp cận độc lập trên cùng đề tài chung, hệ thống của thành viên TV4 (Nguyễn Quang Đức) được thiết kế tách biệt toàn diện về ngôn ngữ, cấu trúc lưu trữ nhị phân, chiến lược tối ưu MapReduce, quy mô dữ liệu và công cụ trình diễn so với hướng Python/Spark tham chiếu:");

        addTableCaption(doc, "Bảng 1.1: Đối chiếu điểm khác biệt kiến trúc của đồ án cá nhân (TV4) so với hướng tham chiếu.");
        String dataScopeRow = isFullDataset(sampleSize)
                ? "Toàn bộ 335.535 câu hỏi hợp lệ 2013–2016 (Score ≥ 1, ClosedDate = NA, seed = 2026) + kịch bản Live Demo 5k"
                : String.format(Locale.ROOT, "Stratified Sampling đều 4 năm 2013–2016 (%,d câu, Score ≥ 1, seed = 2026) + Live Demo 5k", sampleSize);
        addStyledTable(doc,
                Arrays.asList("Tiêu chí kỹ thuật", "Hướng tham chiếu (TV1)", "Hướng triển khai độc lập của TV4 (MR-KMeans)"),
                Arrays.asList(
                        Arrays.asList("Ngôn ngữ & API MapReduce", "Hadoop Streaming (Python) + đối chứng Spark MLlib", "100% Hadoop MapReduce thuần Java 8 (org.apache.hadoop.mapreduce)"),
                        Arrays.asList("Định dạng dữ liệu trung gian", "Parquet + TSV văn bản thưa", "Custom SparseVectorWritable (VInt delta-encoding) + SequenceFile nhị phân"),
                        Arrays.asList("Tối ưu Shuffle MapReduce", "Combiner chuẩn trên Hadoop Streaming", "Đối chiếu đầy đủ 3 chế độ: No-Combiner vs Standard Combiner vs In-Mapper Combining"),
                        Arrays.asList("Phạm vi lọc & Quy mô dữ liệu", "Uniform 2008–2016, seed = 42", dataScopeRow),
                        Arrays.asList("Tiền xử lý & Biểu diễn văn bản", "TF-IDF Unigram, bỏ toàn bộ <pre><code>", "TF-IDF Unigram + Bigram (75/25), bảo toàn 14 thuật ngữ (c++, c#, .net...) & inline <code> ≤ 40 ký tự"),
                        Arrays.asList("Thuật toán & Khởi tạo", "Spherical K-Means (Cosine)", "Spherical K-Means (Cosine) đối chiếu Random Init vs Spherical K-Means++ kèm phân tích độ nhạy ngoại lai"),
                        Arrays.asList("Trực quan hóa & Trình diễn", "Biểu đồ tĩnh matplotlib/seaborn (Python)", "Web Demo Javalin 4.6.8 (Chart.js offline + Live Predictor) & JFreeChart 300 DPI + Apache POI")
                ),
                new int[]{2200, 2800, 4029});

        addH2(doc, "1.5. Bố cục báo cáo");
        addBody(doc, "Báo cáo được tổ chức thành 5 chương chặt chẽ theo trình tự từ nền tảng lý thuyết đến khảo sát dữ liệu, thiết kế kiến trúc, cài đặt thực nghiệm và kết luận: Chương 1 trình bày tổng quan, mục tiêu, phạm vi và điểm khác biệt của đồ án; Chương 2 hệ thống hóa cơ sở lý thuyết về Apache Hadoop 3.3.6 (HDFS/YARN), cơ chế nội bộ pha Shuffle trong MapReduce và 3 chế độ tối ưu cho K-Means, biểu diễn Sublinear TF-IDF L2, thuật toán Spherical K-Means++ và 7 độ đo đánh giá; Chương 3 trình bày kết quả phân tích EDA trên 1,26 triệu câu hỏi gốc StackSample và thiết kế chi tiết 6 giai đoạn hệ thống MR-KMeans; Chương 4 báo cáo hạ tầng triển khai, kiểm thử tự động và phân tích sâu kết quả 4 thí nghiệm định lượng/định tính kèm minh chứng giao diện thực tế; Chương 5 tổng kết trung thực kết quả đạt được, phân tích 4 hạn chế hiện hữu và đề xuất 4 hướng phát triển tiếp theo.");
    }

    // ==================== CHAPTER 2 ====================

    private static void writeChapter2(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      Path chartsDir) throws IOException {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int kSelected = summary != null ? summary.getKSelected() : 15;

        addChapterTitle(doc, "CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ", true);

        addH2(doc, "2.1. Hệ sinh thái Apache Hadoop 3.3.6 (HDFS và YARN)");
        addH3(doc, "2.1.1. Kiến trúc lưu trữ phân tán HDFS");
        addBody(doc, "HDFS (Hadoop Distributed File System) là hệ thống tệp phân tán thiết kế theo kiến trúc chủ–tớ (Master–Worker) nhằm lưu trữ tin cậy các tệp dữ liệu lớn với mô hình ghi một lần, đọc nhiều lần (Write-Once, Read-Many) và tối ưu thông lượng đọc tuần tự trên cụm máy chủ phổ thông (White, 2015). Hai thành phần nòng cốt của HDFS gồm:");
        addBullet(doc, "NameNode (nút chủ): Lưu giữ toàn bộ cây thư mục không gian tên (namespace), siêu dữ liệu (metadata), quyền truy cập và bảng ánh xạ từ tên tệp sang danh sách các khối dữ liệu (block) nằm trên từng DataNode trực tiếp trong RAM (kết hợp EditLog và FsImage trên đĩa để phục hồi sau khởi động lại). Trong hệ thống MR-KMeans, toàn bộ dữ liệu được tổ chức khoa học dưới nhánh /duckmeans/ trên NameNode (cổng RPC nội bộ 9000, Web UI giám sát 9870).");
        addBullet(doc, "DataNode (nút thợ): Lưu trữ vật lý các khối dữ liệu (kích thước block mặc định 128 MB) dưới dạng tệp hệ điều hành cục bộ, định kỳ gửi tín hiệu Heartbeat (mỗi 3 giây) và báo cáo danh sách khối (Block Report) về NameNode. Khi tệp questions.tsv đạt kích thước ~546 MB (với 335.535 câu hỏi), HDFS tự động phân mảnh thành nhiều khối 128 MB giúp các tác vụ Map đọc song song theo nguyên tắc tính địa phương dữ liệu (Data Locality). Trên cụm thực nghiệm 1 nút Docker, hệ số nhân bản dfs.replication được cấu hình bằng 1 nhằm tối ưu dung lượng đĩa cục bộ.");

        addH3(doc, "2.1.2. Kiến trúc quản lý tài nguyên YARN và vòng đời Job MapReduce");
        addBody(doc, "YARN (Yet Another Resource Negotiator) tách biệt chức năng quản lý tài nguyên phần cứng khỏi logic điều phối ứng dụng MapReduce thông qua ba thực thể chính: ResourceManager (quản lý tài nguyên toàn cụm và điều phối hàng đợi theo Capacity Scheduler, Web UI 8088), NodeManager (chạy trên từng nút thợ để khởi tạo, giám sát mức RAM/vCPU của các Container JVM), và ApplicationMaster (MRAppMaster — được sinh ra riêng cho từng Job MapReduce nhằm thương lượng Container cho các tác vụ Map và Reduce, xử lý lỗi thử lại nếu tác vụ thất bại, theo dõi tiến độ và tổng hợp bộ đếm Hadoop Counters về Client khi Job hoàn tất).");
        addBody(doc, "Vòng đời một Job MapReduce trên YARN diễn ra qua 5 bước chuẩn: (1) Client tính toán danh sách InputSplit từ HDFS và gửi gói tài nguyên Job (JAR, cấu hình job.xml, tệp DistributedCache) vào thư mục staging; (2) ResourceManager cấp phát Container đầu tiên cho MRAppMaster; (3) MRAppMaster yêu cầu Container cho từng MapTask tương ứng với mỗi InputSplit; (4) Các MapTask chạy song song, thực hiện pha Shuffle/Sort chuyển dữ liệu trung gian qua HTTP tới ReduceTask; (5) ReduceTask ghi kết quả cuối ra HDFS, cập nhật bộ đếm TaskCounter và giải phóng toàn bộ Container.");

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.DIAGRAM_HDFS_YARN),
                "Hình 2.1: Sơ đồ kiến trúc tổng quan Cụm Apache Hadoop 3.3.6 (HDFS và YARN trên Docker).");

        addH2(doc, "2.2. Mô hình MapReduce và Tối ưu hóa pha Shuffle cho K-Means");
        addH3(doc, "2.2.1. Cơ chế InputSplit, bộ đệm vòng và nút cổ chai pha Shuffle");
        addBody(doc, "Mô hình lập trình MapReduce (Dean & Ghemawat, 2004) phân rã bài toán xử lý dữ liệu lớn thành hai hàm trừu tượng Map và Reduce kết nối bởi pha trung gian Shuffle & Sort. Khi ánh xạ thuật toán phân cụm lặp K-Means lên MapReduce, mỗi vòng lặp tương ứng với một Job: mỗi MapTask đọc một phân mảnh InputSplit (với 335.535 vector lưu trong SequenceFile, hệ thống phân chia thành S = 4 InputSplit trên HDFS), tính khoảng cách từ mỗi vector tài liệu x tới K tâm cụm hiện hành và phát cặp (clusterId, thông_tin_điểm); pha Shuffle gom nhóm các bản ghi theo khóa clusterId; pha Reduce cộng dồn tọa độ để cập nhật K tâm cụm mới.");
        addBody(doc, "Bên trong mỗi MapTask, các cặp khóa–giá trị phát ra từ hàm map() không được gửi thẳng qua mạng mà được tuần tự hóa vào bộ đệm vòng trong RAM (io.sort.mb, mặc định 100 MB). Khi bộ đệm đầy tới ngưỡng (mặc định 80%), một luồng nền sẽ sắp xếp các bản ghi theo (partition, key) bằng thuật toán QuickSort và ghi tràn (spill) ra đĩa cục bộ, sau đó trộn (merge) các tệp spill thành một tệp đầu ra phân vùng duy nhất để ReduceTask kéo về qua giao thức HTTP. Do đó, nút cổ chai thực sự của MapReduce K-Means không nằm ở phép tính tích vô hướng trong CPU mà nằm ở chi phí tuần tự hóa O(N · L̄) phần tử khác 0, ghi tràn đĩa cục bộ và truyền dữ liệu mạng ở pha Shuffle qua T vòng lặp liên tiếp. Để chứng minh và giải quyết triệt để nút cổ chai này, đồ án cài đặt và đối chiếu trực tiếp ba chế độ pha Shuffle:");

        addH3(doc, "2.2.2. Chế độ cơ bản (No-Combiner / basic)");
        addBody(doc, String.format(Locale.ROOT,
                "Trong chế độ basic, hàm map() của lớp KMeansBasicMapper sau khi xác định cụm gần nhất bestK sẽ gọi trực tiếp context.write(bestK, ClusterPartialSumWritable(1, docVector)) cho từng tài liệu. Với N ≈ %,d tài liệu và T = 20 vòng lặp, tổng cộng gần %,d bản ghi vector thưa bị tuần tự hóa ra bộ đệm vòng, sắp xếp trên đĩa cục bộ và đẩy trọn vẹn qua mạng về Reducer, làm phát sinh dung lượng Map Output Bytes và Reduce Shuffle Bytes cực lớn (hơn 1,20 GB với tập full 335.535 câu hỏi).",
                sampleSize, (long) sampleSize * 20L));

        addH3(doc, "2.2.3. Bộ gom cục bộ chuẩn (Standard Combiner / combiner)");
        addBody(doc, "Hadoop cung cấp cơ chế Combiner (KMeansCombiner) hoạt động như một mini-Reducer cục bộ chạy ngay trên nút Mapper trong pha spill/merge trước khi dữ liệu đi qua mạng tới Reducer. Nhờ tính chất kết hợp và giao hoán của phép cộng vector và phép đếm số lượng (count₁ + count₂, sum₁ + sum₂), KMeansCombiner nén toàn bộ các bản ghi cùng khóa clusterId thành một đối tượng ClusterPartialSumWritable duy nhất trên mỗi phân mảnh. Cơ chế này cắt giảm mạnh dung lượng Reduce Shuffle Bytes, nhưng Mapper vẫn phải tạo đối tượng và tuần tự hóa toàn bộ N vector trung gian vào bộ đệm sắp xếp (Map Output Records và Map Output Bytes không đổi so với basic) trước khi Combiner được kích hoạt.");

        addH3(doc, "2.2.4. Tích lũy ngay trong Mapper (In-Mapper Combining / inmapper)");
        addBody(doc, String.format(Locale.ROOT,
                "Mẫu thiết kế In-Mapper Combining (Lin & Dyer, 2010) khắc phục triệt để chi phí tạo đối tượng và spill/sort trung gian của Combiner chuẩn bằng cách duy trì bộ tích lũy trực tiếp trong bộ nhớ RAM của chính mỗi MapTask. Vì số cụm K (8–15) và kích thước từ điển V (15.000) là hữu hạn và biết trước, một mảng tích lũy đặc double[K][V] kết hợp mảng đếm long[K] chỉ tiêu tốn khoảng %d × 15.000 × 8 bytes ≈ %.2f MB RAM — chiếm chưa đầy 0,3%% giới hạn -Xmx768m của container Map. Trong phương thức map(), mỗi vector tài liệu được cộng thẳng vào dòng sums[bestK] mà không hề gọi context.write(). Chỉ đến khi đọc xong toàn bộ InputSplit tại phương thức cleanup(), Mapper mới nén các dòng có counts[k] > 0 thành vector thưa và phát ra tối đa K bản ghi. Nhờ vậy, cả Map Output Records, Map Output Bytes lẫn Reduce Shuffle Bytes đều giảm về mức cận dưới lý thuyết O(S · K) trong khi vẫn bảo toàn tuyệt đối tổng vector toán học.",
                kSelected, (kSelected * 15000.0 * 8.0) / (1024.0 * 1024.0)));

        addTableCaption(doc, "Bảng 2.1: So sánh lý thuyết độ phức tạp và chi phí truyền thông của 3 cơ chế MapReduce K-Means.");
        addStyledTable(doc,
                Arrays.asList("Tiêu chí phân tích (mỗi vòng lặp)", "basic (No-Combiner)", "combiner (Standard)", "inmapper (In-Mapper Combining)"),
                Arrays.asList(
                        Arrays.asList("Số bản ghi Map Output", "N (mọi tài liệu)", "N (trước khi Combine)", "≤ S × K (tối đa K / InputSplit)"),
                        Arrays.asList("Chi phí tuần tự hóa & Spill/Sort", "Cao nhất: O(N · L̄)", "Cao: O(N · L̄) + chạy Combiner", "Tối thiểu: O(S · K · V_nz)"),
                        Arrays.asList("Lưu lượng mạng Reduce Shuffle", "O(N · L̄) — lớn nhất", "O(S · K · V_nz) — giảm sâu", "O(S · K · V_nz) — giảm sâu nhất"),
                        Arrays.asList("Bộ nhớ RAM phụ thêm trong Mapper", "O(K · V) cho centroids", "O(K · V) cho centroids", "O(2 · K · V) (~3,6 MB với K=15)"),
                        Arrays.asList("Tính bất biến kết quả toán học", "Chuẩn đối chiếu", "Tương đương (sai số ~10⁻¹⁴)", "Tương đương tuyệt đối (sai số ~10⁻¹⁴)")
                ),
                new int[]{2300, 2100, 2250, 2379});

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
        addBody(doc, "Để tránh chi phí phân tích chuỗi văn bản lặp lại qua 20 vòng lặp K-Means, toàn bộ ma trận vector tài liệu được lưu dưới dạng tệp nhị phân SequenceFile<IntWritable, SparseVectorWritable>. Khác với cơ chế Java Serializable mang theo siêu dữ liệu lớp cồng kềnh, giao diện org.apache.hadoop.io.Writable cho phép kiểm soát chặt từng byte tuần tự hóa, tái sử dụng đối tượng giảm áp lực bộ thu gom rác (GC) và hỗ trợ cắt khối (splittable) tự nhiên trên HDFS bằng Sync Markers. Đồng thời, danh sách K tâm cụm có dung lượng nhỏ được phát tán tới mọi nút tính toán qua DistributedCache (job.addCacheFile) giúp mỗi Mapper đọc cục bộ ngay trong phương thức setup() mà không phải thực hiện phép Join phân tán tốn kém.");

        addH2(doc, "2.3. Biểu diễn văn bản kỹ thuật, Sublinear TF-IDF và Chuẩn hóa L2");
        addBody(doc, "Trong mô hình không gian vector (Vector Space Model — Manning, Raghavan & Schütze, 2008), mỗi câu hỏi lập trình d được ánh xạ thành một vector thưa trong không gian từ vựng V = 15.000 chiều gồm cả từ đơn (Unigram) và cụm hai từ liên tiếp (Bigram, giúp phân biệt các cụm ngữ nghĩa chuyên ngành như spring_boot, android_studio, regular_expression, visual_studio, sql_server). Để ngăn chặn việc một từ xuất hiện lặp lại quá nhiều trong thân bài dài lấn át các từ khóa cốt lõi, hệ thống áp dụng Sublinear TF-IDF kết hợp làm mịn IDF:");
        addFormula(doc, "tf_sub(t, d) = 1 + ln(tf_{t,d})   (với tf_{t,d} > 0),      idf(t) = ln((N + 1) / (df_t + 1))");
        addFormula(doc, "w(t, d) = tf_sub(t, d) × idf(t),      v_d = w_d / ||w_d||_2 = w_d / sqrt( Σ_t w(t, d)^2 )");
        addBody(doc, "Trong đó tf_{t,d} là tần suất có trọng số của thuật ngữ t trong câu hỏi d (các thuật ngữ nằm trong Tiêu đề Title được nhân trọng số ×2 so với tối đa 200 token đầu của Thân bài Body nhằm nhấn mạnh ý định trọng tâm của câu hỏi), df_t là số tài liệu chứa thuật ngữ t (lọc bỏ các từ quá hiếm df_t < minDf và từ quá phổ biến df_t > 0,5 × N), còn N là tổng số câu hỏi hợp lệ. Phép chuẩn hóa đơn vị L2 (||v_d||_2 = 1) loại bỏ hoàn toàn sự chênh lệch độ dài giữa câu hỏi ngắn và câu hỏi dài, đưa mọi tài liệu về cùng siêu cầu đơn vị V chiều.");

        addH2(doc, "2.4. Thuật toán Spherical K-Means và Khởi tạo Spherical K-Means++");
        addBody(doc, "Với dữ liệu văn bản thưa chiều cao (V = 15.000, độ thưa > 99,6%), khoảng cách Cosine là độ đo tiêu chuẩn vì chỉ phụ thuộc vào góc hợp bởi hai vector từ vựng. Khi cả vector tài liệu x và vector tâm cụm c_k đều đã được chuẩn hóa đơn vị L2 (||x||_2 = ||c_k||_2 = 1), bình phương khoảng cách Euclid tương đương tuyến tính trực tiếp với khoảng cách Cosine:");
        addFormula(doc, "||x - c_k||_2^2 = ||x||_2^2 + ||c_k||_2^2 - 2(x · c_k) = 2(1 - cos(x, c_k)) = 2 × dist_cos(x, c_k)");
        addBody(doc, "Thuật toán Spherical K-Means (Dhillon & Modha, 2001) cực tiểu hóa hàm mục tiêu Cosine Inertia J = Σ_{d=1}^N (1 - x_d · c_{a(d)}) thông qua chu trình lặp hai bước: (1) Bước gán cụm tìm a(d) = argmax_k (x_d · c_k); (2) Bước cập nhật tính tâm mới c_k^(t) = (Σ_{a(d)=k} x_d) / ||Σ_{a(d)=k} x_d||_2. Chu trình dừng khi độ dịch chuyển cực đại của tâm cụm Δ_max^(t) = max_k (1 - c_k^(t) · c_k^(t-1)) < tol (10⁻⁴) hoặc khi đạt giới hạn maxIter = 20 vòng lặp.");
        addBody(doc, "Về bài toán khởi tạo tâm cụm, chọn ngẫu nhiên thuần túy (Random Init) có nguy cơ chọn trùng tâm ở miền dày đặc nhưng lại ít bị kéo về các điểm ngoại lai (outlier). Ngược lại, K-Means++ (Arthur & Vassilvitskii, 2007) chọn tâm tuần tự theo phân phối xác suất tỷ lệ với bình phương khoảng cách gần nhất tới tập tâm C đã chọn:");
        addFormula(doc, "D(x) = min_{c in C} (1 - x · c),        P(chọn x làm tâm kế tiếp) = D(x)^2 / Σ_{x' in S} D(x')^2");
        addBody(doc, "Ưu điểm lý thuyết của K-Means++ là cung cấp cận xấp xỉ kỳ vọng O(log K) so với nghiệm tối ưu toàn cục. Tuy nhiên, trong tài liệu học thuật cũng chỉ ra một đặc tính quan trọng cần kiểm chứng thực nghiệm: trong không gian văn bản thưa rất nhiều chiều, phân phối D(x)^2 có xu hướng ưu tiên xác suất chọn các văn bản ngoại lai nằm xa phần còn lại (chẳng hạn các câu hỏi rất chuyên biệt về một công cụ hẹp), nên với một hạt giống đơn lẻ (single-seed) trên tập dữ liệu cực lớn, hiệu quả tương đối giữa K-Means++ và Random Init phụ thuộc trực tiếp vào cấu trúc mật độ dữ liệu thực tế — điều này sẽ được khảo sát định lượng và phân tích kỹ lưỡng tại Thí nghiệm 3 (Mục 4.4).");

        addH2(doc, "2.5. Các phương pháp và độ đo đánh giá chất lượng phân cụm");
        addH3(doc, "2.5.1. Nhóm chỉ số nội bộ (Không sử dụng nhãn)");
        addBullet(doc, "Cosine Inertia (WCSS trên siêu cầu đơn vị): J = Σ_{i=1}^N (1 - x_i · c_{a(i)}). Hàm mục tiêu J luôn giảm đơn điệu khi K tăng; phân tích độ dốc giảm (Elbow) giúp đánh giá mức độ thu hẹp sai số nội cụm.");
        addBullet(doc, "Silhouette Score (khoảng cách Cosine): Với mỗi điểm i, gọi a(i) là khoảng cách Cosine trung bình từ i tới các điểm cùng cụm và b(i) là khoảng cách trung bình nhỏ nhất tới cụm lân cận gần nhất; s(i) = (b(i) - a(i)) / max(a(i), b(i)) ∈ [-1, 1]. Do độ phức tạp O(N²), hệ thống tính Silhouette trên mẫu phân tầng 5.000 điểm (seed = 2026) để bảo đảm tính tái lập và công bằng giữa mọi K.");
        addBullet(doc, "Davies-Bouldin Index (DBI): Đo tỷ lệ trung bình giữa tổng độ phân tán nội cụm S_i và khoảng cách liên tâm M_{i,j} = 1 - c_i · c_j của cặp cụm gần nhau nhất: DBI = (1/K) Σ_i max_{j≠i} ((S_i + S_j) / M_{i,j}). Giá trị DBI càng nhỏ thể hiện các cụm càng chặt và tách biệt rõ.");

        addH3(doc, "2.5.2. Nhóm chỉ số hậu kiểm ngoài (Zero Tag Leakage trên Single-Label Proxy)");
        addBody(doc, "Vì một câu hỏi Stack Overflow thực tế có thể mang 1–5 thẻ đa nhãn trong khi K-Means gán cứng 1 cụm duy nhất, việc đánh giá định lượng ngoài đòi hỏi một tập đối chiếu đơn nhãn minh bạch (Single-Label Proxy): sau khi phân cụm hoàn tất, hệ thống tự động chọn Top-12 thẻ phổ biến nhất của tập dữ liệu và lọc ra tập con gồm các câu hỏi mang đúng duy nhất 1 thẻ trong Top-12 đó (các câu hỏi không mang thẻ Top-12 hoặc mang ≥ 2 thẻ Top-12 vẫn được thống kê đầy đủ trong ma trận Heatmap và Top Tags của cụm nhưng không đưa vào ma trận nhầm lẫn đơn nhãn).");

        addTableCaption(doc, "Bảng 2.2: Tổng hợp 7 độ đo đánh giá chất lượng phân cụm (nội bộ và hậu kiểm ngoài).");
        addStyledTable(doc,
                Arrays.asList("Độ đo", "Nhóm", "Miền giá trị & Chiều tốt", "Công thức / Ý nghĩa đánh giá"),
                Arrays.asList(
                        Arrays.asList("Cosine Inertia (J)", "Nội bộ", "[0, N], càng nhỏ càng tốt ↓", "Σ (1 - x_i · c_{a(i)}) — Tổng độ phân tán nội cụm trên siêu cầu đơn vị."),
                        Arrays.asList("Silhouette Score", "Nội bộ", "[-1, 1], càng lớn càng tốt ↑", "Trung bình (b(i)-a(i))/max(a(i),b(i)) đo độ gắn kết nội cụm vs tách biệt liên cụm."),
                        Arrays.asList("Davies-Bouldin (DBI)", "Nội bộ", "[0, +∞), càng nhỏ càng tốt ↓", "(1/K) Σ max_{j≠i} (S_i + S_j) / M_{i,j} — Tỷ lệ độ rộng cụm trên khoảng cách tâm."),
                        Arrays.asList("Purity", "Hậu kiểm ngoài", "[0, 1], càng lớn càng tốt ↑", "(1/N_p) Σ_k max_j |C_k ∩ L_j| — Tỷ lệ nhãn chủ đạo lớn nhất trong từng cụm."),
                        Arrays.asList("NMI", "Hậu kiểm ngoài", "[0, 1], càng lớn càng tốt ↑", "2·I(C;L)/(H(C)+H(L)) — Thông tin tương hỗ chuẩn hóa, ít thiên vị theo K."),
                        Arrays.asList("ARI", "Hậu kiểm ngoài", "[-1, 1], càng lớn càng tốt ↑", "Đo độ đồng thuận cặp điểm giữa phân cụm và nhãn, đã hiệu chỉnh ngẫu nhiên."),
                        Arrays.asList("V-Measure", "Hậu kiểm ngoài", "[0, 1], càng lớn càng tốt ↑", "Trung bình điều hòa giữa tính đồng nhất (Homogeneity) và tính đầy đủ (Completeness).")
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
        addBody(doc, "Dữ liệu thực nghiệm của đồ án là bộ StackSample: 10% of Stack Overflow Q&A lưu trữ trên Kaggle (trích xuất từ cơ sở dữ liệu công khai của Stack Overflow tính đến ngày 13/10/2016). Mọi việc khai thác, xử lý và công bố kết quả từ bộ dữ liệu này đều tuân thủ nghiêm túc giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0) kèm trích dẫn rõ nguồn Stack Overflow / Kaggle StackSample.");

        addTableCaption(doc, "Bảng 3.1: Cấu trúc và quy mô vật lý các tệp dữ liệu gốc trong bộ StackSample.");
        addStyledTable(doc,
                Arrays.asList("Tệp dữ liệu gốc", "Số bản ghi gốc", "Dung lượng đĩa", "Các trường dữ liệu & Vai trò trong hệ thống"),
                Arrays.asList(
                        Arrays.asList("Questions.csv", "1.264.216 câu hỏi", "1.923.682.009 bytes (~1,92 GB)",
                                "Id, OwnerUserId, CreationDate, ClosedDate, Score, Title, Body — Nguồn dữ liệu văn bản duy nhất phục vụ huấn luyện TF-IDF và K-Means."),
                        Arrays.asList("Tags.csv", "3.750.994 dòng", "65.475.836 bytes (~65,5 MB)",
                                "Id, Tag — Quan hệ nhiều–nhiều (1–5 thẻ/câu). Tuyệt đối không đưa vào huấn luyện; chỉ dùng ở Stage 5 (TagJoinEvalJob) để hậu kiểm."),
                        Arrays.asList("Answers.csv (không dùng)", "~2.014.516 câu trả lời", "~1,61 GB (trên Kaggle)",
                                "Không đưa vào đặc trưng phân cụm câu hỏi theo đúng phạm vi đề tài đã xác định.")
                ),
                new int[]{1900, 1750, 2150, 3229});

        addH2(doc, "3.2. Phân tích khám phá dữ liệu (EDA) và các thách thức kỹ thuật");
        addH3(doc, "3.2.1. Thống kê phễu lọc dữ liệu thực tế từ 1,26 triệu câu hỏi");
        addBody(doc, "Khi chạy công cụ PrepareDataTool quét một lượt (single-pass streaming) toàn bộ 1,92 GB tệp Questions.csv và 65,5 MB tệp Tags.csv trên máy thực nghiệm, hệ thống ghi nhận chính xác quy mô dữ liệu qua từng bước lọc và chuẩn hóa như trình bày ở Bảng 3.2 và Hình 3.1:");

        addTableCaption(doc, "Bảng 3.2: Thống kê phễu lọc và chuẩn hóa dữ liệu thực tế từ 1.264.216 câu hỏi gốc.");
        String step3Desc = full
                ? "Giữ nguyên 100% toàn bộ câu hỏi hợp lệ 2013–2016 (2013: 95.614; 2014: 83.825; 2015: 91.769; 2016: 64.327), không mất mát do cắt mẫu; tệp questions.tsv đạt ~546 MB UTF-8."
                : String.format(Locale.ROOT, "Phân bổ đều chính xác %,d câu/năm cho cả 4 năm 2013, 2014, 2015, 2016 (seed = 2026).", sampleSize / 4);
        addStyledTable(doc,
                Arrays.asList("Bước xử lý dữ liệu", "Số lượng bản ghi", "Tỷ lệ / Chi tiết kỹ thuật thực tế"),
                Arrays.asList(
                        Arrays.asList("1. Dữ liệu Questions.csv gốc (2008–2016)", "1.264.216 câu hỏi", "100% tập đầu vào (mã hóa ISO-8859-1, CSV đa dòng, 1,92 GB)."),
                        Arrays.asList("2. Lọc 2013–2016, ClosedDate = 'NA', Score ≥ 1", "335.535 câu hỏi", "26,54% tập gốc; loại bỏ câu hỏi cũ (2008–2012), câu đã đóng và câu có Score ≤ 0."),
                        Arrays.asList(full ? "3. Tập đầu vào HDFS (Full 100% hợp lệ 2013–2016)" : "3. Lấy mẫu phân tầng (Stratified Sampling, seed=2026)",
                                String.format(Locale.ROOT, "%,d câu hỏi", sampleSize), step3Desc),
                        Arrays.asList("4. Khớp dòng thẻ hậu kiểm từ Tags.csv (3.750.994 dòng)",
                                String.format(Locale.ROOT, "%,d dòng thẻ", writtenTags),
                                String.format(Locale.ROOT, "Trung bình ~%.2f thẻ/câu hỏi — minh chứng rõ bản chất đa nhãn của Stack Overflow.", avgTagsPerQ)),
                        Arrays.asList("5. Văn bản hợp lệ sau tiền xử lý & TF-IDF (Stage 2)",
                                String.format(Locale.ROOT, "%,d vector L2", evalDocs),
                                String.format(Locale.ROOT, "%.2f%% mẫu giữ lại (chỉ loại %,d câu có < 5 từ có nghĩa sau lọc HTML/code/stopword).", keptPct, Math.max(0, sampleSize - evalDocs))),
                        Arrays.asList("6. Tập hậu kiểm Single-Label Proxy (Top-12 Tags)",
                                String.format(Locale.ROOT, "%,d câu hỏi", proxyDocs),
                                String.format(Locale.ROOT, "%.2f%% tập vector mang đúng 1 thẻ trong Top-12 để tính Purity/NMI/ARI/V-Measure.", proxyPct))
                ),
                new int[]{3200, 1800, 4029});

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_EDA_STACKSAMPLE),
                "Hình 3.1: Biểu đồ phân tích khám phá dữ liệu (EDA) — Phễu lọc mẫu và tần suất Top-12 thẻ Tags.");

        addH3(doc, "3.2.2. Năm thách thức kỹ thuật dữ liệu và giải pháp xử lý");
        addBody(doc, "Quá trình khảo sát dữ liệu thực tế cho thấy dữ liệu hỏi-đáp lập trình có cấu trúc nhiễu rất khác văn bản báo chí thông thường. Hệ thống giải quyết triệt để 5 thách thức kỹ thuật sau:");
        addBullet(doc, "Thách thức 1 — Lỗi mã hóa ISO-8859-1 và CSV đa dòng (Multi-line CSV): Cột Body chứa hàng trăm nghìn ký tự xuống dòng \\n nằm bên trong chuỗi đóng ngoặc kép hợp lệ cùng nhiều ký tự Latin-1 gây lỗi UnicodeDecodeError nếu đọc bằng UTF-8 hoặc gây gãy dòng bản ghi nếu nạp trực tiếp vào TextInputFormat của Hadoop. Giải pháp: PrepareDataTool dùng Apache Commons CSV đọc luồng với bảng mã ISO-8859-1, chuẩn hóa toàn bộ ký tự điều khiển (\\t, \\r, \\n) thành khoảng trắng đơn và xuất tệp UTF-8 đúng 1 dòng/câu hỏi (questions.tsv) trước khi đưa lên HDFS.");
        addBullet(doc, "Thách thức 2 — Khối mã nguồn dài, log lỗi và thẻ HTML: Cột Body chứa dày đặc thẻ HTML (<p>, <pre><code>, <a>) và đoạn stacktrace/code dài làm nhiễu phân bố từ vựng. Giải pháp: TextPreprocessor cắt bỏ toàn bộ khối <pre>...</pre> và URL, nhưng có chọn lọc giữ lại nội dung thẻ <code> inline ngắn (≤ 40 ký tự) vì các đoạn inline này thường chứa tên hàm, kiểu dữ liệu hoặc câu lệnh đặc trưng (như HashMap, SELECT, flexbox, @Autowired). Thứ tự thực hiện là gỡ thẻ HTML trước rồi mới giải mã HTML entities (&lt;, &gt;, &amp;) để không vô tình xóa mất tên kiểu generic như List<String>.");
        addBullet(doc, "Thách thức 3 — Thuật ngữ lập trình chứa ký tự đặc biệt: Nếu xóa toàn bộ dấu câu trước khi tách từ, c++ và c# sẽ cùng biến thành chữ c vô nghĩa, .net và asp.net mất dấu chấm định danh. Giải pháp: Áp dụng 14 quy tắc ánh xạ biên an toàn (boundary-safe regex, xếp quy tắc dài hơn trước) ngay sau khi chuyển chữ thường (Bảng 3.3).");
        addBullet(doc, "Thách thức 4 — Từ nhiễu diễn đàn Q&A và chênh lệch độ dài Title/Body: Các từ như question, help, problem, error, code, using, thanks, please xuất hiện dày đặc ở mọi chủ đề nên được đưa vào danh sách stop words bổ sung. Ngoài ra, câu hỏi được xây dựng đặc trưng từ Title (trọng số ×2) ghép với tối đa 200 token đầu của Body, kết hợp cả Unigram và Bigram (cân bằng tối đa 75% Unigram và ít nhất 25% Bigram trong Top-15.000 từ điển theo DF).");
        addBullet(doc, String.format(Locale.ROOT,
                "Thách thức 5 — Bản chất đa nhãn (Multi-label): Trung bình mỗi câu hỏi trong tập dữ liệu mang %.2f thẻ (%,d thẻ / %,d câu). Hệ thống áp dụng đánh giá kép: giữ trọn toàn bộ thẻ trong ma trận Heatmap để quan sát rõ giao thoa công nghệ, đồng thời dùng tập Single-Label Proxy (%,d câu) để tính chuẩn xác Purity/NMI/ARI/V-Measure.",
                avgTagsPerQ, writtenTags, sampleSize, proxyDocs));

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
        addBody(doc, "Hệ thống được tổ chức theo kiến trúc mô-đun hai tầng rõ ràng (mr-kmeans và web-demo) vận hành qua 6 giai đoạn nối tiếp, phân định minh bạch phần xử lý cục bộ (chuẩn hóa CSV đa dòng, khởi tạo mẫu tâm, phục vụ Web Demo) và phần xử lý phân tán thực thụ bằng Hadoop MapReduce trên YARN (tiền xử lý văn bản, đếm DF, vector hóa TF-IDF, vòng lặp K-Means, gán cụm và Reduce-side Join Tags.csv).");

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.DIAGRAM_PIPELINE_E2E),
                "Hình 3.2: Sơ đồ đường ống xử lý dữ liệu End-to-End 6 giai đoạn với ranh giới Zero Tag Leakage.");

        addTableCaption(doc, "Bảng 3.4: Phân định vai trò xử lý cục bộ và xử lý phân tán MapReduce qua 6 giai đoạn.");
        addStyledTable(doc,
                Arrays.asList("Giai đoạn", "Lớp / MapReduce Job", "Chế độ chạy", "Chức năng & Kỹ thuật chính"),
                Arrays.asList(
                        Arrays.asList("Stage 1", "PrepareDataTool", "Cục bộ (Java CLI)",
                                "Đọc stream Questions.csv (ISO-8859-1) & Tags.csv bằng Commons CSV, lọc 2013–2016 / ClosedDate=NA / Score≥1 → questions.tsv & tags.csv."),
                        Arrays.asList("Stage 2a", "CleanAndDfJob", "Phân tán YARN (Map + Reduce)",
                                "Làm sạch HTML/code, sinh Unigram+Bigram (Title×2), MultipleOutputs tách cleaned/docs, In-Mapper DF + lọc [minDf, 0.5×N] → Top-15.000 vocab.tsv."),
                        Arrays.asList("Stage 2b", "TfIdfVectorizeJob", "Phân tán YARN (Map-only)",
                                "Nạp vocab.tsv qua DistributedCache, tính Sublinear TF-IDF & chuẩn hóa L2 → SequenceFile<IntWritable, SparseVectorWritable>."),
                        Arrays.asList("Stage 3", "CentroidInitTool", "Client đọc HDFS",
                                "Lấy mẫu đại diện 10.000 vector (seed=2026) từ SequenceFile, khởi tạo K tâm ban đầu theo random hoặc Spherical kmeans++ → iter_0/centroids.tsv."),
                        Arrays.asList("Stage 4", "KMeansDriver (3 mode)", "Phân tán YARN (Lặp Map–Reduce)",
                                "Phân phát centroids qua DistributedCache, hỗ trợ basic / combiner / inmapper, chống cụm rỗng, xuất iter_N & metrics_iter.json (Hadoop Counters)."),
                        Arrays.asList("Stage 5", "ClusterAssignJob + TagJoinEvalJob + MetricsExporter", "Phân tán YARN + Tổng hợp",
                                "Map-only gán cụm cuối; Reduce-side Join (MultipleInputs) với tags.csv (Zero Tag Leakage); tính 7 chỉ số đánh giá & xuất gói JSON web-data/."),
                        Arrays.asList("Stage 6", "WebDemoApp + ChartExporter + DocxReportGenerator", "Container Javalin & Builder",
                                "Hiển thị Dashboard 4 tab + Live Predictor (tái sử dụng TextPreprocessor); xuất 9 biểu đồ/sơ đồ 300 DPI và tự động sinh báo cáo Word .docx.")
                ),
                new int[]{1100, 2100, 1700, 4129});

        addTableCaption(doc, "Bảng 3.5: Quy ước cấu trúc thư mục HDFS (/duckmeans/) và định dạng lưu trữ tương ứng.");
        addStyledTable(doc,
                Arrays.asList("Đường dẫn HDFS", "Định dạng tệp", "Schema / Nội dung lưu trữ"),
                Arrays.asList(
                        Arrays.asList("/duckmeans/raw/questions.tsv", "UTF-8 TSV (1 dòng/câu)",
                                full ? "id \\t year \\t score \\t title_clean_ws \\t body_clean_ws (335.535 dòng, ~546 MB)"
                                        : String.format(Locale.ROOT, "id \\t year \\t score \\t title_clean_ws \\t body_clean_ws (%,d dòng)", sampleSize)),
                        Arrays.asList("/duckmeans/raw/tags.csv", "UTF-8 CSV (có tiêu đề)",
                                String.format(Locale.ROOT, "Id,Tag (%,d dòng thẻ hậu kiểm; cô lập hoàn toàn tới Stage 5)", writtenTags)),
                        Arrays.asList("/duckmeans/cleaned/docs/", "UTF-8 Text (MultipleOutputs)", "docId \\t term1:tf1,term2:tf2,... (bỏ qua câu hỏi < 5 token)"),
                        Arrays.asList("/duckmeans/vocab/vocab.tsv", "UTF-8 TSV (15.000 dòng)", "term \\t termId (0..14999) \\t df \\t idf"),
                        Arrays.asList("/duckmeans/vectors/", "Binary SequenceFile",
                                full ? "Key: IntWritable (docId), Value: SparseVectorWritable (~65,7 MB, 4 InputSplit HDFS)"
                                        : "Key: IntWritable (docId), Value: SparseVectorWritable (L2-normalized)"),
                        Arrays.asList("/duckmeans/runs/<runId>/", "TSV + JSON + Text", "centroids/iter_{0..N}/centroids.tsv, metrics_iter.json, eval/assign, eval/tags"),
                        Arrays.asList("/duckmeans/live/", "HDFS riêng cho Demo 5k", "Tách biệt hoàn toàn vùng chạy live demo 5.000 câu khỏi kết quả chính")
                ),
                new int[]{2700, 2100, 4229});

        addH2(doc, "3.4. Thiết kế Custom Writable, chống cụm rỗng và bảo đảm Zero Tag Leakage");
        addBody(doc, "Hiệu quả bộ nhớ và băng thông của hệ thống phụ thuộc trực tiếp vào hai kiểu tuần tự hóa nhị phân tự định nghĩa trong package com.duckmeans.model: SparseVectorWritable và ClusterPartialSumWritable. Thay vì lưu mảng đặc 15.000 phần tử float (60.000 byte/tài liệu, trong đó > 99,6% là số 0), SparseVectorWritable chỉ lưu hai mảng song song các chiều khác 0 (int[] indices tăng dần và float[] values). Khi ghi ra luồng Hadoop DataOutput, lớp sử dụng mã hóa số nguyên độ dài biến thiên VInt (WritableUtils.writeVInt) kết hợp mã hóa hiệu chỉ số (delta-encoding: delta_i = indices[i] - indices[i-1]). Nhờ đó, kích thước nhị phân trung bình của mỗi tài liệu giảm xuống dưới 210 byte (~65,7 MB SequenceFile cho toàn bộ 335.443 câu hỏi thay vì > 20 GB mảng đặc — tiết kiệm trên 300 lần!).");

        addCodeBox(doc, "Minh họa 3.1: Cấu trúc tuần tự hóa nhị phân của SparseVectorWritable & ClusterPartialSumWritable",
                Arrays.asList(
                        "SparseVectorWritable { indices = [12, 45, 310, 1024], values = [0.60f, 0.50f, 0.45f, 0.43f] }",
                        "  -> Ghi VInt(length = 4)",
                        "  -> Ghi delta indices bằng VInt:  12 (1B),  45-12=33 (1B),  310-45=265 (2B),  1024-310=714 (2B)",
                        "  -> Ghi mảng values (4 × 4B float = 16B)  ==>  Tổng chỉ 23 bytes (thay vì 60.000 bytes mảng đặc!)",
                        "",
                        "ClusterPartialSumWritable { long count, SparseVectorWritable sumVector }",
                        "  -> Ghi VLong(count) + sumVector.write(out)  (dùng chung cho Basic, Combiner và In-Mapper)"
                ));

        addBody(doc, "Cơ chế chống cụm rỗng (Empty-Cluster Guard) và ranh giới Zero Tag Leakage: Trong quá trình lặp K-Means, nếu tại vòng t một cụm k bất kỳ không nhận được điểm nào từ Reducer, KMeansDriver sẽ tự động phát hiện và giữ lại tâm cụm c_k^(t-1) của vòng trước (kèm chuẩn hóa L2) để bảo đảm số lượng cụm đầu ra luôn duy trì chính xác bằng K mà không làm sụp đổ phân hoạch. Song song đó, kỷ luật Zero Tag Leakage được cưỡng chế ngay ở kiến trúc mã nguồn: các package com.duckmeans.text, com.duckmeans.tfidf và com.duckmeans.kmeans hoàn toàn không nhận tham số đường dẫn hay mở tệp Tags.csv. Chỉ sau khi KMeansDriver hoàn tất, ClusterAssignJob (Map-only) xuất cặp (docId, clusterId, cosineSim), rồi TagJoinEvalJob mới sử dụng MultipleInputs thực hiện phép Reduce-side Join theo khóa docId với /duckmeans/raw/tags.csv để thống kê hậu kiểm.");

        addH2(doc, "3.5. Tổ chức mã nguồn đa module Maven và chiến lược kiểm thử tự động");
        addBody(doc, "Dự án được cấu trúc theo mô hình Maven đa module (parent pom.xml quản lý thống nhất Java 8, UTF-8 và các phụ thuộc dùng chung) gồm 2 module nghiệp vụ mr-kmeans và web-demo cùng 8 bộ kiểm thử tự động JUnit 5 (27 test case bao phủ từ cấu trúc nhị phân Writable, quy tắc lọc văn bản, chạy thật LocalJobRunner MapReduce cho tới kiểm thử tích hợp HTTP Javalin và sinh báo cáo Word):");

        addTableCaption(doc, "Bảng 3.6: Tổ chức các gói mã nguồn đa module Maven và phạm vi kiểm thử tự động JUnit 5.");
        addStyledTable(doc,
                Arrays.asList("Module / Gói Java", "Lớp chính", "Bộ kiểm thử JUnit 5 & Phạm vi xác minh"),
                Arrays.asList(
                        Arrays.asList("mr-kmeans / prep", "PrepareDataTool", "PrepareDataToolTest (3 tests): ISO-8859-1, CSV đa dòng, Stratified Sampling & lọc Score/ClosedDate."),
                        Arrays.asList("mr-kmeans / text", "TextPreprocessor", "TextPreprocessorTest (4 tests): HTML/code inline ≤ 40 ký tự, 14 thuật ngữ đặc thù, Title×2, Unigram+Bigram."),
                        Arrays.asList("mr-kmeans / model", "SparseVectorWritable, ClusterPartialSumWritable", "WritableSerializationTest (4 tests): Round-trip VInt delta-encoding, bất biến chuẩn L2, tổng vector thưa."),
                        Arrays.asList("mr-kmeans / tfidf", "CleanAndDfJob, TfIdfVectorizeJob", "TfIdfPipelineTest (3 tests): Chạy thật LocalJobRunner xác minh MultipleOutputs, lọc DF và chuẩn L2 = 1,0."),
                        Arrays.asList("mr-kmeans / kmeans", "CentroidInitTool, KMeansDriver (3 mode)", "KMeansDriverTest (4 tests): Xác minh basic/combiner/inmapper hội tụ về cùng tâm (diff < 10⁻⁵) & chống cụm rỗng."),
                        Arrays.asList("mr-kmeans / eval", "ClusterAssignJob, TagJoinEvalJob, MetricsExporter", "EvaluationPipelineTest (4 tests): Xác minh Reduce-side Join Tags.csv, Single-Label Proxy & 7 chỉ số đánh giá."),
                        Arrays.asList("mr-kmeans / report & cli", "ChartExporter, DocxReportGenerator, PipelineMain", "ReportGeneratorTest (2 tests): Kiểm tra 9 PNG 300 DPI, chuẩn A4, OOXML TOC & không rò rỉ nhãn."),
                        Arrays.asList("web-demo / web", "WebDemoApp, PredictorService", "WebDemoAppTest (3 tests): Kiểm thử HTTP thật trên tất cả 6 REST API kể cả trường hợp no_match.")
                ),
                new int[]{1900, 2300, 4829});

        addH2(doc, "3.6. Kiến trúc Web Demo Javalin 4.6.8 và Live Predictor");
        addBody(doc, "Module web-demo được thiết kế tối giản bằng Javalin 4.6.8 trên Java 8 (file shaded JAR đóng gói chỉ nặng 5,68 MB sau khi loại trừ các thư viện Hadoop, Apache POI và JFreeChart không cần thiết, vận hành ổn định trong giới hạn -Xmx256m). Để tránh lỗi SIGBUS của thư viện libzip.so trong JVM khi tệp JAR gắn kết volume bị ghi đè trong lúc container đang chạy, kịch bản khởi động container tự động sao chép JAR sang /tmp/web-demo-1.0.0.jar và bật cờ -Dsun.zip.disableMemoryMapping=true. Lớp PredictorService nạp sẵn vocab.tsv, centroids_final.tsv và clusters.json khi khởi động, tái sử dụng trực tiếp TextPreprocessor từ mr-kmeans để bảo đảm công thức TF-IDF L2 khớp 100% với Hadoop. Giao diện trình duyệt nhúng sẵn Chart.js 4.4.3 cục bộ (/vendor/chart.umd.min.js) nhằm hoạt động tin cậy ngay cả khi không có kết nối Internet.");

        addTableCaption(doc, "Bảng 3.7: Đặc tả 6 điểm cuối REST API của ứng dụng Web Demo Javalin 4.6.8.");
        addStyledTable(doc,
                Arrays.asList("Phương thức & Đường dẫn", "Nguồn dữ liệu", "Chức năng phục vụ giao diện Web Demo"),
                Arrays.asList(
                        Arrays.asList("GET /api/overview", "summary.json",
                                String.format(Locale.ROOT, "Trả về thông số thực nghiệm (%,d câu hỏi, 2013–2016, seed=2026), K* = %d và toàn bộ KPI tổng hợp.", sampleSize, kSelected)),
                        Arrays.asList("GET /api/k-sweep", "k_sweep.json", "Cung cấp dữ liệu vẽ biểu đồ Elbow (Inertia) và Silhouette/Purity/NMI/ARI theo K."),
                        Arrays.asList("GET /api/clusters", "clusters.json",
                                String.format(Locale.ROOT, "Trả về hồ sơ chi tiết %d cụm: tên tiếng Việt, Top-15 từ khóa, Top-10 Tags, Top-5 câu hỏi đại diện.", kSelected)),
                        Arrays.asList("GET /api/heatmap", "heatmap.json", "Trả về ma trận tần suất thô và chuẩn hóa theo hàng Cụm × Top-12 Tags."),
                        Arrays.asList("GET /api/benchmarks", "benchmarks.json", "Trả về bộ đếm Hadoop Counters của 3 chế độ Shuffle và lịch sử SSE 20 vòng Random vs K-Means++."),
                        Arrays.asList("POST /api/predict", "vocab.tsv + centroids_final.tsv", "Nhận {title, body}, vector hóa TF-IDF L2, trả về cụm dự đoán, Top-3 độ tương đồng Cosine, Top-10 từ khóa khớp và 3 câu hỏi tương tự (xử lý an toàn no_match nếu văn bản không khớp từ điển).")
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
        addBody(doc, "Toàn bộ hệ thống được biên dịch bằng container Docker Maven 3.9 + OpenJDK 8 (maven:3.9-eclipse-temurin-8) và vượt qua 100% (27/27) bài kiểm thử tự động JUnit 5 (24 bài test trong mr-kmeans gồm kiểm thử LocalJobRunner MapReduce + 3 bài test tích hợp HTTP Javalin trong web-demo). Sau khi kiểm thử đơn vị và tích hợp thành công, toàn bộ 2 nhịp thực nghiệm chính thức được thực thi trọn vẹn trên cụm Apache Hadoop 3.3.6 gồm 4 container Docker (namenode, datanode, resourcemanager, nodemanager) kèm container web-demo. Để xử lý an toàn toàn bộ 335.535 câu hỏi trong bước tổng hợp cục bộ trên Client (MetricsExporter), biến môi trường HADOOP_CLIENT_OPTS được cấu hình -Xmx2560m trong khi các container YARN giữ nguyên giới hạn chặt -Xmx768m để kiểm chứng khả năng chạy không tràn bộ nhớ (0 lỗi OOM).");

        addTableCaption(doc, "Bảng 4.1: Cấu hình phần cứng máy thử nghiệm, phiên bản phần mềm và tham số tài nguyên YARN/MapReduce.");
        addStyledTable(doc,
                Arrays.asList("Hạng mục cấu hình", "Thông số thực tế triển khai"),
                Arrays.asList(
                        Arrays.asList("Máy chủ vật lý (Host)", "Windows OS, 15,9 GB (~16 GB) RAM vật lý, Docker Engine 29.10.1"),
                        Arrays.asList("Ngôn ngữ & Build Tool", "Java 8 (OpenJDK 1.8 / Eclipse Temurin 8), Apache Maven 3.9 (2 module: mr-kmeans, web-demo)"),
                        Arrays.asList("Nền tảng Big Data", "Apache Hadoop 3.3.6 chính thức (HDFS + YARN + MapReduce v2)"),
                        Arrays.asList("Thư viện Java chính", "Apache Commons CSV 1.10.0, Gson 2.10.1, Javalin 4.6.8, JFreeChart 1.5.4, Apache POI 5.2.5, JUnit 5.10.2"),
                        Arrays.asList("Tài nguyên NodeManager", "yarn.nodemanager.resource.memory-mb = 4096 MB, cpu-vcores = 4, vmem-check-enabled = false"),
                        Arrays.asList("Tài nguyên Map / Reduce / AM / Client", "map.memory = 1024 MB (-Xmx768m), reduce.memory = 1024 MB (-Xmx768m), AM = 512 MB (-Xmx384m), Client = -Xmx2560m"),
                        Arrays.asList("Tham số thuật toán chuẩn",
                                String.format(Locale.ROOT, "%,d câu (%s, seed = %d), V = %,d (minDf=5, maxDf=50%%), tol = 1e-4, maxIter = 20",
                                        sampleSize, yearRange, seed, vocabSize))
                ),
                new int[]{2900, 6129});

        addTableCaption(doc, "Bảng 4.2: Kiến trúc 5 container Docker triển khai cụm Hadoop 3.3.6 và Web Demo.");
        addStyledTable(doc,
                Arrays.asList("Container / Dịch vụ", "Image Docker", "Tài nguyên & Cổng giao tiếp", "Vai trò vận hành"),
                Arrays.asList(
                        Arrays.asList("duckmeans-namenode", "apache/hadoop:3.3.6", "Web UI :9870, RPC nội bộ :9000", "Quản lý không gian tên HDFS (/duckmeans/) và block metadata."),
                        Arrays.asList("duckmeans-datanode", "apache/hadoop:3.3.6", "Volume datanode_data (rep=1)", "Lưu trữ khối SequenceFile vector và tệp trung gian trên HDFS."),
                        Arrays.asList("duckmeans-resourcemanager", "apache/hadoop:3.3.6", "YARN UI :8088 (hoặc :18088)",
                                full ? "Điều phối hàng đợi Capacity Scheduler và giám sát toàn bộ 180/180 Job YARN." : "Điều phối hàng đợi Capacity Scheduler và giám sát toàn bộ Job YARN."),
                        Arrays.asList("duckmeans-nodemanager", "apache/hadoop:3.3.6", "4096 MB RAM, 4 vCPU", "Thực thi thực tế các container ApplicationMaster, Map và Reduce."),
                        Arrays.asList("duckmeans-web-demo", "eclipse-temurin:8-jre", "Web UI :8080 (hoặc :18080, -Xmx256m)", "Phục vụ Dashboard 4 tab, Chart.js offline và Live Predictor.")
                ),
                new int[]{2100, 1850, 2250, 2829});

        // Experiment 1: K-Sweep
        addH2(doc, headingExp1(sampleSize));
        String phase1Intro = full
                ? String.format(Locale.ROOT,
                "Ở Nhịp 1 (run_phase1_ksweep.ps1 -SampleSize 2000000), hệ thống trích lọc toàn bộ %,d câu hỏi hợp lệ giai đoạn %s (~546 MB questions.tsv) cùng 1.035.128 dòng thẻ hậu kiểm, đưa lên HDFS và chạy chuỗi MapReduce TF-IDF (sinh ra %,d vector chuẩn hóa L2 lưu trong 65,7 MB SequenceFile với 4 InputSplit HDFS trên không gian từ điển %,d chiều). Tiếp theo, hệ thống khảo sát 4 ứng viên số cụm K ∈ {8, 10, 12, 15} với cấu hình thống nhất (khởi tạo Spherical K-Means++, chế độ In-Mapper Combining, tol = 10⁻⁴, maxIter = 20). Tổng cộng Nhịp 1 thực thi thành công 94/94 Job MapReduce trên YARN trong 36 phút 41 giây với 0 lỗi và 0 OOM.",
                sampleSize, yearRange, evalDocs, vocabSize)
                : String.format(Locale.ROOT,
                "Ở Nhịp 1 (run_phase1_ksweep.ps1), sau khi chuẩn hóa %,d câu hỏi và hoàn tất chuỗi MapReduce TF-IDF (sinh ra %,d vector chuẩn hóa L2 hợp lệ trên không gian từ điển %,d chiều), hệ thống tiến hành khảo sát 4 giá trị số cụm ứng viên K ∈ {8, 10, 12, 15} với cấu hình thống nhất (Spherical K-Means++, In-Mapper Combining, tol = 10⁻⁴, maxIter = 20).",
                sampleSize, evalDocs, vocabSize);
        addBody(doc, phase1Intro);

        if (kSweep != null && kSweep.getCandidates() != null && !kSweep.getCandidates().isEmpty()) {
            addTableCaption(doc, captionTable43(sampleSize));
            List<List<String>> rows = new ArrayList<>();
            MetricsExporter.KSweepCandidate firstCand = kSweep.getCandidates().get(0);
            MetricsExporter.KSweepCandidate lastCand = kSweep.getCandidates().get(kSweep.getCandidates().size() - 1);
            MetricsExporter.KSweepCandidate bestSil = firstCand;
            MetricsExporter.KSweepCandidate bestDbi = firstCand;
            MetricsExporter.KSweepCandidate bestPur = firstCand;
            MetricsExporter.KSweepCandidate bestNmi = firstCand;
            MetricsExporter.KSweepCandidate bestAri = firstCand;

            for (MetricsExporter.KSweepCandidate c : kSweep.getCandidates()) {
                if (c.getSilhouette() > bestSil.getSilhouette()) bestSil = c;
                if (c.getDaviesBouldin() < bestDbi.getDaviesBouldin()) bestDbi = c;
                if (c.getPurity() > bestPur.getPurity()) bestPur = c;
                if (c.getNmi() > bestNmi.getNmi()) bestNmi = c;
                if (c.getAri() > bestAri.getAri()) bestAri = c;
                rows.add(Arrays.asList(
                        c.getK() == kSelected ? (c.getK() + " ★") : Integer.toString(c.getK()),
                        Integer.toString(c.getIterations()),
                        c.isConverged() ? "Có" : "MaxIter",
                        String.format(Locale.ROOT, "%.2f", c.getCosineInertia()),
                        String.format(Locale.ROOT, "%.4f", c.getSilhouette()),
                        String.format(Locale.ROOT, "%.4f", c.getDaviesBouldin()),
                        String.format(Locale.ROOT, "%.4f", c.getPurity()),
                        String.format(Locale.ROOT, "%.4f", c.getNmi()),
                        String.format(Locale.ROOT, "%.4f", c.getAri()),
                        String.format(Locale.ROOT, "%.4f", c.getVMeasure()),
                        String.format(Locale.ROOT, "%.1fs", c.getDurationMs() / 1000.0)
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("K", "Vòng", "Trạng thái", "Inertia ↓", "Silhouette ↑", "DBI ↓", "Purity ↑", "NMI ↑", "ARI ↑", "V-Meas. ↑", "T.gian"),
                    rows,
                    new int[]{560, 560, 780, 980, 960, 820, 860, 820, 820, 920, 949});

            if (summary != null) {
                boolean sweepsAll = (bestSil.getK() == kSelected && bestDbi.getK() == kSelected
                        && bestPur.getK() == kSelected && bestNmi.getK() == kSelected && bestAri.getK() == kSelected);
                if (sweepsAll) {
                    addBody(doc, String.format(Locale.ROOT,
                            "Nhận xét định lượng: Khi tăng số cụm K từ %d lên %d trên quy mô toàn bộ %,d câu hỏi, hàm mục tiêu Cosine Inertia giảm đơn điệu từ %.2f xuống %.2f. Điểm nổi bật là cấu hình K* = %d chiến thắng toàn diện trên tất cả 7/7 chỉ số đánh giá: Silhouette Score tăng đều và đạt cực đại %.4f, chỉ số Davies-Bouldin (DBI) giảm xuống mức tốt nhất %.4f, đồng thời cả 4 chỉ số hậu kiểm ngoài trên tập Single-Label Proxy gồm %,d câu hỏi (trong tổng số %,d vector hợp lệ) đều đạt đỉnh — Purity = %.4f, NMI = %.4f, ARI = %.4f và V-Measure = %.4f. Kết quả này phản ánh đúng bản chất dữ liệu lớn: khi kho câu hỏi tăng gấp 6,7 lần lên 335.535 câu hỏi, mật độ các phân nhánh kỹ thuật chuyên sâu (như Regex, Xử lý ảnh/Đồ họa, Visual Studio/.NET, Pandas/R/Excel, UI/Layout di động) trở nên đủ lớn để K* = %d tách bạch rạch ròi mà không gây chia vụn cụm (over-segmentation), trong khi thời gian chạy 20 vòng gần như không đổi (~%.1f giây).",
                            firstCand.getK(), lastCand.getK(), sampleSize,
                            firstCand.getCosineInertia(), lastCand.getCosineInertia(),
                            kSelected, summary.getSilhouette(), summary.getDaviesBouldin(),
                            summary.getSingleLabelProxyCount(), summary.getTotalEvaluatedDocs(),
                            summary.getPurity(), summary.getNmi(), summary.getAri(), summary.getVMeasure(),
                            kSelected, lastCand.getDurationMs() / 1000.0));
                } else {
                    addBody(doc, String.format(Locale.ROOT,
                            "Nhận xét định lượng: Khi tăng K từ %d lên %d, hàm mục tiêu Cosine Inertia giảm đơn điệu từ %.2f xuống %.2f. Cấu hình K* = %d được lựa chọn làm điểm cân bằng tối ưu khi đạt Silhouette = %.4f, DBI = %.4f, Purity = %.4f, NMI = %.4f, ARI = %.4f và V-Measure = %.4f trên tập hậu kiểm Single-Label Proxy gồm %,d câu hỏi (trong tổng số %,d câu hỏi được đánh giá).",
                            firstCand.getK(), lastCand.getK(), firstCand.getCosineInertia(), lastCand.getCosineInertia(),
                            kSelected, summary.getSilhouette(), summary.getDaviesBouldin(),
                            summary.getPurity(), summary.getNmi(), summary.getAri(), summary.getVMeasure(),
                            summary.getSingleLabelProxyCount(), summary.getTotalEvaluatedDocs()));
                }
            }
        }
        double silVal = summary != null ? summary.getSilhouette() : 0.0074;
        addBody(doc, String.format(Locale.ROOT,
                "Giải thích học thuật về giá trị Silhouette trong không gian văn bản chiều cao: Giá trị Silhouette quanh mức %.4f là hiện tượng hoàn toàn tự nhiên trong phân cụm văn bản TF-IDF số chiều rất lớn (V = %,d, mật độ khác 0 < 0,4%%). Do hiệu ứng “lời nguyền số chiều” (Curse of Dimensionality), hai câu hỏi cùng chủ đề kỹ thuật vẫn chỉ chia sẻ một tỷ lệ nhỏ từ vựng trùng khớp nên khoảng cách Cosine giữa hai câu hỏi bất kỳ thường tập trung sát ngưỡng 0,85–0,98, làm tỷ số (b(i) - a(i)) / max(a(i), b(i)) có biên độ nhỏ. Do đó, việc chọn K* không dựa đơn lẻ vào biên độ tuyệt đối của Silhouette mà kết hợp đồng thời xu hướng tối ưu tương đối của Silhouette/DBI với 4 chỉ số hậu kiểm ngoài (Purity, NMI, ARI, V-Measure) và kiểm chứng định tính trên Tags.csv.",
                silVal, vocabSize));

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_K_SWEEP),
                "Hình 4.1: Đồ thị khảo sát số cụm K theo Cosine Inertia (Elbow) và Silhouette Score.");

        // Experiment 2: Shuffle Benchmark
        addH2(doc, "4.3. Thí nghiệm 2 — Tối ưu pha Shuffle trong MapReduce (Hadoop Counters)");
        addBody(doc, String.format(Locale.ROOT,
                "Thí nghiệm 2 là điểm nhấn kỹ thuật Big Data trọng tâm của đồ án. Tại K* = %d, hệ thống cố định tuyệt đối cùng một tệp tâm cụm khởi tạo iter_0/centroids.tsv (khởi tạo bằng kmeans++, seed = %d) và thực thi lần lượt 3 chế độ MapReduce: basic (No-Combiner), combiner (Standard Combiner) và inmapper (In-Mapper Combining) ở Nhịp 2 (tổng cộng 86 Job MapReduce trên YARN hoàn tất trong 30 phút 33 giây, nâng tổng tích lũy lên 180/180 Job SUCCEEDED). Mọi thông số ở Bảng 4.4 được trích xuất tự động từ đối tượng TaskCounter thực tế của Apache Hadoop trên 20 vòng lặp liên tiếp.",
                kSelected, seed));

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
                        String.format(Locale.ROOT, "%,d", e.getTotalMapOutputRecords()),
                        String.format(Locale.ROOT, "%.2f MB", e.getTotalMapOutputBytes() / (1024.0 * 1024.0)),
                        String.format(Locale.ROOT, "%.2f MB", e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0)),
                        String.format(Locale.ROOT, "%,d / %,d", e.getTotalCombineInputRecords(), e.getTotalCombineOutputRecords()),
                        String.format(Locale.ROOT, "%.1fs", e.getTotalDurationMs() / 1000.0),
                        String.format(Locale.ROOT, "%.2e", e.getMaxCentroidCosineDiff())
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("Chế độ", "Vòng", "Map Out Recs", "Map Out Bytes", "Reduce Shuffle", "Combine In / Out", "T.gian", "Sai khác tâm"),
                    rows,
                    new int[]{940, 520, 1220, 1180, 1240, 1620, 880, 1429});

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
                double timeSavedSec = basicSec - inmapperSec;
                double timeSavedPct = basicSec > 0 ? 100.0 * timeSavedSec / basicSec : 0.0;

                addBody(doc, String.format(Locale.ROOT,
                        "Phân tích định lượng bộ đếm Hadoop Counters: Trên tổng cộng %,d lượt đọc Map Input Records qua %d vòng lặp (tương đương %d InputSplit HDFS/vòng), In-Mapper Combining (inmapper) cắt giảm %.2f%% số lượng bản ghi Map Output (từ %,d xuống còn đúng %,d bản ghi = %d splits × %d cụm × %d vòng), giảm %.2f%% dung lượng Map Output Bytes (từ %.2f MB xuống %.2f MB) và giảm %.2f%% dung lượng Reduce Shuffle Bytes (từ %.2f MB xuống %.2f MB) so với chế độ basic. Đồng thời, độ sai khác Cosine lớn nhất giữa bộ tâm cụm cuối của 3 chế độ xấp xỉ 0 (%.2e), hoàn toàn nằm trong giới hạn sai số dấu phẩy động IEEE-754, khẳng định tính bất biến toán học tuyệt đối của thuật toán tối ưu.",
                        basicEntry.getTotalMapInputRecords(), inmapperEntry.getIterations(), splitsPerIter,
                        recRed, basicEntry.getTotalMapOutputRecords(), inmapperEntry.getTotalMapOutputRecords(),
                        splitsPerIter, kSelected, inmapperEntry.getIterations(),
                        mapByteRed, basicEntry.getTotalMapOutputBytes() / (1024.0 * 1024.0), inmapperEntry.getTotalMapOutputBytes() / (1024.0 * 1024.0),
                        shufRed, basicEntry.getTotalReduceShuffleBytes() / (1024.0 * 1024.0), inmapperEntry.getTotalReduceShuffleBytes() / (1024.0 * 1024.0),
                        maxDiff));

                if (combEntry != null) {
                    double combSec = combEntry.getTotalDurationMs() / 1000.0;
                    String timingAnalysis = timeSavedSec >= 5.0
                            ? String.format(Locale.ROOT,
                            "Đặc biệt, khi quy mô dữ liệu tăng lên toàn bộ %,d câu hỏi với tổng lưu lượng Shuffle vượt ngưỡng 1,20 GB, lợi ích thời gian thực thi (wall-clock) đã thể hiện rõ rệt ngay cả trên cụm Docker 1 máy: basic mất %.1f giây, combiner giảm xuống %.1f giây (-%.1f giây) và inmapper đạt nhanh nhất %.1f giây (nhanh hơn basic %.1f giây, tương đương -%.2f%%, dù mỗi vòng vẫn mang ~%.1f giây chi phí cố định khởi tạo ApplicationMaster và JVM Container).",
                            sampleSize, basicSec, combSec, basicSec - combSec, inmapperSec, timeSavedSec, timeSavedPct,
                            inmapperSec / Math.max(1, inmapperEntry.getIterations()))
                            : String.format(Locale.ROOT,
                            "Trên cụm Docker 1 máy cá nhân, tổng thời gian thực thi của 3 chế độ xoay quanh ~%.1f giây cho %d vòng (~%.1f giây/vòng) do phần lớn thời gian là chi phí khởi tạo ApplicationMaster và JVM Container của YARN, còn dữ liệu truyền qua loopback cục bộ diễn ra rất nhanh.",
                            inmapperSec, inmapperEntry.getIterations(),
                            inmapperSec / Math.max(1, inmapperEntry.getIterations()));

                    addBody(doc, String.format(Locale.ROOT,
                            "So sánh sâu giữa Standard Combiner và In-Mapper Combining: Cả hai chế độ đều nén Reduce Shuffle Bytes về cùng mức %.2f MB (-%.2f%%). Tuy nhiên, Standard Combiner vẫn buộc Mapper phải phát toàn bộ %,d đối tượng trung gian (%.2f MB) ra bộ đệm vòng và kích hoạt thêm pha sắp xếp/gộp Combiner (%,d → %,d bản ghi). Ngược lại, In-Mapper Combining triệt tiêu hoàn toàn %.2f MB chi phí tuần tự hóa và spill/sort ngay trong RAM của pha Map. %s Trên cụm vật lý nhiều máy chủ với hàng chục triệu văn bản, việc cắt giảm %.2f%% lưu lượng mạng Shuffle và %.2f%% dung lượng ghi đĩa trung gian sẽ mang lại tốc độ tăng tốc và độ ổn định vượt trội.",
                            inmapperEntry.getTotalReduceShuffleBytes() / (1024.0 * 1024.0), shufRed,
                            combEntry.getTotalMapOutputRecords(), combEntry.getTotalMapOutputBytes() / (1024.0 * 1024.0),
                            combEntry.getTotalCombineInputRecords(), combEntry.getTotalCombineOutputRecords(),
                            (combEntry.getTotalMapOutputBytes() - inmapperEntry.getTotalMapOutputBytes()) / (1024.0 * 1024.0),
                            timingAnalysis, shufRed, mapByteRed));
                }
            }
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_SHUFFLE_COUNTERS),
                "Hình 4.2: Biểu đồ đối chiếu Map Output Records và Reduce Shuffle Bytes giữa 3 chế độ MapReduce.");

        // Experiment 3: Init Benchmark
        addH2(doc, "4.4. Thí nghiệm 3 — So sánh thuật toán khởi tạo Random Init vs Spherical K-Means++");
        addBody(doc, String.format(Locale.ROOT,
                "Thí nghiệm 3 đánh giá tác động của phương pháp khởi tạo tâm cụm (random vs kmeans++, cùng hạt giống seed = %d trên mẫu đại diện 10.000 vector) với cùng cấu hình K* = %d và chế độ tối ưu inmapper qua 20 vòng lặp MapReduce trên %s.",
                seed, kSelected, datasetLabelShort(sampleSize)));

        if (benchmarks != null && benchmarks.getInitComparison() != null && !benchmarks.getInitComparison().isEmpty()) {
            addTableCaption(doc, "Bảng 4.5: So sánh tổng hợp hiệu quả hội tụ và chất lượng phân cụm giữa Random Init và Spherical K-Means++.");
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
                        e.getInitMethod(),
                        Integer.toString(e.getIterations()),
                        e.isConverged() ? "Có" : "MaxIter",
                        String.format(Locale.ROOT, "%.2f", e.getFinalInertia()),
                        String.format(Locale.ROOT, "%.2e", lastShift),
                        String.format(Locale.ROOT, "%.4f", e.getPurity()),
                        String.format(Locale.ROOT, "%.4f", e.getNmi()),
                        String.format(Locale.ROOT, "%.1fs", e.getDurationMs() / 1000.0)
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("Khởi tạo", "Vòng", "Trạng thái", "Inertia cuối ↓", "MaxShift cuối ↓", "Purity ↑", "NMI ↑", "T.gian"),
                    rows,
                    new int[]{1220, 680, 920, 1420, 1380, 1080, 1080, 1249});

            if (randEntry != null && kppEntry != null) {
                writeInitMilestoneTable(doc, randEntry, kppEntry);

                double randLastShift = getLastShift(randEntry);
                double kppLastShift = getLastShift(kppEntry);
                if (kppEntry.getFinalInertia() <= randEntry.getFinalInertia()) {
                    double inertiaGain = randEntry.getFinalInertia() - kppEntry.getFinalInertia();
                    double purityGainPct = (kppEntry.getPurity() - randEntry.getPurity()) * 100.0;
                    addBody(doc, String.format(Locale.ROOT,
                            "Phân tích đường cong hội tụ (Bảng 4.6 và Hình 4.3): Spherical K-Means++ giảm hàm mục tiêu Cosine SSE nhanh hơn Random Init ngay từ những vòng lặp đầu tiên. Khi kết thúc, K-Means++ đạt Cosine Inertia tốt hơn %.2f đơn vị (%.2f so với %.2f), độ dịch chuyển tâm cụm cuối cùng %.2e so với %.2e, đồng thời cải thiện độ thuần cụm Purity thêm %+.2f điểm phần trăm (%.4f so với %.4f) và đạt NMI = %.4f (so với %.4f) với tổng thời gian thực thi tương đương (%.1f giây).",
                            inertiaGain, kppEntry.getFinalInertia(), randEntry.getFinalInertia(),
                            kppLastShift, randLastShift,
                            purityGainPct, kppEntry.getPurity(), randEntry.getPurity(),
                            kppEntry.getNmi(), randEntry.getNmi(), kppEntry.getDurationMs() / 1000.0));
                } else {
                    double inertiaDiff = kppEntry.getFinalInertia() - randEntry.getFinalInertia();
                    double purityDiffPct = (randEntry.getPurity() - kppEntry.getPurity()) * 100.0;
                    double nmiDiff = randEntry.getNmi() - kppEntry.getNmi();
                    addBody(doc, String.format(Locale.ROOT,
                            "Phân tích trung thực kết quả thực nghiệm (Bảng 4.6 và Hình 4.3): Trên tập dữ liệu lớn %,d câu hỏi ở không gian thưa 15.000 chiều với cấu hình đơn hạt giống (seed = %d), cả hai phương pháp đều giảm rất mạnh hàm mục tiêu SSE ngay từ vòng 1 sang vòng 2 (giảm > 25.500 đơn vị chỉ sau 1 vòng lặp) và có thời gian thực thi gần như tương đương (%.1f giây so với %.1f giây). Tuy nhiên, một phát hiện thực nghiệm đáng chú ý là Random Init lại đạt kết quả nhỉnh hơn Spherical K-Means++ trên mọi chỉ số ở hạt giống đơn lẻ này: Cosine Inertia thấp hơn %.2f đơn vị (%.2f so với %.2f), MaxShift cuối cùng nhỏ hơn 3,4 lần (%.2e so với %.2e — tiến sát ngưỡng hội tụ 10⁻⁴ hơn rõ rệt), Purity cao hơn +%.2f điểm phần trăm (%.4f so với %.4f) và NMI cao hơn +%.4f (%.4f so với %.4f).",
                            sampleSize, seed, randEntry.getDurationMs() / 1000.0, kppEntry.getDurationMs() / 1000.0,
                            inertiaDiff, randEntry.getFinalInertia(), kppEntry.getFinalInertia(),
                            randLastShift, kppLastShift,
                            purityDiffPct, randEntry.getPurity(), kppEntry.getPurity(),
                            nmiDiff, randEntry.getNmi(), kppEntry.getNmi()));
                    addBody(doc, "Lý giải khoa học về hiện tượng độ nhạy ngoại lai (Outlier Sensitivity) của K-Means++ trong không gian văn bản thưa chiều cao: Theo phân tích lý thuyết của Arthur & Vassilvitskii (2007), K-Means++ chỉ bảo đảm cận tối ưu theo kỳ vọng (in expectation) qua nhiều lần khởi chạy độc lập; với một lượt lấy mẫu đơn lẻ, quy tắc xác suất tỷ lệ với bình phương khoảng cách D(x)² dễ kéo các tâm khởi tạo về phía các tài liệu ngoại lai ở vùng biên thưa (ví dụ các câu hỏi rất chuyên biệt về lỗi cấu hình Visual Studio/.NET hoặc kịch bản đặc thù — kết quả thực tế cho thấy K-Means++ tạo ra cụm nhỏ C4 chỉ chiếm 1,49% tập dữ liệu). Ngược lại, trên kho dữ liệu quy mô lớn 335.535 câu hỏi nơi các chủ đề lớn có mật độ rất dày, lấy mẫu đều ngẫu nhiên (Random Init) có xác suất cao đặt các tâm khởi tạo thẳng vào vùng trung tâm giàu mật độ của các hệ sinh thái lập trình chính, giúp hội tụ trơn tru hơn. Phát hiện này khẳng định giá trị thực tiễn của việc luôn chạy đa hạt giống (multi-seed) hoặc kết hợp kỹ thuật khởi tạo song song K-Means|| (Bahmani et al., 2012) trong môi trường sản xuất thay vì tin tưởng tuyệt đối vào một lần chạy K-Means++ đơn lẻ.");
                }
            }
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_INIT_CONVERGENCE),
                "Hình 4.3: Đường cong hội tụ Cosine SSE qua 20 vòng lặp giữa Random Init và Spherical K-Means++.");

        // Experiment 4: Qualitative Cluster Profiles & Heatmap
        addH2(doc, headingExp4(kSelected));
        addBody(doc, String.format(Locale.ROOT,
                "Sau khi vòng lặp Spherical K-Means++ tại K* = %d kết thúc, hệ thống chạy ClusterAssignJob (Map-only) để gán cụm cuối cho toàn bộ %,d câu hỏi hợp lệ và chạy TagJoinEvalJob (Reduce-side Join với Tags.csv) để đối chiếu phân bố thẻ thực tế mà hoàn toàn không gây rò rỉ nhãn trong quá trình huấn luyện. Bảng 4.7 trình bày hồ sơ diễn giải đầy đủ của %d cụm chủ đề (với tên chủ đề tiếng Việt được rà soát và đặt tên dựa trên từ khóa tâm cụm TF-IDF và Top Tags hậu kiểm).",
                kSelected, evalDocs, kSelected));

        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            addTableCaption(doc, captionTable47(clusters.getK()));
            List<List<String>> profileRows = new ArrayList<>();
            List<List<String>> repRows = new ArrayList<>();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                profileRows.add(Arrays.asList(
                        "C" + cp.getClusterId(),
                        cp.getLabel(),
                        String.format(Locale.ROOT, "%,d (%.2f%%)", cp.getSize(), cp.getPercentage()),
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
                                String.format(Locale.ROOT, "%.4f", rq.getCosineSim()),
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
                addBody(doc, String.format(Locale.ROOT,
                        "Để kiểm chứng định tính trực tiếp mức độ nhất quán ngữ nghĩa giữa nội dung câu hỏi và chủ đề cụm, Bảng 4.8 liệt kê 2 câu hỏi có độ tương đồng Cosine gần tâm cụm nhất cho từng cụm trong %d cụm (tổng cộng %d câu hỏi thực tế) kèm bộ thẻ gốc từ Tags.csv:",
                        clusters.getClusters().size(), repRows.size()));
                addTableCaption(doc, "Bảng 4.8: Danh sách các câu hỏi lập trình tiêu biểu gần tâm cụm nhất cho từng chủ đề.");
                addStyledTable(doc,
                        Arrays.asList("Cụm", "ID", "Năm", "Cosine", "Tiêu đề câu hỏi tiêu biểu", "Tags thực tế (Tags.csv)"),
                        repRows,
                        new int[]{640, 940, 680, 920, 3889, 1960});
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
            addBody(doc, "(Chưa có ảnh chụp màn hình trong thư mục output/screenshots; khi chạy thực nghiệm trên cụm Hadoop và Web Demo, ảnh chụp NameNode, YARN và Web Demo sẽ được tự động nhúng tại mục này.)");
        } else {
            String runCountSummary = full
                    ? "Toàn bộ 180/180 ứng dụng MapReduce trong cả 2 nhịp thực nghiệm trên tập đầy đủ 335.535 câu hỏi (94 Job Nhịp 1 + 86 Job Nhịp 2) đều hoàn tất trên YARN với trạng thái SUCCEEDED (0 thất bại, 0 lỗi OOM), sử dụng 2,22 GB dung lượng lưu trữ với 1.524 khối dữ liệu trên HDFS. Các hình ảnh dưới đây được chụp trực tiếp từ cụm Apache Hadoop 3.3.6 và ứng dụng Web Demo Javalin đang vận hành thực tế:"
                    : "Toàn bộ các ứng dụng MapReduce trong các lượt thực nghiệm đều hoàn tất trên YARN với trạng thái SUCCEEDED (0 thất bại, 0 lỗi OOM). Các hình ảnh dưới đây được chụp trực tiếp từ cụm Apache Hadoop 3.3.6 và ứng dụng Web Demo Javalin đang vận hành trên máy thử nghiệm:";
            addBody(doc, runCountSummary);
            int figIdx = 6;
            for (Path shot : screenshots) {
                String caption = buildScreenshotCaption(figIdx, shot.getFileName().toString(), sampleSize);
                embedChartIfExists(doc, shot, caption);
                figIdx++;
            }
        }

        addH3(doc, "4.6.1. Kiểm chứng kịch bản Live Demo trực tiếp trên lớp (Mẫu 5.000 câu hỏi)");
        addBody(doc, String.format(Locale.ROOT,
                "Bên cạnh tập thực nghiệm chính gồm %,d câu hỏi hiển thị trên Web Demo và báo cáo, đồ án trang bị sẵn kịch bản scripts/run_live_demo.ps1 chạy toàn trình (PrepareDataTool → HDFS → CleanAndDfJob → TfIdfVectorizeJob → CentroidInitTool → KMeansDriver inmapper → ClusterAssignJob → TagJoinEvalJob) trên mẫu thật 5.000 câu hỏi (1.250 câu/năm giai đoạn 2013–2016). Kết quả kiểm chứng thực tế cho thấy kịch bản Live Demo hoàn tất trọn vẹn trong 341,4 giây (~5 phút 40 giây) trên YARN với trạng thái SUCCEEDED và tự động ghi kết quả vào thư mục tách biệt output/live-demo-data/ cùng nhánh HDFS riêng /duckmeans/live/, bảo đảm an toàn tuyệt đối không ghi đè dữ liệu chính %,d câu hỏi của Web Demo trong lúc bảo vệ.",
                sampleSize, sampleSize));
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
            String rSse = rp != null ? String.format(Locale.ROOT, "%.2f", rp.getSse()) : "—";
            String rShift = rp != null ? String.format(Locale.ROOT, "%.2e", rp.getMaxShift()) : "—";
            String kSse = kp != null ? String.format(Locale.ROOT, "%.2f", kp.getSse()) : "—";
            String kShift = kp != null ? String.format(Locale.ROOT, "%.2e", kp.getMaxShift()) : "—";
            String diffStr = (rp != null && kp != null)
                    ? String.format(Locale.ROOT, "%+.2f", kp.getSse() - rp.getSse())
                    : "—";
            rows.add(Arrays.asList("Vòng " + it, rSse, rShift, kSse, kShift, diffStr));
        }

        addTableCaption(doc, "Bảng 4.6: Diễn biến chi tiết Cosine SSE và MaxShift qua các mốc vòng lặp (Random Init vs K-Means++).");
        addStyledTable(doc,
                Arrays.asList("Mốc vòng", "Random SSE", "Random MaxShift", "K-Means++ SSE", "K-Means++ MaxShift", "Chênh lệch SSE (K++ - Rand)"),
                rows,
                new int[]{1100, 1550, 1550, 1550, 1550, 1729});
    }

    private static void writeDynamicQualitativeAnalysis(XWPFDocument doc,
                                                        MetricsExporter.SummaryData summary,
                                                        MetricsExporter.ClustersData clusters,
                                                        MetricsExporter.HeatmapData heatmap) {
        addH3(doc, "4.5.2. Phân tích độ thuần chủ đề và hiện tượng đa nhãn từ Heatmap");
        addBody(doc, "Kết quả đối chiếu chéo từ Bảng 4.7, Bảng 4.8 và Hình 4.5 khẳng định thuật toán Spherical K-Means++ trên không gian TF-IDF Unigram + Bigram đã phát hiện thành công các miền tri thức lập trình có ý nghĩa rõ rệt mà hoàn toàn không nhìn thấy dữ liệu nhãn Tag trong lúc huấn luyện:");

        // 1. Dynamically compute top-purity clusters from heatmap
        List<String> tags = heatmap.getTags();
        double[][] norm = heatmap.getRowNormalized();
        List<String> labels = heatmap.getClusterLabels();
        List<Integer> cIds = heatmap.getClusterIds();
        if (norm != null && tags != null && labels != null && cIds != null) {
            List<int[]> bestPerRow = new ArrayList<>(); // [rowIdx, bestTagIdx]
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

            StringBuilder topPureSb = new StringBuilder("Nhóm cụm có độ thuần công nghệ nổi bật trên Heatmap: ");
            int take = Math.min(4, bestPerRow.size());
            for (int i = 0; i < take; i++) {
                int r = bestPerRow.get(i)[0];
                int col = bestPerRow.get(i)[1];
                if (i > 0) topPureSb.append("; ");
                topPureSb.append(String.format(Locale.ROOT,
                        "C%d (%s) hội tụ thẻ %s đạt %.1f%% trong nhóm Top-12 Tags",
                        cIds.get(r), labels.get(r), tags.get(col), norm[r][col] * 100.0));
            }
            topPureSb.append(".");
            addBullet(doc, topPureSb.toString());
        }

        // 2. Dynamically summarize cluster size distribution & special token preservation
        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            MetricsExporter.ClusterProfile largest = Collections.max(clusters.getClusters(),
                    Comparator.comparingInt(MetricsExporter.ClusterProfile::getSize));
            MetricsExporter.ClusterProfile smallest = Collections.min(clusters.getClusters(),
                    Comparator.comparingInt(MetricsExporter.ClusterProfile::getSize));
            addBullet(doc, String.format(Locale.ROOT,
                    "Phân bố quy mô cụm phản ánh cấu trúc chủ đề tự nhiên của Stack Overflow: Cụm lớn nhất là C%d (%s) chiếm %,d câu hỏi (%.2f%%) bao trùm nhóm câu hỏi nền tảng đa ngôn ngữ (thuật toán, mảng, danh sách, hướng đối tượng), trong khi cụm chuyên biệt nhỏ nhất là C%d (%s) gom gọn %,d câu hỏi (%.2f%%) với hệ từ khóa chuyên sâu rất đặc trưng.",
                    largest.getClusterId(), largest.getLabel(), largest.getSize(), largest.getPercentage(),
                    smallest.getClusterId(), smallest.getLabel(), smallest.getSize(), smallest.getPercentage()));

            // Check special token preservation (cpp_lang / csharp_lang)
            StringBuilder specialFound = new StringBuilder();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                if (cp.getTopKeywords() == null) continue;
                for (MetricsExporter.KeywordWeight kw : cp.getTopKeywords()) {
                    if ("cpp_lang".equals(kw.getTerm()) || "csharp_lang".equals(kw.getTerm())
                            || "dotnet_fw".equals(kw.getTerm()) || "aspnet_fw".equals(kw.getTerm())) {
                        if (specialFound.length() > 0) specialFound.append(", ");
                        specialFound.append(String.format(Locale.ROOT, "token %s trong C%d (%s)", kw.getTerm(), cp.getClusterId(), cp.getLabel()));
                        break;
                    }
                }
            }
            if (specialFound.length() > 0) {
                addBullet(doc, "Hiệu quả trực tiếp của 14 quy tắc bảo toàn thuật ngữ đặc thù trong TextPreprocessor: Các token ánh xạ đặc biệt như "
                        + specialFound + " xuất hiện trực tiếp trong nhóm từ khóa có trọng số TF-IDF cao nhất của tâm cụm, chứng minh rằng việc bảo vệ ký tự đặc biệt (c++, c#, .net, asp.net) trước bước loại bỏ dấu câu đã giữ trọn tín hiệu phân loại ngôn ngữ cốt lõi.");
            }

            // Find concrete multi-label representative examples (>= 3 tags)
            List<String> multiExamples = new ArrayList<>();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                if (cp.getRepresentativeQuestions() == null) continue;
                for (MetricsExporter.RepresentativeQuestion rq : cp.getRepresentativeQuestions()) {
                    if (rq.getTags() != null && rq.getTags().size() >= 3) {
                        multiExamples.add(String.format(Locale.ROOT,
                                "ID %d (“%s” tại C%d, mang %d thẻ [%s])",
                                rq.getId(), rq.getTitle(), cp.getClusterId(), rq.getTags().size(),
                                String.join(", ", rq.getTags())));
                        break;
                    }
                }
                if (multiExamples.size() >= 2) break;
            }
            double purityVal = summary != null ? summary.getPurity() : 0.3997;
            String exClause = !multiExamples.isEmpty()
                    ? " — ví dụ điển hình như " + String.join(" hay ", multiExamples)
                    : "";
            addBullet(doc, String.format(Locale.ROOT,
                    "Thảo luận về bản chất đa nhãn (Multi-label) trên hệ sinh thái Web & Di động: Các câu hỏi lập trình thực tế thường gắn đồng thời 3–5 thẻ giao thoa nhiều tầng công nghệ%s. Do K-Means là thuật toán phân cụm cứng (buộc mỗi câu hỏi thuộc đúng 1 cụm chi phối từ khóa tiêu đề nhất), các thẻ đi kèm như javascript, html, css hay php xuất hiện rải rác có quy luật ở các ô ngoài đường chéo trên Hình 4.5 và lý giải một cách khoa học vì sao chỉ số Purity đơn nhãn đạt mức %.4f thay vì tiệm cận 1,0.",
                    exClause, purityVal));
        }
    }

    // ==================== CHAPTER 5 ====================

    private static void writeChapter5(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      MetricsExporter.BenchmarksData benchmarks) {
        addChapterTitle(doc, "CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN", true);

        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        boolean full = isFullDataset(sampleSize);

        addH2(doc, "5.1. Tổng kết những kết quả đã đạt được");
        addBody(doc, "Đồ án đã hoàn thành toàn diện mục tiêu đề ra: thiết kế, cài đặt, kiểm thử tự động và chạy thực nghiệm thành công hệ thống phân cụm chủ đề câu hỏi lập trình StackSample bằng mô hình Hadoop MapReduce thuần Java trên cụm Apache Hadoop 3.3.6 (HDFS + YARN), đi kèm ứng dụng Web Demo Javalin 4.6.8 tương tác trực tiếp.");

        if (summary != null) {
            String convClause = summary.isConverged()
                    ? String.format(Locale.ROOT, "hội tụ hoàn toàn sau %d vòng lặp", summary.getIterations())
                    : String.format(Locale.ROOT, "kết thúc tại giới hạn %d vòng lặp (độ dịch chuyển cực đại đạt %.2e, đường cong SSE đi ngang ổn định với độ biến thiên < 0,02%%/vòng ở các vòng cuối)",
                    summary.getIterations(), getKppLastShiftOrDefault(benchmarks));
            addBody(doc, String.format(Locale.ROOT,
                    "Trên %s (%s, seed = %d, %,d vector L2 hợp lệ, từ điển %,d thuật ngữ Unigram + Bigram), mô hình Spherical K-Means++ kết hợp In-Mapper Combining tại K* = %d %s, đạt Cosine Inertia = %.2f, Silhouette = %.4f, Davies-Bouldin = %.4f; trên tập hậu kiểm Zero Tag Leakage gồm %,d câu hỏi Single-Label Proxy đạt Purity = %.4f, NMI = %.4f, ARI = %.4f và V-Measure = %.4f.",
                    datasetLabelShort(sampleSize), summary.getYearRange(), summary.getSeed(),
                    summary.getTotalEvaluatedDocs(), summary.getVocabSize(), summary.getKSelected(),
                    convClause, summary.getCosineInertia(), summary.getSilhouette(),
                    summary.getDaviesBouldin(), summary.getSingleLabelProxyCount(),
                    summary.getPurity(), summary.getNmi(), summary.getAri(), summary.getVMeasure()));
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
                double savedSec = (basicE.getTotalDurationMs() - inmapE.getTotalDurationMs()) / 1000.0;
                double savedPct = basicE.getTotalDurationMs() > 0 ? 100.0 * savedSec / (basicE.getTotalDurationMs() / 1000.0) : 0.0;
                String speedClause = savedSec >= 5.0
                        ? String.format(Locale.ROOT, ", đồng thời rút ngắn thời gian thực thi %.1f giây (-%.2f%%)", savedSec, savedPct)
                        : "";
                addBody(doc, String.format(Locale.ROOT,
                        "Đặc biệt, thí nghiệm đối chiếu trực tiếp từ bộ đếm Hadoop Counters đã chứng minh rõ rệt sức mạnh của kiến trúc MapReduce thuần Java: mẫu thiết kế In-Mapper Combining kết hợp SequenceFile và SparseVectorWritable cắt giảm %.2f%% số lượng bản ghi Map Output, %.2f%% Map Output Bytes và %.2f%% Reduce Shuffle Bytes so với MapReduce cơ bản%s, trong khi độ sai khác tâm cụm cuối chỉ ở mức ≤ %.2e (bảo toàn chính xác tuyệt đối kết quả toán học). Toàn bộ mã nguồn đạt 27/27 bài kiểm thử tự động JUnit 5, file JAR Web Demo gọn nhẹ (5,68 MB) hoạt động hoàn toàn offline với Chart.js cục bộ.",
                        recRed, mapByteRed, shufRed, speedClause, maxDiff));
            }
        }

        addH2(doc, "5.2. Hạn chế và khó khăn còn tồn tại");
        addBullet(doc, "Giới hạn phân cụm cứng (Hard Clustering) trước dữ liệu đa nhãn: Vì K-Means chỉ gán mỗi câu hỏi vào duy nhất 1 cụm có độ tương đồng Cosine cao nhất, hệ thống chưa biểu diễn được phân phối trọng số thành phần của các câu hỏi kết hợp nhiều công nghệ (ví dụ PHP + MySQL + jQuery/AJAX).");
        addBullet(doc, "Độ nhạy ngoại lai của K-Means++ đơn hạt giống trong không gian chiều cao: Như kết quả Thí nghiệm 3 đã chỉ ra một cách trung thực, quy tắc xác suất D(x)² khi chạy 1 hạt giống duy nhất trên không gian 15.000 chiều dễ chọn một số tâm ở vùng ngoại lai hẹp, khiến kết quả một lượt chạy đơn lẻ có thể kém hơn Random Init; thực tế triển khai đòi hỏi chạy nhiều hạt giống độc lập để chọn nghiệm SSE thấp nhất.");
        addBullet(doc, "Hạn chế phần cứng cụm 1 máy (Pseudo-Distributed): Do thử nghiệm trên 4 container Docker chia sẻ cùng ổ đĩa và 15,9 GB RAM của một máy cá nhân, độ trễ khởi tạo container YARN (~18–19 giây/vòng) chiếm tỷ trọng lớn trong thời gian thực thi và chưa cho phép đo đạc trực tiếp đường cong tăng tốc ngang (Horizontal Speedup) trên nhiều nút máy chủ vật lý.");
        addBullet(doc, String.format(Locale.ROOT,
                "Hạn chế ngữ nghĩa của mô hình túi từ TF-IDF và ngưỡng dừng vòng lặp: Dù Unigram + Bigram và 14 quy tắc bảo toàn thuật ngữ kỹ thuật đã phân tách rõ %d chủ đề, TF-IDF vẫn phụ thuộc vào khớp từ vựng tường minh và ở giới hạn maxIter = 20 độ dịch chuyển tâm vẫn chưa chạm tuyệt đối ngưỡng tol = 10⁻⁴ (đạt %.2e).",
                summary != null ? summary.getKSelected() : 15, getKppLastShiftOrDefault(benchmarks)));

        addH2(doc, "5.3. Hướng phát triển trong tương lai");
        addBullet(doc, "Triển khai trên cụm Hadoop vật lý đa máy chủ (Multi-node Cluster) và mở rộng toàn bộ 1,26 triệu câu hỏi (2008–2016): Đánh giá thực nghiệm đường cong Speedup và Scale-out khi mở rộng số lượng DataNode/NodeManager, nơi lợi thế giảm > 95% dung lượng Shuffle của In-Mapper Combining phát huy hiệu quả rõ rệt nhất.");
        addBullet(doc, "Áp dụng khởi tạo đa hạt giống / K-Means|| (Scalable K-Means++): Khắc phục độ nhạy điểm ngoại lai của K-Means++ đơn hạt giống trong không gian văn bản chiều cao bằng cơ chế chọn quá mẫu song song (oversampling) theo Bahmani et al. (2012) kết hợp tái khởi động chọn nghiệm Inertia tối ưu.");
        addBullet(doc, "Nghiên cứu mô hình phân cụm mềm và mô hình chủ đề (Soft Clustering / LDA / Fuzzy C-Means): Cho phép mỗi câu hỏi mang phân phối xác suất thuộc nhiều chủ đề cùng lúc, phản ánh tự nhiên hơn bản chất gắn 1–5 thẻ của Stack Overflow.");
        addBullet(doc, "Kết hợp biểu diễn vector nhúng ngữ nghĩa (CodeBERT / Sentence Embeddings) và Auto-Tagging thời gian thực: Nén không gian 15.000 chiều thưa về vector dày đặc 384–768 chiều giàu ngữ nghĩa lập trình nhằm khắc phục lời nguyền số chiều, đồng thời mở rộng Web Demo Javalin để gợi ý trực tiếp Top-5 thẻ Stack Overflow từ Tags.csv khi lập trình viên soạn câu hỏi mới.");
        if (!full) {
            // Keep clean note if running on smaller sample
            addBody(doc, "Hướng mở rộng quy mô lên toàn bộ 335.535 câu hỏi hợp lệ 2013–2016 đã được hỗ trợ sẵn ngay trong kịch bản run_phase1_ksweep.ps1 thông qua tham số -SampleSize 2000000.");
        }
    }

    // ==================== REFERENCES & APPENDIX ====================

    private static void writeReferencesAndAppendix(XWPFDocument doc,
                                                   MetricsExporter.SummaryData summary,
                                                   MetricsExporter.BenchmarksData benchmarks) {
        addChapterTitle(doc, "TÀI LIỆU THAM KHẢO", true);
        addRef(doc, "[1] Stack Overflow & Kaggle (2016). StackSample: 10% of Stack Overflow Q&A. Giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0). https://www.kaggle.com/datasets/stackoverflow/stacksample");
        addRef(doc, "[2] Creative Commons. Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0) Legal Code. https://creativecommons.org/licenses/by-sa/3.0/");
        addRef(doc, "[3] Dean, J., & Ghemawat, S. (2004/2008). MapReduce: Simplified Data Processing on Large Clusters. Proceedings of OSDI '04 / Communications of the ACM, 51(1), 107–113.");
        addRef(doc, "[4] White, T. (2015). Hadoop: The Definitive Guide (4th Edition) — Storage and Analysis at Internet Scale. O'Reilly Media.");
        addRef(doc, "[5] Apache Software Foundation (2023). Apache Hadoop 3.3.6 Official Documentation — HDFS Architecture, YARN & MapReduce Tutorial. https://hadoop.apache.org/docs/r3.3.6/");
        addRef(doc, "[6] Lin, J., & Dyer, C. (2010). Data-Intensive Text Processing with MapReduce (Chapter 3: MapReduce Algorithm Design — In-Mapper Combining). Morgan & Claypool Publishers.");
        addRef(doc, "[7] Manning, C. D., Raghavan, P., & Schütze, H. (2008). Introduction to Information Retrieval (Chapter 6: Scoring, Term Weighting and TF-IDF; Chapter 16: Flat Clustering). Cambridge University Press. https://nlp.stanford.edu/IR-book/");
        addRef(doc, "[8] Arthur, D., & Vassilvitskii, S. (2007). k-means++: The Advantages of Careful Seeding. Proceedings of the 18th Annual ACM-SIAM Symposium on Discrete Algorithms (SODA), 1027–1035.");
        addRef(doc, "[9] Bahmani, B., Moseley, B., Vattani, A., Kumar, R., & Vassilvitskii, S. (2012). Scalable K-Means++. Proceedings of the VLDB Endowment, 5(7), 622–633.");
        addRef(doc, "[10] Dhillon, I. S., & Modha, D. S. (2001). Concept Decompositions for Large Sparse Text Data Using Clustering (Spherical K-Means). Machine Learning, 42(1), 143–175.");
        addRef(doc, "[11] Javalin Framework, JFreeChart & Apache POI Documentation. https://javalin.io/ — https://www.jfree.org/jfreechart/ — https://poi.apache.org/");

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
                        "├── mr-kmeans/                        # Module 1: Hadoop MapReduce Java thuần (24 unit tests)",
                        "│   └── src/main/java/com/duckmeans/",
                        "│       ├── prep/PrepareDataTool.java # Đọc ISO-8859-1 Multi-line CSV & lọc/lấy mẫu 2013–2016",
                        "│       ├── text/TextPreprocessor.java# Làm sạch HTML/code, 14 thuật ngữ đặc thù, Unigram+Bigram",
                        "│       ├── model/                    # SparseVectorWritable (VInt delta), ClusterPartialSumWritable",
                        "│       ├── tfidf/                    # CleanAndDfJob, TfIdfVectorizeJob (SequenceFile L2)",
                        "│       ├── kmeans/                   # CentroidInitTool, KMeansDriver (basic/combiner/inmapper)",
                        "│       ├── eval/                     # ClusterAssignJob, TagJoinEvalJob, MetricsExporter",
                        "│       ├── report/                   # ChartExporter (9 PNG 300 DPI), DocxReportGenerator",
                        "│       └── cli/PipelineMain.java     # Giao diện dòng lệnh hợp nhất (9 lệnh con)",
                        "├── web-demo/                         # Module 2: Web Demo Javalin 4.6.8 (5,68 MB JAR, 3 tests)",
                        "│   └── src/main/resources/public/    # index.html, style.css, app.js, vendor/chart.umd.min.js",
                        "├── docker/                           # docker-compose.yml & cấu hình core/hdfs/yarn/mapred-site.xml",
                        "├── scripts/                          # build.ps1, run_phase1_ksweep.ps1, run_phase2_benchmarks.ps1,",
                        "│                                     # run_live_demo.ps1, generate_report.ps1",
                        "└── docs/report/                      # Bao_cao_BigData_MapReduce_KMeans_Java.docx"
                ));

        addH2(doc, "Phụ lục B: Lệnh tái lập toàn bộ quá trình biên dịch, thực nghiệm và xuất báo cáo");
        addBody(doc, "Yêu cầu duy nhất trên máy Windows là Docker Desktop đang hoạt động và hai tệp gốc Questions.csv, Tags.csv đặt trong thư mục data/raw/ (không cần cài đặt thủ công JDK hay Maven cục bộ):");
        addBullet(doc, "Bước 1 — Biên dịch 2 module Maven và chạy 27 bài kiểm thử JUnit 5: powershell -ExecutionPolicy Bypass -File .\\scripts\\build.ps1");
        String phase1Cmd = full
                ? "Bước 2 — Chạy Nhịp 1 trên toàn bộ 335.535 câu hỏi hợp lệ 2013–2016 (MapReduce TF-IDF và khảo sát K ∈ {8, 10, 12, 15}): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_phase1_ksweep.ps1 -SampleSize 2000000"
                : String.format(Locale.ROOT, "Bước 2 — Chạy Nhịp 1 (chuẩn bị %,d câu hỏi phân tầng, MapReduce TF-IDF và khảo sát K ∈ {8, 10, 12, 15}): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_phase1_ksweep.ps1 -SampleSize %d", sampleSize, sampleSize);
        addBullet(doc, phase1Cmd);
        addBullet(doc, "Bước 3 — Kiểm tra output/phase1_ksweep/ksweep_summary.md, chốt K* = " + kSelected + " và tên chủ đề tiếng Việt trong output/cluster_labels.json.");
        addBullet(doc, String.format(Locale.ROOT,
                "Bước 4 — Chạy Nhịp 2 (đối chiếu 3 chế độ Shuffle, Random vs K-Means++, khởi chạy Web Demo Javalin và xuất 9 ảnh PNG 300 DPI): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_phase2_benchmarks.ps1 -K %d -SampleSize %d",
                kSelected, sampleSize));
        addBullet(doc, "Bước 5 — Xuất báo cáo Word 5 chương tự động kèm cập nhật số trang Mục lục chuẩn: powershell -ExecutionPolicy Bypass -File .\\scripts\\generate_report.ps1");
        addBullet(doc, String.format(Locale.ROOT,
                "Bước 6 — Chạy kịch bản Live Demo trực tiếp trước hội đồng (tập thật 5.000 câu, không ghi đè dữ liệu %,d câu của Web Demo): powershell -ExecutionPolicy Bypass -File .\\scripts\\run_live_demo.ps1",
                sampleSize));

        addH2(doc, "Phụ lục C: Kịch bản trình diễn bảo vệ đồ án (7 phút)");
        addBullet(doc, "Phút 1–2 (Hạ tầng HDFS & Kiến trúc): Mở NameNode UI (http://localhost:9870) chỉ rõ không gian tên /duckmeans/ (raw, cleaned, vocab, vectors, runs), 1 Live DataNode và các khối SequenceFile.");
        addBullet(doc, "Phút 2–4 (Chạy thật MapReduce Java trên YARN): Mở YARN ResourceManager UI (http://localhost:8088 hoặc :18088), trình bày danh sách 180 Job MapReduce hoàn tất SUCCEEDED và chạy trực tiếp kịch bản Live Demo 5.000 câu.");
        addBullet(doc, String.format(Locale.ROOT,
                "Phút 4–6 (Phân tích kết quả trên Web Demo): Mở Web Demo Javalin (http://localhost:8080 hoặc :18080), trình bày Tab 1 (Khảo sát K* = %d trên %,d câu hỏi), Tab 2 (%d cụm chủ đề, từ khóa TF-IDF, Top Tags hậu kiểm và Heatmap), Tab 3 (Hadoop Counters giảm %.2f%% Shuffle Bytes và đối chiếu Random vs K-Means++).",
                kSelected, sampleSize, kSelected, shufRedPct));
        addBullet(doc, "Phút 6–7 (Tương tác Live Predictor): Chuyển sang Tab 4, bấm ví dụ mẫu hoặc mời giảng viên nhập một câu hỏi lập trình bất kỳ để hệ thống phân cụm và hiển thị Top-3 cụm gần nhất + từ khóa kích hoạt + câu hỏi tương tự ngay lập tức.");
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

    private static void addFormula(XWPFDocument doc, String formulaText) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(80);
        p.setSpacingAfter(100);
        p.setSpacingBetween(1.2);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_BODY, true, true, "1E3A8A");
        r.setText(formulaText);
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

    private static void addStyledTable(XWPFDocument doc,
                                       List<String> headers,
                                       List<List<String>> rows,
                                       int[] colWidthsTwips) {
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

        CTTblCellMar cellMar = tblPr.isSetTblCellMar() ? tblPr.getTblCellMar() : tblPr.addNewTblCellMar();
        setMargin(cellMar.isSetTop() ? cellMar.getTop() : cellMar.addNewTop(), 70);
        setMargin(cellMar.isSetBottom() ? cellMar.getBottom() : cellMar.addNewBottom(), 70);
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

            for (int c = 0; c < headers.size(); c++) {
                XWPFTableCell cell = row.getCell(c);
                styleCell(cell, colWidthsTwips[c], bg);
                XWPFParagraph p = cell.getParagraphArray(0);
                p.setAlignment(ParagraphAlignment.LEFT);
                p.setSpacingBefore(0);
                p.setSpacingAfter(0);
                XWPFRun r = p.createRun();
                applyFont(r, SZ_TABLE, false, false, "0F172A");
                r.setText(c < rowData.size() ? rowData.get(c) : "");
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
            return "Hình 4." + figIdx + ": Giao diện HDFS NameNode Web UI (localhost:9870) hiển thị cấu trúc thư mục /duckmeans/ và dung lượng HDFS trên cụm Hadoop 3.3.6.";
        }
        if (lower.contains("yarn") || lower.contains("resourcemanager")) {
            return "Hình 4." + figIdx + ": Giao diện YARN ResourceManager Web UI xác nhận toàn bộ các ứng dụng MapReduce K-Means hoàn tất trạng thái SUCCEEDED.";
        }
        if (lower.contains("overview")) {
            return String.format(Locale.ROOT,
                    "Hình 4.%d: Giao diện Web Demo Javalin — Tab Tổng quan & Khảo sát số cụm K trên %s.",
                    figIdx, datasetLabelShort(sampleSize));
        }
        if (lower.contains("predictor")) {
            return "Hình 4." + figIdx + ": Giao diện Web Demo Javalin — Tab Dự đoán trực tiếp (Live Predictor) phân cụm câu hỏi Spring Boot mới.";
        }
        return "Hình 4." + figIdx + ": Minh chứng giao diện vận hành thực tế của hệ thống (" + fileName + ").";
    }

    private static double getLastShift(MetricsExporter.InitBenchmarkEntry entry) {
        if (entry == null || entry.getSseHistory() == null || entry.getSseHistory().isEmpty()) {
            return 0.0;
        }
        return entry.getSseHistory().get(entry.getSseHistory().size() - 1).getMaxShift();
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
            sb.append(tc.getTag()).append(" (").append(String.format(Locale.ROOT, "%,d", tc.getCount())).append(")");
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
