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
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTHpsMeasure;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTJcTable;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTShd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSimpleField;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblCellMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTrPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STJcTable;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STShd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STVerticalJc;

import javax.imageio.ImageIO;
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
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Generates the complete 5-chapter academic Word report
 * ({@code docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx}) using Apache POI.
 *
 * <p>Formatting follows the A4 layout standard ({@code 11909 x 16834} twips, {@code 1440} twip margins,
 * {@code Times New Roman}, Chapter 14pt bold, H2 12.5pt bold, H3 12pt bold, Body 12pt), populated
 * dynamically from {@code output/web-data/*.json}, 300 DPI PNG charts, and UI screenshots.
 */
public final class DocxReportGenerator {

    private static final String FONT_FAMILY = "Times New Roman";
    private static final int PAGE_WIDTH_TWIPS = 11909;
    private static final int PAGE_HEIGHT_TWIPS = 16834;
    private static final int MARGIN_TWIPS = 1440;
    private static final int HEADER_FOOTER_TWIPS = 720;

    private static final int SZ_CHAPTER = 28; // 14pt
    private static final int SZ_H2 = 25;      // 12.5pt
    private static final int SZ_H3 = 24;      // 12pt
    private static final int SZ_BODY = 24;    // 12pt
    private static final int SZ_CAPTION = 21; // 10.5pt
    private static final int SZ_TABLE = 20;   // 10pt

    private static final String HEADER_BG = "1E3A8A";
    private static final String ZEBRA_BG = "F8FAFC";
    private static final String BORDER_HEX = "CBD5E1";

    private static final Gson GSON = new Gson();

    private DocxReportGenerator() {
    }

    /**
     * Builds the Word report at {@code outDocx} from {@code webDataDir}, {@code chartsDir},
     * and optional {@code screenshotsDir}.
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
            configureHeaderAndFooter(doc);

            writeCoverPage(doc, summary);
            writeTocOverviewPage(doc);

            writeChapter1(doc, summary);
            writeChapter2(doc);
            writeChapter3(doc, summary);
            writeChapter4(doc, summary, kSweep, clusters, heatmap, benchmarks, chartsDir, screenshotsDir);
            writeChapter5(doc, summary, benchmarks);
            writeReferencesAndAppendix(doc, summary);

            try (OutputStream out = Files.newOutputStream(outDocx)) {
                doc.write(out);
            }
        }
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

    private static void configureHeaderAndFooter(XWPFDocument doc) {
        CTSectPr sectPr = doc.getDocument().getBody().getSectPr();
        XWPFHeaderFooterPolicy policy = new XWPFHeaderFooterPolicy(doc, sectPr);

        XWPFHeader header = policy.createHeader(XWPFHeaderFooterPolicy.DEFAULT);
        XWPFParagraph hp = header.createParagraph();
        hp.setAlignment(ParagraphAlignment.RIGHT);
        XWPFRun hr = hp.createRun();
        applyFont(hr, 18, false, true, "64748B");
        hr.setText("Báo cáo Đồ án Big Data — MapReduce Java & Spherical K-Means++ (DuckMeans)");

        XWPFFooter footer = policy.createFooter(XWPFHeaderFooterPolicy.DEFAULT);
        XWPFParagraph fp = footer.createParagraph();
        fp.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun fr1 = fp.createRun();
        applyFont(fr1, 20, false, false, "475569");
        fr1.setText("Trang ");
        CTSimpleField pageField = fp.getCTP().addNewFldSimple();
        pageField.setInstr("PAGE");
    }

    private static void writeCoverPage(XWPFDocument doc, MetricsExporter.SummaryData summary) {
        addCenteredLine(doc, "BÁO CÁO ĐỒ ÁN MÔN HỌC BIG DATA", 32, true, false, "1E3A8A", 120);
        addCenteredLine(doc, "HỆ THỐNG PHÂN CỤM CHỦ ĐỀ CÂU HỎI LẬP TRÌNH BẰNG HADOOP MAPREDUCE THUẦN JAVA",
                28, true, false, "0F172A", 360);

        addCenteredLine(doc, "Đề tài đăng ký:", 24, false, true, "475569", 80);
        addCenteredLine(doc, "“Áp dụng mô hình MapReduce vào thuật toán K-means để phân cụm chủ đề các câu hỏi lập trình”",
                28, true, false, "1E293B", 480);

        int sampleSize = summary != null ? summary.getSampleSize() : 50000;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;
        int kSelected = summary != null ? summary.getKSelected() : 10;

        List<List<String>> metaRows = Arrays.asList(
                Arrays.asList("Thành viên thực hiện", "Nguyễn Quang Đức (TV4 — Mã nguồn và báo cáo độc lập)"),
                Arrays.asList("Nền tảng MapReduce", "Java 8 thuần (org.apache.hadoop.mapreduce), Apache Hadoop 3.3.6 (HDFS + YARN)"),
                Arrays.asList("Thuật toán & Tối ưu", "Spherical K-Means++ (Cosine) + In-Mapper Combining + SequenceFile + DistributedCache"),
                Arrays.asList("Web Demo & Trực quan", "Javalin 4.6.8 + Live TF-IDF Predictor + JFreeChart & Apache POI"),
                Arrays.asList("Bộ dữ liệu", "StackSample: 10% of Stack Overflow Q&A (Kaggle, giấy phép CC BY-SA 3.0)"),
                Arrays.asList("Cấu hình thực nghiệm chuẩn",
                        String.format(Locale.ROOT, "%,d câu hỏi (%s, seed=%d, K*=%d, Zero Tag Leakage)",
                                sampleSize, yearRange, seed, kSelected))
        );
        addStyledTable(doc, Arrays.asList("Hạng mục", "Thông tin triển khai"), metaRows,
                new int[]{3200, 5829});

        addBody(doc, "");
        addCenteredLine(doc, "Năm thực hiện: 2026", 24, true, false, "334155", 0);
    }

    private static void writeTocOverviewPage(XWPFDocument doc) {
        addChapterTitle(doc, "MỤC LỤC TỔNG QUAN BÁO CÁO", true);
        addBody(doc, "Tài liệu này trình bày toàn bộ cơ sở lý thuyết, thiết kế kiến trúc, cài đặt mã nguồn thuần Java trên nền tảng Apache Hadoop 3.3.6 và kết quả thực nghiệm định lượng của hệ thống phân cụm chủ đề câu hỏi lập trình DuckMeans:");
        addBullet(doc, "CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI — Bối cảnh Stack Overflow, mục tiêu bài toán, định hướng MapReduce thuần Java và phạm vi thực nghiệm.");
        addBullet(doc, "CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ — Kiến trúc HDFS/YARN, cơ chế tối ưu Shuffle (Combiner & In-Mapper Combining), TF-IDF Unigram+Bigram, Spherical K-Means++ và các chỉ số đánh giá.");
        addBullet(doc, "CHƯƠNG 3: KHẢO SÁT DỮ LIỆU VÀ THIẾT KẾ HỆ THỐNG — Đặc tả StackSample (CC BY-SA 3.0), giải pháp xử lý ISO-8859-1 / Multi-line CSV, cấu trúc SparseVectorWritable, 4 MapReduce Jobs và nguyên tắc Zero Tag Leakage.");
        addBullet(doc, "CHƯƠNG 4: CÀI ĐẶT THỰC NGHIỆM, KẾT QUẢ VÀ ĐÁNH GIÁ — Hạ tầng Docker 4 container, 4 thí nghiệm đối chiếu với số liệu thực tế từ Hadoop Counters, hồ sơ các cụm chủ đề, biểu đồ và minh chứng Web UI.");
        addBullet(doc, "CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN — Tổng kết đóng góp, phân tích thẳng thắn các giới hạn hiện tại và hướng mở rộng.");
        addBullet(doc, "TÀI LIỆU THAM KHẢO & PHỤ LỤC — Danh mục trích dẫn chuẩn và hướng dẫn tái lập kịch bản chạy thực nghiệm.");
    }

    private static void writeChapter1(XWPFDocument doc, MetricsExporter.SummaryData summary) {
        int sampleSize = summary != null ? summary.getSampleSize() : 50000;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;
        int vocabSize = summary != null ? summary.getVocabSize() : 15000;
        int kSelected = summary != null ? summary.getKSelected() : 10;

        addChapterTitle(doc, "CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI", true);

        addH2(doc, "1.1. Bối cảnh và đặt vấn đề");
        addBody(doc, "Các diễn đàn hỏi-đáp kỹ thuật quy mô lớn như Stack Overflow tích lũy hàng triệu câu hỏi thuộc nhiều lĩnh vực lập trình, cơ sở dữ liệu, hệ điều hành và phát triển ứng dụng. Mặc dù hệ thống cho phép người dùng tự gắn thẻ (Tag), việc phân loại thủ công thường phát sinh tình trạng thiếu nhất quán: người hỏi gắn thẻ quá chung chung, gắn thiếu công nghệ trọng tâm, hoặc gắn đồng thời nhiều thẻ chồng chéo gây khó khăn cho bài toán thống kê xu hướng và gợi ý câu hỏi tương tự.");
        addBody(doc, "Đề tài nghiên cứu bài toán phân cụm không giám sát (Unsupervised Clustering) các câu hỏi lập trình chỉ dựa trên nội dung văn bản (Tiêu đề và Thân bài) theo mô hình tính toán phân tán MapReduce kết hợp thuật toán Spherical K-Means++. Tập dữ liệu đầu vào là bộ StackSample: 10% of Stack Overflow Q&A (nguồn Kaggle, trích xuất từ Stack Overflow theo giấy phép CC BY-SA 3.0), có kích thước thực tế khoảng 1,92 GB cho bảng câu hỏi (~1,26 triệu bản ghi) và 65,5 MB cho bảng thẻ (~3,75 triệu dòng).");

        addH2(doc, "1.2. Mục tiêu và phạm vi nghiên cứu");
        addBody(doc, String.format(Locale.ROOT,
                "Hệ thống được xây dựng nhằm giải quyết đồng thời 4 mục tiêu kỹ thuật cốt lõi trên mẫu chuẩn %,d câu hỏi lập trình giai đoạn %s (hạt giống tái lập seed = %d, từ điển V = %,d thuật ngữ, số cụm lựa chọn K* = %d):",
                sampleSize, yearRange, seed, vocabSize, kSelected));
        addBullet(doc, "Triển khai 100% pipeline xử lý phân tán bằng Hadoop MapReduce API thuần Java (org.apache.hadoop.mapreduce) vận hành thực tế trên HDFS và YARN 3.3.6.");
        addBullet(doc, "Bảo đảm tuyệt đối nguyên tắc liêm chính học thuật Zero Tag Leakage: dữ liệu nhãn từ Tags.csv hoàn toàn không tham gia khâu trích chọn đặc trưng hay huấn luyện tâm cụm, chỉ được nối (Join) bằng MapReduce ở bước hậu kiểm cuối cùng.");
        addBullet(doc, "Thực nghiệm đối chiếu định lượng cơ chế tối ưu Shuffle trong MapReduce (No-Combiner vs Standard Combiner vs In-Mapper Combining) dựa trên bộ đếm Hadoop Counters thực tế, cùng với so sánh thuật toán khởi tạo Random Init vs Spherical K-Means++ và khảo sát số cụm K.");
        addBullet(doc, "Xây dựng ứng dụng Web Demo bằng Java (Javalin 4.6.8) dùng chung lớp tiền xử lý TextPreprocessor với module MapReduce, cho phép khám phá hồ sơ từng cụm và dự đoán chủ đề trực tiếp cho câu hỏi lập trình mới.");

        addH2(doc, "1.3. Điểm khác biệt của hướng tiếp cận thuần Java");
        addBody(doc, "Thay vì phụ thuộc vào các thư viện máy học bậc cao hoặc kịch bản Hadoop Streaming Python, hệ thống DuckMeans được thiết kế độc lập từ đầu bằng Java 8 với bốn điểm nhấn kiến trúc:");
        addBullet(doc, "Cấu trúc dữ liệu nén tùy biến SparseVectorWritable và ClusterPartialSumWritable sử dụng nén số nguyên biến thiên (VInt) kết hợp mã hóa khoảng cách chỉ số (delta-encoding), giúp giảm đáng kể chi phí tuần tự hóa trên mạng và đĩa.");
        addBullet(doc, "Định dạng nhị phân SequenceFile<IntWritable, SparseVectorWritable> cho phép MapReduce đọc/ghi trực tiếp vector đặc trưng TF-IDF mà không cần phân tích cú pháp văn bản lặp lại qua từng vòng lặp K-Means.");
        addBullet(doc, "Phân phát ma trận tâm cụm qua DistributedCache kết hợp kỹ thuật In-Mapper Combining tích lũy tổng vector cục bộ trong bộ nhớ Mapper và chỉ phát tối đa K bản ghi trên mỗi InputSplit.");
        addBullet(doc, "Tiền xử lý chuyên biệt cho văn bản lập trình: bảo toàn các thuật ngữ dễ biến dạng bởi dấu câu (c++, c#, f#, .net, asp.net, node.js, objective-c) và kết hợp Unigram với Bigram theo trọng số Title × 2.");

        addH2(doc, "1.4. Bố cục báo cáo");
        addBody(doc, "Báo cáo được tổ chức thành 5 chương: Chương 1 giới thiệu bối cảnh và mục tiêu; Chương 2 trình bày cơ sở lý thuyết Hadoop MapReduce, TF-IDF và Spherical K-Means++; Chương 3 mô tả khảo sát dữ liệu StackSample và thiết kế chi tiết 6 giai đoạn; Chương 4 báo cáo kết quả 4 thí nghiệm định lượng và định tính trên Docker Hadoop; Chương 5 tổng kết hạn chế và hướng phát triển.");
    }

    private static void writeChapter2(XWPFDocument doc) {
        addChapterTitle(doc, "CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ", true);

        addH2(doc, "2.1. Hệ sinh thái Apache Hadoop 3.3.6 (HDFS và YARN)");
        addBody(doc, "Apache Hadoop cung cấp hai tầng nền tảng cho xử lý dữ liệu lớn: hệ thống tệp phân tán HDFS (Hadoop Distributed File System) và trình quản lý tài nguyên YARN (Yet Another Resource Negotiator). HDFS tách tệp lớn thành các khối dữ liệu (block) lưu trữ trên các DataNode dưới sự điều phối siêu dữ liệu của NameNode. YARN tách biệt vai trò cấp phát tài nguyên cụm (ResourceManager / NodeManager) với vòng đời điều phối công việc của từng ứng dụng MapReduce (ApplicationMaster).");
        addBody(doc, "Một Job MapReduce chuẩn vận hành theo chu trình Map → Shuffle & Sort → Reduce. Hàm Map đọc từng cặp (key, value) từ InputSplit trên HDFS và phát ra cặp khóa-giá trị trung gian. Hệ thống thực hiện phân vùng (Partition), sắp xếp (Sort), trộn mạng (Shuffle) và truyền về Reducer để tổng hợp kết quả cuối cùng.");

        addH2(doc, "2.2. Tối ưu hóa pha Shuffle trong MapReduce");
        addBody(doc, "Với các thuật toán học máy lặp như K-Means, chi phí nút cổ chai thường không nằm ở phép cộng vector mà nằm ở băng thông mạng và ghi đĩa trung gian trong pha Shuffle khi số lượng bản ghi phát ra từ Mapper tỷ lệ thuận với số tài liệu N.");
        addH3(doc, "2.2.1. Chế độ cơ bản (No-Combiner / basic)");
        addBody(doc, "Mỗi Mapper phát trực tiếp một bản ghi (clusterId, ClusterPartialSumWritable(1, docVector)) cho từng tài liệu. Với N tài liệu và T vòng lặp, tổng số bản ghi phải sắp xếp và đẩy qua mạng là N × T, tạo ra giá trị Map Output Records và Reduce Shuffle Bytes rất lớn.");
        addH3(doc, "2.2.2. Bộ gom cục bộ chuẩn (Standard Combiner / combiner)");
        addBody(doc, "Hadoop cho phép gắn lớp KMeansCombiner kế thừa Reducer để cộng dồn các bản ghi cùng clusterId ngay trên node Mapper trước khi truyền qua mạng. Tuy nhiên, Mapper vẫn phải khởi tạo và tuần tự hóa N đối tượng trung gian vào bộ đệm vòng (circular buffer), và Combiner chỉ được Hadoop kích hoạt tùy theo ngưỡng tràn bộ đệm (io.sort.spill.percent).");
        addH3(doc, "2.2.3. Tích lũy ngay trong Mapper (In-Mapper Combining / inmapper)");
        addBody(doc, "Kỹ thuật In-Mapper Combining khởi tạo bộ tích lũy dày đặc theo K cụm (mảng tổng double[K][V] và đếm long[K]) trong phương thức setup() của mỗi Mapper. Trong map(), mỗi vector câu hỏi được cộng trực tiếp vào bộ tích lũy cụm gần nhất ngay trên RAM mà không phát bản ghi trung gian. Chỉ khi kết thúc toàn bộ InputSplit tại cleanup(), Mapper mới nén các tổng vector khác 0 và phát ra tối đa K bản ghi. Nhờ vậy, số bản ghi Map Output giảm từ O(N) xuống còn O(K × số_splits), cắt giảm triệt để lưu lượng Shuffle mà vẫn bảo toàn chính xác tuyệt đối kết quả toán học.");
        addH3(doc, "2.2.4. SequenceFile, Custom Writable và DistributedCache");
        addBody(doc, "Để tối ưu hóa đọc/ghi và truyền mạng, vector đặc trưng được lưu dưới dạng tệp nhị phân SequenceFile<IntWritable, SparseVectorWritable>. Khác với TextInputFormat phải tách chuỗi và parse số thực mỗi vòng lặp, SparseVectorWritable đọc thẳng mảng nhị phân đã chuẩn hóa L2. Đồng thời, tệp tâm cụm iter_{t-1}/centroids.tsv có kích thước nhỏ được phân phát đồng loạt tới thư mục làm việc của mọi container Mapper thông qua DistributedCache (job.addCacheFile).");

        addH2(doc, "2.3. Biểu diễn văn bản và trọng số TF-IDF");
        addBody(doc, "Mỗi câu hỏi lập trình sau khi làm sạch và tách thành tập thuật ngữ Unigram + Bigram được ánh xạ vào không gian vector thưa V chiều bằng công thức Sublinear TF-IDF nhằm giảm tác động lệch của những từ lặp lại quá nhiều lần trong phần mô tả dài:");
        addBody(doc, "    w(t, d) = (1 + ln(tf_{t,d})) × ln((N + 1) / (df_t + 1))");
        addBody(doc, "trong đó tf_{t,d} là tần suất xuất hiện có trọng số của thuật ngữ t trong tài liệu d (từ trong Title được nhân trọng số ×2), df_t là số tài liệu chứa thuật ngữ t, và N là tổng số tài liệu hợp lệ. Cuối cùng, mọi vector đều được chuẩn hóa đơn vị L2 (||v_d||_2 = 1) để chiếu lên siêu cầu đơn vị.");

        addH2(doc, "2.4. Thuật toán Spherical K-Means và khởi tạo K-Means++");
        addBody(doc, "Với văn bản thưa nhiều chiều, khoảng cách Euclid dễ bị ảnh hưởng bởi độ dài văn bản còn sót lại. Thuật toán Spherical K-Means tối ưu hóa độ tương đồng Cosine giữa vector tài liệu x và tâm cụm đơn vị c_k (||c_k||_2 = 1):");
        addBody(doc, "    sim(x, c_k) = x · c_k ,    dist_cos(x, c_k) = 1 - (x · c_k)");
        addBody(doc, "Ở bước gán cụm, tài liệu x được gán vào cụm a(x) = argmax_k (x · c_k). Ở bước cập nhật tại Reducer, tâm cụm mới được tính bằng tổng vector các tài liệu trong cụm rồi chuẩn hóa lại về chuẩn L2 = 1. Quá trình lặp dừng khi độ dịch chuyển cực đại của các tâm cụm Δ_max = max_k (1 - c_k^(t) · c_k^(t-1)) < tol (10^-4) hoặc đạt số vòng tối đa.");
        addBody(doc, "Thay vì chọn ngẫu nhiên K điểm ban đầu dễ rơi vào cực tiểu cục bộ hoặc tạo cụm trùng lặp, phương pháp Spherical K-Means++ (Arthur & Vassilvitskii, 2007) chọn ngẫu nhiên tâm đầu tiên, sau đó lần lượt chọn tâm tiếp theo với xác suất tỷ lệ thuận với bình phương khoảng cách Cosine gần nhất D(x)^2 tới các tâm đã chọn, giúp các tâm khởi tạo phân tán đều trên các vùng chủ đề chính.");

        addH2(doc, "2.5. Các độ đo đánh giá phân cụm");
        addBody(doc, "Hệ thống kết hợp song song hai nhóm chỉ số đánh giá định lượng:");
        addBullet(doc, "Nhóm chỉ số nội bộ (không dùng nhãn): Cosine Inertia = Σ (1 - x · c_{a(x)}) đo độ chặt tổng thể; Silhouette Score (tính trên mẫu phân tầng 5.000 điểm với khoảng cách Cosine, miền giá trị [-1, 1], càng cao càng tách biệt tốt); Davies-Bouldin Index (DBI, càng nhỏ thể hiện tỷ lệ phân tán nội cụm trên khoảng cách liên cụm càng tốt).");
        addBullet(doc, "Nhóm chỉ số hậu kiểm ngoài (đối chiếu Tags.csv trên tập Single-Label Proxy): Lọc các câu hỏi mang đúng 1 thẻ thuộc Top-12 thẻ phổ biến nhất của tập mẫu để tính Purity, Normalized Mutual Information (NMI), Adjusted Rand Index (ARI) và V-Measure (trung bình điều hòa của Homogeneity và Completeness).");
    }

    private static void writeChapter3(XWPFDocument doc, MetricsExporter.SummaryData summary) {
        int sampleSize = summary != null ? summary.getSampleSize() : 50000;
        String yearRange = summary != null ? summary.getYearRange() : "2013-2016";
        long seed = summary != null ? summary.getSeed() : 2026L;

        addChapterTitle(doc, "CHƯƠNG 3: KHẢO SÁT DỮ LIỆU VÀ THIẾT KẾ HỆ THỐNG", true);

        addH2(doc, "3.1. Đặc tả bộ dữ liệu StackSample và điều kiện bản quyền");
        addBody(doc, "Dữ liệu thực nghiệm được trích xuất từ bộ StackSample: 10% of Stack Overflow Q&A (Kaggle, phát hành từ dữ liệu công khai của Stack Overflow theo giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported — CC BY-SA 3.0). Bộ dữ liệu gốc gồm các câu hỏi có mã Id là bội số của 10 từ tháng 8/2008 đến tháng 10/2016.");

        addStyledTable(doc,
                Arrays.asList("Tệp dữ liệu gốc", "Quy mô xấp xỉ", "Dung lượng đĩa", "Các cột chính & Vai trò trong hệ thống"),
                Arrays.asList(
                        Arrays.asList("Questions.csv", "~1.264.216 câu hỏi", "1.923.682.009 bytes (~1,92 GB)",
                                "Id, CreationDate, ClosedDate, Score, Title, Body — Nguồn văn bản đầu vào duy nhất cho phân cụm."),
                        Arrays.asList("Tags.csv", "~3.750.994 dòng", "65.475.836 bytes (~65,5 MB)",
                                "Id, Tag — Chỉ sử dụng tại Stage 5 (TagJoinEvalJob) sau khi K-Means hội tụ (Zero Tag Leakage).")
                ),
                new int[]{2000, 1800, 2200, 3029});

        addH2(doc, "3.2. Thách thức kỹ thuật và chiến lược tiền xử lý dữ liệu");
        addBody(doc, "Quá trình khảo sát trực tiếp Questions.csv cho thấy 5 thách thức kỹ thuật cần xử lý triệt để trước và trong MapReduce:");
        addBullet(doc, "Bảng mã ISO-8859-1 và CSV đa dòng: Cột Body chứa ký tự xuống dòng hợp lệ bên trong dấu ngoặc kép và ký tự Latin-1. Nếu nạp trực tiếp vào TextInputFormat của Hadoop sẽ làm gãy bản ghi. Stage 1 (PrepareDataTool) sử dụng thư viện Apache Commons CSV đọc luồng ISO-8859-1, thay thế ký tự điều khiển (\\t, \\r, \\n) thành khoảng trắng và xuất tệp UTF-8 chuẩn hóa 1 dòng/câu hỏi (questions.tsv).");
        addBullet(doc, "Tiêu chí lọc và lấy mẫu phân tầng (Stratified Reservoir Sampling): Lọc các câu hỏi chưa đóng (ClosedDate rỗng hoặc 'NA'), điểm Score >= 1, nằm trong giai đoạn " + yearRange + ", lấy mẫu phân tầng đều theo từng năm với seed = " + seed + " đạt tổng mẫu " + String.format(Locale.ROOT, "%,d", sampleSize) + " câu hỏi.");
        addBullet(doc, "Nhiễu HTML và khối mã nguồn dài: TextPreprocessor loại bỏ khối <pre><code>...</code></pre> nhưng giữ lại thẻ <code> inline có độ dài ≤ 40 ký tự để bảo tồn tên API, hàm và kiểu dữ liệu quan trọng; đồng thời giải mã HTML entities và xóa URL.");
        addBullet(doc, "Bảo toàn thuật ngữ lập trình chứa ký tự đặc biệt: Trước khi chuẩn hóa ký tự [a-z0-9_], hệ thống ánh xạ tường minh các thuật ngữ đặc thù như c++ → cpp_lang, c# → csharp_lang, f# → fsharp_lang, asp.net → aspnet_fw, .net → dotnet_fw, node.js → nodejs_rt, react.js → reactjs_fw, objective-c → objectivec_lang, pl/sql → plsql_lang, t-sql → tsql_lang.");
        addBullet(doc, "Loại bỏ từ nhiễu đặc thù diễn đàn Q&A và ghép N-gram: Bên cạnh stop words tiếng Anh chuẩn, loại bỏ các từ không mang tính phân biệt chủ đề (question, help, problem, issue, error, code, using, thanks, please...) và xây dựng đặc trưng từ Title (trọng số ×2) + tối đa 200 token đầu của Body, sinh cả Unigram lẫn Bigram (cân bằng tỷ lệ 75% Unigram / 25% Bigram trong Top-15.000 từ điển).");

        addH2(doc, "3.3. Kiến trúc đường ống 6 giai đoạn và chuỗi MapReduce Jobs");
        addBody(doc, "Toàn bộ hệ thống được đóng gói thành 2 module Maven: mr-kmeans (lõi xử lý MapReduce và xuất báo cáo) và web-demo (máy chủ Javalin 4.6.8). Chuỗi xử lý gồm 6 giai đoạn nối tiếp qua HDFS (/duckmeans/):");

        addStyledTable(doc,
                Arrays.asList("Giai đoạn", "Thành phần / Job", "Đầu vào → Đầu ra chính", "Cơ chế kỹ thuật nổi bật"),
                Arrays.asList(
                        Arrays.asList("Stage 1", "PrepareDataTool", "Questions.csv + Tags.csv → questions.tsv + tags.csv",
                                "Apache Commons CSV (ISO-8859-1), Stratified Reservoir Sampling theo năm."),
                        Arrays.asList("Stage 2a", "CleanAndDfJob", "questions.tsv → cleaned/docs + vocab.tsv",
                                "MultipleOutputs tách văn bản sạch & In-Mapper DF; lọc minDf & maxDf 50%."),
                        Arrays.asList("Stage 2b", "TfIdfVectorizeJob", "cleaned/docs + vocab.tsv → SequenceFile",
                                "Map-only nạp vocab.tsv qua DistributedCache, chuẩn hóa L2 SparseVectorWritable."),
                        Arrays.asList("Stage 3", "CentroidInitTool", "SequenceFile → iter_0/centroids.tsv",
                                "Mẫu hóa 10.000 vector (seed=2026), hỗ trợ random & Spherical kmeans++."),
                        Arrays.asList("Stage 4", "KMeansDriver", "SequenceFile + iter_0 → iter_N + metrics_iter.json",
                                "Hỗ trợ 3 chế độ basic / combiner / inmapper, ghi Hadoop Counters từng vòng."),
                        Arrays.asList("Stage 5", "ClusterAssignJob + TagJoinEvalJob + MetricsExporter",
                                "centroids + vectors + tags.csv → output/web-data/*.json",
                                "Map-only gán cụm + Reduce-side Join Tags.csv (MultipleInputs), Zero Tag Leakage."),
                        Arrays.asList("Stage 6", "WebDemoApp (Javalin) & Report", "output/web-data/* → Web UI + PNG + DOCX",
                                "Live Predictor dùng lại TextPreprocessor, JFreeChart & Apache POI.")
                ),
                new int[]{1200, 2100, 2600, 3129});

        addH2(doc, "3.4. Thiết kế Custom Writable và bảo đảm Zero Tag Leakage");
        addBody(doc, "Lớp SparseVectorWritable lưu trữ hai mảng song song int[] indices (sắp xếp tăng dần) và float[] values. Khi tuần tự hóa qua Hadoop DataOutput, số lượng phần tử và khoảng cách giữa hai chỉ số liên tiếp (index - prevIndex) được mã hóa bằng WritableUtils.writeVInt, giảm kích thước lưu trữ và băng thông truyền tải so với lưu chuỗi văn bản hoặc mảng đặc.");
        addBody(doc, "Lớp ClusterPartialSumWritable đóng gói bộ đếm long count cùng vector tổng các tài liệu thuộc cùng cụm. Trong KMeansCombiner và KMeansReducer, các partial sum được hợp nhất tuyến tính trước khi chuẩn hóa L2 tại Reducer. Đặc biệt, toàn bộ quá trình từ Stage 1 đến Stage 4 không bao giờ đọc tới cột Tag; chỉ sau khi K-Means hội tụ, TagJoinEvalJob mới thực hiện Reduce-side Join theo docId để phục vụ diễn giải và tính Purity/NMI/ARI/V-Measure.");

        addH2(doc, "3.5. Kiến trúc Web Demo Javalin và Live Predictor");
        addBody(doc, "Module web-demo kế thừa trực tiếp mr-kmeans (loại trừ hadoop-client để tinh gọn dung lượng và RAM). Lớp PredictorService nạp sẵn vocab.tsv, centroids_final.tsv và clusters.json lúc khởi động; khi người dùng gửi cặp (title, body) qua POST /api/predict, máy chủ gọi đúng TextPreprocessor.extractTermFrequencies, tính vector TF-IDF L2 và trả về Top-3 cụm có độ tương đồng Cosine cao nhất cùng danh sách từ khóa khớp và câu hỏi đại diện.");
    }

    private static void writeChapter4(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      MetricsExporter.KSweepData kSweep,
                                      MetricsExporter.ClustersData clusters,
                                      MetricsExporter.HeatmapData heatmap,
                                      MetricsExporter.BenchmarksData benchmarks,
                                      Path chartsDir,
                                      Path screenshotsDir) throws IOException {
        addChapterTitle(doc, "CHƯƠNG 4: CÀI ĐẶT THỰC NGHIỆM, KẾT QUẢ VÀ ĐÁNH GIÁ", true);

        addH2(doc, "4.1. Môi trường triển khai Docker Hadoop 3.3.6");
        addBody(doc, "Hệ thống được triển khai và kiểm thử toàn phần trên cụm Apache Hadoop 3.3.6 đóng gói bằng Docker Compose gồm 4 container chính và 1 container Web Demo chạy trên máy tính cá nhân Windows (16 GB RAM). Cần lưu ý trung thực về mặt phương pháp luận: mô hình 4 container Pseudo-Distributed trên một máy vật lý nhằm kiểm chứng tính đúng đắn của kiến trúc MapReduce phân tán (lưu trữ khối HDFS, cấp phát container YARN, cơ chế DistributedCache, pha Shuffle và Hadoop Counters), không dùng để đánh đồng tốc độ wall-clock với một cụm máy chủ vật lý nhiều nút mạng thực thụ.");

        addStyledTable(doc,
                Arrays.asList("Container / Dịch vụ", "Image Docker", "Tài nguyên & Cổng giao tiếp", "Vai trò trong cụm"),
                Arrays.asList(
                        Arrays.asList("duckmeans-namenode", "apache/hadoop:3.3.6", "Web UI :9870, RPC :9000", "Quản lý không gian tên HDFS (/duckmeans/) và block metadata."),
                        Arrays.asList("duckmeans-datanode", "apache/hadoop:3.3.6", "Volume datanode_data", "Lưu trữ vật lý các khối SequenceFile và tệp trung gian."),
                        Arrays.asList("duckmeans-resourcemanager", "apache/hadoop:3.3.6", "YARN UI :8088 / :18088", "Điều phối tài nguyên YARN và lịch biểu các Job MapReduce."),
                        Arrays.asList("duckmeans-nodemanager", "apache/hadoop:3.3.6", "4096 MB RAM, 4 vCPU", "Thực thi container Map/Reduce (map/reduce memory 1024 MB, -Xmx768m)."),
                        Arrays.asList("duckmeans-web-demo", "eclipse-temurin:8-jre", "Web UI :8080 / :18080 (-Xmx256m)", "Phục vụ dashboard kết quả và API dự đoán trực tiếp Javalin.")
                ),
                new int[]{2100, 1900, 2200, 2829});

        // Experiment 1: K-Sweep
        addH2(doc, "4.2. Thí nghiệm 1 — Khảo sát số cụm K (K-Sweep)");
        int kSelected = summary != null ? summary.getKSelected() : 10;
        addBody(doc, "Thí nghiệm 1 chạy quy trình K-Means++ kết hợp chế độ tối ưu In-Mapper Combining qua nhiều ứng viên số cụm K để tìm điểm cân bằng giữa độ nén nội cụm (Cosine Inertia), độ tách biệt giữa các cụm (Silhouette Score, Davies-Bouldin Index) và mức độ tương đồng ngữ nghĩa hậu kiểm với nhãn gốc (Purity, NMI, ARI, V-Measure).");

        if (kSweep != null && kSweep.getCandidates() != null && !kSweep.getCandidates().isEmpty()) {
            List<List<String>> rows = new ArrayList<>();
            for (MetricsExporter.KSweepCandidate c : kSweep.getCandidates()) {
                rows.add(Arrays.asList(
                        Integer.toString(c.getK()),
                        Integer.toString(c.getIterations()),
                        c.isConverged() ? "Có" : "Chưa",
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
                    Arrays.asList("K", "Vòng", "Hội tụ", "Inertia", "Silhouette", "DBI", "Purity", "NMI", "ARI", "V-Meas.", "T.gian"),
                    rows,
                    new int[]{480, 620, 740, 1020, 960, 860, 860, 840, 840, 900, 909});
        }

        if (summary != null) {
            addBody(doc, String.format(Locale.ROOT,
                    "Từ bảng kết quả thực nghiệm, cấu hình được chọn là K* = %d với Cosine Inertia = %.2f, Silhouette Score = %.4f, Davies-Bouldin Index = %.4f; trên tập hậu kiểm Single-Label Proxy (%,d câu hỏi trong tổng số %,d câu đã gán cụm) đạt Purity = %.4f, NMI = %.4f, ARI = %.4f và V-Measure = %.4f.",
                    summary.getKSelected(), summary.getCosineInertia(), summary.getSilhouette(),
                    summary.getDaviesBouldin(), summary.getSingleLabelProxyCount(), summary.getTotalEvaluatedDocs(),
                    summary.getPurity(), summary.getNmi(), summary.getAri(), summary.getVMeasure()));
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_K_SWEEP),
                "Hình 4.1: Đồ thị khảo sát số cụm K theo Cosine Inertia (Elbow) và Silhouette Score.");

        // Experiment 2: Shuffle Benchmark
        addH2(doc, "4.3. Thí nghiệm 2 — Tối ưu pha Shuffle trong MapReduce (Hadoop Counters)");
        addBody(doc, "Thí nghiệm 2 cố định cùng tập tâm cụm khởi tạo iter_0 (thuật toán kmeans++, K* = " + kSelected + ") và chạy lần lượt theo 3 kiến trúc Mapper/Combiner: basic (No-Combiner), combiner (Standard Combiner) và inmapper (In-Mapper Combining). Mọi số liệu dưới đây được trích xuất trực tiếp từ bộ đếm TaskCounter của Hadoop sau khi hoàn tất chu trình hội tụ.");

        if (benchmarks != null && benchmarks.getShuffleComparison() != null && !benchmarks.getShuffleComparison().isEmpty()) {
            List<List<String>> rows = new ArrayList<>();
            MetricsExporter.ShuffleBenchmarkEntry basicEntry = null;
            MetricsExporter.ShuffleBenchmarkEntry inmapperEntry = null;
            double maxDiff = 0.0;
            for (MetricsExporter.ShuffleBenchmarkEntry e : benchmarks.getShuffleComparison()) {
                if ("basic".equalsIgnoreCase(e.getMode())) {
                    basicEntry = e;
                } else if ("inmapper".equalsIgnoreCase(e.getMode())) {
                    inmapperEntry = e;
                }
                maxDiff = Math.max(maxDiff, Math.abs(e.getMaxCentroidCosineDiff()));
                rows.add(Arrays.asList(
                        e.getMode(),
                        Integer.toString(e.getIterations()),
                        String.format(Locale.ROOT, "%,d", e.getTotalMapInputRecords()),
                        String.format(Locale.ROOT, "%,d", e.getTotalMapOutputRecords()),
                        String.format(Locale.ROOT, "%.2f MB", e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0)),
                        String.format(Locale.ROOT, "%,d / %,d", e.getTotalCombineInputRecords(), e.getTotalCombineOutputRecords()),
                        String.format(Locale.ROOT, "%.1fs", e.getTotalDurationMs() / 1000.0),
                        String.format(Locale.ROOT, "%.2e", e.getMaxCentroidCosineDiff())
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("Chế độ", "Vòng", "Map In Recs", "Map Out Recs", "Reduce Shuffle", "Combine In / Out", "T.gian", "Sai khác tâm"),
                    rows,
                    new int[]{950, 560, 1180, 1220, 1280, 1520, 880, 1439});

            if (basicEntry != null && inmapperEntry != null && basicEntry.getTotalMapOutputRecords() > 0) {
                double recRed = 100.0 * (1.0 - (double) inmapperEntry.getTotalMapOutputRecords() / basicEntry.getTotalMapOutputRecords());
                double shufRed = basicEntry.getTotalReduceShuffleBytes() > 0
                        ? 100.0 * (1.0 - (double) inmapperEntry.getTotalReduceShuffleBytes() / basicEntry.getTotalReduceShuffleBytes())
                        : 0.0;
                addBody(doc, String.format(Locale.ROOT,
                        "Phân tích cho thấy In-Mapper Combining (inmapper) cắt giảm %.2f%% số lượng bản ghi Map Output (từ %,d xuống còn %,d bản ghi) và giảm %.2f%% dung lượng Reduce Shuffle Bytes so với chế độ basic. Đồng thời, độ sai khác Cosine lớn nhất giữa bộ tâm cụm cuối của 3 chế độ xấp xỉ 0 (%.2e), khẳng định cơ chế tối ưu không làm sai lệch kết quả hội tụ toán học.",
                        recRed, basicEntry.getTotalMapOutputRecords(), inmapperEntry.getTotalMapOutputRecords(),
                        shufRed, maxDiff));
            }
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_SHUFFLE_COUNTERS),
                "Hình 4.2: Đối chiếu Map Output Records và Reduce Shuffle Bytes giữa 3 chế độ MapReduce.");

        // Experiment 3: Init Benchmark
        addH2(doc, "4.4. Thí nghiệm 3 — So sánh thuật toán khởi tạo Random Init vs Spherical K-Means++");
        addBody(doc, "Thí nghiệm 3 đánh giá tác động của bước khởi tạo tâm cụm (random vs kmeans++) trên cùng cấu hình K* = " + kSelected + " và chế độ inmapper.");

        if (benchmarks != null && benchmarks.getInitComparison() != null && !benchmarks.getInitComparison().isEmpty()) {
            List<List<String>> rows = new ArrayList<>();
            for (MetricsExporter.InitBenchmarkEntry e : benchmarks.getInitComparison()) {
                rows.add(Arrays.asList(
                        e.getInitMethod(),
                        Integer.toString(e.getIterations()),
                        e.isConverged() ? "Có" : "Chưa",
                        String.format(Locale.ROOT, "%.2f", e.getFinalInertia()),
                        String.format(Locale.ROOT, "%.4f", e.getPurity()),
                        String.format(Locale.ROOT, "%.4f", e.getNmi()),
                        String.format(Locale.ROOT, "%.1fs", e.getDurationMs() / 1000.0)
                ));
            }
            addStyledTable(doc,
                    Arrays.asList("Khởi tạo", "Số vòng", "Hội tụ", "Inertia cuối", "Purity", "NMI", "Tổng thời gian"),
                    rows,
                    new int[]{1400, 950, 950, 1500, 1200, 1200, 1829});
        }
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_INIT_CONVERGENCE),
                "Hình 4.3: Đường cong hội tụ Cosine SSE qua từng vòng lặp giữa Random Init và Spherical K-Means++.");

        // Experiment 4: Qualitative Cluster Profiles & Heatmap
        addH2(doc, "4.5. Thí nghiệm 4 — Diễn giải định tính K* cụm & Hậu kiểm Tags.csv");
        addBody(doc, "Sau khi vòng lặp K-Means++ hội tụ, Job ClusterAssignJob và TagJoinEvalJob thực hiện gán nhãn và đối chiếu với Tags.csv. Bảng dưới đây tổng hợp hồ sơ của từng cụm gồm nhãn chủ đề tiếng Việt, quy mô câu hỏi, Top từ khóa có trọng số TF-IDF cao nhất tại tâm cụm và Top thẻ hậu kiểm thực tế.");

        if (clusters != null && clusters.getClusters() != null && !clusters.getClusters().isEmpty()) {
            List<List<String>> profileRows = new ArrayList<>();
            List<List<String>> repRows = new ArrayList<>();
            for (MetricsExporter.ClusterProfile cp : clusters.getClusters()) {
                profileRows.add(Arrays.asList(
                        "C" + cp.getClusterId(),
                        cp.getLabel(),
                        String.format(Locale.ROOT, "%,d (%.1f%%)", cp.getSize(), cp.getPercentage()),
                        formatKeywords(cp.getTopKeywords(), 8),
                        formatTags(cp.getTopTags(), 6)
                ));
                if (cp.getRepresentativeQuestions() != null && !cp.getRepresentativeQuestions().isEmpty()) {
                    MetricsExporter.RepresentativeQuestion rq = cp.getRepresentativeQuestions().get(0);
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
            addStyledTable(doc,
                    Arrays.asList("Cụm", "Tên chủ đề diễn giải", "Quy mô", "Top từ khóa tâm cụm (TF-IDF)", "Top Tags hậu kiểm"),
                    profileRows,
                    new int[]{680, 2100, 1300, 2600, 2349});

            if (!repRows.isEmpty()) {
                addH3(doc, "4.5.1. Câu hỏi tiêu biểu đại diện gần tâm cụm nhất");
                addStyledTable(doc,
                        Arrays.asList("Cụm", "ID", "Năm", "Cosine", "Tiêu đề câu hỏi tiêu biểu", "Tags thực tế"),
                        repRows,
                        new int[]{680, 920, 720, 950, 3859, 1900});
            }
        }

        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_CLUSTER_SIZES),
                "Hình 4.4: Biểu đồ phân bố số lượng câu hỏi trên từng cụm chủ đề.");
        embedChartIfExists(doc, chartsDir.resolve(ChartExporter.CHART_HEATMAP),
                "Hình 4.5: Ma trận Heatmap phân bố chéo Cụm × Top-12 Thẻ Tags (Zero Tag Leakage).");

        if (heatmap != null && heatmap.getTags() != null && !heatmap.getTags().isEmpty()) {
            addBody(doc, "Quan sát ma trận Heatmap cho thấy các cụm chủ đề đơn ngữ/công nghệ chuyên biệt (như Java/Spring, Python/Pandas, JavaScript/Web, SQL/Cơ sở dữ liệu) tập trung mật độ thẻ áp đảo trên đường chéo ngữ nghĩa. Những câu hỏi mang bản chất đa nhãn giao thoa giữa nhiều công nghệ (ví dụ kết hợp python + django + postgresql hoặc javascript + html + css) có xu hướng rơi vào cụm công nghệ chi phối từ khóa tiêu đề do giới hạn phân cụm cứng (hard clustering) của K-Means.");
        }

        // Screenshots section
        addH2(doc, "4.6. Minh chứng vận hành thực tế trên Hadoop Web UI & Web Demo Javalin");
        List<Path> screenshots = listSortedPngs(screenshotsDir);
        if (screenshots.isEmpty()) {
            addBody(doc, "(Chưa có ảnh chụp màn hình trong thư mục screenshots; khi chạy kịch bản thực nghiệm trên cụm Hadoop và Web Demo, ảnh chụp NameNode :9870, YARN :8088 và Web Demo :8080 sẽ được tự động nhúng tại mục này.)");
        } else {
            addBody(doc, "Các hình ảnh dưới đây được chụp trực tiếp từ quá trình chạy thực tế các Job MapReduce trên Hadoop Web UI và ứng dụng Web Demo Javalin:");
            int figIdx = 6;
            for (Path shot : screenshots) {
                String caption = "Hình 4." + figIdx + ": Minh chứng giao diện vận hành (" + shot.getFileName().toString() + ").";
                embedChartIfExists(doc, shot, caption);
                figIdx++;
            }
        }
    }

    private static void writeChapter5(XWPFDocument doc,
                                      MetricsExporter.SummaryData summary,
                                      MetricsExporter.BenchmarksData benchmarks) {
        addChapterTitle(doc, "CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN", true);

        addH2(doc, "5.1. Tổng kết kết quả đạt được");
        addBody(doc, "Đồ án đã thiết kế, cài đặt và kiểm chứng hoàn chỉnh hệ thống phân cụm chủ đề câu hỏi lập trình StackSample theo mô hình Hadoop MapReduce thuần Java trên cụm Apache Hadoop 3.3.6 (HDFS + YARN). Hệ thống tuân thủ chặt chẽ nguyên tắc Zero Tag Leakage từ khâu chuẩn hóa dữ liệu cho tới hậu kiểm đánh giá, đồng thời tích hợp Web Demo Javalin 4.6.8 phục vụ trình diễn trực quan.");
        if (summary != null) {
            addBody(doc, String.format(Locale.ROOT,
                    "Trên tập thực nghiệm %,d câu hỏi (%s, seed=%d), mô hình Spherical K-Means++ kết hợp In-Mapper Combining tại K* = %d hội tụ sau %d vòng lặp, đạt Silhouette = %.4f, Purity = %.4f và NMI = %.4f.",
                    summary.getSampleSize(), summary.getYearRange(), summary.getSeed(),
                    summary.getKSelected(), summary.getIterations(),
                    summary.getSilhouette(), summary.getPurity(), summary.getNmi()));
        }
        if (benchmarks != null && benchmarks.getShuffleComparison() != null && !benchmarks.getShuffleComparison().isEmpty()) {
            addBody(doc, "Thí nghiệm đối chiếu Hadoop Counters chứng minh kỹ thuật In-Mapper Combining kết hợp SequenceFile và SparseVectorWritable giải quyết hiệu quả nút cổ chai truyền mạng của pha Shuffle mà vẫn giữ nguyên độ chính xác hội tụ.");
        }

        addH2(doc, "5.2. Hạn chế của hệ thống hiện tại");
        addBullet(doc, "Bản chất phân cụm cứng (Hard Clustering): Mỗi câu hỏi chỉ được gán vào duy nhất 1 cụm có độ tương đồng Cosine cao nhất, chưa biểu diễn trực tiếp độ thuộc đa nhãn của các câu hỏi giao thoa nhiều công nghệ (ví dụ tích hợp backend Python với truy vấn SQL).");
        addBullet(doc, "Giới hạn môi trường cụm 1 máy: Thử nghiệm chạy trên 4 container Docker Pseudo-Distributed trên máy cá nhân 16 GB RAM, do đó thông lượng I/O và thời gian chạy bị giới hạn bởi tài nguyên chia sẻ trên một máy chủ đơn lẻ.");
        addBullet(doc, "Biểu diễn túi từ TF-IDF: Mặc dù Bigram đã nắm bắt được nhiều cụm từ kỹ thuật đặc thù, TF-IDF vẫn phụ thuộc khớp từ vựng chính xác và chưa mô hình hóa hoàn toàn đồng nghĩa ngữ nghĩa sâu.");

        addH2(doc, "5.3. Hướng phát triển");
        addBullet(doc, "Triển khai thử nghiệm trên cụm YARN vật lý đa nút mạng để đánh giá độ co giãn (scalability) khi nâng kích thước tập mẫu lên toàn bộ ~1,26 triệu câu hỏi của StackSample.");
        addBullet(doc, "Nghiên cứu mở rộng sang mô hình phân cụm mềm (Soft K-Means / Latent Dirichlet Allocation) để gán phân phối xác suất đa chủ đề phù hợp hơn với cấu trúc nhiều thẻ của Stack Overflow.");
        addBullet(doc, "Kết hợp biểu diễn vector thưa TF-IDF với vector nhúng ngữ nghĩa (sentence embeddings) nhằm tăng độ chính xác phân tách các câu hỏi diễn đạt đồng nghĩa.");
    }

    private static void writeReferencesAndAppendix(XWPFDocument doc, MetricsExporter.SummaryData summary) {
        addChapterTitle(doc, "TÀI LIỆU THAM KHẢO", true);
        addBullet(doc, "[1] Stack Overflow / Kaggle (2016). StackSample: 10% of Stack Overflow Q&A. Giấy phép Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0). https://www.kaggle.com/datasets/stackoverflow/stacksample");
        addBullet(doc, "[2] Creative Commons. Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0). https://creativecommons.org/licenses/by-sa/3.0/");
        addBullet(doc, "[3] Dean, J., & Ghemawat, S. (2004/2008). MapReduce: Simplified Data Processing on Large Clusters. OSDI '04 / Communications of the ACM, 51(1), 107-113.");
        addBullet(doc, "[4] Apache Software Foundation. Apache Hadoop 3.3.6 Documentation — HDFS, YARN, and MapReduce Tutorial. https://hadoop.apache.org/docs/r3.3.6/");
        addBullet(doc, "[5] Lin, J., & Dyer, C. (2010). Data-Intensive Text Processing with MapReduce (In-Mapper Combining Pattern). Morgan & Claypool Publishers.");
        addBullet(doc, "[6] Manning, C. D., Raghavan, P., & Schütze, H. (2008). Introduction to Information Retrieval (Ch. 6: TF-IDF & Cosine; Ch. 16: Flat Clustering). Cambridge University Press.");
        addBullet(doc, "[7] Arthur, D., & Vassilvitskii, S. (2007). k-means++: The Advantages of Careful Seeding. Proceedings of the 18th Annual ACM-SIAM Symposium on Discrete Algorithms (SODA), 1027-1035.");
        addBullet(doc, "[8] Dhillon, I. S., & Modha, D. S. (2001). Concept Decompositions for Large Sparse Text Data Using Clustering (Spherical K-Means). Machine Learning, 42(1), 143-175.");

        addChapterTitle(doc, "PHỤ LỤC: HƯỚNG DẪN TÁI LẬP THỰC NGHIỆM", true);
        int kSelected = summary != null ? summary.getKSelected() : 10;
        addBody(doc, "Toàn bộ mã nguồn, cấu hình Docker Hadoop 3.3.6 và kịch bản tự động hóa PowerShell được tổ chức trong kho lưu trữ dự án để tái lập đầy đủ kết quả:");
        addBullet(doc, "Bước 1 — Biên dịch và kiểm thử toàn bộ 2 module Maven qua Docker: .\\scripts\\build.ps1");
        addBullet(doc, "Bước 2 — Chạy Nhịp 1 (chuẩn bị mẫu phân tầng 50.000 câu hỏi, MapReduce TF-IDF và khảo sát K ∈ {8, 10, 12, 15}): .\\scripts\\run_phase1_ksweep.ps1");
        addBullet(doc, "Bước 3 — Chạy Nhịp 2 (đối chiếu 3 chế độ Shuffle, so sánh Random vs K-Means++, xuất dữ liệu Web Demo và biểu đồ PNG): .\\scripts\\run_phase2_benchmarks.ps1 -K " + kSelected);
        addBullet(doc, "Bước 4 — Biên dịch lại báo cáo Word tự động từ số liệu thực nghiệm: .\\scripts\\generate_report.ps1");
        addBullet(doc, "Bước 5 — Trình diễn trực tiếp Live Demo trên YARN (mẫu thật 5.000 câu hỏi): .\\scripts\\run_live_demo.ps1");
    }

    private static void addChapterTitle(XWPFDocument doc, String text, boolean pageBreakBefore) {
        XWPFParagraph p = doc.createParagraph();
        p.setPageBreak(pageBreakBefore);
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBefore(200);
        p.setSpacingAfter(160);
        setOutlineLevel(p, 0);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_CHAPTER, true, false, "1E3A8A");
        r.setText(text);
    }

    private static void addH2(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBefore(180);
        p.setSpacingAfter(100);
        p.setKeepNext(true);
        setOutlineLevel(p, 1);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_H2, true, false, "0F172A");
        r.setText(text);
    }

    private static void addH3(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setSpacingBefore(140);
        p.setSpacingAfter(80);
        p.setKeepNext(true);
        setOutlineLevel(p, 2);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_H3, true, false, "1E293B");
        r.setText(text);
    }

    private static void addBody(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setSpacingBefore(0);
        p.setSpacingAfter(100);
        p.setSpacingBetween(1.15);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_BODY, false, false, "111827");
        r.setText(text);
    }

    private static void addBullet(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.BOTH);
        p.setIndentationLeft(420);
        p.setIndentationHanging(220);
        p.setSpacingBefore(0);
        p.setSpacingAfter(80);
        p.setSpacingBetween(1.15);
        XWPFRun r = p.createRun();
        applyFont(r, SZ_BODY, false, false, "111827");
        r.setText("•  " + text);
    }

    private static void addCenteredLine(XWPFDocument doc,
                                        String text,
                                        int szHalfPts,
                                        boolean bold,
                                        boolean italic,
                                        String hexColor,
                                        int spacingAfter) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingBefore(60);
        p.setSpacingAfter(spacingAfter);
        XWPFRun r = p.createRun();
        applyFont(r, szHalfPts, bold, italic, hexColor);
        r.setText(text);
    }

    private static void applyFont(XWPFRun run,
                                  int szHalfPts,
                                  boolean bold,
                                  boolean italic,
                                  String hexColor) {
        run.setFontFamily(FONT_FAMILY);
        run.setBold(bold);
        run.setItalic(italic);
        if (hexColor != null) {
            run.setColor(hexColor);
        }

        CTRPr rPr = run.getCTR().isSetRPr() ? run.getCTR().getRPr() : run.getCTR().addNewRPr();
        CTFonts fonts = rPr.sizeOfRFontsArray() > 0 ? rPr.getRFontsArray(0) : rPr.addNewRFonts();
        fonts.setAscii(FONT_FAMILY);
        fonts.setHAnsi(FONT_FAMILY);
        fonts.setCs(FONT_FAMILY);
        fonts.setEastAsia(FONT_FAMILY);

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
        setMargin(cellMar.isSetLeft() ? cellMar.getLeft() : cellMar.addNewLeft(), 100);
        setMargin(cellMar.isSetRight() ? cellMar.getRight() : cellMar.addNewRight(), 100);

        // Header row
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

        // Data rows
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
        spacer.setSpacingAfter(80);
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

        double maxWidthPt = 445.0; // fits inside A4 with 1-inch margins
        double maxHeightPt = 310.0;
        double ratio = (double) img.getHeight() / img.getWidth();
        double widthPt = maxWidthPt;
        double heightPt = widthPt * ratio;
        if (heightPt > maxHeightPt) {
            heightPt = maxHeightPt;
            widthPt = heightPt / ratio;
        }

        XWPFParagraph imgPara = doc.createParagraph();
        imgPara.setAlignment(ParagraphAlignment.CENTER);
        imgPara.setSpacingBefore(100);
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
        capPara.setAlignment(ParagraphAlignment.CENTER);
        capPara.setSpacingBefore(0);
        capPara.setSpacingAfter(140);
        XWPFRun capRun = capPara.createRun();
        applyFont(capRun, SZ_CAPTION, false, true, "334155");
        capRun.setText(caption);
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
