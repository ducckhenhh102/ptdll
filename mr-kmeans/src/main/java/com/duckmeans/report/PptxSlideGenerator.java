package com.duckmeans.report;

import com.duckmeans.eval.MetricsExporter;
import com.google.gson.Gson;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.TableCell;
import org.apache.poi.sl.usermodel.TextParagraph;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFAutoShape;
import org.apache.poi.xslf.usermodel.XSLFNotes;
import org.apache.poi.xslf.usermodel.XSLFPictureData;
import org.apache.poi.xslf.usermodel.XSLFPictureShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableCell;
import org.apache.poi.xslf.usermodel.XSLFTableRow;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.apache.poi.xslf.usermodel.XSLFTextShape;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Generates a 13-slide 16:9 modern academic PowerPoint defense deck
 * ({@code docs/report/Slide_BigData_MapReduce_KMeans_Java.pptx}) using Apache POI XSLF.
 *
 * <p>Uses live experimental JSON outputs from {@code output/web-data/}, 300-DPI charts/diagrams
 * from {@code output/charts/}, live Hadoop/Web Demo screenshots from {@code output/screenshots/},
 * and includes Vietnamese Presenter View speaker notes on every slide.
 */
public final class PptxSlideGenerator {

    private static final int SLIDE_W = 960; // 13.333 in (16:9)
    private static final int SLIDE_H = 540; // 7.5 in
    private static final int TOTAL_SLIDES = 13;

    private static final String FONT_UI = "Segoe UI";
    private static final String FONT_MONO = "Consolas";

    // Modern Academic Light Palette
    private static final Color BG_LIGHT = new Color(248, 250, 252);     // #F8FAFC
    private static final Color WHITE = Color.WHITE;
    private static final Color NAVY_DARK = new Color(15, 23, 42);       // #0F172A
    private static final Color NAVY = new Color(30, 58, 138);           // #1E3A8A
    private static final Color BLUE_SOFT = new Color(239, 246, 255);    // #EFF6FF
    private static final Color TEAL = new Color(15, 118, 110);          // #0F766E
    private static final Color TEAL_SOFT = new Color(240, 253, 250);    // #F0FDFA
    private static final Color AMBER = new Color(180, 83, 9);           // #B45309
    private static final Color AMBER_SOFT = new Color(255, 251, 235);   // #FFFBEB
    private static final Color SLATE_700 = new Color(51, 65, 85);       // #334155
    private static final Color SLATE_500 = new Color(100, 116, 139);    // #64748B
    private static final Color BORDER = new Color(203, 213, 225);       // #CBD5E1
    private static final Color ROW_ALT = new Color(241, 245, 249);      // #F1F5F9

    private static final Gson GSON = new Gson();
    private static final DecimalFormatSymbols VI_SYMBOLS = createViSymbols();

    private PptxSlideGenerator() {
    }

