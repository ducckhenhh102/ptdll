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
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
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

    private static final int CHART_WIDTH = 2200;
    private static final int CHART_HEIGHT = 1300;
    private static final Gson GSON = new Gson();

    private static final Color NAVY = new Color(30, 58, 138);
    private static final Color BLUE = new Color(37, 99, 235);
    private static final Color EMERALD = new Color(5, 150, 105);
    private static final Color AMBER = new Color(217, 119, 6);
    private static final Color CORAL = new Color(220, 38, 38);
    private static final Color SLATE_DARK = new Color(30, 41, 59);
    private static final Color SLATE_MID = new Color(100, 116, 139);
    private static final Color GRID_LIGHT = new Color(226, 232, 240);

    static {
        System.setProperty("java.awt.headless", "true");
    }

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
            shuffleMbDataset.addValue(mb, "Reduce Shuffle (MB)", label);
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
                "Dung lượng Reduce Shuffle (MB)",
                "Chế độ MapReduce",
                "Dung lượng (MB)",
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
                    ? String.format(Locale.ROOT, "Spherical K-Means++ (%d vòng, Inertia=%.1f)",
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
                "Đường cong hội tụ Cosine SSE: Random Init vs Spherical K-Means++",
                "Vòng lặp (Iteration)",
                "Cosine SSE (Inertia)",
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

    private static <T> T readJsonOptional(Path file, Class<T> clazz) throws IOException {
        if (file == null || !Files.isRegularFile(file)) {
            return null;
        }
        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return GSON.fromJson(json, clazz);
    }
}
