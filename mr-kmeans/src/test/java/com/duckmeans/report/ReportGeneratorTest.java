package com.duckmeans.report;

import com.duckmeans.cli.PipelineMain;
import com.duckmeans.eval.MetricsExporter;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportGeneratorTest {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final byte[] PNG_MAGIC = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    @TempDir
    Path tempDir;

    @Test
    void chartExporterAndDocxGeneratorProduceValidArtifacts() throws Exception {
        Path webDataDir = tempDir.resolve("web-data");
        Path chartsDir = tempDir.resolve("charts");
        Path screenshotsDir = tempDir.resolve("screenshots");
        Files.createDirectories(webDataDir);
        Files.createDirectories(screenshotsDir);

        writeFixtures(webDataDir);

        ChartExporter.exportAllCharts(webDataDir, chartsDir);

        List<String> expectedCharts = Arrays.asList(
                "chart_k_sweep.png",
                "chart_cluster_sizes.png",
                "chart_heatmap.png",
                "chart_shuffle_counters.png",
                "chart_init_convergence.png",
                "diagram_hdfs_yarn.png",
                "diagram_shuffle_modes.png",
                "diagram_pipeline_e2e.png",
                "chart_eda_stacksample.png"
        );
        for (String name : expectedCharts) {
            Path chartPath = chartsDir.resolve(name);
            assertTrue(Files.isRegularFile(chartPath), "Missing chart: " + name);
            byte[] bytes = Files.readAllBytes(chartPath);
            assertTrue(bytes.length > 1024, "Chart too small: " + name + " (" + bytes.length + " bytes)");
            assertArrayEquals(PNG_MAGIC, Arrays.copyOf(bytes, 8), "Invalid PNG magic header for " + name);
        }

        // First generate without screenshots (empty screenshotsDir)
        Path outDocxNoScreens = tempDir.resolve("report_no_screens.docx");
        DocxReportGenerator.generate(webDataDir, chartsDir, screenshotsDir, outDocxNoScreens);
        assertTrue(Files.isRegularFile(outDocxNoScreens));

        try (InputStream in = Files.newInputStream(outDocxNoScreens);
             XWPFDocument doc = new XWPFDocument(in)) {

            assertTrue(doc.getAllPictures().size() >= 9,
                    "Expected at least 9 embedded charts & diagrams, found " + doc.getAllPictures().size());
            assertTrue(doc.getTables().size() >= 12,
                    "Expected at least 12 tables (cover + front + chapter tables + code boxes), found " + doc.getTables().size());

            CTSectPr sectPr = doc.getDocument().getBody().getSectPr();
            assertNotNull(sectPr, "CTSectPr must exist");
            CTPageSz pgSz = sectPr.getPgSz();
            assertNotNull(pgSz, "CTPageSz must exist");
            assertEquals(BigInteger.valueOf(11909), pgSz.getW());
            assertEquals(BigInteger.valueOf(16834), pgSz.getH());

            CTPageMar pgMar = sectPr.getPgMar();
            assertNotNull(pgMar, "CTPageMar must exist");
            assertEquals(BigInteger.valueOf(1440), pgMar.getTop());
            assertEquals(BigInteger.valueOf(1440), pgMar.getBottom());
            assertEquals(BigInteger.valueOf(1440), pgMar.getLeft());
            assertEquals(BigInteger.valueOf(1440), pgMar.getRight());

            String fullText = extractAllText(doc);
            assertTrue(doc.getHeaderList().isEmpty(), "Document must not include page running headers");
            assertFalse(fullText.contains("LỜI CAM ĐOAN"), "LỜI CAM ĐOAN must be omitted");
            assertFalse(fullText.contains("LỜI CẢM ƠN"), "LỜI CẢM ƠN must be omitted");
            assertFalse(fullText.contains("PHỤ LỤC"), "PHỤ LỤC must be omitted");
            assertTrue(fullText.contains("MỤC LỤC"), "Missing MỤC LỤC");
            assertTrue(fullText.contains("DANH MỤC TỪ VIẾT TẮT"), "Missing DANH MỤC TỪ VIẾT TẮT");
            assertTrue(fullText.contains("DANH MỤC BẢNG BIỂU"), "Missing DANH MỤC BẢNG BIỂU");
            assertTrue(fullText.contains("DANH MỤC HÌNH VẼ"), "Missing DANH MỤC HÌNH VẼ");
            assertFalse(fullText.contains("Lưu ý khi mở bằng Microsoft Word"),
                    "TOC must not contain informal grey instruction hint");
            assertFalse(fullText.contains("Tóm lược nhanh cấu trúc 5 chương chính"),
                    "TOC must not contain informal 6-bullet summary");
            String bodyXml = doc.getDocument().getBody().xmlText();
            assertTrue(bodyXml.contains("TOC \\o \"1-3\" \\h \\z \\u"),
                    "Missing standard OOXML TOC complex field instruction");
            assertTrue(bodyXml.contains("CaptionTable,4"),
                    "Missing List of Tables OOXML TOC instruction");
            assertTrue(bodyXml.contains("CaptionFigure,4"),
                    "Missing List of Figures OOXML TOC instruction");
            assertTrue(fullText.contains("CHƯƠNG 1"), "Missing CHƯƠNG 1");
            assertTrue(fullText.contains("CHƯƠNG 2"), "Missing CHƯƠNG 2");
            assertTrue(fullText.contains("CHƯƠNG 3"), "Missing CHƯƠNG 3");
            assertTrue(fullText.contains("CHƯƠNG 4"), "Missing CHƯƠNG 4");
            assertTrue(fullText.contains("CHƯƠNG 5"), "Missing CHƯƠNG 5");
            assertTrue(fullText.contains("Bảng 2.1:"), "Missing Bảng 2.1");
            assertTrue(fullText.contains("Bảng 2.2:"), "Missing Bảng 2.2");
            assertTrue(fullText.contains("Bảng 4.3:"), "Missing numbered table caption Bảng 4.3");
            assertTrue(fullText.contains("Bảng 4.6:"), "Missing iteration milestone table Bảng 4.6");
            assertTrue(fullText.contains("Hình 2.1:"), "Missing diagram caption Hình 2.1");
            assertTrue(fullText.contains("Hình 3.1:"), "Missing diagram caption Hình 3.1");
            assertTrue(fullText.contains("CC BY-SA 3.0"), "Missing CC BY-SA 3.0 citation");
            assertTrue(fullText.contains("StackSample"), "Missing StackSample citation");
            assertTrue(fullText.contains("0,2145"), "Missing fixture Silhouette value 0,2145");
            assertTrue(fullText.contains("0,6840"), "Missing fixture Purity value 0,6840");
            assertTrue(fullText.contains("inmapper"), "Missing inmapper mode reference");
            assertTrue(fullText.contains("kmeans++"), "Missing kmeans++ reference");
            assertTrue(fullText.contains("MiB"), "Missing MiB unit in Shuffle benchmark");
            assertTrue(fullText.contains("9 lớp kiểm thử"), "Missing exact 9 test classes count");
            assertTrue(fullText.contains("3 câu hỏi đại diện của cụm dự đoán"),
                    "Missing accurate PredictorService representative questions wording");
            assertTrue(fullText.contains("Lập trình Java & Spring Boot"), "Missing custom cluster label");
            assertTrue(fullText.contains("5,22 × 10⁻¹⁵"),
                    "Section 4.3 prose should report non-zero max centroid cosine diff 5,22 × 10⁻¹⁵");
            assertFalse(fullText.contains("chiến thắng toàn diện"),
                    "Must avoid exaggerated phrasing");
            assertFalse(fullText.contains("ô ngoài đường chéo"),
                    "Must not refer to off-diagonal cells for unordered cluster/tag matrix");
            assertTrue(fullText.contains("315,8 MiB"), "Missing exact /duckmeans/cleaned/docs/ size");
            assertTrue(fullText.contains("/duckmeans/cleaned/df_tmp/"), "Missing /duckmeans/cleaned/df_tmp/ row");
            assertTrue(fullText.contains("tag_counts/"), "Missing tag_counts/ directory in Bảng 3.5");
            assertFalse(fullText.contains("eval/assign"), "Must not reference obsolete eval/assign path");
            assertFalse(fullText.contains("cận dưới O(S · K)"), "Must not use O(...) as lower bound");
            assertFalse(fullText.contains("tf_{t,d}"), "Inline math subscripts must be rendered via Word subscript runs");
            assertFalse(fullText.contains("Δ_max^(t)"), "Inline math superscripts must be rendered via Word superscript runs");
            assertTrue(fullText.contains("25 byte"), "Minh họa 3.1 must report exact 25-byte VInt+float layout");
            assertFalse(fullText.contains("Tổng 23 byte"), "Obsolete 23-byte example must be removed");
            assertFalse(fullText.contains("giữ toàn bộ thẻ khi xây dựng Heatmap"),
                    "Must accurately describe 12-column Top-12 Heatmap");
            assertTrue(bodyXml.contains("oMathPara"),
                    "Missing native Word OMML equations in Chapter 2");
        }

        // Second generate with a sample screenshot PNG present
        createDummyScreenshot(screenshotsDir.resolve("01_namenode_ui.png"));
        Path outDocxWithScreens = tempDir.resolve("report_with_screens.docx");
        DocxReportGenerator.generate(webDataDir, chartsDir, screenshotsDir, outDocxWithScreens);

        try (InputStream in = Files.newInputStream(outDocxWithScreens);
             XWPFDocument doc = new XWPFDocument(in)) {
            assertTrue(doc.getAllPictures().size() >= 10,
                    "Expected at least 10 embedded images (9 charts/diagrams + 1 screenshot), found "
                            + doc.getAllPictures().size());
            String screenText = extractAllText(doc);
            assertTrue(screenText.contains("Giao diện HDFS NameNode Web UI"),
                    "Expected friendly Vietnamese caption for namenode screenshot");
            assertFalse(screenText.contains("(01_namenode_ui.png)"),
                    "Must not leak raw screenshot filename in caption");
        }
    }

    @Test
    void pipelineMainCliSupportsHelpChartsAndReport() throws Exception {
        Path webDataDir = tempDir.resolve("cli-web-data");
        Path chartsDir = tempDir.resolve("cli-charts");
        Path screenshotsDir = tempDir.resolve("cli-screens");
        Path outDocx = tempDir.resolve("cli-report.docx");
        Files.createDirectories(webDataDir);
        Files.createDirectories(screenshotsDir);
        writeFixtures(webDataDir);

        PipelineMain.main(new String[]{"--help"});
        PipelineMain.main(new String[]{
                "charts",
                "--web-data-dir", webDataDir.toString(),
                "--charts-dir", chartsDir.toString()
        });
        PipelineMain.main(new String[]{
                "report",
                "--web-data-dir", webDataDir.toString(),
                "--charts-dir", chartsDir.toString(),
                "--screenshots-dir", screenshotsDir.toString(),
                "--out", outDocx.toString()
        });

        assertTrue(Files.isRegularFile(chartsDir.resolve("chart_k_sweep.png")));
        assertTrue(Files.isRegularFile(outDocx));
        try (InputStream in = Files.newInputStream(outDocx);
             XWPFDocument doc = new XWPFDocument(in)) {
            assertTrue(doc.getAllPictures().size() >= 5);
        }

        Path outPptx = tempDir.resolve("cli-slides.pptx");
        PipelineMain.main(new String[]{
                "slides",
                "--web-data-dir", webDataDir.toString(),
                "--charts-dir", chartsDir.toString(),
                "--screenshots-dir", screenshotsDir.toString(),
                "--out", outPptx.toString()
        });
        assertTrue(Files.isRegularFile(outPptx));
        try (InputStream in = Files.newInputStream(outPptx);
             XMLSlideShow ppt = new XMLSlideShow(in)) {
            assertEquals(13, ppt.getSlides().size(), "Expected 13 defense slides");
            assertEquals(960, ppt.getPageSize().width);
            assertEquals(540, ppt.getPageSize().height);
            assertTrue(ppt.getPictureData().size() >= 9,
                    "Expected at least 9 embedded PNG charts/diagrams in slides");
            for (XSLFSlide s : ppt.getSlides()) {
                assertNotNull(s.getNotes(), "Every slide must have Presenter View speaker notes");
            }
        }
    }

    private static void writeFixtures(Path webDataDir) throws IOException {
        List<String> topTags = Arrays.asList("java", "python", "javascript", "sql");

        MetricsExporter.SummaryData summary = new MetricsExporter.SummaryData(
                50000,
                "2013-2016",
                2026L,
                15000,
                10,
                "kmeans++",
                "inmapper",
                12,
                true,
                38421.75,
                0.2145,
                2.3180,
                0.6840,
                0.5120,
                0.4410,
                0.5180,
                24500,
                49850,
                topTags
        );
        Files.write(webDataDir.resolve("summary.json"), GSON.toJson(summary).getBytes(StandardCharsets.UTF_8));

        MetricsExporter.KSweepData kSweep = new MetricsExporter.KSweepData(Arrays.asList(
                new MetricsExporter.KSweepCandidate(8, 11, true, 39810.50, 0.1980, 2.4800, 0.6420, 0.4890, 0.4150, 0.4910, 42000L),
                new MetricsExporter.KSweepCandidate(10, 12, true, 38421.75, 0.2145, 2.3180, 0.6840, 0.5120, 0.4410, 0.5180, 45500L),
                new MetricsExporter.KSweepCandidate(12, 14, true, 37290.10, 0.2090, 2.3650, 0.6950, 0.5180, 0.4360, 0.5210, 51000L),
                new MetricsExporter.KSweepCandidate(15, 16, true, 35980.40, 0.1940, 2.4910, 0.7110, 0.5210, 0.4220, 0.5230, 59800L)
        ));
        Files.write(webDataDir.resolve("k_sweep.json"), GSON.toJson(kSweep).getBytes(StandardCharsets.UTF_8));

        MetricsExporter.ClusterProfile c0 = new MetricsExporter.ClusterProfile(
                0,
                "Lập trình Java & Spring Boot",
                18500,
                37.11,
                Arrays.asList(
                        new MetricsExporter.KeywordWeight("java", 0.421),
                        new MetricsExporter.KeywordWeight("spring", 0.312),
                        new MetricsExporter.KeywordWeight("hibernate", 0.198)
                ),
                Arrays.asList(
                        new MetricsExporter.TagCount("java", 14200),
                        new MetricsExporter.TagCount("spring", 4800)
                ),
                Collections.singletonList(
                        new MetricsExporter.RepresentativeQuestion(
                                10010,
                                "How to configure Spring Boot DataSource with HikariCP",
                                42,
                                2015,
                                0.8842,
                                Arrays.asList("java", "spring")
                        )
                )
        );
        MetricsExporter.ClusterProfile c1 = new MetricsExporter.ClusterProfile(
                1,
                "Python, Pandas & Phân tích Dữ liệu",
                16350,
                32.80,
                Arrays.asList(
                        new MetricsExporter.KeywordWeight("python", 0.455),
                        new MetricsExporter.KeywordWeight("pandas", 0.330),
                        new MetricsExporter.KeywordWeight("dataframe", 0.240)
                ),
                Arrays.asList(
                        new MetricsExporter.TagCount("python", 13500),
                        new MetricsExporter.TagCount("pandas", 5100)
                ),
                Collections.singletonList(
                        new MetricsExporter.RepresentativeQuestion(
                                20020,
                                "Merge two pandas DataFrames on multiple columns",
                                68,
                                2016,
                                0.8975,
                                Arrays.asList("python", "pandas")
                        )
                )
        );
        MetricsExporter.ClusterProfile c2 = new MetricsExporter.ClusterProfile(
                2,
                "Phát triển Web Frontend (JavaScript/CSS)",
                15000,
                30.09,
                Arrays.asList(
                        new MetricsExporter.KeywordWeight("javascript", 0.410),
                        new MetricsExporter.KeywordWeight("jquery", 0.295),
                        new MetricsExporter.KeywordWeight("ajax", 0.215)
                ),
                Arrays.asList(
                        new MetricsExporter.TagCount("javascript", 11900),
                        new MetricsExporter.TagCount("jquery", 6200)
                ),
                Collections.singletonList(
                        new MetricsExporter.RepresentativeQuestion(
                                30030,
                                "Async AJAX call inside JavaScript loop",
                                31,
                                2014,
                                0.8610,
                                Arrays.asList("javascript", "jquery")
                        )
                )
        );

        MetricsExporter.ClustersData clusters = new MetricsExporter.ClustersData(
                10,
                Arrays.asList(c0, c1, c2)
        );
        Files.write(webDataDir.resolve("clusters.json"), GSON.toJson(clusters).getBytes(StandardCharsets.UTF_8));

        MetricsExporter.HeatmapData heatmap = new MetricsExporter.HeatmapData(
                Arrays.asList(0, 1, 2),
                Arrays.asList(c0.getLabel(), c1.getLabel(), c2.getLabel()),
                topTags,
                new int[][]{
                        {14200, 120, 95, 410},
                        {180, 13500, 110, 320},
                        {150, 90, 11900, 210}
                },
                new double[][]{
                        {0.9578, 0.0081, 0.0064, 0.0277},
                        {0.0128, 0.9568, 0.0078, 0.0227},
                        {0.0121, 0.0073, 0.9636, 0.0170}
                }
        );
        Files.write(webDataDir.resolve("heatmap.json"), GSON.toJson(heatmap).getBytes(StandardCharsets.UTF_8));

        MetricsExporter.BenchmarksData benchmarks = new MetricsExporter.BenchmarksData(
                10,
                Arrays.asList(
                        new MetricsExporter.ShuffleBenchmarkEntry("basic", 12, 74200L, 598200L, 598200L, 198450000L, 0L, 0L, 189120000L, 38421.75, 5.22e-15),
                        new MetricsExporter.ShuffleBenchmarkEntry("combiner", 12, 58100L, 598200L, 598200L, 198450000L, 598200L, 3600L, 14250000L, 38421.75, 3.11e-15),
                        new MetricsExporter.ShuffleBenchmarkEntry("inmapper", 12, 45500L, 598200L, 240L, 4820000L, 0L, 0L, 4910000L, 38421.75, 0.0)
                ),
                Arrays.asList(
                        new MetricsExporter.InitBenchmarkEntry(
                                "random", 18, true, 39610.20, 0.6310, 0.4790, 68400L,
                                Arrays.asList(
                                        new MetricsExporter.SseHistoryPoint(1, 44200.0, 0.18),
                                        new MetricsExporter.SseHistoryPoint(2, 41500.0, 0.09),
                                        new MetricsExporter.SseHistoryPoint(3, 39950.0, 0.03),
                                        new MetricsExporter.SseHistoryPoint(4, 39610.2, 0.00008)
                                )
                        ),
                        new MetricsExporter.InitBenchmarkEntry(
                                "kmeans++", 12, true, 38421.75, 0.6840, 0.5120, 45500L,
                                Arrays.asList(
                                        new MetricsExporter.SseHistoryPoint(1, 41200.0, 0.12),
                                        new MetricsExporter.SseHistoryPoint(2, 39100.0, 0.04),
                                        new MetricsExporter.SseHistoryPoint(3, 38421.75, 0.00005)
                                )
                        )
                )
        );
        Files.write(webDataDir.resolve("benchmarks.json"), GSON.toJson(benchmarks).getBytes(StandardCharsets.UTF_8));
    }

    private static void createDummyScreenshot(Path path) throws IOException {
        BufferedImage img = new BufferedImage(800, 450, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(240, 245, 250));
        g.fillRect(0, 0, 800, 450);
        g.setColor(new Color(30, 64, 175));
        g.fillRect(0, 0, 800, 60);
        g.dispose();
        ImageIO.write(img, "png", path.toFile());
    }

    private static String extractAllText(XWPFDocument doc) {
        StringBuilder sb = new StringBuilder();
        for (XWPFParagraph p : doc.getParagraphs()) {
            sb.append(p.getText()).append('\n');
        }
        for (XWPFTable table : doc.getTables()) {
            for (XWPFTableRow row : table.getRows()) {
                for (XWPFTableCell cell : row.getTableCells()) {
                    sb.append(cell.getText()).append('\t');
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }
}
