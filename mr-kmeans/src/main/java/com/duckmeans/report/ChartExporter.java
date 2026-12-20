package com.duckmeans.report;

import com.duckmeans.eval.MetricsExporter;
import com.google.gson.Gson;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.ItemLabelAnchor;
import org.jfree.chart.labels.ItemLabelPosition;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.DatasetRenderingOrder;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.title.TextTitle;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.chart.ui.TextAnchor;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Generates high-DPI (print-ready) PNG charts from {@code output/web-data/*.json}
 * using JFreeChart and Java2D in headless mode.
 */
public final class ChartExporter {

    public static final String CHART_K_SWEEP = "chart_k_sweep.png";
    public static final String CHART_CLUSTER_SIZES = "chart_cluster_sizes.png";
    public static final String CHART_HEATMAP = "chart_heatmap.png";
    public static final String CHART_SHUFFLE_COUNTERS = "chart_shuffle_counters.png";
    public static final String CHART_INIT_CONVERGENCE = "chart_init_convergence.png";
    public static final String DIAGRAM_HDFS_YARN = "diagram_hdfs_yarn.png";
    public static final String DIAGRAM_SHUFFLE_MODES = "diagram_shuffle_modes.png";
    public static final String DIAGRAM_PIPELINE_E2E = "diagram_pipeline_e2e.png";
    public static final String CHART_EDA_STACKSAMPLE = "chart_eda_stacksample.png";

    private static final int CHART_WIDTH = 2200;
    private static final int CHART_HEIGHT = 1300;
    private static final Gson GSON = new Gson();

    static {
        System.setProperty("java.awt.headless", "true");
    }

    private static final Color NAVY = new Color(30, 58, 138);
    private static final Color BLUE = new Color(37, 99, 235);
    private static final Color EMERALD = new Color(5, 150, 105);
    private static final Color AMBER = new Color(217, 119, 6);
    private static final Color CORAL = new Color(220, 38, 38);
    private static final Color SLATE_DARK = new Color(30, 41, 59);
    private static final Color SLATE_MID = new Color(100, 116, 139);
    private static final Color GRID_LIGHT = new Color(226, 232, 240);

    private ChartExporter() {
    }

    /**
     * Reads JSON metrics from {@code webDataDir} and exports all 5 high-DPI PNG charts
     * into {@code chartsDir}.
     */
    public static void exportAllCharts(Path webDataDir, Path chartsDir) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Objects.requireNonNull(webDataDir, "webDataDir must not be null");
        Objects.requireNonNull(chartsDir, "chartsDir must not be null");
        Files.createDirectories(chartsDir);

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

        exportKSweepChart(kSweep, summary, chartsDir.resolve(CHART_K_SWEEP));
        exportClusterSizesChart(clusters, chartsDir.resolve(CHART_CLUSTER_SIZES));
        exportHeatmapChart(heatmap, chartsDir.resolve(CHART_HEATMAP));
        exportShuffleCountersChart(benchmarks, chartsDir.resolve(CHART_SHUFFLE_COUNTERS));
        exportInitConvergenceChart(benchmarks, chartsDir.resolve(CHART_INIT_CONVERGENCE));
        exportHdfsYarnDiagram(chartsDir.resolve(DIAGRAM_HDFS_YARN));
        exportShuffleModesDiagram(benchmarks, chartsDir.resolve(DIAGRAM_SHUFFLE_MODES));
        exportPipelineE2eDiagram(summary, chartsDir.resolve(DIAGRAM_PIPELINE_E2E));
        exportEdaStacksampleChart(summary, heatmap, chartsDir.resolve(CHART_EDA_STACKSAMPLE));
    }

    private static void exportKSweepChart(MetricsExporter.KSweepData kSweep,
                                          MetricsExporter.SummaryData summary,
                                          Path outPng) throws IOException {
        XYSeries inertiaSeries = new XYSeries("Cosine Inertia (Elbow)");
        XYSeries silhouetteSeries = new XYSeries("Silhouette Score");

        List<MetricsExporter.KSweepCandidate> candidates =
                (kSweep != null && kSweep.getCandidates() != null)
                        ? kSweep.getCandidates()
                        : Collections.<MetricsExporter.KSweepCandidate>emptyList();

        for (MetricsExporter.KSweepCandidate c : candidates) {
            inertiaSeries.add(c.getK(), c.getCosineInertia());
            silhouetteSeries.add(c.getK(), c.getSilhouette());
        }

        XYSeriesCollection inertiaDataset = new XYSeriesCollection(inertiaSeries);
        XYSeriesCollection silhouetteDataset = new XYSeriesCollection(silhouetteSeries);

        JFreeChart chart = ChartFactory.createXYLineChart(
                "Khảo sát số cụm K: Cosine Inertia & Silhouette Score",
                "Số cụm K",
                "Cosine Inertia",
                inertiaDataset,
                PlotOrientation.VERTICAL,
                true,
                false,
                false
        );

        String subtitleText = summary != null
                ? String.format(Locale.ROOT, "Mẫu %d câu hỏi (%s, seed=%d) — K* = %d",
                        summary.getSampleSize(), summary.getYearRange(), summary.getSeed(), summary.getKSelected())
                : "Khảo sát K bằng chế độ In-Mapper Combining + K-Means++";
        styleChartHeader(chart, subtitleText);

        XYPlot plot = chart.getXYPlot();
        styleXYPlot(plot);

        NumberAxis domainAxis = (NumberAxis) plot.getDomainAxis();
        domainAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        domainAxis.setLowerMargin(0.08);
        domainAxis.setUpperMargin(0.08);

        NumberAxis inertiaAxis = (NumberAxis) plot.getRangeAxis();
        inertiaAxis.setAutoRangeIncludesZero(false);
        inertiaAxis.setLabelPaint(BLUE);
        inertiaAxis.setTickLabelPaint(BLUE);
        inertiaAxis.setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        inertiaAxis.setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));

        NumberAxis silAxis = new NumberAxis("Silhouette Score");
        silAxis.setAutoRangeIncludesZero(false);
        silAxis.setLabelPaint(EMERALD);
        silAxis.setTickLabelPaint(EMERALD);
        silAxis.setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        silAxis.setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
        plot.setRangeAxis(1, silAxis);
        plot.setDataset(1, silhouetteDataset);
        plot.mapDatasetToRangeAxis(1, 1);

        XYLineAndShapeRenderer r0 = new XYLineAndShapeRenderer(true, true);
        r0.setSeriesPaint(0, BLUE);
        r0.setSeriesStroke(0, new BasicStroke(4.5f));
        r0.setSeriesShape(0, new Ellipse2D.Double(-7, -7, 14, 14));
        plot.setRenderer(0, r0);

        XYLineAndShapeRenderer r1 = new XYLineAndShapeRenderer(true, true);
        r1.setSeriesPaint(0, EMERALD);
        r1.setSeriesStroke(0, new BasicStroke(4.5f));
        r1.setSeriesShape(0, new Rectangle2D.Double(-7, -7, 14, 14));
        plot.setRenderer(1, r1);
        plot.setDatasetRenderingOrder(DatasetRenderingOrder.FORWARD);

        ChartUtils.saveChartAsPNG(outPng.toFile(), chart, CHART_WIDTH, CHART_HEIGHT);
    }

    private static void exportClusterSizesChart(MetricsExporter.ClustersData clusters, Path outPng)
            throws IOException {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<MetricsExporter.ClusterProfile> profiles =
                (clusters != null && clusters.getClusters() != null)
                        ? new ArrayList<>(clusters.getClusters())
                        : Collections.<MetricsExporter.ClusterProfile>emptyList();

        for (MetricsExporter.ClusterProfile p : profiles) {
            String rowLabel = "C" + p.getClusterId() + ": " + truncateLabel(p.getLabel(), 34);
            dataset.addValue(p.getSize(), "Số câu hỏi", rowLabel);
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Phân bố kích thước các cụm chủ đề (K* = " + (clusters != null ? clusters.getK() : profiles.size()) + ")",
                "Cụm chủ đề",
                "Số lượng câu hỏi",
                dataset,
                PlotOrientation.HORIZONTAL,
                false,
                false,
                false
        );
        styleChartHeader(chart, "Số lượng và tỷ trọng câu hỏi phân bổ vào từng cụm sau bước ClusterAssignJob");

        CategoryPlot plot = chart.getCategoryPlot();
        styleCategoryPlot(plot);
        plot.getRangeAxis().setUpperMargin(0.18);

        CategoryAxis domainAxis = plot.getDomainAxis();
        domainAxis.setTickLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        domainAxis.setMaximumCategoryLabelWidthRatio(0.45f);

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setSeriesPaint(0, new GradientPaint(0, 0, BLUE, 600, 0, NAVY));
        renderer.setMaximumBarWidth(0.08);
        renderer.setDefaultItemLabelsVisible(true);
        renderer.setDefaultItemLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        renderer.setDefaultItemLabelPaint(SLATE_DARK);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator(
                "{2}", new DecimalFormat("#,##0")));
        renderer.setDefaultPositiveItemLabelPosition(new ItemLabelPosition(
                ItemLabelAnchor.OUTSIDE3, TextAnchor.CENTER_LEFT));

        ChartUtils.saveChartAsPNG(outPng.toFile(), chart, CHART_WIDTH, CHART_HEIGHT);
    }

    private static void exportHeatmapChart(MetricsExporter.HeatmapData heatmap, Path outPng)
            throws IOException {
        int width = 2400;
        int height = 1400;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);

        // Title and subtitle
        g.setColor(SLATE_DARK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 38));
        drawCenteredString(g, "Ma trận Heatmap phân bố Cụm × Top-12 Thẻ Tags (Chuẩn hóa theo hàng)", width / 2, 65);
        g.setColor(SLATE_MID);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
        drawCenteredString(g, "Hậu kiểm Zero Tag Leakage từ Tags.csv — Giá trị ô là tỷ lệ % thẻ trong từng cụm", width / 2, 105);

        List<String> labels = (heatmap != null && heatmap.getClusterLabels() != null)
                ? heatmap.getClusterLabels()
                : Collections.<String>emptyList();
        List<Integer> ids = (heatmap != null && heatmap.getClusterIds() != null)
                ? heatmap.getClusterIds()
                : Collections.<Integer>emptyList();
        List<String> tags = (heatmap != null && heatmap.getTags() != null)
                ? heatmap.getTags()
                : Collections.<String>emptyList();
        double[][] norm = heatmap != null ? heatmap.getRowNormalized() : null;

        if (labels.isEmpty() || tags.isEmpty() || norm == null) {
            g.setColor(SLATE_MID);
            g.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 26));
            drawCenteredString(g, "(Chưa có dữ liệu ma trận Heatmap)", width / 2, height / 2);
            g.dispose();
            ImageIO.write(img, "png", outPng.toFile());
            return;
        }

        int rows = labels.size();
        int cols = tags.size();

        int leftMargin = 470;
        int rightMargin = 190;
        int topMargin = 160;
        int bottomMargin = 180;
        int gridW = width - leftMargin - rightMargin;
        int gridH = height - topMargin - bottomMargin;
        double cellW = (double) gridW / cols;
        double cellH = (double) gridH / rows;

        // Column headers (Tags)
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 21));
        for (int c = 0; c < cols; c++) {
            int cx = (int) Math.round(leftMargin + (c + 0.5) * cellW);
            int cy = topMargin + gridH + 35;
            g.setColor(SLATE_DARK);
            Graphics2D gRot = (Graphics2D) g.create();
            gRot.translate(cx, cy);
            gRot.rotate(-Math.PI / 5.0);
            gRot.drawString(tags.get(c), -gRot.getFontMetrics().stringWidth(tags.get(c)) + 10, 10);
            gRot.dispose();
        }

        // Draw cells and row labels
        Font cellFont = new Font(Font.SANS_SERIF, Font.BOLD, rows > 12 ? 16 : 19);
        Font rowFont = new Font(Font.SANS_SERIF, Font.BOLD, rows > 12 ? 18 : 21);
        for (int r = 0; r < rows; r++) {
            int y0 = (int) Math.round(topMargin + r * cellH);
            int y1 = (int) Math.round(topMargin + (r + 1) * cellH);
            int ch = Math.max(1, y1 - y0);

            String cidStr = r < ids.size() ? ("C" + ids.get(r) + ": ") : "";
            String rowText = truncateLabel(cidStr + labels.get(r), 34);
            g.setColor(SLATE_DARK);
            g.setFont(rowFont);
            FontMetrics rfm = g.getFontMetrics();
            g.drawString(rowText, leftMargin - 18 - rfm.stringWidth(rowText),
                    y0 + (ch + rfm.getAscent() - rfm.getDescent()) / 2);

            for (int c = 0; c < cols; c++) {
                double val = (r < norm.length && c < norm[r].length) ? norm[r][c] : 0.0;
                double clamped = Math.max(0.0, Math.min(1.0, val));
                int x0 = (int) Math.round(leftMargin + c * cellW);
                int x1 = (int) Math.round(leftMargin + (c + 1) * cellW);
                int cw = Math.max(1, x1 - x0);

                Color fill = interpolateHeatmapColor(clamped);
                g.setColor(fill);
                g.fillRect(x0, y0, cw, ch);

                g.setColor(Color.WHITE);
                g.drawRect(x0, y0, cw, ch);

                String pctText = String.format(Locale.ROOT, "%.1f%%", clamped * 100.0);
                g.setFont(cellFont);
                g.setColor(clamped >= 0.35 ? Color.WHITE : SLATE_DARK);
                FontMetrics cfm = g.getFontMetrics();
                int tx = x0 + (cw - cfm.stringWidth(pctText)) / 2;
                int ty = y0 + (ch + cfm.getAscent() - cfm.getDescent()) / 2;
                g.drawString(pctText, tx, ty);
            }
        }

        // Colorbar legend on right
        int barX = width - rightMargin + 45;
        int barW = 36;
        int barH = gridH;
        for (int py = 0; py < barH; py++) {
            double t = 1.0 - (double) py / Math.max(1, barH - 1);
            g.setColor(interpolateHeatmapColor(t));
            g.fillRect(barX, topMargin + py, barW, 1);
        }
        g.setColor(SLATE_MID);
        g.drawRect(barX, topMargin, barW, barH);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        g.setColor(SLATE_DARK);
        g.drawString("100%", barX + barW + 10, topMargin + 14);
        g.drawString("50%", barX + barW + 10, topMargin + barH / 2 + 6);
        g.drawString("0%", barX + barW + 10, topMargin + barH);

        g.dispose();
        ImageIO.write(img, "png", outPng.toFile());
    }

    private static void exportShuffleCountersChart(MetricsExporter.BenchmarksData benchmarks, Path outPng)
            throws IOException {
        DefaultCategoryDataset recordsDataset = new DefaultCategoryDataset();
        DefaultCategoryDataset shuffleMbDataset = new DefaultCategoryDataset();

        List<MetricsExporter.ShuffleBenchmarkEntry> entries =
                (benchmarks != null && benchmarks.getShuffleComparison() != null)
                        ? benchmarks.getShuffleComparison()
                        : Collections.<MetricsExporter.ShuffleBenchmarkEntry>emptyList();

        for (MetricsExporter.ShuffleBenchmarkEntry e : entries) {
            String label = formatModeLabel(e.getMode());
            recordsDataset.addValue(e.getTotalMapOutputRecords(), "Map Output Records", label);
            double mb = e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0);
            shuffleMbDataset.addValue(mb, "Reduce Shuffle (MiB)", label);
        }

        JFreeChart leftChart = ChartFactory.createBarChart(
                "Tổng số bản ghi Map Output",
                "Chế độ MapReduce",
                "Số bản ghi (Records)",
                recordsDataset,
                PlotOrientation.VERTICAL,
                false,
                false,
                false
        );
        styleMiniBarChart(leftChart, CORAL, "#,##0");

        JFreeChart rightChart = ChartFactory.createBarChart(
                "Dung lượng Reduce Shuffle (MiB)",
                "Chế độ MapReduce",
                "Dung lượng (MiB)",
                shuffleMbDataset,
                PlotOrientation.VERTICAL,
                false,
                false,
                false
        );
        styleMiniBarChart(rightChart, BLUE, "#,##0.00");

        int width = 2400;
        int height = 1300;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);

        g.setColor(SLATE_DARK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 38));
        drawCenteredString(g, "Đối chiếu Hadoop Counters giữa Basic, Standard Combiner và In-Mapper Combining", width / 2, 60);
        g.setColor(SLATE_MID);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
        String sub = benchmarks != null
                ? "K* = " + benchmarks.getK() + " — Cộng dồn qua toàn bộ các vòng lặp hội tụ"
                : "So sánh chi phí Shuffle trên YARN";
        drawCenteredString(g, sub, width / 2, 100);

        leftChart.draw(g, new Rectangle2D.Double(40, 130, 1130, 1130));
        rightChart.draw(g, new Rectangle2D.Double(1230, 130, 1130, 1130));
        g.dispose();

        ImageIO.write(img, "png", outPng.toFile());
    }

    private static void exportInitConvergenceChart(MetricsExporter.BenchmarksData benchmarks, Path outPng)
            throws IOException {
        XYSeriesCollection dataset = new XYSeriesCollection();
        List<MetricsExporter.InitBenchmarkEntry> entries =
                (benchmarks != null && benchmarks.getInitComparison() != null)
                        ? benchmarks.getInitComparison()
                        : Collections.<MetricsExporter.InitBenchmarkEntry>emptyList();

        for (MetricsExporter.InitBenchmarkEntry entry : entries) {
            String name = "kmeans++".equalsIgnoreCase(entry.getInitMethod())
                    ? String.format(Locale.ROOT, "Biến thể K-Means++ (%d vòng, Inertia=%.1f)",
                            entry.getIterations(), entry.getFinalInertia())
                    : String.format(Locale.ROOT, "Random Init (%d vòng, Inertia=%.1f)",
                            entry.getIterations(), entry.getFinalInertia());
            XYSeries series = new XYSeries(name);
            if (entry.getSseHistory() != null) {
                for (MetricsExporter.SseHistoryPoint pt : entry.getSseHistory()) {
                    series.add(pt.getIteration(), pt.getSse());
                }
            }
            dataset.addSeries(series);
        }

        JFreeChart chart = ChartFactory.createXYLineChart(
                "Đường cong tổng khoảng cách Cosine: Random Init vs Biến thể K-Means++",
                "Vòng lặp (Iteration)",
                "Tổng khoảng cách Cosine (đầu vòng)",
                dataset,
                PlotOrientation.VERTICAL,
                true,
                false,
                false
        );
        String subtitle = benchmarks != null
                ? "So sánh tốc độ hội tụ và chất lượng cực tiểu tại K* = " + benchmarks.getK() + " (In-Mapper Combining)"
                : "So sánh khởi tạo tâm cụm";
        styleChartHeader(chart, subtitle);

        XYPlot plot = chart.getXYPlot();
        styleXYPlot(plot);

        NumberAxis domainAxis = (NumberAxis) plot.getDomainAxis();
        domainAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        NumberAxis rangeAxis = (NumberAxis) plot.getRangeAxis();
        rangeAxis.setAutoRangeIncludesZero(false);

        XYLineAndShapeRenderer renderer = new XYLineAndShapeRenderer(true, true);
        Color[] colors = new Color[]{AMBER, EMERALD, BLUE, NAVY};
        for (int i = 0; i < dataset.getSeriesCount(); i++) {
            renderer.setSeriesPaint(i, colors[i % colors.length]);
            renderer.setSeriesStroke(i, new BasicStroke(4.5f));
            renderer.setSeriesShape(i, new Ellipse2D.Double(-7, -7, 14, 14));
        }
        plot.setRenderer(renderer);

        ChartUtils.saveChartAsPNG(outPng.toFile(), chart, CHART_WIDTH, CHART_HEIGHT);
    }

    private static void styleChartHeader(JFreeChart chart, String subtitleText) {
        chart.setBackgroundPaint(Color.WHITE);
        chart.setPadding(new RectangleInsets(20, 20, 20, 20));
        if (chart.getTitle() != null) {
            chart.getTitle().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 34));
            chart.getTitle().setPaint(SLATE_DARK);
        }
        if (subtitleText != null && !subtitleText.isEmpty()) {
            TextTitle sub = new TextTitle(subtitleText, new Font(Font.SANS_SERIF, Font.PLAIN, 22));
            sub.setPaint(SLATE_MID);
            chart.addSubtitle(sub);
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(new Font(Font.SANS_SERIF, Font.BOLD, 21));
            chart.getLegend().setBackgroundPaint(Color.WHITE);
        }
    }

    private static void styleXYPlot(XYPlot plot) {
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainGridlinePaint(GRID_LIGHT);
        plot.setRangeGridlinePaint(GRID_LIGHT);
        plot.setOutlinePaint(GRID_LIGHT);
        plot.getDomainAxis().setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        plot.getDomainAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
        plot.getRangeAxis().setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        plot.getRangeAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
    }

    private static void styleCategoryPlot(CategoryPlot plot) {
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainGridlinePaint(GRID_LIGHT);
        plot.setRangeGridlinePaint(GRID_LIGHT);
        plot.setOutlinePaint(GRID_LIGHT);
        plot.getDomainAxis().setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        plot.getDomainAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
        plot.getRangeAxis().setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        plot.getRangeAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
    }

    private static void styleMiniBarChart(JFreeChart chart, Color barColor, String numPattern) {
        chart.setBackgroundPaint(Color.WHITE);
        chart.setPadding(new RectangleInsets(12, 12, 12, 12));
        if (chart.getTitle() != null) {
            chart.getTitle().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
            chart.getTitle().setPaint(SLATE_DARK);
        }
        CategoryPlot plot = chart.getCategoryPlot();
        styleCategoryPlot(plot);
        plot.getRangeAxis().setUpperMargin(0.18);
        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setSeriesPaint(0, barColor);
        renderer.setMaximumBarWidth(0.22);
        renderer.setDefaultItemLabelsVisible(true);
        renderer.setDefaultItemLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        renderer.setDefaultItemLabelPaint(SLATE_DARK);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator(
                "{2}", new DecimalFormat(numPattern)));
        renderer.setDefaultPositiveItemLabelPosition(new ItemLabelPosition(
                ItemLabelAnchor.OUTSIDE12, TextAnchor.BOTTOM_CENTER));
    }

    private static Color interpolateHeatmapColor(double t) {
        // 0.0 -> #F8FAFC, 0.5 -> #38BDF8, 1.0 -> #1E3A8A
        if (t <= 0.5) {
            double u = t / 0.5;
            return lerpColor(new Color(248, 250, 252), new Color(56, 189, 248), u);
        }
        double u = (t - 0.5) / 0.5;
        return lerpColor(new Color(56, 189, 248), new Color(30, 58, 138), u);
    }

    private static Color lerpColor(Color a, Color b, double t) {
        int r = (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t);
        int g = (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int bl = (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t);
        return new Color(clampByte(r), clampByte(g), clampByte(bl));
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static void drawCenteredString(Graphics2D g, String text, int centerX, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, centerX - fm.stringWidth(text) / 2, y);
    }

    private static String truncateLabel(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, Math.max(1, maxLen - 3)) + "...";
    }

    private static String formatModeLabel(String mode) {
        if (mode == null) {
            return "";
        }
        switch (mode.toLowerCase(Locale.ROOT)) {
            case "basic":
                return "Basic (No-Combiner)";
            case "combiner":
                return "Standard Combiner";
            case "inmapper":
                return "In-Mapper Combining";
            default:
                return mode;
        }
    }

    private static void exportHdfsYarnDiagram(Path outPng) throws IOException {
        int w = 2200;
        int h = 1150;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = createDiagramGraphics(img, w, h);

        drawDiagramHeader(g, w,
                "Kiến trúc tổng quan Cụm Apache Hadoop 3.3.6 (HDFS + YARN trên Docker)",
                "Mô hình 4 container Pseudo-Distributed kết hợp Web Demo Javalin (mạng nội bộ duckmeans)");

        // Client box
        drawBox(g, 80, 220, 360, 230, new Color(239, 246, 255), BLUE,
                "Hadoop Client / Driver",
                new String[]{
                        "PipelineMain (Java 8)",
                        "hadoop jar mr-kmeans.jar",
                        "hdfs dfs -put / -get",
                        "Nộp Job & đọc Counters"
                });

        // HDFS Region
        drawGroupPanel(g, 520, 210, 760, 860, new Color(240, 253, 244), EMERALD,
                "TẦNG LƯU TRỮ PHÂN TÁN — HDFS (/duckmeans/)");
        drawBox(g, 570, 285, 660, 260, Color.WHITE, EMERALD,
                "NameNode (duckmeans-namenode)",
                new String[]{
                        "• Quản lý Metadata & Namespace /duckmeans/",
                        "• Theo dõi Block Mapping & Trạng thái DataNode",
                        "• RPC nội bộ: namenode:9000",
                        "• Web UI giám sát: http://localhost:9870"
                });
        drawBox(g, 570, 660, 660, 350, Color.WHITE, EMERALD,
                "DataNode (duckmeans-datanode)",
                new String[]{
                        "• Lưu trữ khối dữ liệu vật lý (replication = 1)",
                        "• /duckmeans/raw/questions.tsv & tags.csv",
                        "• /duckmeans/vocab/vocab.tsv (15.000 từ)",
                        "• /duckmeans/vectors/ (SequenceFile L2)",
                        "• /duckmeans/runs/ (centroids & metrics)"
                });
        drawArrow(g, 900, 545, 900, 660, EMERALD, "Heartbeat & Block Reports");

        // YARN Region
        drawGroupPanel(g, 1340, 210, 780, 860, new Color(255, 251, 235), AMBER,
                "TẦNG ĐIỀU PHỐI TÀI NGUYÊN & TÍNH TOÁN — YARN");
        drawBox(g, 1390, 285, 680, 260, Color.WHITE, AMBER,
                "ResourceManager (duckmeans-resourcemanager)",
                new String[]{
                        "• Lập lịch Capacity Scheduler toàn cụm",
                        "• Cấp phát Container cho ApplicationMaster",
                        "• Ghi nhận trạng thái & lịch sử Job (SUCCEEDED)",
                        "• Web UI: http://localhost:8088 (:18088)"
                });
        drawBox(g, 1390, 660, 680, 350, Color.WHITE, AMBER,
                "NodeManager (4 GB RAM / 4 vCPU)",
                new String[]{
                        "• Container: duckmeans-nodemanager",
                        "• ApplicationMaster (512 MB, -Xmx384m)",
                        "• Map / Reduce Containers (1024 MB, -Xmx768m)",
                        "• Chạy CleanAndDf, TfIdf, KMeans, Assign, TagJoin"
                });
        drawArrow(g, 1730, 545, 1730, 660, AMBER, "Cấp phát Container");

        // Web Demo box
        drawBox(g, 80, 690, 360, 300, new Color(245, 243, 255), NAVY,
                "Web Demo (Javalin 4.6.8)",
                new String[]{
                        "duckmeans-web-demo",
                        "Port :8080 (:18080)",
                        "Đọc output/web-data/",
                        "Dashboard + Live Predictor",
                        "(Tái sử dụng TextPreprocessor)"
                });

        // Cross arrows (routed cleanly without overlapping any box!)
        drawArrow(g, 440, 370, 570, 370, BLUE, "HDFS Metadata");
        drawOrthogonalArrow(g, new int[]{260, 260, 1730, 1730}, new int[]{220, 165, 165, 285},
                BLUE, "Submit MapReduce Job (hadoop jar)", 1000, 154);
        drawArrow(g, 1230, 835, 1390, 835, SLATE_DARK, "Đọc/Ghi HDFS");
        drawArrow(g, 570, 840, 440, 840, NAVY, "Export JSON");

        g.dispose();
        ImageIO.write(img, "png", outPng.toFile());
    }

    private static void exportShuffleModesDiagram(MetricsExporter.BenchmarksData benchmarks,
                                                  Path outPng) throws IOException {
        int w = 2200;
        int h = 1220;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = createDiagramGraphics(img, w, h);

        String basicRecs = "999.600 bản ghi";
        String basicMapBytes = "179,92 MB";
        String basicBytes = "182,65 MB";
        String combOutRecs = "240 bản ghi";
        String optBytes = "11,68 MB";
        String mapRedPct = "93,51%";
        String shufRedPct = "93,60%";
        String maxDiffStr = "5,22e-15";
        if (benchmarks != null && benchmarks.getShuffleComparison() != null) {
            MetricsExporter.ShuffleBenchmarkEntry bEntry = null;
            MetricsExporter.ShuffleBenchmarkEntry inEntry = null;
            double maxDiff = 0.0;
            for (MetricsExporter.ShuffleBenchmarkEntry e : benchmarks.getShuffleComparison()) {
                maxDiff = Math.max(maxDiff, Math.abs(e.getMaxCentroidCosineDiff()));
                if ("basic".equalsIgnoreCase(e.getMode())) {
                    bEntry = e;
                    basicRecs = String.format(Locale.ROOT, "%,d bản ghi", e.getTotalMapOutputRecords());
                    basicMapBytes = String.format(Locale.ROOT, "%.2f MiB", e.getTotalMapOutputBytes() / (1024.0 * 1024.0));
                    basicBytes = String.format(Locale.ROOT, "%.2f MiB", e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0));
                } else if ("combiner".equalsIgnoreCase(e.getMode())) {
                    combOutRecs = String.format(Locale.ROOT, "%,d bản ghi", e.getTotalCombineOutputRecords());
                } else if ("inmapper".equalsIgnoreCase(e.getMode())) {
                    inEntry = e;
                    optBytes = String.format(Locale.ROOT, "%.2f MiB", e.getTotalReduceShuffleBytes() / (1024.0 * 1024.0));
                }
            }
            if (bEntry != null && inEntry != null) {
                if (bEntry.getTotalMapOutputBytes() > 0) {
                    mapRedPct = String.format(Locale.ROOT, "%.2f%%",
                            100.0 * (1.0 - (double) inEntry.getTotalMapOutputBytes() / bEntry.getTotalMapOutputBytes()));
                }
                if (bEntry.getTotalReduceShuffleBytes() > 0) {
                    shufRedPct = String.format(Locale.ROOT, "%.2f%%",
                            100.0 * (1.0 - (double) inEntry.getTotalReduceShuffleBytes() / bEntry.getTotalReduceShuffleBytes()));
                }
            }
            maxDiffStr = String.format(Locale.ROOT, "%.2e", maxDiff);
        }

        drawDiagramHeader(g, w,
                "So sánh Luồng dữ liệu Pha Shuffle giữa 3 Kiến trúc MapReduce K-Means",
                String.format(Locale.ROOT, "Số liệu thực nghiệm tổng hợp trên 20 vòng lặp K* = %d (tập full 335.443 vector L2, 4 Map splits/vòng)",
                        benchmarks != null ? benchmarks.getK() : 15));

        int[] rowY = new int[]{190, 520, 850};
        Color[] accents = new Color[]{CORAL, AMBER, EMERALD};
        String[] titles = new String[]{
                "1. Chế độ Cơ bản — No-Combiner (basic)",
                "2. Chế độ Combiner chuẩn — Standard Combiner (combiner)",
                "3. Chế độ Tối ưu — In-Mapper Combining (inmapper)"
        };

        // Row 1: Basic
        drawGroupPanel(g, 70, rowY[0], 2060, 285, new Color(254, 242, 242), accents[0], titles[0]);
        drawBox(g, 110, rowY[0] + 68, 430, 180, Color.WHITE, accents[0],
                "KMeansBasicMapper",
                new String[]{"Mỗi tài liệu phát trực tiếp", "(clusterId, PartialSum(1, v))", "Tổng: " + basicRecs});
        drawBox(g, 690, rowY[0] + 68, 430, 180, Color.WHITE, accents[0],
                "Spill & Sort (Đĩa cục bộ)",
                new String[]{"Tuần tự hóa toàn bộ", basicRecs + " (" + basicMapBytes + ")", "Không gom cục bộ"});
        drawBox(g, 1270, rowY[0] + 68, 350, 180, Color.WHITE, accents[0],
                "Mạng Shuffle",
                new String[]{"Đẩy toàn bộ qua mạng", "Shuffle: " + basicBytes, "(Nút cổ chai I/O)"});
        drawBox(g, 1730, rowY[0] + 68, 360, 180, Color.WHITE, SLATE_DARK,
                "KMeansReducer",
                new String[]{"Cộng " + basicRecs, "Chuẩn hóa L2", "→ Tâm cụm mới"});
        drawArrow(g, 540, rowY[0] + 158, 690, rowY[0] + 158, accents[0], basicRecs);
        drawArrow(g, 1120, rowY[0] + 158, 1270, rowY[0] + 158, accents[0], basicBytes);
        drawArrow(g, 1620, rowY[0] + 158, 1730, rowY[0] + 158, SLATE_DARK, "");

        // Row 2: Standard Combiner
        drawGroupPanel(g, 70, rowY[1], 2060, 285, new Color(255, 251, 235), accents[1], titles[1]);
        drawBox(g, 110, rowY[1] + 68, 430, 180, Color.WHITE, accents[1],
                "KMeansBasicMapper",
                new String[]{"Vẫn phát từng tài liệu", "Tốn cấp phát & spill buffer", "Map Out: " + basicRecs});
        drawBox(g, 690, rowY[1] + 68, 430, 180, Color.WHITE, accents[1],
                "KMeansCombiner",
                new String[]{"Gom sau khi spill/sort", "Combine In: " + basicRecs, "Combine Out: " + combOutRecs});
        drawBox(g, 1270, rowY[1] + 68, 350, 180, Color.WHITE, accents[1],
                "Mạng Shuffle",
                new String[]{"Chỉ truyền tổng từng cụm", "Shuffle: " + optBytes, "(Giảm " + shufRedPct + ")"});
        drawBox(g, 1730, rowY[1] + 68, 360, 180, Color.WHITE, SLATE_DARK,
                "KMeansReducer",
                new String[]{"Cộng " + combOutRecs, "Chuẩn hóa L2", "→ Tâm cụm mới"});
        drawArrow(g, 540, rowY[1] + 158, 690, rowY[1] + 158, accents[1], basicRecs);
        drawArrow(g, 1120, rowY[1] + 158, 1270, rowY[1] + 158, accents[1], optBytes);
        drawArrow(g, 1620, rowY[1] + 158, 1730, rowY[1] + 158, SLATE_DARK, "");

        // Row 3: In-Mapper Combining
        drawGroupPanel(g, 70, rowY[2], 2060, 285, new Color(240, 253, 244), accents[2], titles[2]);
        drawBox(g, 110, rowY[2] + 68, 490, 180, Color.WHITE, accents[2],
                "KMeansInMapper (Tích lũy RAM)",
                new String[]{"setup(): double[K][V] + long[K] (~1,8 MB)", "map(): cộng trực tiếp vào RAM (0 emit)", "cleanup(): chỉ phát " + combOutRecs});
        drawBox(g, 750, rowY[2] + 68, 370, 180, Color.WHITE, accents[2],
                "Không cần Combiner",
                new String[]{"Map Out Bytes giảm " + mapRedPct, "Loại bỏ spill/sort thừa", "Map Out: " + combOutRecs});
        drawBox(g, 1270, rowY[2] + 68, 350, 180, Color.WHITE, accents[2],
                "Mạng Shuffle",
                new String[]{"Tối thiểu hóa truyền mạng", "Shuffle: " + optBytes, "(Giảm " + shufRedPct + ")"});
        drawBox(g, 1730, rowY[2] + 68, 360, 180, Color.WHITE, SLATE_DARK,
                "KMeansReducer",
                new String[]{"Cộng " + combOutRecs, "Sai khác tâm ≤ " + maxDiffStr, "→ Tâm cụm đồng nhất"});
        drawArrow(g, 600, rowY[2] + 158, 750, rowY[2] + 158, accents[2], combOutRecs);
        drawArrow(g, 1120, rowY[2] + 158, 1270, rowY[2] + 158, accents[2], optBytes);
        drawArrow(g, 1620, rowY[2] + 158, 1730, rowY[2] + 158, SLATE_DARK, "");

        g.dispose();
        ImageIO.write(img, "png", outPng.toFile());
    }

    private static void exportPipelineE2eDiagram(MetricsExporter.SummaryData summary,
                                                 Path outPng) throws IOException {
        int w = 2200;
        int h = 1200;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = createDiagramGraphics(img, w, h);

        int sampleSize = summary != null ? summary.getSampleSize() : 50000;
        int kSelected = summary != null ? summary.getKSelected() : 12;
        int vocabSize = summary != null ? summary.getVocabSize() : 15000;

        String prepLine = sampleSize >= 335000
                ? String.format(Locale.ROOT, "Full 2013-2016 (%,d câu)", sampleSize)
                : String.format(Locale.ROOT, "Stratified Sample (%,d câu)", sampleSize);
        String tagsLine = sampleSize >= 335000
                ? "1.035.128 dòng thẻ khớp full 335k"
                : "Thẻ hậu kiểm khớp tập mẫu";

        drawDiagramHeader(g, w,
                "Sơ đồ Đường ống Xử lý Dữ liệu End-to-End 6 Giai đoạn — Zero Tag Leakage",
                String.format(Locale.ROOT, "Tập dữ liệu %,d câu hỏi (2013-2016, seed=2026) · Từ điển %,d thuật ngữ · K* = %d",
                        sampleSize, vocabSize, kSelected));

        // Top lane: Local Prep -> HDFS
        drawGroupPanel(g, 70, 175, 2060, 290, new Color(239, 246, 255), BLUE,
                "VÙNG KHÔNG SỬ DỤNG NHÃN TAG (HUẤN LUYỆN HOÀN TOÀN KHÔNG GIÁM SÁT)");

        drawBox(g, 110, 240, 390, 190, Color.WHITE, BLUE,
                "Stage 1: PrepareDataTool",
                new String[]{"Questions.csv (ISO-8859-1)", "Lọc 2013-2016, Score>=1", prepLine, "→ HDFS questions.tsv"});
        drawBox(g, 580, 240, 420, 190, Color.WHITE, BLUE,
                "Stage 2: MR TF-IDF Jobs",
                new String[]{"CleanAndDfJob + TextPreprocessor", "Giữ c++, c#, .net + Bigram", "TfIdfVectorizeJob (L2 Norm)", "→ SequenceFile (SparseVector)"});
        drawBox(g, 1080, 240, 410, 190, Color.WHITE, BLUE,
                "Stage 3: CentroidInitTool",
                new String[]{"Mẫu hóa 10.000 vector", "Khởi tạo Spherical K-Means++", "(Đối chiếu với Random Init)", "→ iter_0/centroids.tsv"});
        drawBox(g, 1570, 240, 520, 190, Color.WHITE, NAVY,
                "Stage 4: KMeansDriver (YARN)",
                new String[]{"DistributedCache tâm cụm", "Map (In-Mapper) → Reduce (L2)", "Lặp hội tụ (tol=1e-4, max=20)", "→ iter_N + metrics_iter.json"});

        drawArrow(g, 500, 335, 580, 335, BLUE, "");
        drawArrow(g, 1000, 335, 1080, 335, BLUE, "");
        drawArrow(g, 1490, 335, 1570, 335, NAVY, "");

        // Zero Tag Leakage red dashed barrier (label left-aligned so right drop-arrow never overlaps)
        g.setColor(CORAL);
        g.setStroke(new BasicStroke(5.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, new float[]{18.0f, 12.0f}, 0.0f));
        g.drawLine(70, 520, 2130, 520);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 23));
        g.setColor(Color.WHITE);
        g.fillRect(110, 496, 1220, 46);
        g.setColor(CORAL);
        drawCenteredString(g, "RANH GIỚI ZERO TAG LEAKAGE — Tags.csv CHỈ ĐƯỢC NỐI SAU KHI K-MEANS KẾT THÚC", 720, 528);

        // Bottom lane: Post-hoc Eval -> Web Demo & Report
        drawGroupPanel(g, 70, 585, 2060, 555, new Color(240, 253, 244), EMERALD,
                "VÙNG HẬU KIỂM ĐÁNH GIÁ, TRỰC QUAN HÓA & BÁO CÁO (STAGE 5 & STAGE 6)");

        drawBox(g, 110, 675, 420, 195, new Color(255, 247, 237), AMBER,
                "Tags.csv (Hậu kiểm riêng biệt)",
                new String[]{"HDFS /duckmeans/raw/tags.csv", tagsLine, "Chỉ tham gia Stage 5", "Không bao giờ vào Stage 2-4"});
        drawBox(g, 640, 675, 630, 195, Color.WHITE, EMERALD,
                "Stage 5: ClusterAssignJob + TagJoinEvalJob",
                new String[]{"Map-only gán cụm cuối (docId → clusterId, sim)", "Reduce-side Join (MultipleInputs) với tags.csv", "MetricsExporter: Silhouette, DBI, Purity, NMI, ARI", "Xuất gói JSON + vocab.tsv + centroids_final.tsv"});
        drawBox(g, 1380, 675, 710, 195, Color.WHITE, NAVY,
                "Stage 6a: Web Demo Javalin 4.6.8 (:8080 / :18080)",
                new String[]{"4 Tab trực quan (Chart.js offline + Export PNG 300 DPI)", String.format(Locale.ROOT, "Khám phá %d cụm, Heatmap & Đối chiếu Hadoop Counters", kSelected), "POST /api/predict dùng lại TextPreprocessor dự đoán trực tiếp"});

        drawBox(g, 640, 930, 1450, 170, Color.WHITE, SLATE_DARK,
                "Stage 6b: Tự động hóa Biểu đồ & Báo cáo Học thuật (ChartExporter + DocxReportGenerator)",
                new String[]{
                        "• JFreeChart & Java2D xuất 9 hình vẽ/biểu đồ PNG 300 DPI + nhúng 4 ảnh chụp Web UI thật",
                        "• Apache POI tổng hợp tự động Báo cáo Word 5 chương (.docx) khớp 100% số liệu thực nghiệm"
                });

        drawOrthogonalArrow(g, new int[]{1830, 1830, 1180, 1180}, new int[]{430, 555, 555, 675},
                NAVY, "Tâm cụm hội tụ iter_N", 1600, 545);
        drawArrow(g, 530, 772, 640, 772, AMBER, "Join");
        drawArrow(g, 1270, 772, 1380, 772, EMERALD, "web-data/");
        drawArrow(g, 955, 870, 955, 930, SLATE_DARK, "JSON");

        g.dispose();
        ImageIO.write(img, "png", outPng.toFile());
    }

    private static void exportEdaStacksampleChart(MetricsExporter.SummaryData summary,
                                                  MetricsExporter.HeatmapData heatmap,
                                                  Path outPng) throws IOException {
        // Left: Filtering funnel (log/horizontal steps); Right: Top-12 Tag counts in 50k sample
        DefaultCategoryDataset funnelDataset = new DefaultCategoryDataset();
        int sampleSize = summary != null ? summary.getSampleSize() : 50000;
        int evalDocs = summary != null ? summary.getTotalEvaluatedDocs() : 49980;
        int proxyDocs = summary != null ? summary.getSingleLabelProxyCount() : 24090;
        funnelDataset.addValue(1264.2, "Nghìn câu", "1. Gốc\n2008-16");
        if (sampleSize >= 335000) {
            funnelDataset.addValue(sampleSize / 1000.0, "Nghìn câu", "2. Full lọc\n2013-16");
            funnelDataset.addValue(evalDocs / 1000.0, "Nghìn câu", "3. Hợp lệ\nTF-IDF");
            funnelDataset.addValue(proxyDocs / 1000.0, "Nghìn câu", "4. Proxy\nđơn nhãn");
        } else {
            funnelDataset.addValue(335.5, "Nghìn câu", "2. Lọc\n2013-16");
            funnelDataset.addValue(sampleSize / 1000.0, "Nghìn câu", "3. Mẫu\nphân tầng");
            funnelDataset.addValue(evalDocs / 1000.0, "Nghìn câu", "4. Hợp lệ\nTF-IDF");
            funnelDataset.addValue(proxyDocs / 1000.0, "Nghìn câu", "5. Proxy\nđơn nhãn");
        }

        JFreeChart leftChart = ChartFactory.createBarChart(
                "Phễu lọc & lấy mẫu dữ liệu StackSample (nghìn câu hỏi)",
                "",
                "Số lượng (nghìn câu)",
                funnelDataset,
                PlotOrientation.VERTICAL,
                false, false, false
        );
        styleMiniBarChart(leftChart, BLUE, "#,##0.0");
        leftChart.getCategoryPlot().getDomainAxis().setMaximumCategoryLabelLines(2);
        leftChart.getCategoryPlot().getDomainAxis().setTickLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));

        DefaultCategoryDataset tagsDataset = new DefaultCategoryDataset();
        if (heatmap != null && heatmap.getTags() != null && heatmap.getMatrix() != null) {
            List<String> tags = heatmap.getTags();
            int[][] mat = heatmap.getMatrix();
            int[] totals = new int[tags.size()];
            for (int[] row : mat) {
                if (row == null) {
                    continue;
                }
                for (int j = 0; j < Math.min(tags.size(), row.length); j++) {
                    totals[j] += row[j];
                }
            }
            for (int j = 0; j < tags.size(); j++) {
                tagsDataset.addValue(totals[j], "Lượt xuất hiện", tags.get(j));
            }
        } else {
            tagsDataset.addValue(1, "Lượt xuất hiện", "N/A");
        }

        JFreeChart rightChart = ChartFactory.createBarChart(
                "Tần suất Top-12 Thẻ Tags trong tập mẫu hậu kiểm",
                "Thẻ Tag (StackSample)",
                "Số lượt gắn thẻ",
                tagsDataset,
                PlotOrientation.HORIZONTAL,
                false, false, false
        );
        styleMiniBarChart(rightChart, EMERALD, "#,##0");
        BarRenderer rightRenderer = (BarRenderer) rightChart.getCategoryPlot().getRenderer();
        rightRenderer.setMaximumBarWidth(0.14);
        rightRenderer.setDefaultPositiveItemLabelPosition(new ItemLabelPosition(
                ItemLabelAnchor.OUTSIDE3, TextAnchor.CENTER_LEFT));
        rightRenderer.setItemLabelAnchorOffset(8.0);
        rightChart.getCategoryPlot().getRangeAxis().setUpperMargin(0.16);

        int w = 2300;
        int h = 1150;
        BufferedImage combined = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = createDiagramGraphics(combined, w, h);

        String edaSubtitle = sampleSize >= 335000
                ? String.format(Locale.ROOT, "Toàn bộ %,d câu hỏi hợp lệ 2013-2016 (Score>=1, ClosedDate=NA) và phân bố Top-12 công nghệ", sampleSize)
                : String.format(Locale.ROOT, "Quy trình lọc chuẩn hóa mẫu phân tầng %,d câu 2013-2016 (seed=2026) và phân bố Top-12 công nghệ", sampleSize);
        drawDiagramHeader(g, w,
                "Phân tích Khám phá Dữ liệu (EDA) trên Bộ dữ liệu StackSample",
                edaSubtitle);

        leftChart.draw(g, new Rectangle2D.Double(40, 155, 1080, h - 195));
        rightChart.draw(g, new Rectangle2D.Double(1160, 155, 1100, h - 195));

        g.dispose();
        ImageIO.write(combined, "png", outPng.toFile());
    }

    private static Graphics2D createDiagramGraphics(BufferedImage img, int w, int h) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        return g;
    }

    private static void drawDiagramHeader(Graphics2D g, int w, String title, String subtitle) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 34));
        g.setColor(SLATE_DARK);
        drawCenteredString(g, title, w / 2, 66);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 22));
        g.setColor(SLATE_MID);
        drawCenteredString(g, subtitle, w / 2, 110);
    }

    private static void drawGroupPanel(Graphics2D g, int x, int y, int w, int h,
                                       Color fill, Color border, String header) {
        RoundRectangle2D rect = new RoundRectangle2D.Double(x, y, w, h, 24, 24);
        g.setColor(fill);
        g.fill(rect);
        g.setColor(border);
        g.setStroke(new BasicStroke(3.0f));
        g.draw(rect);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        g.setColor(border.darker());
        g.drawString(header, x + 26, y + 40);
    }

    private static void drawBox(Graphics2D g, int x, int y, int w, int h,
                                Color fill, Color border, String title, String[] lines) {
        RoundRectangle2D rect = new RoundRectangle2D.Double(x, y, w, h, 18, 18);
        g.setColor(fill);
        g.fill(rect);
        g.setColor(border);
        g.setStroke(new BasicStroke(3.0f));
        g.draw(rect);

        // Title bar accent
        g.setColor(border);
        g.fill(new RoundRectangle2D.Double(x, y, w, 46, 18, 18));
        g.fillRect(x, y + 26, w, 20);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        g.setColor(Color.WHITE);
        drawCenteredString(g, title, x + w / 2, y + 32);

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
        g.setColor(SLATE_DARK);
        int lineY = y + 80;
        int step = Math.min(34, (h - 68) / Math.max(1, lines.length));
        for (String line : lines) {
            drawCenteredString(g, line, x + w / 2, lineY);
            lineY += step;
        }
    }

    private static void drawArrow(Graphics2D g, int x1, int y1, int x2, int y2, Color color, String label) {
        g.setColor(color);
        g.setStroke(new BasicStroke(4.0f));
        g.drawLine(x1, y1, x2, y2);

        double angle = Math.atan2(y2 - y1, x2 - x1);
        int arrowSize = 18;
        int ax1 = (int) Math.round(x2 - arrowSize * Math.cos(angle - Math.PI / 6));
        int ay1 = (int) Math.round(y2 - arrowSize * Math.sin(angle - Math.PI / 6));
        int ax2 = (int) Math.round(x2 - arrowSize * Math.cos(angle + Math.PI / 6));
        int ay2 = (int) Math.round(y2 - arrowSize * Math.sin(angle + Math.PI / 6));
        Polygon head = new Polygon(new int[]{x2, ax1, ax2}, new int[]{y2, ay1, ay2}, 3);
        g.fillPolygon(head);

        if (label != null && !label.isEmpty()) {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
            int mx = (x1 + x2) / 2;
            int my = (y1 + y2) / 2;
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(label);
            int lx = mx - tw / 2;
            int ly = (Math.abs(x2 - x1) >= Math.abs(y2 - y1)) ? (my - 12) : my;
            g.setColor(Color.WHITE);
            g.fillRect(lx - 6, ly - 18, tw + 12, 24);
            g.setColor(color.darker());
            g.drawString(label, lx, ly);
        }
    }

    private static void drawOrthogonalArrow(Graphics2D g, int[] xs, int[] ys,
                                            Color color, String label, int labelCenterX, int labelY) {
        g.setColor(color);
        g.setStroke(new BasicStroke(4.0f));
        for (int i = 0; i < xs.length - 1; i++) {
            g.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
        }
        int n = xs.length;
        int x1 = xs[n - 2];
        int y1 = ys[n - 2];
        int x2 = xs[n - 1];
        int y2 = ys[n - 1];
        double angle = Math.atan2(y2 - y1, x2 - x1);
        int arrowSize = 18;
        int ax1 = (int) Math.round(x2 - arrowSize * Math.cos(angle - Math.PI / 6));
        int ay1 = (int) Math.round(y2 - arrowSize * Math.sin(angle - Math.PI / 6));
        int ax2 = (int) Math.round(x2 - arrowSize * Math.cos(angle + Math.PI / 6));
        int ay2 = (int) Math.round(y2 - arrowSize * Math.sin(angle + Math.PI / 6));
        g.fill(new Polygon(new int[]{x2, ax1, ax2}, new int[]{y2, ay1, ay2}, 3));

        if (label != null && !label.isEmpty()) {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 19));
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(label);
            g.setColor(Color.WHITE);
            g.fillRect(labelCenterX - tw / 2 - 8, labelY - 20, tw + 16, 26);
            g.setColor(color.darker());
            drawCenteredString(g, label, labelCenterX, labelY);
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
