package com.duckmeans.cli;

import com.duckmeans.eval.ClusterAssignJob;
import com.duckmeans.eval.MetricsExporter;
import com.duckmeans.eval.TagJoinEvalJob;
import com.duckmeans.kmeans.CentroidIO;
import com.duckmeans.kmeans.CentroidInitTool;
import com.duckmeans.kmeans.KMeansDriver;
import com.duckmeans.prep.PrepareDataTool;
import com.duckmeans.report.ChartExporter;
import com.duckmeans.report.DocxReportGenerator;
import com.duckmeans.report.PptxSlideGenerator;
import com.duckmeans.tfidf.CleanAndDfJob;
import com.duckmeans.tfidf.TfIdfVectorizeJob;
import com.google.gson.Gson;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Unified CLI entrypoint for the MR-KMeans Hadoop MapReduce pipeline,
 * benchmark aggregation, JFreeChart PNG export, and Apache POI Word report generation.
 */
public final class PipelineMain {

    private static final Gson GSON = new Gson();

    private PipelineMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args == null || args.length == 0) {
            printHelp();
            System.exit(1);
            return;
        }

        String first = args[0].trim();
        if ("--help".equals(first) || "-h".equals(first) || "help".equals(first)) {
            printHelp();
            return;
        }

        String cmd = first.toLowerCase(Locale.ROOT);
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        if (hasHelpFlag(subArgs)) {
            printHelp();
            return;
        }

        switch (cmd) {
            case "prepare":
                PrepareDataTool.main(subArgs);
                break;
            case "charts":
                runCharts(subArgs);
                break;
            case "report":
                runReport(subArgs);
                break;
            case "slides":
                runSlides(subArgs);
                break;
            case "tfidf":
            case "init":
            case "kmeans":
            case "eval":
            case "phase1-export":
            case "phase2-export":
                HadoopDispatcher.dispatch(cmd, subArgs);
                break;
            default:
                // Allow Hadoop generic options (-D...) before the subcommand
                if (first.startsWith("-")) {
                    HadoopDispatcher.dispatchWithGenericOptions(args);
                } else {
                    System.err.println("Unknown subcommand: " + cmd);
                    printHelp();
                    System.exit(1);
                }
        }
    }

    private static final class HadoopDispatcher {
        static void dispatchWithGenericOptions(String[] args) throws Exception {
            org.apache.hadoop.conf.Configuration conf = new org.apache.hadoop.conf.Configuration();
            String[] remaining = new org.apache.hadoop.util.GenericOptionsParser(conf, args).getRemainingArgs();
            if (remaining.length == 0) {
                printHelp();
                System.exit(1);
                return;
            }
            String cmd = remaining[0].trim().toLowerCase(Locale.ROOT);
            String[] subArgs = Arrays.copyOfRange(remaining, 1, remaining.length);
            if (hasHelpFlag(subArgs)) {
                printHelp();
                return;
            }
            dispatchWithConf(conf, cmd, subArgs);
        }

        static void dispatch(String cmd, String[] subArgs) throws Exception {
            org.apache.hadoop.conf.Configuration conf = new org.apache.hadoop.conf.Configuration();
            String[] remaining = new org.apache.hadoop.util.GenericOptionsParser(conf, subArgs).getRemainingArgs();
            dispatchWithConf(conf, cmd, remaining);
        }

        private static void dispatchWithConf(org.apache.hadoop.conf.Configuration conf, String cmd, String[] subArgs)
                throws Exception {
            switch (cmd) {
                case "prepare":
                    PrepareDataTool.main(subArgs);
                    break;
                case "tfidf":
                    runTfIdf(conf, subArgs);
                    break;
                case "init":
                    runInit(conf, subArgs);
                    break;
                case "kmeans":
                    runKMeans(conf, subArgs);
                    break;
                case "eval":
                    runEval(conf, subArgs);
                    break;
                case "phase1-export":
                    runPhase1Export(conf, subArgs);
                    break;
                case "phase2-export":
                    runPhase2Export(conf, subArgs);
                    break;
                case "charts":
                    runCharts(subArgs);
                    break;
                case "report":
                    runReport(subArgs);
                    break;
                default:
                    System.err.println("Unknown subcommand: " + cmd);
                    printHelp();
                    System.exit(1);
            }
        }

        private static void runTfIdf(org.apache.hadoop.conf.Configuration conf, String[] args)
            throws IOException, InterruptedException, ClassNotFoundException {
        String inputTsv = null;
        String cleanedDir = null;
        String dfDir = null;
        String vocabOut = null;
        String vectorsOut = null;
        int vocabLimit = 15_000;
        int minDf = 5;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--input-tsv":
                    inputTsv = requireValue(args, ++i, "--input-tsv");
                    break;
                case "--cleaned-dir":
                    cleanedDir = requireValue(args, ++i, "--cleaned-dir");
                    break;
                case "--df-dir":
                    dfDir = requireValue(args, ++i, "--df-dir");
                    break;
                case "--vocab-out":
                    vocabOut = requireValue(args, ++i, "--vocab-out");
                    break;
                case "--vectors-out":
                    vectorsOut = requireValue(args, ++i, "--vectors-out");
                    break;
                case "--vocab-limit":
                    vocabLimit = Integer.parseInt(requireValue(args, ++i, "--vocab-limit"));
                    break;
                case "--min-df":
                    minDf = Integer.parseInt(requireValue(args, ++i, "--min-df"));
                    break;
                default:
                    throw new IllegalArgumentException("Unknown tfidf argument: " + args[i]);
            }
        }

        requireNonEmpty(inputTsv, "--input-tsv");
        requireNonEmpty(cleanedDir, "--cleaned-dir");
        requireNonEmpty(dfDir, "--df-dir");
        requireNonEmpty(vocabOut, "--vocab-out");
        requireNonEmpty(vectorsOut, "--vectors-out");

        long validDocs = CleanAndDfJob.run(
                conf,
                new Path(inputTsv),
                new Path(cleanedDir),
                new Path(dfDir),
                new Path(vocabOut),
                vocabLimit,
                minDf
        );
        long vectorizedDocs = TfIdfVectorizeJob.run(
                conf,
                new Path(cleanedDir),
                new Path(vocabOut),
                new Path(vectorsOut),
                validDocs
        );
        System.out.println("TF-IDF pipeline completed: validDocs=" + validDocs + ", vectorizedDocs=" + vectorizedDocs);
    }

    private static void runInit(Configuration conf, String[] args) throws IOException {
        String vectorsDir = null;
        String outCentroids = null;
        int k = 0;
        String initMethod = "kmeans++";
        int sampleCap = CentroidInitTool.DEFAULT_SAMPLE_CAP;
        long seed = CentroidInitTool.DEFAULT_SEED;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--vectors-dir":
                    vectorsDir = requireValue(args, ++i, "--vectors-dir");
                    break;
                case "--out-centroids":
                    outCentroids = requireValue(args, ++i, "--out-centroids");
                    break;
                case "--k":
                    k = Integer.parseInt(requireValue(args, ++i, "--k"));
                    break;
                case "--init":
                    initMethod = requireValue(args, ++i, "--init");
                    break;
                case "--sample-cap":
                    sampleCap = Integer.parseInt(requireValue(args, ++i, "--sample-cap"));
                    break;
                case "--seed":
                    seed = Long.parseLong(requireValue(args, ++i, "--seed"));
                    break;
                default:
                    throw new IllegalArgumentException("Unknown init argument: " + args[i]);
            }
        }

        requireNonEmpty(vectorsDir, "--vectors-dir");
        requireNonEmpty(outCentroids, "--out-centroids");
        if (k <= 0) {
            throw new IllegalArgumentException("--k must be > 0");
        }

        CentroidInitTool.initCentroids(
                conf,
                new Path(vectorsDir),
                new Path(outCentroids),
                k,
                initMethod,
                sampleCap,
                seed
        );
        System.out.println("Initialized k=" + k + " centroids via " + initMethod + " at " + outCentroids);
    }

    private static void runKMeans(Configuration conf, String[] args)
            throws IOException, InterruptedException, ClassNotFoundException {
        String vectorsDir = null;
        String initCentroids = null;
        String runDir = null;
        String vocabFile = null;
        int k = 0;
        int vocabSize = 0;
        String mode = "inmapper";
        double tol = 1e-4;
        int maxIter = 20;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--vectors-dir":
                    vectorsDir = requireValue(args, ++i, "--vectors-dir");
                    break;
                case "--init-centroids":
                    initCentroids = requireValue(args, ++i, "--init-centroids");
                    break;
                case "--run-dir":
                    runDir = requireValue(args, ++i, "--run-dir");
                    break;
                case "--k":
                    k = Integer.parseInt(requireValue(args, ++i, "--k"));
                    break;
                case "--vocab-size":
                    vocabSize = Integer.parseInt(requireValue(args, ++i, "--vocab-size"));
                    break;
                case "--vocab-file":
                    vocabFile = requireValue(args, ++i, "--vocab-file");
                    break;
                case "--mode":
                    mode = requireValue(args, ++i, "--mode");
                    break;
                case "--tol":
                    tol = Double.parseDouble(requireValue(args, ++i, "--tol"));
                    break;
                case "--max-iter":
                    maxIter = Integer.parseInt(requireValue(args, ++i, "--max-iter"));
                    break;
                default:
                    throw new IllegalArgumentException("Unknown kmeans argument: " + args[i]);
            }
        }

        requireNonEmpty(vectorsDir, "--vectors-dir");
        requireNonEmpty(initCentroids, "--init-centroids");
        requireNonEmpty(runDir, "--run-dir");
        if (k <= 0) {
            throw new IllegalArgumentException("--k must be > 0");
        }
        if (vocabSize <= 0) {
            requireNonEmpty(vocabFile, "--vocab-size or --vocab-file");
            vocabSize = inferVocabSize(conf, new Path(vocabFile));
        }

        KMeansDriver.KMeansRunResult result = KMeansDriver.run(
                conf,
                new Path(vectorsDir),
                new Path(initCentroids),
                new Path(runDir),
                k,
                vocabSize,
                mode,
                tol,
                maxIter
        );
        System.out.println("KMeans completed: mode=" + mode
                + ", k=" + k
                + ", iterations=" + result.getIterations()
                + ", converged=" + result.isConverged()
                + ", finalMaxShift=" + result.getFinalMaxShift()
                + ", finalCentroids=" + result.getFinalCentroidsFile());
    }

    private static void runEval(Configuration conf, String[] args)
            throws IOException, InterruptedException, ClassNotFoundException {
        String vectorsDir = null;
        String questionsTsv = null;
        String tagsCsv = null;
        String vocabFile = null;
        String runDirStr = null;
        String centroidsFileStr = null;
        String assignDirStr = null;
        String tagCountsDirStr = null;
        String webDataDirStr = null;
        String evalOutDirStr = null;
        String labelsJsonStr = null;
        int k = 0;
        int vocabSize = 0;
        int sampleSize = 0;
        String yearRange = "2013-2016";
        long seed = MetricsExporter.DEFAULT_SEED;
        String initMethod = "kmeans++";
        String shuffleMode = "inmapper";
        double tol = 1e-4;
        long durationMs = -1L;
        boolean copyWebArtifacts = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--vectors-dir":
                    vectorsDir = requireValue(args, ++i, "--vectors-dir");
                    break;
                case "--questions-tsv":
                    questionsTsv = requireValue(args, ++i, "--questions-tsv");
                    break;
                case "--tags-csv":
                    tagsCsv = requireValue(args, ++i, "--tags-csv");
                    break;
                case "--vocab-file":
                    vocabFile = requireValue(args, ++i, "--vocab-file");
                    break;
                case "--run-dir":
                    runDirStr = requireValue(args, ++i, "--run-dir");
                    break;
                case "--centroids-file":
                    centroidsFileStr = requireValue(args, ++i, "--centroids-file");
                    break;
                case "--assign-dir":
                    assignDirStr = requireValue(args, ++i, "--assign-dir");
                    break;
                case "--tag-counts-dir":
                    tagCountsDirStr = requireValue(args, ++i, "--tag-counts-dir");
                    break;
                case "--web-data-dir":
                    webDataDirStr = requireValue(args, ++i, "--web-data-dir");
                    break;
                case "--eval-out-dir":
                    evalOutDirStr = requireValue(args, ++i, "--eval-out-dir");
                    break;
                case "--labels-json":
                    labelsJsonStr = requireValue(args, ++i, "--labels-json");
                    break;
                case "--k":
                    k = Integer.parseInt(requireValue(args, ++i, "--k"));
                    break;
                case "--vocab-size":
                    vocabSize = Integer.parseInt(requireValue(args, ++i, "--vocab-size"));
                    break;
                case "--sample-size":
                    sampleSize = Integer.parseInt(requireValue(args, ++i, "--sample-size"));
                    break;
                case "--year-range":
                    yearRange = requireValue(args, ++i, "--year-range");
                    break;
                case "--seed":
                    seed = Long.parseLong(requireValue(args, ++i, "--seed"));
                    break;
                case "--init":
                    initMethod = requireValue(args, ++i, "--init");
                    break;
                case "--mode":
                    shuffleMode = requireValue(args, ++i, "--mode");
                    break;
                case "--tol":
                    tol = Double.parseDouble(requireValue(args, ++i, "--tol"));
                    break;
                case "--duration-ms":
                    durationMs = Long.parseLong(requireValue(args, ++i, "--duration-ms"));
                    break;
                case "--copy-web-artifacts":
                    copyWebArtifacts = true;
                    break;
                default:
                    throw new IllegalArgumentException("Unknown eval argument: " + args[i]);
            }
        }

        requireNonEmpty(vectorsDir, "--vectors-dir");
        requireNonEmpty(questionsTsv, "--questions-tsv");
        requireNonEmpty(tagsCsv, "--tags-csv");
        requireNonEmpty(vocabFile, "--vocab-file");
        requireNonEmpty(runDirStr, "--run-dir");
        if (k <= 0) {
            throw new IllegalArgumentException("--k must be > 0");
        }

        Path vocabPath = new Path(vocabFile);
        if (vocabSize <= 0) {
            vocabSize = inferVocabSize(conf, vocabPath);
        }

        Path runDir = new Path(runDirStr);
        Path metricsIterJson = new Path(runDir, "metrics_iter.json");
        List<KMeansDriver.IterationMetrics> iterMetrics = MetricsExporter.loadIterationMetrics(conf, metricsIterJson);
        int finalIter = iterMetrics.size();

        Path centroidsPath = centroidsFileStr != null
                ? new Path(centroidsFileStr)
                : new Path(runDir, "centroids/iter_" + finalIter + "/centroids.tsv");
        Path assignDir = assignDirStr != null ? new Path(assignDirStr) : new Path(runDir, "assign");
        Path tagCountsDir = tagCountsDirStr != null ? new Path(tagCountsDirStr) : new Path(runDir, "tag_counts");

        if (durationMs < 0L) {
            durationMs = sumDurationMs(iterMetrics);
        }

        ClusterAssignJob.run(conf, new Path(vectorsDir), centroidsPath, assignDir, k, vocabSize);
        TagJoinEvalJob.run(conf, assignDir, new Path(tagsCsv), tagCountsDir);

        KMeansDriver.KMeansRunResult runResult = MetricsExporter.loadRunResult(conf, centroidsPath, metricsIterJson, tol);
        MetricsExporter.RunMetadata metadata = new MetricsExporter.RunMetadata(
                sampleSize, yearRange, seed, vocabSize, k, initMethod, shuffleMode, durationMs
        );

        Path primaryOutDir;
        if (webDataDirStr != null) {
            primaryOutDir = new Path(webDataDirStr);
        } else if (evalOutDirStr != null) {
            primaryOutDir = new Path(evalOutDirStr);
        } else {
            primaryOutDir = new Path(runDir, "eval");
        }

        Path labelsPath = labelsJsonStr != null ? new Path(labelsJsonStr) : null;
        MetricsExporter.EvalMetrics eval = MetricsExporter.exportRunMetrics(
                conf,
                new Path(vectorsDir),
                new Path(questionsTsv),
                vocabPath,
                centroidsPath,
                assignDir,
                tagCountsDir,
                runResult,
                metadata,
                labelsPath,
                primaryOutDir
        );

        if (webDataDirStr != null && evalOutDirStr != null && !webDataDirStr.equals(evalOutDirStr)) {
            Path secondaryOutDir = new Path(evalOutDirStr);
            copyFile(conf, new Path(primaryOutDir, "summary.json"), new Path(secondaryOutDir, "summary.json"));
            copyFile(conf, new Path(primaryOutDir, "clusters.json"), new Path(secondaryOutDir, "clusters.json"));
            copyFile(conf, new Path(primaryOutDir, "heatmap.json"), new Path(secondaryOutDir, "heatmap.json"));
        }

        if (copyWebArtifacts && webDataDirStr != null) {
            MetricsExporter.copyArtifactsForWebData(conf, vocabPath, centroidsPath, new Path(webDataDirStr));
        }

        System.out.println(String.format(
                Locale.ROOT,
                "Eval completed (K=%d): inertia=%.2f, silhouette=%.4f, dbi=%.4f, purity=%.4f, nmi=%.4f, ari=%.4f, vMeasure=%.4f",
                k, eval.getCosineInertia(), eval.getSilhouette(), eval.getDaviesBouldin(),
                eval.getPurity(), eval.getNmi(), eval.getAri(), eval.getVMeasure()
        ));
    }

    private static void runPhase1Export(Configuration conf, String[] args) throws IOException {
        List<String> runDirs = new ArrayList<>();
        String phase1OutDir = null;
        String webDataDir = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--runs":
                    String csv = requireValue(args, ++i, "--runs");
                    for (String part : csv.split(",")) {
                        String trimmed = part.trim();
                        if (!trimmed.isEmpty()) {
                            runDirs.add(trimmed);
                        }
                    }
                    break;
                case "--run":
                    runDirs.add(requireValue(args, ++i, "--run"));
                    break;
                case "--phase1-out-dir":
                    phase1OutDir = requireValue(args, ++i, "--phase1-out-dir");
                    break;
                case "--web-data-dir":
                    webDataDir = requireValue(args, ++i, "--web-data-dir");
                    break;
                default:
                    throw new IllegalArgumentException("Unknown phase1-export argument: " + args[i]);
            }
        }

        if (runDirs.isEmpty()) {
            throw new IllegalArgumentException("At least one --run or --runs is required");
        }
        requireNonEmpty(phase1OutDir, "--phase1-out-dir");

        List<MetricsExporter.KSweepEntry> entries = new ArrayList<>(runDirs.size());
        List<MetricsExporter.KSweepCandidate> candidates = new ArrayList<>(runDirs.size());

        for (String runDirStr : runDirs) {
            Path runDir = new Path(runDirStr);
            Path evalDir = new Path(runDir, "eval");
            MetricsExporter.SummaryData summary = readHadoopJson(
                    conf, new Path(evalDir, "summary.json"), MetricsExporter.SummaryData.class);
            MetricsExporter.ClustersData clusters = readHadoopJson(
                    conf, new Path(evalDir, "clusters.json"), MetricsExporter.ClustersData.class);
            MetricsExporter.HeatmapData heatmap = readHadoopJson(
                    conf, new Path(evalDir, "heatmap.json"), MetricsExporter.HeatmapData.class);
            List<KMeansDriver.IterationMetrics> iterMetrics = MetricsExporter.loadIterationMetrics(
                    conf, new Path(runDir, "metrics_iter.json"));

            long durationMs = sumDurationMs(iterMetrics);
            MetricsExporter.EvalMetrics eval = new MetricsExporter.EvalMetrics(summary, clusters, heatmap);
            entries.add(new MetricsExporter.KSweepEntry(eval, durationMs));
            candidates.add(MetricsExporter.KSweepCandidate.fromEval(eval, durationMs));
        }

        MetricsExporter.exportPhase1KSweep(conf, entries, new Path(phase1OutDir));
        if (webDataDir != null) {
            MetricsExporter.exportKSweepJson(conf, candidates, new Path(webDataDir));
        }
        System.out.println("Phase 1 K-Sweep exported (" + entries.size() + " K runs) to " + phase1OutDir);
    }

    private static void runPhase2Export(Configuration conf, String[] args) throws IOException {
        int k = 0;
        String basicRunStr = null;
        String combinerRunStr = null;
        String inmapperRunStr = null;
        String randomRunStr = null;
        String kppRunStr = null;
        String webDataDirStr = null;
        String ksweepJsonStr = null;
        String vocabFileStr = null;
        int vocabSize = 0;
        double tol = 1e-4;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--k":
                    k = Integer.parseInt(requireValue(args, ++i, "--k"));
                    break;
                case "--basic-run":
                    basicRunStr = requireValue(args, ++i, "--basic-run");
                    break;
                case "--combiner-run":
                    combinerRunStr = requireValue(args, ++i, "--combiner-run");
                    break;
                case "--inmapper-run":
                    inmapperRunStr = requireValue(args, ++i, "--inmapper-run");
                    break;
                case "--random-run":
                    randomRunStr = requireValue(args, ++i, "--random-run");
                    break;
                case "--kpp-run":
                    kppRunStr = requireValue(args, ++i, "--kpp-run");
                    break;
                case "--web-data-dir":
                    webDataDirStr = requireValue(args, ++i, "--web-data-dir");
                    break;
                case "--ksweep-json":
                    ksweepJsonStr = requireValue(args, ++i, "--ksweep-json");
                    break;
                case "--vocab-file":
                    vocabFileStr = requireValue(args, ++i, "--vocab-file");
                    break;
                case "--vocab-size":
                    vocabSize = Integer.parseInt(requireValue(args, ++i, "--vocab-size"));
                    break;
                case "--tol":
                    tol = Double.parseDouble(requireValue(args, ++i, "--tol"));
                    break;
                default:
                    throw new IllegalArgumentException("Unknown phase2-export argument: " + args[i]);
            }
        }

        if (k <= 0) {
            throw new IllegalArgumentException("--k must be > 0");
        }
        requireNonEmpty(basicRunStr, "--basic-run");
        requireNonEmpty(combinerRunStr, "--combiner-run");
        requireNonEmpty(inmapperRunStr, "--inmapper-run");
        requireNonEmpty(randomRunStr, "--random-run");
        requireNonEmpty(webDataDirStr, "--web-data-dir");
        if (kppRunStr == null) {
            kppRunStr = inmapperRunStr;
        }

        if (vocabSize <= 0) {
            requireNonEmpty(vocabFileStr, "--vocab-size or --vocab-file");
            vocabSize = inferVocabSize(conf, new Path(vocabFileStr));
        }

        Path basicRun = new Path(basicRunStr);
        Path combinerRun = new Path(combinerRunStr);
        Path inmapperRun = new Path(inmapperRunStr);

        List<KMeansDriver.IterationMetrics> basicIter = MetricsExporter.loadIterationMetrics(
                conf, new Path(basicRun, "metrics_iter.json"));
        List<KMeansDriver.IterationMetrics> combinerIter = MetricsExporter.loadIterationMetrics(
                conf, new Path(combinerRun, "metrics_iter.json"));
        List<KMeansDriver.IterationMetrics> inmapperIter = MetricsExporter.loadIterationMetrics(
                conf, new Path(inmapperRun, "metrics_iter.json"));

        double[][] refCentroids = CentroidIO.loadCentroidsDense(
                new Path(inmapperRun, "centroids/iter_" + inmapperIter.size() + "/centroids.tsv"),
                conf, k, vocabSize);
        double[][] basicCentroids = CentroidIO.loadCentroidsDense(
                new Path(basicRun, "centroids/iter_" + basicIter.size() + "/centroids.tsv"),
                conf, k, vocabSize);
        double[][] combinerCentroids = CentroidIO.loadCentroidsDense(
                new Path(combinerRun, "centroids/iter_" + combinerIter.size() + "/centroids.tsv"),
                conf, k, vocabSize);

        double basicFinalSse = lastSse(basicIter);
        double combinerFinalSse = lastSse(combinerIter);
        double inmapperFinalSse = lastSse(inmapperIter);

        List<MetricsExporter.ShuffleBenchmarkEntry> shuffleEntries = Arrays.asList(
                MetricsExporter.buildShuffleBenchmarkEntry(
                        "basic", basicIter, basicFinalSse,
                        MetricsExporter.computeMaxCentroidCosineDiff(basicCentroids, refCentroids)),
                MetricsExporter.buildShuffleBenchmarkEntry(
                        "combiner", combinerIter, combinerFinalSse,
                        MetricsExporter.computeMaxCentroidCosineDiff(combinerCentroids, refCentroids)),
                MetricsExporter.buildShuffleBenchmarkEntry(
                        "inmapper", inmapperIter, inmapperFinalSse, 0.0)
        );

        Path randomRun = new Path(randomRunStr);
        Path kppRun = new Path(kppRunStr);

        List<KMeansDriver.IterationMetrics> randomIter = MetricsExporter.loadIterationMetrics(
                conf, new Path(randomRun, "metrics_iter.json"));
        List<KMeansDriver.IterationMetrics> kppIter = MetricsExporter.loadIterationMetrics(
                conf, new Path(kppRun, "metrics_iter.json"));

        MetricsExporter.SummaryData randomSummary = readOptionalSummary(conf, new Path(randomRun, "eval/summary.json"));
        MetricsExporter.SummaryData kppSummary = readOptionalSummary(conf, new Path(kppRun, "eval/summary.json"));

        boolean randomConv = isConverged(randomIter, tol);
        boolean kppConv = isConverged(kppIter, tol);

        List<MetricsExporter.InitBenchmarkEntry> initEntries = Arrays.asList(
                MetricsExporter.buildInitBenchmarkEntry(
                        "random",
                        randomSummary != null ? randomSummary.isConverged() : randomConv,
                        randomIter,
                        randomSummary != null ? randomSummary.getCosineInertia() : lastSse(randomIter),
                        randomSummary != null ? randomSummary.getPurity() : 0.0,
                        randomSummary != null ? randomSummary.getNmi() : 0.0),
                MetricsExporter.buildInitBenchmarkEntry(
                        "kmeans++",
                        kppSummary != null ? kppSummary.isConverged() : kppConv,
                        kppIter,
                        kppSummary != null ? kppSummary.getCosineInertia() : lastSse(kppIter),
                        kppSummary != null ? kppSummary.getPurity() : 0.0,
                        kppSummary != null ? kppSummary.getNmi() : 0.0)
        );

        Path webDataDir = new Path(webDataDirStr);
        MetricsExporter.exportBenchmarksJson(conf, k, shuffleEntries, initEntries, webDataDir);

        if (ksweepJsonStr != null) {
            Path ksweepPath = new Path(ksweepJsonStr);
            FileSystem fs = FileSystem.get(ksweepPath.toUri(), conf);
            if (fs.exists(ksweepPath)) {
                List<MetricsExporter.KSweepCandidate> candidates = MetricsExporter.loadKSweepCandidates(conf, ksweepPath);
                MetricsExporter.exportKSweepJson(conf, candidates, webDataDir);
            }
        }

        System.out.println("Phase 2 benchmarks exported for K=" + k + " into " + webDataDirStr);
    }

    private static int inferVocabSize(Configuration conf, Path vocabFile) throws IOException {
        int maxId = -1;
        FileSystem fs = FileSystem.get(vocabFile.toUri(), conf);
        try (FSDataInputStream in = fs.open(vocabFile);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length >= 2) {
                    int id = Integer.parseInt(cols[1].trim());
                    if (id > maxId) {
                        maxId = id;
                    }
                }
            }
        }
        if (maxId < 0) {
            throw new IOException("Empty or invalid vocab file: " + vocabFile);
        }
        return maxId + 1;
    }

    private static long sumDurationMs(List<KMeansDriver.IterationMetrics> metrics) {
        long sum = 0L;
        for (KMeansDriver.IterationMetrics m : metrics) {
            sum += m.getDurationMs();
        }
        return sum;
    }

    private static double lastSse(List<KMeansDriver.IterationMetrics> metrics) {
        return metrics.isEmpty() ? 0.0 : metrics.get(metrics.size() - 1).getSse();
    }

    private static boolean isConverged(List<KMeansDriver.IterationMetrics> metrics, double tol) {
        return !metrics.isEmpty() && metrics.get(metrics.size() - 1).getMaxShift() < tol;
    }

    private static MetricsExporter.SummaryData readOptionalSummary(Configuration conf, Path path) throws IOException {
        FileSystem fs = FileSystem.get(path.toUri(), conf);
        if (!fs.exists(path)) {
            return null;
        }
        return readHadoopJson(conf, path, MetricsExporter.SummaryData.class);
    }

    private static <T> T readHadoopJson(Configuration conf, Path path, Class<T> clazz) throws IOException {
        FileSystem fs = FileSystem.get(path.toUri(), conf);
        StringBuilder sb = new StringBuilder();
        try (FSDataInputStream in = fs.open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
        }
        return GSON.fromJson(sb.toString(), clazz);
    }

    private static void copyFile(Configuration conf, Path src, Path dst) throws IOException {
        FileSystem srcFs = FileSystem.get(src.toUri(), conf);
        FileSystem dstFs = FileSystem.get(dst.toUri(), conf);
        if (dst.getParent() != null && !dstFs.exists(dst.getParent())) {
            dstFs.mkdirs(dst.getParent());
        }
        byte[] buf = new byte[16 * 1024];
        try (FSDataInputStream in = srcFs.open(src);
             org.apache.hadoop.fs.FSDataOutputStream out = dstFs.create(dst, true)) {
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
        }
    }
    } // end HadoopDispatcher

    private static void runCharts(String[] args) throws IOException {
        String webDataDir = "output/web-data";
        String chartsDir = "output/charts";

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--web-data-dir":
                    webDataDir = requireValue(args, ++i, "--web-data-dir");
                    break;
                case "--charts-dir":
                    chartsDir = requireValue(args, ++i, "--charts-dir");
                    break;
                default:
                    throw new IllegalArgumentException("Unknown charts argument: " + args[i]);
            }
        }

        ChartExporter.exportAllCharts(Paths.get(webDataDir), Paths.get(chartsDir));
        System.out.println("Exported 9 PNG charts & diagrams into " + chartsDir);
    }

    private static void runReport(String[] args) throws IOException {
        String webDataDir = "output/web-data";
        String chartsDir = "output/charts";
        String screenshotsDir = "output/screenshots";
        String outDocx = "docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx";

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--web-data-dir":
                    webDataDir = requireValue(args, ++i, "--web-data-dir");
                    break;
                case "--charts-dir":
                    chartsDir = requireValue(args, ++i, "--charts-dir");
                    break;
                case "--screenshots-dir":
                    screenshotsDir = requireValue(args, ++i, "--screenshots-dir");
                    break;
                case "--out":
                    outDocx = requireValue(args, ++i, "--out");
                    break;
                default:
                    throw new IllegalArgumentException("Unknown report argument: " + args[i]);
            }
        }

        DocxReportGenerator.generate(
                Paths.get(webDataDir),
                Paths.get(chartsDir),
                Paths.get(screenshotsDir),
                Paths.get(outDocx)
        );
        System.out.println("Generated Word report at " + outDocx);
    }

    private static void runSlides(String[] args) throws IOException {
        String webDataDir = "output/web-data";
        String chartsDir = "output/charts";
        String screenshotsDir = "output/screenshots";
        String outPptx = "docs/report/Slide_BigData_MapReduce_KMeans_Java.pptx";

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--web-data-dir":
                    webDataDir = requireValue(args, ++i, "--web-data-dir");
                    break;
                case "--charts-dir":
                    chartsDir = requireValue(args, ++i, "--charts-dir");
                    break;
                case "--screenshots-dir":
                    screenshotsDir = requireValue(args, ++i, "--screenshots-dir");
                    break;
                case "--out":
                    outPptx = requireValue(args, ++i, "--out");
                    break;
                default:
                    throw new IllegalArgumentException("Unknown slides argument: " + args[i]);
            }
        }

        PptxSlideGenerator.generate(
                Paths.get(webDataDir),
                Paths.get(chartsDir),
                Paths.get(screenshotsDir),
                Paths.get(outPptx)
        );
        System.out.println("Generated PowerPoint slides at " + outPptx);
    }

    private static boolean hasHelpFlag(String[] args) {
        for (String a : args) {
            if ("--help".equals(a) || "-h".equals(a)) {
                return true;
            }
        }
        return false;
    }

    private static String requireValue(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    private static void requireNonEmpty(String value, String flag) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing required argument: " + flag);
        }
    }

    private static void printHelp() {
        System.out.println("MR-KMeans MapReduce K-Means++ CLI (com.duckmeans.cli.PipelineMain)");
        System.out.println("Usage: <subcommand> [options]");
        System.out.println();
        System.out.println("Subcommands:");
        System.out.println("  prepare        Stratified sample Questions.csv + filter Tags.csv into TSV/CSV");
        System.out.println("  tfidf          Run CleanAndDfJob + TfIdfVectorizeJob to produce SequenceFiles");
        System.out.println("  init           Initialize K centroids (random or kmeans++)");
        System.out.println("  kmeans         Run iterative Spherical K-Means (basic | combiner | inmapper)");
        System.out.println("  eval           Run ClusterAssignJob + TagJoinEvalJob + MetricsExporter");
        System.out.println("  phase1-export  Aggregate Phase 1 K-Sweep runs into ksweep_summary.md & JSON");
        System.out.println("  phase2-export  Aggregate Phase 2 Shuffle & Init benchmarks into benchmarks.json");
        System.out.println("  charts         Generate 9 high-DPI PNG charts & diagrams from output/web-data/*.json");
        System.out.println("  report         Generate Bao_cao_BigData_MapReduce_KMeans_Java.docx");
        System.out.println("  slides         Generate Slide_BigData_MapReduce_KMeans_Java.pptx");
    }
}