    private static DecimalFormatSymbols createViSymbols() {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.ROOT);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        return s;
    }

    private static String fmtInt(long value) {
        return new DecimalFormat("#,##0", VI_SYMBOLS).format(value);
    }

    private static String fmtDec(double value, int decimals) {
        StringBuilder pat = new StringBuilder("#,##0");
        if (decimals > 0) {
            pat.append('.');
            for (int i = 0; i < decimals; i++) {
                pat.append('0');
            }
        }
        return new DecimalFormat(pat.toString(), VI_SYMBOLS).format(value);
    }

    /**
     * Generates the 13-slide PowerPoint presentation at {@code outPptx}.
     */
    public static void generate(Path webDataDir,
                                Path chartsDir,
                                Path screenshotsDir,
                                Path outPptx) throws IOException {
        Objects.requireNonNull(webDataDir, "webDataDir must not be null");
        Objects.requireNonNull(chartsDir, "chartsDir must not be null");
        Objects.requireNonNull(outPptx, "outPptx must not be null");

        MetricsExporter.SummaryData summary = readJsonOptional(
                webDataDir.resolve("summary.json"), MetricsExporter.SummaryData.class);
        MetricsExporter.KSweepData kSweep = readJsonOptional(
                webDataDir.resolve("k_sweep.json"), MetricsExporter.KSweepData.class);
        MetricsExporter.ClustersData clusters = readJsonOptional(
                webDataDir.resolve("clusters.json"), MetricsExporter.ClustersData.class);
        MetricsExporter.BenchmarksData benchmarks = readJsonOptional(
                webDataDir.resolve("benchmarks.json"), MetricsExporter.BenchmarksData.class);

        if (outPptx.getParent() != null) {
            Files.createDirectories(outPptx.getParent());
        }

        try (XMLSlideShow ppt = new XMLSlideShow()) {
            ppt.setPageSize(new Dimension(SLIDE_W, SLIDE_H));

            buildSlide01Cover(ppt, summary);
            buildSlide02ProblemAndGoals(ppt, summary);
            buildSlide03DatasetEda(ppt, summary, chartsDir);
            buildSlide04ArchitecturePipeline(ppt, summary, chartsDir);
            buildSlide05HadoopInfraAndTests(ppt, chartsDir);
            buildSlide06AlgorithmAndInit(ppt);
            buildSlide07ShuffleOptimizationTheory(ppt, summary, chartsDir);
            buildSlide08ShuffleBenchmarkResults(ppt, summary, benchmarks, chartsDir);
            buildSlide09KSweepResults(ppt, summary, kSweep, chartsDir);
            buildSlide10InitComparison(ppt, summary, benchmarks, chartsDir);
            buildSlide11ClusterProfilesAndHeatmap(ppt, summary, clusters, chartsDir);
            buildSlide12LiveOperationsAndDemo(ppt, screenshotsDir);
            buildSlide13ConclusionAndFuture(ppt, summary, benchmarks);

            try (OutputStream out = Files.newOutputStream(outPptx)) {
                ppt.write(out);
            }
        }
    }

    // ==================== SLIDE 1: COVER ====================

    private static void buildSlide01Cover(XMLSlideShow ppt, MetricsExporter.SummaryData summary) {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XSLFSlide slide = ppt.createSlide();
        setSlideBackground(slide, WHITE);

        // Left navy panel
        addRect(slide, 0, 0, 290, SLIDE_H, NAVY_DARK, null, 0);
        addRect(slide, 290, 0, 6, SLIDE_H, TEAL, null, 0);

        // Left panel university & metadata
        addText(slide, 26, 36, 240, 65,
                "TRƯỜNG ĐẠI HỌC THỦY LỢI\nKHOA CÔNG NGHỆ THÔNG TIN",
                12.5, true, WHITE, TextParagraph.TextAlign.LEFT);
        addRect(slide, 26, 102, 70, 3, TEAL, null, 0);

        addText(slide, 26, 130, 240, 50,
                "BÁO CÁO ĐỒ ÁN MÔN HỌC\nPHÂN TÍCH DỮ LIỆU LỚN",
                11, true, new Color(147, 197, 253), TextParagraph.TextAlign.LEFT);

        // Key highlight pills on left panel
        addCoverMetricPill(slide, 26, 220, 238, 48, fmtInt(sampleSize) + " câu hỏi", "Toàn bộ StackSample hợp lệ 2013–2016");
        addCoverMetricPill(slide, 26, 280, 238, 48, "180 / 180 Job YARN", "Apache Hadoop 3.3.6 MapReduce Java 8");
        addCoverMetricPill(slide, 26, 340, 238, 48, "-95,07% Shuffle", "In-Mapper Combining · K* = " + kSelected);
        addCoverMetricPill(slide, 26, 400, 238, 48, "27 / 27 Tests", "9 lớp JUnit 5 · Web Demo Javalin offline");

        addText(slide, 26, 486, 240, 30,
                "Hà Nội, năm 2026",
                11, false, new Color(148, 163, 184), TextParagraph.TextAlign.LEFT);

        // Right main title area
        addPillBadge(slide, 336, 54, 245, 26, "ĐỀ TÀI NGHIÊN CỨU · THÀNH VIÊN 4", BLUE_SOFT, NAVY);

        addText(slide, 336, 98, 590, 145,
                "ÁP DỤNG MÔ HÌNH MAPREDUCE\nVÀO THUẬT TOÁN K\u2011MEANS\nĐỂ PHÂN CỤM CHỦ ĐỀ\nCÁC CÂU HỎI LẬP TRÌNH",
                27, true, NAVY_DARK, TextParagraph.TextAlign.LEFT);

        addText(slide, 336, 260, 580, 56,
                "Hướng triển khai độc lập (MR-KMeans): Apache Hadoop 3.3.6 MapReduce thuần Java 8,\nIn-Mapper Combining, Spherical K-Means, SequenceFile & Web Demo Javalin 4.6.8",
                13, false, SLATE_700, TextParagraph.TextAlign.LEFT);

        // Info card at bottom right
        addCard(slide, 336, 342, 586, 152, BG_LIGHT, BORDER, NAVY, true);
        addKeyValueLine(slide, 358, 358, 545, 26, "Giảng viên hướng dẫn:", "ThS. Nguyễn Đắc Phương Thảo");
        addKeyValueLine(slide, 358, 388, 545, 26, "Sinh viên thực hiện:", "Nguyễn Quang Đức — MSV: 2351160512");
        addKeyValueLine(slide, 358, 418, 545, 26, "Bộ dữ liệu & Giấy phép:", "StackSample (Kaggle / Stack Overflow, CC BY-SA 3.0)");
        addKeyValueLine(slide, 358, 448, 545, 26, "Kho mã nguồn độc lập:", "https://github.com/ducckhenhh102/ptdll");

        setNotes(slide,
                "Kính chào cô Nguyễn Đắc Phương Thảo cùng các bạn. Em là Nguyễn Quang Đức (MSV 2351160512, Thành viên 4). "
                        + "Hôm nay em xin trình bày đồ án môn Phân tích Dữ liệu lớn với đề tài: Áp dụng mô hình MapReduce vào thuật toán K-Means "
                        + "để phân cụm chủ đề các câu hỏi lập trình. Hệ thống MR-KMeans của em cài đặt 100% bằng Hadoop MapReduce thuần Java 8, "
                        + "chạy thực nghiệm trên toàn bộ 335.535 câu hỏi hợp lệ giai đoạn 2013–2016 với trọng tâm là tối ưu pha Shuffle và kỷ luật Zero Tag Leakage.");
    }

    // ==================== SLIDE 2: PROBLEM & GOALS ====================

    private static void buildSlide02ProblemAndGoals(XMLSlideShow ppt, MetricsExporter.SummaryData summary) {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 335443;

        XSLFSlide slide = createContentSlide(ppt, 2, "01 · TỔNG QUAN",
                "Đặt vấn đề & Mục tiêu đồ án",
                "Tự động gom nhóm chủ đề từ văn bản thuần (Title + Body) và giải quyết nút cổ chai Shuffle trong MapReduce");

        // Left card: Problem
        addCard(slide, 36, 98, 430, 396, WHITE, BORDER, AMBER, false);
        addText(slide, 54, 114, 395, 28, "Bài toán thực tiễn trên Stack Overflow", 15.5, true, NAVY_DARK, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 54, 150, 395, 325, Arrays.asList(
                "Gắn thẻ thủ công thiếu nhất quán: Người mới dễ gắn thiếu thẻ cốt lõi hoặc dùng các thẻ quá chung chung.",
                "Bản chất đa nhãn (1–5 thẻ/câu): Một câu hỏi thường giao thoa nhiều tầng công nghệ (ví dụ PHP + MySQL + jQuery).",
                "Dữ liệu văn bản thưa chiều cao: " + fmtInt(sampleSize) + " câu sau lọc (" + fmtInt(evalDocs)
                        + " vector TF-IDF 15.000 chiều, 521,12 MiB TSV) đòi hỏi tính toán phân tán.",
                "Nút cổ chai MapReduce lặp: Chạy K-Means 20 vòng phát hơn 6,7 triệu bản ghi (>1,2 GiB Shuffle) nếu không tối ưu."
        ), 12.5, SLATE_700);

        // Right card: 4 Goals
        addCard(slide, 492, 98, 432, 396, WHITE, BORDER, NAVY, false);
        addText(slide, 510, 114, 395, 28, "4 Mục tiêu hướng triển khai độc lập (TV4)", 15.5, true, NAVY_DARK, TextParagraph.TextAlign.LEFT);

        addMiniGoalBox(slide, 510, 152, 396, 72, "1. Thuần Java 8 Hadoop MapReduce API",
                "Tự cài đặt 6 giai đoạn bằng org.apache.hadoop.mapreduce, SparseVectorWritable (VInt) & SequenceFile — không dùng Spark/Python.", NAVY);
        addMiniGoalBox(slide, 510, 234, 396, 72, "2. Chứng minh tối ưu pha Shuffle bằng Counters",
                "Đối chiếu 3 chế độ Basic, Standard Combiner và In-Mapper Combining qua Map Output Records & Reduce Shuffle MiB.", TEAL);
        addMiniGoalBox(slide, 510, 316, 396, 72, "3. Kỷ luật Zero Tag Leakage & Đánh giá đa chiều",
                "Tách biệt hoàn toàn Tags.csv khỏi huấn luyện; đánh giá 3 chỉ số nội bộ + 4 chỉ số ngoài (Single-Label Proxy) + Heatmap.", NAVY);
        addMiniGoalBox(slide, 510, 398, 396, 72, "4. Web Demo Javalin & Live Predictor offline",
                "Đóng gói JAR gọn 5,68 MiB + Chart.js cục bộ, dùng chung TextPreprocessor để phân loại câu hỏi mới tức thì.", TEAL);

        setNotes(slide,
                "Trên Stack Overflow, lập trình viên tự gắn 1 đến 5 thẻ nên dễ thiếu nhất quán và giao thoa nhiều công nghệ. "
                        + "Khi đưa toàn bộ 335.535 câu hỏi hợp lệ vào không gian TF-IDF 15.000 chiều và chạy K-Means lặp 20 vòng trên MapReduce, "
                        + "nút cổ chai lớn nhất nằm ở pha Shuffle với hơn 6,7 triệu bản ghi trung gian. "
                        + "Vì vậy đồ án tập trung vào 4 mục tiêu bên phải, nổi bật là cài đặt 100% Java 8 thuần, đối chiếu định lượng 3 chiến lược Shuffle và tuân thủ Zero Tag Leakage.");
    }

    // ==================== SLIDE 3: EDA STACKSAMPLE ====================

    private static void buildSlide03DatasetEda(XMLSlideShow ppt,
                                               MetricsExporter.SummaryData summary,
                                               Path chartsDir) throws IOException {
        int sampleSize = summary != null ? summary.getSampleSize() : 335535;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 335443;
        int proxyDocs = summary != null ? summary.getSingleLabelProxyCount() : 161313;

        XSLFSlide slide = createContentSlide(ppt, 3, "02 · KHẢO SÁT DỮ LIỆU",
                "Phân tích khám phá dữ liệu StackSample (EDA)",
                "Toàn bộ 335.535 câu hỏi hợp lệ 2013–2016 (CC BY-SA 3.0) và 5 thách thức tiền xử lý văn bản lập trình");

        // Left: Funnel summary + 5 challenges
        addCard(slide, 36, 96, 340, 176, WHITE, BORDER, NAVY, false);
        addText(slide, 50, 108, 312, 24, "Phễu lọc dữ liệu thực tế", 13.5, true, NAVY, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 50, 134, 312, 130, Arrays.asList(
                "Gốc 2008–2016: 1.264.216 câu (1,79 GiB)",
                "Lọc 2013–2016, Mở, Score ≥ 1: " + fmtInt(sampleSize) + " câu (521,12 MiB)",
                "Thẻ hậu kiểm Tags.csv: 1.035.128 dòng (~3,08 thẻ/câu)",
                "Vector TF-IDF hợp lệ: " + fmtInt(evalDocs) + " (99,97%)",
                "Single-Label Proxy (Top-12): " + fmtInt(proxyDocs) + " câu"
        ), 10.5, SLATE_700);

        addCard(slide, 36, 284, 340, 214, WHITE, BORDER, TEAL, false);
        addText(slide, 50, 296, 312, 24, "5 thách thức & giải pháp TextPreprocessor", 13.5, true, TEAL, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 50, 322, 312, 168, Arrays.asList(
                "ISO-8859-1 & CSV đa dòng: Stream Commons CSV → 1 dòng/câu UTF-8.",
                "HTML & code dài: Bỏ <pre>, giữ inline <code> ≤ 40 ký tự (HashMap, SELECT).",
                "14 thuật ngữ ký tự đặc biệt: Ánh xạ c++ → cpp_lang, c# → csharp_lang, .net → dotnet_fw.",
                "Title×2 + 200 token Body, 75% Unigram + 25% Bigram (V = 15.000).",
                "Đa nhãn: Heatmap 12 cột song song tập đơn nhãn Proxy."
        ), 10.2, SLATE_700);

        // Right: Chart EDA
        addCard(slide, 392, 96, 532, 402, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.CHART_EDA_STACKSAMPLE), 400, 106, 516, 362);
        addText(slide, 402, 472, 512, 22,
                "Hình 3.1: Phễu lọc từ 1,26 triệu câu gốc và tần suất Top-12 thẻ hậu kiểm (javascript dẫn đầu 34.162 lượt).",
                9.5, false, SLATE_500, TextParagraph.TextAlign.CENTER);

        setNotes(slide,
                "Từ 1,26 triệu câu hỏi gốc trong Questions.csv (1,79 GiB), hệ thống lọc lấy toàn bộ 335.535 câu mở giai đoạn 2013–2016 có Score từ 1 trở lên, "
                        + "đạt 335.443 vector hợp lệ (99,97%) và 1.035.128 lượt gắn thẻ hậu kiểm. "
                        + "Điểm quan trọng của bộ tiền xử lý là đọc luồng ISO-8859-1 chống vỡ dòng CSV, giữ lại thẻ inline code ngắn chứa tên hàm/từ khóa, "
                        + "và đặc biệt là 14 quy tắc ánh xạ bảo toàn ký tự đặc biệt như c++, c#, .net trước khi xóa dấu câu.");
    }

    // ==================== SLIDE 4: ARCHITECTURE & ZERO TAG LEAKAGE ====================

    private static void buildSlide04ArchitecturePipeline(XMLSlideShow ppt,
                                                         MetricsExporter.SummaryData summary,
                                                         Path chartsDir) throws IOException {
        XSLFSlide slide = createContentSlide(ppt, 4, "03 · KIẾN TRÚC HỆ THỐNG",
                "Đường ống 6 giai đoạn & Ranh giới Zero Tag Leakage",
                "Tách biệt tuyệt đối Tags.csv khỏi huấn luyện; lưu trữ nhị phân bằng Custom SparseVectorWritable");

        // Top large diagram
        addCard(slide, 36, 94, 888, 304, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.DIAGRAM_PIPELINE_E2E), 46, 102, 868, 288);

        // Bottom 3 key technical takeaways
        addBottomTakeawayCard(slide, 36, 408, 286, 92, "1. Ranh giới Zero Tag Leakage",
                "Các gói text, tfidf, kmeans không đọc Tags.csv. Chỉ Stage 5 (TagJoinEvalJob) dùng MultipleInputs nối Reduce-side hậu kiểm.", NAVY);
        addBottomTakeawayCard(slide, 337, 408, 286, 92, "2. SparseVectorWritable (VInt)",
                "Ghi VInt(len) + cặp xen kẽ (delta, float). Ví dụ 4 chiều tốn đúng 25 byte (thay vì 60.000 byte); 335.443 vector chỉ 62,62 MiB.", TEAL);
        addBottomTakeawayCard(slide, 638, 408, 286, 92, "3. Tổ chức HDFS (/duckmeans/)",
                "raw/ (538,7 MiB), cleaned/ (docs 315,8 + df_tmp 98,6 MiB), vectors/ (62,6 MiB, 4 splits), runs/ (1,1 GiB), live/ (25,1 MiB).", AMBER);

        setNotes(slide,
                "Sơ đồ trên mô tả toàn bộ 6 giai đoạn từ dữ liệu thô tới Web Demo. "
                        + "Đường nét đứt đỏ ở giữa là ranh giới Zero Tag Leakage: từ Stage 1 đến Stage 4 hoàn toàn không chạm tới Tags.csv; chỉ sau khi K-Means kết thúc ở Stage 5, "
                        + "TagJoinEvalJob mới nối Reduce-side để hậu kiểm. "
                        + "Ngoài ra, lớp SparseVectorWritable tự thiết kế ghi độ lệch chỉ số bằng VInt xen kẽ trọng số float giúp nén toàn bộ 335.443 vector xuống chỉ 62,62 MiB SequenceFile chia làm 4 InputSplits.");
    }

    // ==================== SLIDE 5: HADOOP INFRA & TESTS ====================

    private static void buildSlide05HadoopInfraAndTests(XMLSlideShow ppt, Path chartsDir) throws IOException {
        XSLFSlide slide = createContentSlide(ppt, 5, "03 · HẠ TẦNG & KIỂM THỬ",
                "Triển khai Docker Hadoop 3.3.6 & Kiểm thử 27/27 JUnit 5",
                "Môi trường Pseudo-Distributed 5 container trên Windows (15,9 GB RAM) kèm kiểm thử tự động 9 lớp");

        // Left: HDFS/YARN Diagram
        addCard(slide, 36, 96, 512, 402, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.DIAGRAM_HDFS_YARN), 44, 106, 496, 364);
        addText(slide, 46, 473, 492, 22,
                "Hình 2.1: Cụm Apache Hadoop 3.3.6 (4 container HDFS/YARN) + Container Web Demo Javalin.",
                9.5, false, SLATE_500, TextParagraph.TextAlign.CENTER);

        // Right top: Cluster stats
        addCard(slide, 564, 96, 360, 146, WHITE, BORDER, NAVY, false);
        addText(slide, 580, 108, 330, 24, "Cấu hình tài nguyên & Kết quả cụm thật", 13.5, true, NAVY, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 580, 134, 330, 102, Arrays.asList(
                "NodeManager: 4.096 MB RAM, 4 vCPU; Map/Reduce: -Xmx768m; Client: -Xmx2560m.",
                "HDFS thực tế: 1 Live DataNode, 2,22 GB DFS Used, 1.524 blocks (0 missing/corrupt).",
                "YARN thực tế: 180 / 180 ứng dụng SUCCEEDED (0 FAILED, 0 KILLED, 0 OOM trong log)."
        ), 10.5, SLATE_700);

        // Right bottom: Surefire 9 classes compact table
        addCard(slide, 564, 254, 360, 244, WHITE, BORDER, TEAL, false);
        addText(slide, 580, 264, 330, 22, "Báo cáo Maven Surefire: 9 lớp · 27/27 đạt (0 lỗi)", 12.5, true, TEAL, TextParagraph.TextAlign.LEFT);
        addStyledTable(slide, 578, 290, 334, 196,
                Arrays.asList("Lớp kiểm thử (JUnit 5)", "Số bài", "Lớp kiểm thử (JUnit 5)", "Số bài"),
                Arrays.asList(
                        Arrays.asList("SanityTest", "1", "KMeansDriverTest", "3"),
                        Arrays.asList("PrepareDataToolTest", "5", "MetricsExporterTest", "2"),
                        Arrays.asList("TextPreprocessorTest", "6", "ReportGeneratorTest", "2"),
                        Arrays.asList("WritableTest", "3", "WebDemoAppTest", "3"),
                        Arrays.asList("TfIdfPipelineTest", "2", "Tổng (9 lớp)", "27")
                ),
                new double[]{126, 41, 126, 41}, 9.5, 4, 2,
                new TextParagraph.TextAlign[]{
                        TextParagraph.TextAlign.LEFT, TextParagraph.TextAlign.RIGHT,
                        TextParagraph.TextAlign.LEFT, TextParagraph.TextAlign.RIGHT
                });

        setNotes(slide,
                "Cụm Hadoop 3.3.6 được triển khai qua Docker Compose gồm 4 container HDFS/YARN và 1 container Web Demo. "
                        + "Trước khi chạy cụm thật, toàn bộ mã nguồn vượt qua 27/27 bài kiểm thử trên 9 lớp JUnit 5 gồm cả LocalJobRunner MapReduce và kiểm thử HTTP Javalin. "
                        + "Khi thực thi trên tập đầy đủ 335.535 câu, toàn bộ 180 ứng dụng YARN hoàn tất ở trạng thái SUCCEEDED và log container không ghi nhận lỗi tràn bộ nhớ OOM.");
    }

    // ==================== SLIDE 6: ALGORITHM & K-MEANS++ VARIANT ====================

    private static void buildSlide06AlgorithmAndInit(XMLSlideShow ppt) {
        XSLFSlide slide = createContentSlide(ppt, 6, "04 · CƠ SỞ THUẬT TOÁN",
                "Sublinear TF-IDF L2, Spherical K-Means & Biến thể Khởi tạo",
                "Chuyển hóa khoảng cách Euclid trên mặt cầu đơn vị thành tích vô hướng cosine và đặc thù biến thể CentroidInitTool");

        // Card 1: TF-IDF L2
        addCard(slide, 36, 98, 434, 188, WHITE, BORDER, NAVY, false);
        addText(slide, 54, 110, 400, 24, "1. Biểu diễn Sublinear TF-IDF & Chuẩn hóa L2", 14, true, NAVY, TextParagraph.TextAlign.LEFT);
        addFormulaBox(slide, 50, 140, 406, 56,
                "tf_sub(t,d) = 1 + ln(tf(t,d))  |  idf(t) = ln((N+1)/(df(t)+1))\n"
                        + "w(t,d) = tf_sub · idf(t)  →  v_d = w_d / ‖w_d‖₂  (‖v_d‖₂ = 1)");
        addBullets(slide, 54, 204, 398, 76, Arrays.asList(
                "Tiêu đề Title nhân trọng số ×2 so với 200 token đầu của Body.",
                "Giảm ảnh hưởng từ lặp nhiều lần; loại bỏ chênh lệch độ dài văn bản."
        ), 11, SLATE_700);

        // Card 2: Spherical K-Means
        addCard(slide, 490, 98, 434, 188, WHITE, BORDER, TEAL, false);
        addText(slide, 508, 110, 400, 24, "2. Spherical K-Means trên siêu cầu đơn vị", 14, true, TEAL, TextParagraph.TextAlign.LEFT);
        addFormulaBox(slide, 504, 140, 406, 56,
                "‖x − c_k‖₂² = 2(1 − x · c_k) = 2 · d_cos(x, c_k)\n"
                        + "a(i) = argmax_k (x_i · c_k)  |  c_k^(t) = (∑ x_i) / ‖∑ x_i‖₂");
        addBullets(slide, 508, 204, 398, 76, Arrays.asList(
                "Cực tiểu hóa Cosine Inertia J = ∑(1 − x_i · c_a(i)); dừng khi Δ_max < 10⁻⁴ hoặc 20 vòng.",
                "Cơ chế chống cụm rỗng: giữ lại tâm vòng trước (chuẩn L2) nếu cụm không có điểm."
        ), 11, SLATE_700);

        // Card 3 (Bottom full width): K-Means++ variant nuance
        addCard(slide, 36, 304, 888, 192, AMBER_SOFT, new Color(245, 158, 11), AMBER, false);
        addText(slide, 56, 316, 845, 24, "3. Lưu ý học thuật về Biến thể Khởi tạo K-Means++ trong CentroidInitTool", 14, true, AMBER, TextParagraph.TextAlign.LEFT);
        addFormulaBox(slide, 56, 346, 848, 42,
                "d_cos(x, C) = min_{c ∈ C}(1 − x · c)   |   P(chọn x) = d_cos(x, C)² / ∑_{x' ∈ S} d_cos(x', C)²  (|S| ≤ 10.000 vector)");
        addBullets(slide, 56, 396, 848, 92, Arrays.asList(
                "Khác biệt với K-Means++ kinh điển (Arthur & Vassilvitskii, 2007): trên mặt cầu đơn vị, bình phương khoảng cách Euclid ‖x − c‖₂² = 2·d_cos (tuyến tính theo d_cos), còn CentroidInitTool dùng trọng số d_cos² (tương đương bậc 4 khoảng cách Euclid) trên mẫu tối đa 10.000 vector.",
                "Do đó cận xấp xỉ kỳ vọng O(log K) của K-Means++ Euclid không tự động áp dụng cho biến thể này — đây cũng là cơ sở để đối chiếu thực nghiệm ở Thí nghiệm 3."
        ), 11.2, NAVY_DARK);

        setNotes(slide,
                "Về nền tảng thuật toán, mỗi câu hỏi được biểu diễn bằng Sublinear TF-IDF và chuẩn hóa L2 về mặt cầu đơn vị. "
                        + "Nhờ chuẩn hóa L2, bình phương khoảng cách Euclid bằng đúng 2 lần khoảng cách cosine, nên bước gán cụm của Spherical K-Means rút gọn thành tìm tích vô hướng lớn nhất. "
                        + "Điểm cần lưu ý ở khung màu cam bên dưới: lớp CentroidInitTool cài đặt một biến thể lấy mẫu theo bình phương khoảng cách cosine d_cos² trên mẫu 10.000 vector, "
                        + "nên cận kỳ vọng O(log K) của Arthur & Vassilvitskii không tự động áp dụng — lát nữa Thí nghiệm 3 sẽ đối chiếu trực tiếp với Random Init.");
    }

    // ==================== SLIDE 7: SHUFFLE OPTIMIZATION THEORY ====================

    private static void buildSlide07ShuffleOptimizationTheory(XMLSlideShow ppt,
                                                              MetricsExporter.SummaryData summary,
                                                              Path chartsDir) throws IOException {
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XSLFSlide slide = createContentSlide(ppt, 7, "05 · TRỌNG TÂM KỸ THUẬT BIG DATA",
                "Ba chiến lược tối ưu pha Shuffle trong MapReduce K-Means",
                "Phân biệt vai trò của Standard Combiner và In-Mapper Combining theo số bản ghi Map Output & dung lượng Shuffle");

        // Top diagram
        addCard(slide, 36, 94, 888, 306, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.DIAGRAM_SHUFFLE_MODES), 44, 102, 872, 290);

        // Bottom 3 mode cards
        addBottomTakeawayCard(slide, 36, 410, 286, 90, "1. basic (No-Combiner)",
                "Phát O(N) bản ghi: 335.443 × 20 = 6.708.860 bản ghi ra Map Output & đẩy toàn bộ qua mạng Shuffle.", AMBER);
        addBottomTakeawayCard(slide, 337, 410, 286, 90, "2. combiner (Standard)",
                "Mapper vẫn phát đủ N bản ghi vào bộ đệm spill/merge rồi mới gộp; số bản ghi sau Combine phụ thuộc spill/merge.", NAVY);
        addBottomTakeawayCard(slide, 638, 410, 286, 90, "3. inmapper (In-Mapper Combining)",
                "Tích lũy double[" + kSelected + "][15.000] (~1,72 MiB RAM); chỉ phát ≤ S × K = 4 × 15 × 20 = 1.200 bản ghi ở cleanup(); dung lượng O(S×K×V_nz).", TEAL);

        setNotes(slide,
                "Đây là trọng tâm kỹ thuật Big Data của đồ án: so sánh 3 kiến trúc pha Shuffle. "
                        + "Ở chế độ basic, Mapper phát thẳng từng tài liệu ra ngoài, tạo 6,7 triệu bản ghi. "
                        + "Ở Standard Combiner, dữ liệu Shuffle giảm mạnh nhờ gộp cục bộ, nhưng Mapper vẫn phải tạo và sắp xếp đủ 6,7 triệu bản ghi vào bộ đệm spill. "
                        + "Còn với In-Mapper Combining, mỗi Mapper giữ một mảng tích lũy chỉ khoảng 1,72 MiB trong RAM, không phát bản ghi nào trong map(), "
                        + "và chỉ phát tối đa K bản ghi ở cleanup(), giới hạn chặt tổng số bản ghi không vượt quá S × K × 20 = 1.200 bản ghi.");
    }

    // ==================== SLIDE 8: SHUFFLE BENCHMARK RESULTS ====================

    private static void buildSlide08ShuffleBenchmarkResults(XMLSlideShow ppt,
                                                            MetricsExporter.SummaryData summary,
                                                            MetricsExporter.BenchmarksData benchmarks,
                                                            Path chartsDir) throws IOException {
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XSLFSlide slide = createContentSlide(ppt, 8, "06 · THÍ NGHIỆM TRỌNG TÂM",
                "Thí nghiệm 2 — Đối chiếu Hadoop Counters (K* = " + kSelected + ", 20 vòng)",
                "Cả Combiner và In-Mapper đều giảm 95,07% Shuffle MiB, nhưng chỉ In-Mapper giảm 99,98% số bản ghi Map Output");

        // Top 3 hero KPI cards
        double recRed = 99.98;
        double shufRed = 95.07;
        double timeRed = 7.04;
        String maxDiffStr = "1,01 × 10⁻¹⁴";
        List<List<String>> tblRows = new ArrayList<>();
        if (benchmarks != null && benchmarks.getShuffleComparison() != null && !benchmarks.getShuffleComparison().isEmpty()) {
            MetricsExporter.ShuffleBenchmarkEntry bE = null;
            MetricsExporter.ShuffleBenchmarkEntry iE = null;
            double maxD = 0.0;
            for (MetricsExporter.ShuffleBenchmarkEntry e : benchmarks.getShuffleComparison()) {
                if ("basic".equalsIgnoreCase(e.getMode())) bE = e;
                if ("inmapper".equalsIgnoreCase(e.getMode())) iE = e;
                maxD = Math.max(maxD, Math.abs(e.getMaxCentroidCosineDiff()));
                tblRows.add(Arrays.asList(
                        e.getMode(),
                        fmtInt(e.getTotalMapOutputRecords()),
                        fmtDec(e.getTotalMapOutputBytes() / (1024.0 * 1024.0), 2),
                        fmtDec(e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0), 2),
                        fmtDec(e.getTotalDurationMs() / 1000.0, 1) + "s"
                ));
            }
            if (bE != null && iE != null) {
                recRed = 100.0 * (1.0 - (double) iE.getTotalMapOutputRecords() / Math.max(1L, bE.getTotalMapOutputRecords()));
                shufRed = 100.0 * (1.0 - (double) iE.getTotalReduceShuffleBytes() / Math.max(1L, bE.getTotalReduceShuffleBytes()));
                timeRed = 100.0 * (double) (bE.getTotalDurationMs() - iE.getTotalDurationMs()) / Math.max(1L, bE.getTotalDurationMs());
            }
            maxDiffStr = String.format(Locale.ROOT, "%.2e", maxD).replace('.', ',');
        }

        addKpiBannerCard(slide, 36, 94, 212, 66, "-" + fmtDec(recRed, 2) + "%", "Map Output Records (6,71M → 1.200)", TEAL, TEAL_SOFT);
        addKpiBannerCard(slide, 260, 94, 212, 66, "-" + fmtDec(shufRed, 2) + "%", "Reduce Shuffle (1.225,7 → 60,4 MiB)", NAVY, BLUE_SOFT);
        addKpiBannerCard(slide, 484, 94, 212, 66, "-" + fmtDec(timeRed, 2) + "%", "Thời gian 1 máy (420,0 → 390,4s)", AMBER, AMBER_SOFT);
        addKpiBannerCard(slide, 708, 94, 216, 66, "≤ 1,01×10⁻¹⁴", "Sai khác cosine lớn nhất tâm cuối", NAVY_DARK, ROW_ALT);

        // Left: Chart
        addCard(slide, 36, 172, 486, 326, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.CHART_SHUFFLE_COUNTERS), 44, 180, 470, 310);

        // Right: Table + concise analysis
        addCard(slide, 536, 172, 388, 326, WHITE, BORDER, NAVY, false);
        addText(slide, 552, 184, 356, 22, "Bảng 4.4: Bộ đếm Hadoop Counters (20 vòng)", 12.5, true, NAVY, TextParagraph.TextAlign.LEFT);
        if (!tblRows.isEmpty()) {
            addStyledTable(slide, 550, 212, 360, 128,
                    Arrays.asList("Chế độ", "Map Recs", "Map MiB", "Shuffle MiB", "T.gian"),
                    tblRows,
                    new double[]{66, 82, 70, 80, 62}, 9.5, 2);
        }
        addBullets(slide, 552, 350, 356, 138, Arrays.asList(
                "Lý do cần đo cả hai bộ đếm: combiner và inmapper có cùng Shuffle 60,38 MiB, nhưng Map Output của combiner vẫn là 6.708.860 bản ghi (1.207,43 MiB).",
                "Thời gian trung bình 390,4 / 20 ≈ 19,5 giây/vòng trên cụm Docker 1 máy; cần đo lặp lại trên cụm nhiều máy để đánh giá speedup mạng.",
                "Sai khác tâm cuối giữa 3 chế độ xấp xỉ " + maxDiffStr + "."
        ), 10.2, SLATE_700);

        setNotes(slide,
                "Slide 8 là kết quả định lượng rõ nhất của đồ án. Qua 20 vòng lặp tại K = 15, cả Combiner và In-Mapper đều giảm 95,07% dung lượng Shuffle từ 1.225,72 MiB xuống 60,38 MiB. "
                        + "Tuy nhiên, nhìn sang cột Map Output Records: Combiner vẫn buộc Mapper phát ra đủ 6.708.860 bản ghi, trong khi In-Mapper Combining chỉ phát đúng 1.200 bản ghi — giảm 99,98%. "
                        + "Ngay trên một máy Docker, thời gian chạy giảm từ 420 giây xuống 390,4 giây (tương đương 7,04%), trong khi sai khác cosine giữa các tâm cuối chỉ cỡ 10 mũ trừ 14.");
    }

    // ==================== SLIDE 9: K-SWEEP RESULTS ====================

    private static void buildSlide09KSweepResults(XMLSlideShow ppt,
                                                  MetricsExporter.SummaryData summary,
                                                  MetricsExporter.KSweepData kSweep,
                                                  Path chartsDir) throws IOException {
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XSLFSlide slide = createContentSlide(ppt, 9, "07 · THÍ NGHIỆM 1",
                "Khảo sát số cụm K ∈ {8, 10, 12, 15} trên 335.443 vector",
                "Đánh giá đồng thời 3 chỉ số nội bộ (không nhãn) và 4 chỉ số hậu kiểm ngoài (Single-Label Proxy: 161.313 câu)");

        // Left: K-sweep chart
        addCard(slide, 36, 96, 480, 402, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.CHART_K_SWEEP), 44, 106, 464, 362);
        addText(slide, 46, 472, 460, 22,
                "Hình 4.1: Cosine Inertia giảm đều và Silhouette đạt đỉnh tại K = " + kSelected + ".",
                9.5, false, SLATE_500, TextParagraph.TextAlign.CENTER);

        // Right: Table + honest interpretation
        addCard(slide, 530, 96, 394, 402, WHITE, BORDER, NAVY, false);
        addText(slide, 546, 108, 364, 22, "Bảng 4.3: Tổng hợp chỉ số khảo sát K (20 vòng)", 12.5, true, NAVY, TextParagraph.TextAlign.LEFT);

        List<List<String>> rows = new ArrayList<>();
        int highlightRow = -1;
        if (kSweep != null && kSweep.getCandidates() != null) {
            int idx = 0;
            for (MetricsExporter.KSweepCandidate c : kSweep.getCandidates()) {
                if (c.getK() == kSelected) highlightRow = idx;
                rows.add(Arrays.asList(
                        c.getK() == kSelected ? (c.getK() + " ★") : Integer.toString(c.getK()),
                        fmtDec(c.getCosineInertia(), 0),
                        fmtDec(c.getSilhouette(), 4),
                        fmtDec(c.getDaviesBouldin(), 2),
                        fmtDec(c.getPurity(), 4),
                        fmtDec(c.getNmi(), 4)
                ));
                idx++;
            }
        }
        if (!rows.isEmpty()) {
            addStyledTable(slide, 544, 136, 366, 148,
                    Arrays.asList("K", "Inertia ↓", "Sil. ↑", "DBI ↓", "Purity ↑", "NMI/V ↑"),
                    rows,
                    new double[]{44, 72, 62, 54, 66, 68}, 9.5, highlightRow);
        }

        addBullets(slide, 546, 296, 364, 192, Arrays.asList(
                "Lựa chọn K = " + kSelected + ": đạt Silhouette cao nhất (0,0074) và Davies–Bouldin thấp nhất (3,2766) trong 4 mức khảo sát.",
                "NMI và V-Measure trùng nhau (0,2502) do chuẩn hóa NMI theo trung bình cộng entropy.",
                "Vai trò Tags.csv: ksweep_summary.md đề xuất K thuần theo Silhouette; chỉ số ngoài báo cáo hậu kiểm (không tham gia huấn luyện).",
                "Giới hạn: Silhouette gần 0 cho thấy cụm còn chồng lấn theo cosine và cả 4 cấu hình dừng ở giới hạn 20 vòng; cần khảo sát thêm K > 15."
        ), 10.5, SLATE_700);

        setNotes(slide,
                "Ở Thí nghiệm 1, hệ thống khảo sát 4 mức K là 8, 10, 12 và 15. "
                        + "K = 15 đạt Silhouette cao nhất (0,0074) và Davies–Bouldin thấp nhất (3,2766), đồng thời Purity đạt 0,3997 và NMI = V-Measure = 0,2502 trên tập 161.313 câu Proxy. "
                        + "Tuy nhiên em cũng nhận xét khách quan rằng Silhouette vẫn gần 0 do các cụm văn bản 15.000 chiều còn chồng lấn, và cả 4 mức đều dừng ở giới hạn 20 vòng. "
                        + "Vì vậy K = 15 được chọn trong phạm vi khảo sát này để chạy tiếp Thí nghiệm 2, 3 và 4.");
    }

    // ==================== SLIDE 10: INIT COMPARISON ====================

    private static void buildSlide10InitComparison(XMLSlideShow ppt,
                                                   MetricsExporter.SummaryData summary,
                                                   MetricsExporter.BenchmarksData benchmarks,
                                                   Path chartsDir) throws IOException {
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XSLFSlide slide = createContentSlide(ppt, 10, "08 · THÍ NGHIỆM 3",
                "So sánh khởi tạo: Random Init vs Biến thể K-Means++",
                "K* = " + kSelected + ", chế độ inmapper, seed = 2026, 20 vòng lặp — Phân tích khách quan kết quả trên một hạt giống");

        // Left: Convergence chart
        addCard(slide, 36, 96, 490, 402, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.CHART_INIT_CONVERGENCE), 44, 106, 474, 362);
        addText(slide, 46, 472, 470, 22,
                "Hình 4.3: Tổng khoảng cách cosine đầu vòng (bộ đếm SSE_SCALED) qua 20 vòng lặp.",
                9.5, false, SLATE_500, TextParagraph.TextAlign.CENTER);

        // Right: Comparison table + objective notes
        addCard(slide, 540, 96, 384, 402, WHITE, BORDER, AMBER, false);
        addText(slide, 556, 108, 354, 22, "Bảng 4.5: Tổng hợp kết quả sau 20 vòng", 12.5, true, NAVY_DARK, TextParagraph.TextAlign.LEFT);

        List<List<String>> rows = new ArrayList<>();
        if (benchmarks != null && benchmarks.getInitComparison() != null) {
            for (MetricsExporter.InitBenchmarkEntry e : benchmarks.getInitComparison()) {
                double lastShift = (e.getSseHistory() != null && !e.getSseHistory().isEmpty())
                        ? e.getSseHistory().get(e.getSseHistory().size() - 1).getMaxShift() : 0.0;
                rows.add(Arrays.asList(
                        "kmeans++".equalsIgnoreCase(e.getInitMethod()) ? "Biến thể K++" : "Random Init",
                        fmtDec(e.getFinalInertia(), 2),
                        String.format(Locale.ROOT, "%.2e", lastShift).replace('.', ','),
                        fmtDec(e.getPurity(), 4),
                        fmtDec(e.getNmi(), 4)
                ));
            }
        }
        if (!rows.isEmpty()) {
            addStyledTable(slide, 554, 136, 356, 104,
                    Arrays.asList("Phương pháp", "Inertia ↓", "MaxShift", "Purity ↑", "NMI ↑"),
                    rows,
                    new double[]{88, 76, 68, 62, 62}, 9.5, 0);
        }

        addBullets(slide, 556, 252, 354, 236, Arrays.asList(
                "Tại seed = 2026: Random Init đạt Cosine Inertia thấp hơn 475,70 đơn vị và Purity cao hơn 2,20 đpt so với biến thể K-Means++.",
                "Ghi chú hai số đo: SSE_SCALED vòng 20 (285.487,76) tính theo tâm đầu vòng; Cosine Inertia (285.461,63) tính lại theo tâm cuối.",
                "Giới hạn: Một seed chưa đủ kết luận độ ổn định; biến thể d_cos² trên mẫu 10.000 vector cần phân tích tâm đầu & chạy đa seed.",
                "Giữ biến thể K-Means++ cho phân tích 15 cụm & Web Demo để đồng nhất cấu hình với K-Sweep và Shuffle."
        ), 10.5, SLATE_700);

        setNotes(slide,
                "Thí nghiệm 3 cho thấy một kết quả rất đáng chú ý: với seed = 2026, Random Init đạt Cosine Inertia thấp hơn 475,70 đơn vị và Purity cao hơn 2,20 điểm phần trăm so với biến thể K-Means++. "
                        + "Báo cáo trình bày thẳng kết quả này thay vì kết luận thiên lệch: một lần chạy chưa đủ để khẳng định thuật toán nào ổn định hơn, "
                        + "và biến thể lấy mẫu theo d_cos² trên 10.000 vector có thể ưu tiên chọn điểm xa trung tâm. "
                        + "Nghiên cứu vẫn giữ biến thể K-Means++ cho phần phân tích 15 cụm và Web Demo để đồng nhất cấu hình với Thí nghiệm 1 và Thí nghiệm 2.");
    }

    // ==================== SLIDE 11: 15 CLUSTERS & HEATMAP ====================

    private static void buildSlide11ClusterProfilesAndHeatmap(XMLSlideShow ppt,
                                                              MetricsExporter.SummaryData summary,
                                                              MetricsExporter.ClustersData clusters,
                                                              Path chartsDir) throws IOException {
        int kSelected = summary != null ? summary.getKSelected() : 15;

        XSLFSlide slide = createContentSlide(ppt, 11, "09 · THÍ NGHIỆM 4",
                "Hồ sơ " + kSelected + " cụm chủ đề & Ma trận Heatmap hậu kiểm Tags",
                "Đánh giá định tính theo từ khóa TF-IDF và phân bố 12 thẻ phổ biến nhất (Zero Tag Leakage)");

        // Two charts side by side
        addCard(slide, 36, 94, 424, 294, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.CHART_CLUSTER_SIZES), 42, 100, 412, 262);
        addText(slide, 42, 365, 412, 20, "Hình 4.4: Phân bố kích thước 15 cụm (C0 lớn nhất 17,03%, C4 nhỏ nhất 1,49%).",
                9.2, false, SLATE_500, TextParagraph.TextAlign.CENTER);

        addCard(slide, 474, 94, 450, 294, WHITE, BORDER, null, false);
        embedPictureFit(ppt, slide, chartsDir.resolve(ChartExporter.CHART_HEATMAP), 480, 100, 438, 262);
        addText(slide, 480, 365, 438, 20, "Hình 4.5: Heatmap Cụm × Top-12 Tags (chuẩn hóa theo hàng lượt gắn thẻ Top-12).",
                9.2, false, SLATE_500, TextParagraph.TextAlign.CENTER);

        // Bottom 3 insight cards
        addBottomTakeawayCard(slide, 36, 398, 286, 102, "Phân biệt 2 tỷ lệ (Ví dụ C9 Java)",
                "Thẻ java chiếm 11.604/14.279 = 81,3% lượt gắn thẻ Top-12 của C9, tương ứng 11.604/18.582 = 62,4% số câu hỏi trong C9.", NAVY);
        addBottomTakeawayCard(slide, 337, 398, 286, 102, "Nhóm miền kỹ thuật tách rõ",
                "C6 Di động (android 13.067 + ios 3.972), C7 Frontend (jquery/css/html), C12 SQL (mysql/sql), C8 (pandas/r/excel), C0 có token cpp_lang.", TEAL);
        addBottomTakeawayCard(slide, 638, 398, 286, 102, "Heatmap 12 cột vs Tập đơn nhãn",
                "Câu 30277770 (javascript + python) vào 2 cột Heatmap và loại khỏi Proxy; câu 27137960 (5 thẻ, chỉ c++ ∈ Top-12) giữ lại nhãn c++.", AMBER);

        setNotes(slide,
                "Sau khi gán cụm cho 335.443 câu hỏi và nối hậu kiểm với Tags.csv, Hình 4.4 và 4.5 thể hiện rõ các miền công nghệ lớn như Java Enterprise (C9), Di động Android/iOS (C6), Frontend (C7), SQL (C12) và Dữ liệu bảng Pandas/R/Excel (C8). "
                        + "Em cũng tách bạch rõ hai tỷ lệ trên C9: 81,3% là tỷ lệ lượt gắn thẻ java trong nhóm Top-12, còn 62,4% là tỷ lệ câu hỏi của C9 có thẻ java. "
                        + "Đồng thời minh họa rõ cách lọc giữa Heatmap 12 cột và tập đơn nhãn Single-Label Proxy qua hai câu hỏi thực tế 30277770 và 27137960.");
    }

    // ==================== SLIDE 12: LIVE UI & DEMO ====================

    private static void buildSlide12LiveOperationsAndDemo(XMLSlideShow ppt, Path screenshotsDir) throws IOException {
        XSLFSlide slide = createContentSlide(ppt, 12, "10 · MINH CHỨNG & DEMO",
                "Vận hành cụm Hadoop 3.3.6 & Ứng dụng Web Demo Javalin",
                "Minh chứng thực tế HDFS NameNode, YARN 180 Apps và Live Predictor phân loại câu hỏi Spring Boot mới");

        // Top-left: NameNode
        addCard(slide, 36, 94, 286, 196, WHITE, BORDER, NAVY, false);
        embedPictureFit(ppt, slide, resolveScreenshot(screenshotsDir, "01_namenode_hdfs_ui.png"), 44, 102, 270, 162);
        addText(slide, 42, 269, 274, 18, "HDFS NameNode (:9870) — Nhánh /duckmeans/", 9, true, SLATE_700, TextParagraph.TextAlign.CENTER);

        // Bottom-left: YARN
        addCard(slide, 36, 300, 286, 198, WHITE, BORDER, TEAL, false);
        embedPictureFit(ppt, slide, resolveScreenshot(screenshotsDir, "02_yarn_resourcemanager_ui.png"), 44, 308, 270, 164);
        addText(slide, 42, 477, 274, 18, "YARN ResourceManager (:18088) — 180/180 hoàn tất", 9, true, SLATE_700, TextParagraph.TextAlign.CENTER);

        // Right large: Web Demo Live Predictor
        addCard(slide, 336, 94, 588, 316, WHITE, BORDER, NAVY, false);
        embedPictureFit(ppt, slide, resolveScreenshot(screenshotsDir, "04_webdemo_predictor.png"), 346, 104, 568, 280);
        addText(slide, 344, 389, 572, 18,
                "Web Demo MR-KMeans (:18080) — Live Predictor: Spring Boot @Autowired → C9 Java Enterprise (Cosine = 0,2114)",
                9.5, true, NAVY, TextParagraph.TextAlign.CENTER);

        // Bottom-right: Live Demo 5k strip
        addCard(slide, 336, 420, 588, 78, TEAL_SOFT, TEAL, TEAL, true);
        addText(slide, 356, 428, 552, 22, "Kịch bản Demo trực tiếp trên lớp (scripts/run_live_demo.ps1)", 12, true, TEAL, TextParagraph.TextAlign.LEFT);
        addText(slide, 356, 452, 552, 40,
                "Cấu hình rút gọn: 5.000 câu (4.999 vector), K = 10, 8.000 đặc trưng, 8 vòng (inmapper) · Hoàn tất 341,4s trên HDFS /duckmeans/live/ · Web Demo Javalin: http://localhost:18080 (trả Top-3 cụm, từ khóa khớp & 3 câu đại diện của cụm).",
                10, false, NAVY_DARK, TextParagraph.TextAlign.LEFT);

        setNotes(slide,
                "Slide 12 tổng hợp minh chứng chạy thật trên cụm Docker Hadoop 3.3.6 và giao diện Web Demo Javalin tại localhost:18080. "
                        + "Bên trái là HDFS NameNode quản lý nhánh /duckmeans/ và YARN ResourceManager ghi nhận 180/180 ứng dụng hoàn tất. "
                        + "Bên phải là Tab Dự đoán trực tiếp trên Web Demo: khi nhập câu hỏi về Spring Boot @Autowired, hệ thống dùng chung TextPreprocessor để vector hóa TF-IDF L2 và phân vào đúng Cụm 9 (Hệ sinh thái Java Enterprise, Cosine 0,2114) kèm Top-3 cụm gần nhất, từ khóa kích hoạt và 3 câu hỏi đại diện của cụm.");
    }

    // ==================== SLIDE 13: CONCLUSION & FUTURE ====================

    private static void buildSlide13ConclusionAndFuture(XMLSlideShow ppt,
                                                        MetricsExporter.SummaryData summary,
                                                        MetricsExporter.BenchmarksData benchmarks) {
        XSLFSlide slide = createContentSlide(ppt, 13, "11 · TỔNG KẾT",
                "Kết luận, Hạn chế & Hướng phát triển",
                "Tổng kết khách quan kết quả đạt được và định hướng mở rộng hệ thống phân cụm dữ liệu lớn");

        // 3 balanced columns
        addCard(slide, 36, 98, 286, 334, WHITE, BORDER, TEAL, false);
        addText(slide, 54, 114, 250, 26, "1. Kết quả đạt được", 14.5, true, TEAL, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 54, 148, 250, 270, Arrays.asList(
                "Cài đặt hoàn chỉnh MR-KMeans bằng Hadoop MapReduce thuần Java 8 (27/27 tests trên 9 lớp JUnit 5).",
                "Thực nghiệm toàn bộ 335.535 câu hỏi (335.443 vector), 180/180 YARN SUCCEEDED, 0 lỗi OOM.",
                "In-Mapper Combining giảm 99,98% Map Out Recs, 95,07% Shuffle MiB và 7,04% thời gian; sai khác tâm ≤ 1,01×10⁻¹⁴.",
                "Hoàn thiện Web Demo Javalin 5,68 MiB (Chart.js offline) & Live Predictor."
        ), 11, SLATE_700);

        addCard(slide, 337, 98, 286, 334, WHITE, BORDER, AMBER, false);
        addText(slide, 355, 114, 250, 26, "2. Hạn chế còn tồn tại", 14.5, true, AMBER, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 355, 148, 250, 270, Arrays.asList(
                "Silhouette gần 0 (0,0074) cho thấy cụm còn chồng lấn; K-Means gán cứng chưa biểu diễn trọn bản chất đa nhãn.",
                "Mới chạy 1 hạt giống (seed = 2026) và dừng ở giới hạn 20 vòng trước ngưỡng tol = 10⁻⁴.",
                "Môi trường Docker 1 máy chưa đo được tăng tốc ngang theo số nút vật lý hay tách riêng I/O đĩa / JVM.",
                "Mô hình túi từ TF-IDF chưa nắm bắt sâu quan hệ đồng nghĩa ngữ cảnh."
        ), 11, SLATE_700);

        addCard(slide, 638, 98, 286, 334, WHITE, BORDER, NAVY, false);
        addText(slide, 656, 114, 250, 26, "3. Hướng phát triển", 14.5, true, NAVY, TextParagraph.TextAlign.LEFT);
        addBullets(slide, 656, 148, 250, 270, Arrays.asList(
                "Triển khai cụm Hadoop nhiều máy chủ vật lý và mở rộng lên toàn bộ 1,26 triệu câu hỏi để đo Speedup.",
                "Đánh giá đa hạt giống, so sánh trọng số d_cos với d_cos², thử K-Means|| và K > 15.",
                "Thử nghiệm phân cụm mềm / mô hình chủ đề (LDA, Fuzzy C-Means) phù hợp dữ liệu đa nhãn.",
                "Kết hợp vector nhúng ngữ nghĩa (CodeBERT / Sentence Embeddings) và gợi ý tự động Top-5 thẻ."
        ), 11, SLATE_700);

        // Closing Thank You / Q&A Banner
        addRect(slide, 36, 446, 888, 54, NAVY_DARK, null, 0);
        addText(slide, 56, 456, 560, 34,
                "Cảm ơn Thầy/Cô và các bạn đã lắng nghe!  —  Mời đặt câu hỏi (Q&A)",
                15, true, WHITE, TextParagraph.TextAlign.LEFT);
        addText(slide, 626, 460, 280, 26,
                "Web Demo: http://localhost:18080",
                12, true, new Color(147, 197, 253), TextParagraph.TextAlign.RIGHT);

        setNotes(slide,
                "Tóm lại, đồ án đã hoàn thiện trọn vẹn đường ống Hadoop MapReduce thuần Java trên 335.535 câu hỏi, "
                        + "chứng minh định lượng hiệu quả giảm 99,98% bản ghi Map Output và 95,07% dung lượng Shuffle của In-Mapper Combining, "
                        + "cùng Web Demo Javalin chạy trực tiếp. Em cũng đã nhìn nhận rõ 4 hạn chế hiện tại và 4 hướng phát triển tiếp theo. "
                        + "Em xin cảm ơn cô và các bạn đã lắng nghe; sau đây em xin phép chuyển sang trình diễn trực tiếp Web Demo và trả lời câu hỏi ạ.");
    }

    // ==================== SLIDE & SHAPE HELPERS ====================

    private static XSLFSlide createContentSlide(XMLSlideShow ppt,
                                                int slideNumber,
                                                String sectionBadge,
                                                String title,
                                                String subtitle) {
        XSLFSlide slide = ppt.createSlide();
        setSlideBackground(slide, BG_LIGHT);

        // Top navy bar
        addRect(slide, 0, 0, SLIDE_W, 5, NAVY, null, 0);

        // Header white strip
        addRect(slide, 0, 5, SLIDE_W, 78, WHITE, BORDER, 0.75);

        // Section badge
        addPillBadge(slide, 36, 14, 210, 20, sectionBadge, BLUE_SOFT, NAVY);

        // Title & Subtitle
        addText(slide, 36, 35, 840, 28, title, 19, true, NAVY_DARK, TextParagraph.TextAlign.LEFT);
        addText(slide, 36, 61, 888, 18, subtitle, 10.2, false, SLATE_500, TextParagraph.TextAlign.LEFT);

        // Footer
        addRect(slide, 36, 512, 888, 0.75, BORDER, null, 0);
        addText(slide, 36, 516, 650, 18,
                "ĐH Thủy Lợi · Đồ án Big Data · MR-KMeans (Hadoop 3.3.6 MapReduce Java 8) · Nguyễn Quang Đức (2351160512)",
                8.8, false, SLATE_500, TextParagraph.TextAlign.LEFT);
        addText(slide, 820, 516, 104, 18,
                slideNumber + " / " + TOTAL_SLIDES,
                9.5, true, NAVY, TextParagraph.TextAlign.RIGHT);

        return slide;
    }

    private static void setSlideBackground(XSLFSlide slide, Color color) {
        slide.getBackground().setFillColor(color);
    }

    private static void addRect(XSLFSlide slide, double x, double y, double w, double h,
                                Color fill, Color line, double lineWidth) {
        XSLFAutoShape rect = slide.createAutoShape();
        rect.setShapeType(ShapeType.RECT);
        rect.setAnchor(new Rectangle2D.Double(x, y, w, h));
        if (fill != null) {
            rect.setFillColor(fill);
        }
        if (line != null && lineWidth > 0) {
            rect.setLineColor(line);
            rect.setLineWidth(lineWidth);
        } else {
            rect.setLineColor(null);
        }
    }

    private static void addCard(XSLFSlide slide, double x, double y, double w, double h,
                                Color fill, Color border, Color accentColor, boolean leftBar) {
        XSLFAutoShape card = slide.createAutoShape();
        card.setShapeType(ShapeType.RECT);
        card.setAnchor(new Rectangle2D.Double(x, y, w, h));
        card.setFillColor(fill);
        if (border != null) {
            card.setLineColor(border);
            card.setLineWidth(0.9);
        } else {
            card.setLineColor(null);
        }
        if (accentColor != null) {
            if (leftBar) {
                addRect(slide, x, y, 4.5, h, accentColor, null, 0);
            } else {
                addRect(slide, x, y, w, 3.5, accentColor, null, 0);
            }
        }
    }

    private static void addPillBadge(XSLFSlide slide, double x, double y, double w, double h,
                                     String text, Color bg, Color fg) {
        XSLFAutoShape pill = slide.createAutoShape();
        pill.setShapeType(ShapeType.ROUND_RECT);
        pill.setAnchor(new Rectangle2D.Double(x, y, w, h));
        pill.setFillColor(bg);
        pill.setLineColor(null);
        pill.setVerticalAlignment(VerticalAlignment.MIDDLE);
        pill.setInsets(new org.apache.poi.sl.usermodel.Insets2D(2, 8, 2, 8));
        pill.clearText();
        XSLFTextParagraph p = pill.addNewTextParagraph();
        p.setTextAlign(TextParagraph.TextAlign.LEFT);
        XSLFTextRun r = p.addNewTextRun();
        r.setText(text);
        r.setFontFamily(FONT_UI);
        r.setFontSize(9.2);
        r.setBold(true);
        r.setFontColor(fg);
    }

    private static void addCoverMetricPill(XSLFSlide slide, double x, double y, double w, double h,
                                           String bigVal, String caption) {
        XSLFAutoShape box = slide.createAutoShape();
        box.setShapeType(ShapeType.ROUND_RECT);
        box.setAnchor(new Rectangle2D.Double(x, y, w, h));
        box.setFillColor(new Color(30, 41, 59));
        box.setLineColor(new Color(51, 65, 85));
        box.setLineWidth(0.75);
        box.clearText();
        box.setInsets(new org.apache.poi.sl.usermodel.Insets2D(4, 12, 4, 10));

        XSLFTextParagraph p1 = box.addNewTextParagraph();
        XSLFTextRun r1 = p1.addNewTextRun();
        r1.setText(bigVal);
        r1.setFontFamily(FONT_UI);
        r1.setFontSize(13.5);
        r1.setBold(true);
        r1.setFontColor(new Color(94, 234, 212));

        XSLFTextParagraph p2 = box.addNewTextParagraph();
        XSLFTextRun r2 = p2.addNewTextRun();
        r2.setText(caption);
        r2.setFontFamily(FONT_UI);
        r2.setFontSize(9.0);
        r2.setFontColor(new Color(203, 213, 225));
    }

    private static void addKeyValueLine(XSLFSlide slide, double x, double y, double w, double h,
                                        String key, String value) {
        XSLFTextBox tb = slide.createTextBox();
        tb.setAnchor(new Rectangle2D.Double(x, y, w, h));
        tb.setInsets(new org.apache.poi.sl.usermodel.Insets2D(2, 2, 2, 2));
        tb.clearText();
        XSLFTextParagraph p = tb.addNewTextParagraph();
        XSLFTextRun r1 = p.addNewTextRun();
        r1.setText(key + " ");
        r1.setFontFamily(FONT_UI);
        r1.setFontSize(12.0);
        r1.setBold(true);
        r1.setFontColor(NAVY);

        XSLFTextRun r2 = p.addNewTextRun();
        r2.setText(value);
        r2.setFontFamily(FONT_UI);
        r2.setFontSize(12.0);
        r2.setFontColor(NAVY_DARK);
    }

    private static void addMiniGoalBox(XSLFSlide slide, double x, double y, double w, double h,
                                       String title, String body, Color accent) {
        addCard(slide, x, y, w, h, BG_LIGHT, BORDER, accent, true);
        addText(slide, x + 12, y + 6, w - 20, 20, title, 11.5, true, accent, TextParagraph.TextAlign.LEFT);
        addText(slide, x + 12, y + 26, w - 20, h - 30, body, 10.0, false, SLATE_700, TextParagraph.TextAlign.LEFT);
    }

    private static void addBottomTakeawayCard(XSLFSlide slide, double x, double y, double w, double h,
                                              String title, String body, Color accent) {
        addCard(slide, x, y, w, h, WHITE, BORDER, accent, true);
        addText(slide, x + 12, y + 7, w - 20, 20, title, 11.2, true, accent, TextParagraph.TextAlign.LEFT);
        addText(slide, x + 12, y + 27, w - 20, h - 32, body, 9.6, false, SLATE_700, TextParagraph.TextAlign.LEFT);
    }

    private static void addKpiBannerCard(XSLFSlide slide, double x, double y, double w, double h,
                                         String bigVal, String label, Color accent, Color bg) {
        addCard(slide, x, y, w, h, bg, BORDER, accent, true);
        addText(slide, x + 14, y + 6, w - 20, 32, bigVal, 21, true, accent, TextParagraph.TextAlign.LEFT);
        addText(slide, x + 14, y + 40, w - 20, 20, label, 9.2, false, NAVY_DARK, TextParagraph.TextAlign.LEFT);
    }

    private static void addFormulaBox(XSLFSlide slide, double x, double y, double w, double h, String formula) {
        XSLFAutoShape box = slide.createAutoShape();
        box.setShapeType(ShapeType.RECT);
        box.setAnchor(new Rectangle2D.Double(x, y, w, h));
        box.setFillColor(BLUE_SOFT);
        box.setLineColor(new Color(147, 197, 253));
        box.setLineWidth(0.8);
        box.setVerticalAlignment(VerticalAlignment.MIDDLE);
        box.setInsets(new org.apache.poi.sl.usermodel.Insets2D(4, 8, 4, 8));
        box.clearText();
        for (String line : formula.split("\n", -1)) {
            XSLFTextParagraph p = box.addNewTextParagraph();
            p.setTextAlign(TextParagraph.TextAlign.CENTER);
            p.setSpaceAfter(2.0);
            XSLFTextRun r = p.addNewTextRun();
            r.setText(line);
            r.setFontFamily(FONT_MONO);
            r.setFontSize(9.5);
            r.setBold(true);
            r.setFontColor(NAVY);
        }
    }

    private static void addText(XSLFSlide slide, double x, double y, double w, double h,
                                String text, double fontSize, boolean bold, Color color,
                                TextParagraph.TextAlign align) {
        XSLFTextBox tb = slide.createTextBox();
        tb.setAnchor(new Rectangle2D.Double(x, y, w, h));
        tb.setInsets(new org.apache.poi.sl.usermodel.Insets2D(1, 2, 1, 2));
        tb.clearText();
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            XSLFTextParagraph p = tb.addNewTextParagraph();
            p.setTextAlign(align);
            if (i < lines.length - 1) {
                p.setSpaceAfter(3.0);
            }
            XSLFTextRun r = p.addNewTextRun();
            r.setText(lines[i]);
            r.setFontFamily(FONT_UI);
            r.setFontSize(fontSize);
            r.setBold(bold);
            r.setFontColor(color);
        }
    }

    private static void addBullets(XSLFSlide slide, double x, double y, double w, double h,
                                   List<String> items, double fontSize, Color color) {
        XSLFTextBox tb = slide.createTextBox();
        tb.setAnchor(new Rectangle2D.Double(x, y, w, h));
        tb.setInsets(new org.apache.poi.sl.usermodel.Insets2D(2, 2, 2, 2));
        tb.clearText();
        for (int i = 0; i < items.size(); i++) {
            XSLFTextParagraph p = tb.addNewTextParagraph();
            p.setTextAlign(TextParagraph.TextAlign.LEFT);
            p.setLeftMargin(14.0);
            p.setIndent(-14.0);
            p.setSpaceAfter(5.5);
            p.setLineSpacing(115.0);

            String item = items.get(i);
            XSLFTextRun bullet = p.addNewTextRun();
            bullet.setText("▪  ");
            bullet.setFontFamily(FONT_UI);
            bullet.setFontSize(fontSize);
            bullet.setBold(true);
            bullet.setFontColor(NAVY);

            int colonIdx = item.indexOf(':');
            if (colonIdx > 0 && colonIdx <= 42) {
                XSLFTextRun head = p.addNewTextRun();
                head.setText(item.substring(0, colonIdx + 1));
                head.setFontFamily(FONT_UI);
                head.setFontSize(fontSize);
                head.setBold(true);
                head.setFontColor(NAVY_DARK);

                XSLFTextRun tail = p.addNewTextRun();
                tail.setText(item.substring(colonIdx + 1));
                tail.setFontFamily(FONT_UI);
                tail.setFontSize(fontSize);
                tail.setFontColor(color);
            } else {
                XSLFTextRun run = p.addNewTextRun();
                run.setText(item);
                run.setFontFamily(FONT_UI);
                run.setFontSize(fontSize);
                run.setFontColor(color);
            }
        }
    }

    private static XSLFTable addStyledTable(XSLFSlide slide, double x, double y, double w, double h,
                                            List<String> headers, List<List<String>> rows,
                                            double[] colWidths, double fontSize, int highlightRowIdx) {
        return addStyledTable(slide, x, y, w, h, headers, rows, colWidths, fontSize, highlightRowIdx, 0, null);
    }

    private static XSLFTable addStyledTable(XSLFSlide slide, double x, double y, double w, double h,
                                            List<String> headers, List<List<String>> rows,
                                            double[] colWidths, double fontSize, int highlightRowIdx,
                                            int highlightFromCol, TextParagraph.TextAlign[] colAligns) {
        XSLFTable table = slide.createTable();

        XSLFTableRow headerRow = table.addRow();
        headerRow.setHeight(24.0);
        for (int c = 0; c < headers.size(); c++) {
            XSLFTableCell cell = headerRow.addCell();
            styleTableCell(cell, NAVY, WHITE, headers.get(c), fontSize, true, TextParagraph.TextAlign.CENTER);
        }

        double rowH = Math.max(20.0, (h - 24.0) / Math.max(1, rows.size()));
        for (int r = 0; r < rows.size(); r++) {
            XSLFTableRow row = table.addRow();
            row.setHeight(rowH);
            Color baseBg = (r % 2 == 1 ? ROW_ALT : WHITE);
            List<String> rowVals = rows.get(r);
            for (int c = 0; c < headers.size(); c++) {
                XSLFTableCell cell = row.addCell();
                boolean hl = (r == highlightRowIdx && c >= highlightFromCol);
                Color bg = hl ? TEAL_SOFT : baseBg;
                Color fg = hl ? TEAL : NAVY_DARK;
                String val = c < rowVals.size() ? rowVals.get(c) : "";
                TextParagraph.TextAlign align = (colAligns != null && c < colAligns.length)
                        ? colAligns[c]
                        : ((c == 0) ? TextParagraph.TextAlign.LEFT : TextParagraph.TextAlign.RIGHT);
                styleTableCell(cell, bg, fg, val, fontSize, hl || c == 0, align);
            }
        }

        for (int c = 0; c < colWidths.length; c++) {
            table.setColumnWidth(c, colWidths[c]);
        }
        table.setAnchor(new Rectangle2D.Double(x, y, w, h));
        return table;
    }

    private static void styleTableCell(XSLFTableCell cell, Color fill, Color textColor,
                                       String text, double fontSize, boolean bold,
                                       TextParagraph.TextAlign align) {
        cell.setFillColor(fill);
        cell.setVerticalAlignment(VerticalAlignment.MIDDLE);
        cell.setInsets(new org.apache.poi.sl.usermodel.Insets2D(2, 5, 2, 5));
        for (TableCell.BorderEdge edge : TableCell.BorderEdge.values()) {
            cell.setBorderColor(edge, BORDER);
            cell.setBorderWidth(edge, 0.75);
        }
        XSLFTextRun r = cell.setText(text == null ? "" : text);
        if (!cell.getTextParagraphs().isEmpty()) {
            cell.getTextParagraphs().get(0).setTextAlign(align);
        }
        r.setFontFamily(FONT_UI);
        r.setFontSize(fontSize);
        r.setBold(bold);
        r.setFontColor(textColor);
    }

    private static void embedPictureFit(XMLSlideShow ppt, XSLFSlide slide, Path imgPath,
                                        double boxX, double boxY, double boxW, double boxH) throws IOException {
        if (imgPath == null || !Files.isRegularFile(imgPath)) {
            return;
        }
        BufferedImage bi = ImageIO.read(imgPath.toFile());
        if (bi == null || bi.getWidth() <= 0 || bi.getHeight() <= 0) {
            return;
        }
        double imgRatio = (double) bi.getWidth() / bi.getHeight();
        double boxRatio = boxW / boxH;
        double drawW;
        double drawH;
        if (imgRatio > boxRatio) {
            drawW = boxW;
            drawH = boxW / imgRatio;
        } else {
            drawH = boxH;
            drawW = boxH * imgRatio;
        }
        double drawX = boxX + (boxW - drawW) / 2.0;
        double drawY = boxY + (boxH - drawH) / 2.0;

        byte[] bytes = Files.readAllBytes(imgPath);
        XSLFPictureData picData = ppt.addPicture(bytes, PictureData.PictureType.PNG);
        XSLFPictureShape pic = slide.createPicture(picData);
        pic.setAnchor(new Rectangle2D.Double(drawX, drawY, drawW, drawH));
    }

    private static Path resolveScreenshot(Path screenshotsDir, String fileName) {
        if (screenshotsDir == null) {
            return null;
        }
        Path candidate = screenshotsDir.resolve(fileName);
        return Files.isRegularFile(candidate) ? candidate : null;
    }

    private static void setNotes(XSLFSlide slide, String notesText) {
        XMLSlideShow ppt = slide.getSlideShow();
        XSLFNotes notesSlide = ppt.getNotesSlide(slide);
        for (XSLFTextShape ph : notesSlide.getPlaceholders()) {
            if (ph.getTextType() == Placeholder.BODY) {
                ph.clearText();
                XSLFTextParagraph p = ph.addNewTextParagraph();
                XSLFTextRun r = p.addNewTextRun();
                r.setText(notesText);
                r.setFontFamily(FONT_UI);
                r.setFontSize(12.0);
                break;
            }
        }
    }

    private static <T> T readJsonOptional(Path file, Class<T> clazz) throws IOException {
        if (file == null || !Files.isRegularFile(file)) {
            return null;
        }
        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return GSON.fromJson(json, clazz);
    }
}
