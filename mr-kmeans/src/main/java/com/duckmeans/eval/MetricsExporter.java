package com.duckmeans.eval;

import com.duckmeans.kmeans.CentroidIO;
import com.duckmeans.kmeans.KMeansDriver;
import com.duckmeans.model.SparseVectorWritable;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.SequenceFile;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Stage 5c post-clustering metrics computation and JSON/Markdown exporter.
 *
 * <p>Computes internal metrics (Cosine Inertia, stratified-sampled Silhouette Score,
 * Davies-Bouldin Index) and external post-hoc metrics on the Single-Label Proxy subset
 * (Purity, NMI, ARI, V-Measure) without ever leaking {@code Tags.csv} into clustering.
 */
public final class MetricsExporter {

    public static final int SILHOUETTE_SAMPLE_CAP = 5_000;
    public static final int TOP_TAGS_GLOBAL = 12;
    public static final int TOP_KEYWORDS_PER_CLUSTER = 15;
    public static final int TOP_TAGS_PER_CLUSTER = 10;
    public static final int TOP_REP_QUESTIONS_PER_CLUSTER = 5;
    public static final long DEFAULT_SEED = 2026L;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private MetricsExporter() {
    }

    public static final class RunMetadata {
        private final int sampleSize;
        private final String yearRange;
        private final long seed;
        private final int vocabSize;
        private final int kSelected;
        private final String initMethod;
        private final String shuffleMode;
        private final long durationMs;

        public RunMetadata(int sampleSize,
                           String yearRange,
                           long seed,
                           int vocabSize,
                           int kSelected,
                           String initMethod,
                           String shuffleMode,
                           long durationMs) {
            this.sampleSize = sampleSize;
            this.yearRange = yearRange;
            this.seed = seed;
            this.vocabSize = vocabSize;
            this.kSelected = kSelected;
            this.initMethod = initMethod;
            this.shuffleMode = shuffleMode;
            this.durationMs = durationMs;
        }

        public int getSampleSize() {
            return sampleSize;
        }

        public String getYearRange() {
            return yearRange;
        }

        public long getSeed() {
            return seed;
        }

        public int getVocabSize() {
            return vocabSize;
        }

        public int getKSelected() {
            return kSelected;
        }

        public String getInitMethod() {
            return initMethod;
        }

        public String getShuffleMode() {
            return shuffleMode;
        }

        public long getDurationMs() {
            return durationMs;
        }
    }

    public static final class SummaryData {
        private final int sampleSize;
        private final String yearRange;
        private final long seed;
        private final int vocabSize;
        private final int kSelected;
        private final String initMethod;
        private final String shuffleMode;
        private final int iterations;
        private final boolean converged;
        private final double cosineInertia;
        private final double silhouette;
        private final double daviesBouldin;
        private final double purity;
        private final double nmi;
        private final double ari;
        private final double vMeasure;
        private final int singleLabelProxyCount;
        private final int totalEvaluatedDocs;
        private final List<String> top12Tags;

        public SummaryData(int sampleSize,
                           String yearRange,
                           long seed,
                           int vocabSize,
                           int kSelected,
                           String initMethod,
                           String shuffleMode,
                           int iterations,
                           boolean converged,
                           double cosineInertia,
                           double silhouette,
                           double daviesBouldin,
                           double purity,
                           double nmi,
                           double ari,
                           double vMeasure,
                           int singleLabelProxyCount,
                           int totalEvaluatedDocs,
                           List<String> top12Tags) {
            this.sampleSize = sampleSize;
            this.yearRange = yearRange;
            this.seed = seed;
            this.vocabSize = vocabSize;
            this.kSelected = kSelected;
            this.initMethod = initMethod;
            this.shuffleMode = shuffleMode;
            this.iterations = iterations;
            this.converged = converged;
            this.cosineInertia = cosineInertia;
            this.silhouette = silhouette;
            this.daviesBouldin = daviesBouldin;
            this.purity = purity;
            this.nmi = nmi;
            this.ari = ari;
            this.vMeasure = vMeasure;
            this.singleLabelProxyCount = singleLabelProxyCount;
            this.totalEvaluatedDocs = totalEvaluatedDocs;
            this.top12Tags = Collections.unmodifiableList(new ArrayList<>(top12Tags));
        }

        public int getSampleSize() { return sampleSize; }
        public String getYearRange() { return yearRange; }
        public long getSeed() { return seed; }
        public int getVocabSize() { return vocabSize; }
        public int getKSelected() { return kSelected; }
        public String getInitMethod() { return initMethod; }
        public String getShuffleMode() { return shuffleMode; }
        public int getIterations() { return iterations; }
        public boolean isConverged() { return converged; }
        public double getCosineInertia() { return cosineInertia; }
        public double getSilhouette() { return silhouette; }
        public double getDaviesBouldin() { return daviesBouldin; }
        public double getPurity() { return purity; }
        public double getNmi() { return nmi; }
        public double getAri() { return ari; }
        public double getVMeasure() { return vMeasure; }
        public int getSingleLabelProxyCount() { return singleLabelProxyCount; }
        public int getTotalEvaluatedDocs() { return totalEvaluatedDocs; }
        public List<String> getTop12Tags() { return top12Tags; }
    }

    public static final class KeywordWeight {
        private final String term;
        private final double weight;

        public KeywordWeight(String term, double weight) {
            this.term = term;
            this.weight = weight;
        }

        public String getTerm() { return term; }
        public double getWeight() { return weight; }
    }

    public static final class TagCount {
        private final String tag;
        private final int count;

        public TagCount(String tag, int count) {
            this.tag = tag;
            this.count = count;
        }

        public String getTag() { return tag; }
        public int getCount() { return count; }
    }

    public static final class RepresentativeQuestion {
        private final int id;
        private final String title;
        private final int score;
        private final int year;
        private final double cosineSim;
        private final List<String> tags;

        public RepresentativeQuestion(int id,
                                      String title,
                                      int score,
                                      int year,
                                      double cosineSim,
                                      List<String> tags) {
            this.id = id;
            this.title = title;
            this.score = score;
            this.year = year;
            this.cosineSim = cosineSim;
            this.tags = Collections.unmodifiableList(new ArrayList<>(tags));
        }

        public int getId() { return id; }
        public String getTitle() { return title; }
        public int getScore() { return score; }
        public int getYear() { return year; }
        public double getCosineSim() { return cosineSim; }
        public List<String> getTags() { return tags; }
    }

    public static final class ClusterProfile {
        private final int clusterId;
        private final String label;
        private final int size;
        private final double percentage;
        private final List<KeywordWeight> topKeywords;
        private final List<TagCount> topTags;
        private final List<RepresentativeQuestion> representativeQuestions;

        public ClusterProfile(int clusterId,
                              String label,
                              int size,
                              double percentage,
                              List<KeywordWeight> topKeywords,
                              List<TagCount> topTags,
                              List<RepresentativeQuestion> representativeQuestions) {
            this.clusterId = clusterId;
            this.label = label;
            this.size = size;
            this.percentage = percentage;
            this.topKeywords = Collections.unmodifiableList(new ArrayList<>(topKeywords));
            this.topTags = Collections.unmodifiableList(new ArrayList<>(topTags));
            this.representativeQuestions = Collections.unmodifiableList(new ArrayList<>(representativeQuestions));
        }

        public int getClusterId() { return clusterId; }
        public String getLabel() { return label; }
        public int getSize() { return size; }
        public double getPercentage() { return percentage; }
        public List<KeywordWeight> getTopKeywords() { return topKeywords; }
        public List<TagCount> getTopTags() { return topTags; }
        public List<RepresentativeQuestion> getRepresentativeQuestions() { return representativeQuestions; }
    }

    public static final class ClustersData {
        private final int k;
        private final List<ClusterProfile> clusters;

        public ClustersData(int k, List<ClusterProfile> clusters) {
            this.k = k;
            this.clusters = Collections.unmodifiableList(new ArrayList<>(clusters));
        }

        public int getK() { return k; }
        public List<ClusterProfile> getClusters() { return clusters; }
    }

    public static final class HeatmapData {
        private final List<Integer> clusterIds;
        private final List<String> clusterLabels;
        private final List<String> tags;
        private final int[][] matrix;
        private final double[][] rowNormalized;

        public HeatmapData(List<Integer> clusterIds,
                           List<String> clusterLabels,
                           List<String> tags,
                           int[][] matrix,
                           double[][] rowNormalized) {
            this.clusterIds = Collections.unmodifiableList(new ArrayList<>(clusterIds));
            this.clusterLabels = Collections.unmodifiableList(new ArrayList<>(clusterLabels));
            this.tags = Collections.unmodifiableList(new ArrayList<>(tags));
            this.matrix = matrix;
            this.rowNormalized = rowNormalized;
        }

        public List<Integer> getClusterIds() { return clusterIds; }
        public List<String> getClusterLabels() { return clusterLabels; }
        public List<String> getTags() { return tags; }
        public int[][] getMatrix() { return matrix; }
        public double[][] getRowNormalized() { return rowNormalized; }
    }

    public static final class EvalMetrics {
        private final SummaryData summary;
        private final ClustersData clusters;
        private final HeatmapData heatmap;

        public EvalMetrics(SummaryData summary, ClustersData clusters, HeatmapData heatmap) {
            this.summary = summary;
            this.clusters = clusters;
            this.heatmap = heatmap;
        }

        public SummaryData getSummary() { return summary; }
        public ClustersData getClusters() { return clusters; }
        public HeatmapData getHeatmap() { return heatmap; }

        public int getKSelected() { return summary.kSelected; }
        public int getIterations() { return summary.iterations; }
        public boolean isConverged() { return summary.converged; }
        public double getCosineInertia() { return summary.cosineInertia; }
        public double getSilhouette() { return summary.silhouette; }
        public double getDaviesBouldin() { return summary.daviesBouldin; }
        public double getPurity() { return summary.purity; }
        public double getNmi() { return summary.nmi; }
        public double getAri() { return summary.ari; }
        public double getVMeasure() { return summary.vMeasure; }
        public int getSingleLabelProxyCount() { return summary.singleLabelProxyCount; }
        public int getTotalEvaluatedDocs() { return summary.totalEvaluatedDocs; }
        public List<String> getTop12Tags() { return summary.top12Tags; }
    }

    public static final class KSweepCandidate {
        private final int k;
        private final int iterations;
        private final boolean converged;
        private final double cosineInertia;
        private final double silhouette;
        private final double daviesBouldin;
        private final double purity;
        private final double nmi;
        private final double ari;
        private final double vMeasure;
        private final long durationMs;

        public KSweepCandidate(int k,
                               int iterations,
                               boolean converged,
                               double cosineInertia,
                               double silhouette,
                               double daviesBouldin,
                               double purity,
                               double nmi,
                               double ari,
                               double vMeasure,
                               long durationMs) {
            this.k = k;
            this.iterations = iterations;
            this.converged = converged;
            this.cosineInertia = cosineInertia;
            this.silhouette = silhouette;
            this.daviesBouldin = daviesBouldin;
            this.purity = purity;
            this.nmi = nmi;
            this.ari = ari;
            this.vMeasure = vMeasure;
            this.durationMs = durationMs;
        }

        public static KSweepCandidate fromEval(EvalMetrics eval, long durationMs) {
            SummaryData s = eval.getSummary();
            return new KSweepCandidate(
                    s.kSelected,
                    s.iterations,
                    s.converged,
                    s.cosineInertia,
                    s.silhouette,
                    s.daviesBouldin,
                    s.purity,
                    s.nmi,
                    s.ari,
                    s.vMeasure,
                    durationMs
            );
        }

        public int getK() { return k; }
        public int getIterations() { return iterations; }
        public boolean isConverged() { return converged; }
        public double getCosineInertia() { return cosineInertia; }
        public double getSilhouette() { return silhouette; }
        public double getDaviesBouldin() { return daviesBouldin; }
        public double getPurity() { return purity; }
        public double getNmi() { return nmi; }
        public double getAri() { return ari; }
        public double getVMeasure() { return vMeasure; }
        public long getDurationMs() { return durationMs; }
    }

    public static final class KSweepData {
        private final List<KSweepCandidate> candidates;

        public KSweepData(List<KSweepCandidate> candidates) {
            this.candidates = Collections.unmodifiableList(new ArrayList<>(candidates));
        }

        public List<KSweepCandidate> getCandidates() { return candidates; }
    }

    public static final class KSweepEntry {
        private final EvalMetrics evalMetrics;
        private final long durationMs;

        public KSweepEntry(EvalMetrics evalMetrics, JsonObject unusedClustersJson, long durationMs) {
            this(evalMetrics, durationMs);
        }

        public KSweepEntry(EvalMetrics evalMetrics, long durationMs) {
            this.evalMetrics = Objects.requireNonNull(evalMetrics, "evalMetrics must not be null");
            this.durationMs = durationMs;
        }

        public EvalMetrics getEvalMetrics() { return evalMetrics; }
        public long getDurationMs() { return durationMs; }
    }

    public static final class ShuffleBenchmarkEntry {
        private final String mode;
        private final int iterations;
        private final long totalDurationMs;
        private final long totalMapInputRecords;
        private final long totalMapOutputRecords;
        private final long totalMapOutputBytes;
        private final long totalCombineInputRecords;
        private final long totalCombineOutputRecords;
        private final long totalReduceShuffleBytes;
        private final double finalInertia;
        private final double maxCentroidCosineDiff;

        public ShuffleBenchmarkEntry(String mode,
                                     int iterations,
                                     long totalDurationMs,
                                     long totalMapInputRecords,
                                     long totalMapOutputRecords,
                                     long totalMapOutputBytes,
                                     long totalCombineInputRecords,
                                     long totalCombineOutputRecords,
                                     long totalReduceShuffleBytes,
                                     double finalInertia,
                                     double maxCentroidCosineDiff) {
            this.mode = mode;
            this.iterations = iterations;
            this.totalDurationMs = totalDurationMs;
            this.totalMapInputRecords = totalMapInputRecords;
            this.totalMapOutputRecords = totalMapOutputRecords;
            this.totalMapOutputBytes = totalMapOutputBytes;
            this.totalCombineInputRecords = totalCombineInputRecords;
            this.totalCombineOutputRecords = totalCombineOutputRecords;
            this.totalReduceShuffleBytes = totalReduceShuffleBytes;
            this.finalInertia = finalInertia;
            this.maxCentroidCosineDiff = maxCentroidCosineDiff;
        }

        public String getMode() { return mode; }
        public int getIterations() { return iterations; }
        public long getTotalDurationMs() { return totalDurationMs; }
        public long getTotalMapInputRecords() { return totalMapInputRecords; }
        public long getTotalMapOutputRecords() { return totalMapOutputRecords; }
        public long getTotalMapOutputBytes() { return totalMapOutputBytes; }
        public long getTotalCombineInputRecords() { return totalCombineInputRecords; }
        public long getTotalCombineOutputRecords() { return totalCombineOutputRecords; }
        public long getTotalReduceShuffleBytes() { return totalReduceShuffleBytes; }
        public double getFinalInertia() { return finalInertia; }
        public double getMaxCentroidCosineDiff() { return maxCentroidCosineDiff; }
    }

    public static final class SseHistoryPoint {
        private final int iteration;
        private final double sse;
        private final double maxShift;

        public SseHistoryPoint(int iteration, double sse, double maxShift) {
            this.iteration = iteration;
            this.sse = sse;
            this.maxShift = maxShift;
        }

        public int getIteration() { return iteration; }
        public double getSse() { return sse; }
        public double getMaxShift() { return maxShift; }
    }

    public static final class InitBenchmarkEntry {
        private final String initMethod;
        private final int iterations;
        private final boolean converged;
        private final double finalInertia;
        private final double purity;
        private final double nmi;
        private final long durationMs;
        private final List<SseHistoryPoint> sseHistory;

        public InitBenchmarkEntry(String initMethod,
                                  int iterations,
                                  boolean converged,
                                  double finalInertia,
                                  double purity,
                                  double nmi,
                                  long durationMs,
                                  List<SseHistoryPoint> sseHistory) {
            this.initMethod = initMethod;
            this.iterations = iterations;
            this.converged = converged;
            this.finalInertia = finalInertia;
            this.purity = purity;
            this.nmi = nmi;
            this.durationMs = durationMs;
            this.sseHistory = Collections.unmodifiableList(new ArrayList<>(sseHistory));
        }

        public String getInitMethod() { return initMethod; }
        public int getIterations() { return iterations; }
        public boolean isConverged() { return converged; }
        public double getFinalInertia() { return finalInertia; }
        public double getPurity() { return purity; }
        public double getNmi() { return nmi; }
        public long getDurationMs() { return durationMs; }
        public List<SseHistoryPoint> getSseHistory() { return sseHistory; }
    }

    public static final class BenchmarksData {
        private final int k;
        private final List<ShuffleBenchmarkEntry> shuffleComparison;
        private final List<InitBenchmarkEntry> initComparison;

        public BenchmarksData(int k,
                              List<ShuffleBenchmarkEntry> shuffleComparison,
                              List<InitBenchmarkEntry> initComparison) {
            this.k = k;
            this.shuffleComparison = Collections.unmodifiableList(new ArrayList<>(shuffleComparison));
            this.initComparison = Collections.unmodifiableList(new ArrayList<>(initComparison));
        }

        public int getK() { return k; }
        public List<ShuffleBenchmarkEntry> getShuffleComparison() { return shuffleComparison; }
        public List<InitBenchmarkEntry> getInitComparison() { return initComparison; }
    }

    private static final class DocAssignment {
        final int docId;
        final int clusterId;
        final double cosineSim;

        DocAssignment(int docId, int clusterId, double cosineSim) {
            this.docId = docId;
            this.clusterId = clusterId;
            this.cosineSim = cosineSim;
        }
    }

    private static final class QuestionMeta {
        final int id;
        final int year;
        final int score;
        final String title;

        QuestionMeta(int id, int year, int score, String title) {
            this.id = id;
            this.year = year;
            this.score = score;
            this.title = title;
        }
    }

    private static final class SampledVector {
        final int clusterId;
        final SparseVectorWritable vector;

        SampledVector(int clusterId, SparseVectorWritable vector) {
            this.clusterId = clusterId;
            this.vector = vector;
        }
    }

    /**
     * Computes internal & external clustering evaluation metrics and writes
     * {@code summary.json}, {@code clusters.json}, and {@code heatmap.json} into {@code outWebDataDir}.
     */
    public static EvalMetrics exportRunMetrics(Configuration conf,
                                             Path vectorsSeqDir,
                                             Path questionsTsv,
                                             Path vocabTsv,
                                             Path centroidsTsv,
                                             Path assignDir,
                                             Path tagCountsDir,
                                             KMeansDriver.KMeansRunResult runResult,
                                             RunMetadata metadata,
                                             Path optionalClusterLabelsJson,
                                             Path outWebDataDir) throws IOException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(vectorsSeqDir, "vectorsSeqDir must not be null");
        Objects.requireNonNull(questionsTsv, "questionsTsv must not be null");
        Objects.requireNonNull(vocabTsv, "vocabTsv must not be null");
        Objects.requireNonNull(centroidsTsv, "centroidsTsv must not be null");
        Objects.requireNonNull(assignDir, "assignDir must not be null");
        Objects.requireNonNull(tagCountsDir, "tagCountsDir must not be null");
        Objects.requireNonNull(metadata, "metadata must not be null");

        String[] idToTerm = loadVocabTerms(conf, vocabTsv);
        int vocabSize = metadata.getVocabSize() > 0 ? metadata.getVocabSize() : idToTerm.length;
        int k = metadata.getKSelected();
        double[][] centroids = CentroidIO.loadCentroidsDense(centroidsTsv, conf, k, vocabSize);

        Map<Integer, DocAssignment> assignMap = loadAssignments(conf, assignDir);
        int totalEvaluatedDocs = assignMap.size();

        // Group assignments per cluster and compute Cosine Inertia + intra-cluster scatter
        List<List<DocAssignment>> docsByCluster = new ArrayList<>(k);
        for (int c = 0; c < k; c++) {
            docsByCluster.add(new ArrayList<DocAssignment>());
        }

        double cosineInertia = 0.0;
        double[] clusterScatterSum = new double[k];
        for (DocAssignment da : assignMap.values()) {
            if (da.clusterId < 0 || da.clusterId >= k) {
                continue;
            }
            double dist = Math.max(0.0, 1.0 - da.cosineSim);
            cosineInertia += dist;
            clusterScatterSum[da.clusterId] += dist;
            docsByCluster.get(da.clusterId).add(da);
        }

        double daviesBouldin = computeDaviesBouldin(centroids, docsByCluster, clusterScatterSum);
        double silhouette = computeStratifiedSilhouette(
                conf, vectorsSeqDir, assignMap, docsByCluster, metadata.getSeed()
        );

        // Read tag counts and Top-12 global tags
        Map<Integer, Map<String, Integer>> clusterTagCounts = new HashMap<>();
        Map<String, Integer> globalTagCounts = new HashMap<>();
        loadClusterTagCounts(conf, tagCountsDir, clusterTagCounts, globalTagCounts);
        List<String> top12Tags = selectTopTags(globalTagCounts, TOP_TAGS_GLOBAL);

        // Select Top-5 representative doc IDs per cluster
        Map<Integer, List<DocAssignment>> repDocsByCluster = new HashMap<>(k);
        Set<Integer> repDocIds = new HashSet<>();
        Comparator<DocAssignment> repComparator = new Comparator<DocAssignment>() {
            @Override
            public int compare(DocAssignment a, DocAssignment b) {
                int cmp = Double.compare(b.cosineSim, a.cosineSim);
                return cmp != 0 ? cmp : Integer.compare(a.docId, b.docId);
            }
        };
        for (int c = 0; c < k; c++) {
            List<DocAssignment> list = new ArrayList<>(docsByCluster.get(c));
            list.sort(repComparator);
            List<DocAssignment> top5 = list.subList(0, Math.min(TOP_REP_QUESTIONS_PER_CLUSTER, list.size()));
            repDocsByCluster.put(c, new ArrayList<>(top5));
            for (DocAssignment da : top5) {
                repDocIds.add(da.docId);
            }
        }

        Map<Integer, QuestionMeta> repQuestionMeta = loadQuestionMetadata(conf, questionsTsv, repDocIds);

        // Stream doc_tags to collect representative doc tags AND single-label proxy contingency matrix
        Map<Integer, List<String>> repDocTags = new HashMap<>();
        ExternalEvalResult external = evaluateSingleLabelProxyAndRepTags(
                conf, TagJoinEvalJob.getDocTagsDir(tagCountsDir), k, top12Tags, repDocIds, repDocTags
        );

        Map<String, String> customLabels = loadClusterLabels(conf, optionalClusterLabelsJson);
        List<ClusterProfile> clusterProfiles = new ArrayList<>(k);
        List<Integer> clusterIds = new ArrayList<>(k);
        List<String> clusterLabels = new ArrayList<>(k);

        for (int c = 0; c < k; c++) {
            int size = docsByCluster.get(c).size();
            double pct = totalEvaluatedDocs > 0 ? (size * 100.0) / totalEvaluatedDocs : 0.0;
            List<KeywordWeight> topKeywords = extractTopKeywords(centroids[c], idToTerm, TOP_KEYWORDS_PER_CLUSTER);
            List<TagCount> topTags = extractTopClusterTags(clusterTagCounts.get(c), TOP_TAGS_PER_CLUSTER);

            String label = resolveClusterLabel(c, customLabels, topTags, topKeywords);
            clusterIds.add(c);
            clusterLabels.add(label);

            List<RepresentativeQuestion> repQuestions = new ArrayList<>();
            for (DocAssignment da : repDocsByCluster.get(c)) {
                QuestionMeta meta = repQuestionMeta.get(da.docId);
                String title = meta != null ? meta.title : ("Question #" + da.docId);
                int score = meta != null ? meta.score : 0;
                int year = meta != null ? meta.year : 0;
                List<String> tags = repDocTags.getOrDefault(da.docId, Collections.<String>emptyList());
                repQuestions.add(new RepresentativeQuestion(da.docId, title, score, year, da.cosineSim, tags));
            }

            clusterProfiles.add(new ClusterProfile(c, label, size, pct, topKeywords, topTags, repQuestions));
        }

        HeatmapData heatmap = buildHeatmap(clusterIds, clusterLabels, top12Tags, clusterTagCounts);

        int iterations = runResult != null ? runResult.getIterations() : 0;
        boolean converged = runResult != null && runResult.isConverged();
        SummaryData summary = new SummaryData(
                metadata.getSampleSize() > 0 ? metadata.getSampleSize() : totalEvaluatedDocs,
                metadata.getYearRange(),
                metadata.getSeed(),
                vocabSize,
                k,
                metadata.getInitMethod(),
                metadata.getShuffleMode(),
                iterations,
                converged,
                cosineInertia,
                silhouette,
                daviesBouldin,
                external.purity,
                external.nmi,
                external.ari,
                external.vMeasure,
                external.singleLabelProxyCount,
                totalEvaluatedDocs,
                top12Tags
        );

        ClustersData clustersData = new ClustersData(k, clusterProfiles);
        EvalMetrics evalMetrics = new EvalMetrics(summary, clustersData, heatmap);

        if (outWebDataDir != null) {
            writeJson(conf, new Path(outWebDataDir, "summary.json"), summary);
            writeJson(conf, new Path(outWebDataDir, "clusters.json"), clustersData);
            writeJson(conf, new Path(outWebDataDir, "heatmap.json"), heatmap);
        }

        return evalMetrics;
    }

    /**
     * Phase 1 helper: exports {@code ksweep_summary.md}, {@code ksweep_candidates.json},
     * and {@code cluster_labels_template.json} into {@code phase1OutDir}.
     */
    public static void exportPhase1KSweep(List<KSweepEntry> entries,
                                          Path phase1OutDir) throws IOException {
        exportPhase1KSweep(new Configuration(), entries, phase1OutDir);
    }

    public static void exportPhase1KSweep(Configuration conf,
                                          List<KSweepEntry> entries,
                                          Path phase1OutDir) throws IOException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(entries, "entries must not be null");
        Objects.requireNonNull(phase1OutDir, "phase1OutDir must not be null");

        List<KSweepCandidate> candidates = new ArrayList<>(entries.size());
        KSweepEntry bestEntry = null;
        for (KSweepEntry entry : entries) {
            candidates.add(KSweepCandidate.fromEval(entry.getEvalMetrics(), entry.getDurationMs()));
            if (bestEntry == null
                    || entry.getEvalMetrics().getSilhouette() > bestEntry.getEvalMetrics().getSilhouette()) {
                bestEntry = entry;
            }
        }

        writeJson(conf, new Path(phase1OutDir, "ksweep_candidates.json"), new KSweepData(candidates));

        Map<String, String> labelTemplate = new LinkedHashMap<>();
        if (bestEntry != null) {
            for (ClusterProfile profile : bestEntry.getEvalMetrics().getClusters().getClusters()) {
                labelTemplate.put(Integer.toString(profile.getClusterId()), profile.getLabel());
            }
        }
        writeJson(conf, new Path(phase1OutDir, "cluster_labels_template.json"), labelTemplate);

        String markdown = buildKSweepMarkdown(entries, bestEntry);
        writeText(conf, new Path(phase1OutDir, "ksweep_summary.md"), markdown);
    }

    /**
     * Exports {@code k_sweep.json} into {@code outWebDataDir}.
     */
    public static void exportKSweepJson(List<KSweepCandidate> candidates, Path outWebDataDir) throws IOException {
        exportKSweepJson(new Configuration(), candidates, outWebDataDir);
    }

    public static void exportKSweepJson(Configuration conf,
                                        List<KSweepCandidate> candidates,
                                        Path outWebDataDir) throws IOException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(candidates, "candidates must not be null");
        Objects.requireNonNull(outWebDataDir, "outWebDataDir must not be null");
        writeJson(conf, new Path(outWebDataDir, "k_sweep.json"), new KSweepData(candidates));
    }

    /**
     * Phase 2 helper: exports {@code benchmarks.json} into {@code outWebDataDir}.
     */
    public static void exportBenchmarksJson(int k,
                                            List<ShuffleBenchmarkEntry> shuffleComparison,
                                            List<InitBenchmarkEntry> initComparison,
                                            Path outWebDataDir) throws IOException {
        exportBenchmarksJson(new Configuration(), k, shuffleComparison, initComparison, outWebDataDir);
    }

    public static void exportBenchmarksJson(Configuration conf,
                                            int k,
                                            List<ShuffleBenchmarkEntry> shuffleComparison,
                                            List<InitBenchmarkEntry> initComparison,
                                            Path outWebDataDir) throws IOException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(shuffleComparison, "shuffleComparison must not be null");
        Objects.requireNonNull(initComparison, "initComparison must not be null");
        Objects.requireNonNull(outWebDataDir, "outWebDataDir must not be null");
        writeJson(conf, new Path(outWebDataDir, "benchmarks.json"),
                new BenchmarksData(k, shuffleComparison, initComparison));
    }

    /**
     * Aggregates per-iteration Hadoop Counters into a {@link ShuffleBenchmarkEntry}.
     */
    public static ShuffleBenchmarkEntry buildShuffleBenchmarkEntry(String mode,
                                                                   List<KMeansDriver.IterationMetrics> iterMetrics,
                                                                   double finalInertia,
                                                                   double maxCentroidCosineDiff) {
        long duration = 0L;
        long mapIn = 0L;
        long mapOut = 0L;
        long mapOutBytes = 0L;
        long combIn = 0L;
        long combOut = 0L;
        long shuffleBytes = 0L;
        for (KMeansDriver.IterationMetrics m : iterMetrics) {
            duration += m.getDurationMs();
            mapIn += m.getMapInputRecords();
            mapOut += m.getMapOutputRecords();
            mapOutBytes += m.getMapOutputBytes();
            combIn += m.getCombineInputRecords();
            combOut += m.getCombineOutputRecords();
            shuffleBytes += m.getReduceShuffleBytes();
        }
        return new ShuffleBenchmarkEntry(
                mode,
                iterMetrics.size(),
                duration,
                mapIn,
                mapOut,
                mapOutBytes,
                combIn,
                combOut,
                shuffleBytes,
                finalInertia,
                maxCentroidCosineDiff
        );
    }

    /**
     * Builds an {@link InitBenchmarkEntry} from iteration metrics and external evaluation scores.
     */
    public static InitBenchmarkEntry buildInitBenchmarkEntry(String initMethod,
                                                               boolean converged,
                                                               List<KMeansDriver.IterationMetrics> iterMetrics,
                                                               double finalInertia,
                                                               double purity,
                                                               double nmi) {
        long totalDuration = 0L;
        List<SseHistoryPoint> history = new ArrayList<>(iterMetrics.size());
        for (KMeansDriver.IterationMetrics m : iterMetrics) {
            totalDuration += m.getDurationMs();
            history.add(new SseHistoryPoint(m.getIteration(), m.getSse(), m.getMaxShift()));
        }
        return new InitBenchmarkEntry(
                initMethod,
                iterMetrics.size(),
                converged,
                finalInertia,
                purity,
                nmi,
                totalDuration,
                history
        );
    }

    /**
     * Computes {@code max_k (1.0 - dot(a[k], b[k]))} between two centroid matrices.
     */
    public static double computeMaxCentroidCosineDiff(double[][] a, double[][] b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        int k = Math.min(a.length, b.length);
        double maxDiff = 0.0;
        for (int c = 0; c < k; c++) {
            double diff = CentroidIO.cosineDistance(a[c], b[c]);
            if (diff > maxDiff) {
                maxDiff = diff;
            }
        }
        return maxDiff;
    }

    /**
     * Copies {@code vocab.tsv} and {@code centroids_final.tsv} into {@code outWebDataDir}
     * so {@code web-demo} has all required artifacts in one self-contained directory.
     */
    public static void copyArtifactsForWebData(Configuration conf,
                                               Path vocabTsv,
                                               Path finalCentroidsTsv,
                                               Path outWebDataDir) throws IOException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(vocabTsv, "vocabTsv must not be null");
        Objects.requireNonNull(finalCentroidsTsv, "finalCentroidsTsv must not be null");
        Objects.requireNonNull(outWebDataDir, "outWebDataDir must not be null");

        copyFile(conf, vocabTsv, new Path(outWebDataDir, "vocab.tsv"));
        copyFile(conf, finalCentroidsTsv, new Path(outWebDataDir, "centroids_final.tsv"));
    }

    /**
     * Loads {@code metrics_iter.json} written by {@link KMeansDriver}.
     */
    public static List<KMeansDriver.IterationMetrics> loadIterationMetrics(Configuration conf,
                                                                           Path metricsIterJson) throws IOException {
        String json = readText(conf, metricsIterJson);
        Type listType = new TypeToken<List<KMeansDriver.IterationMetrics>>() {}.getType();
        List<KMeansDriver.IterationMetrics> list = GSON.fromJson(json, listType);
        return list != null ? list : Collections.<KMeansDriver.IterationMetrics>emptyList();
    }

    /**
     * Reconstructs a {@link KMeansDriver.KMeansRunResult} from {@code finalCentroids} and
     * {@code metrics_iter.json} for standalone CLI evaluation steps.
     */
    public static KMeansDriver.KMeansRunResult loadRunResult(Configuration conf,
                                                             Path finalCentroidsFile,
                                                             Path metricsIterJson,
                                                             double tol) throws IOException {
        List<KMeansDriver.IterationMetrics> metrics = loadIterationMetrics(conf, metricsIterJson);
        int iterations = metrics.size();
        double finalMaxShift = iterations > 0 ? metrics.get(iterations - 1).getMaxShift() : 0.0;
        boolean converged = iterations > 0 && finalMaxShift < tol;
        return new KMeansDriver.KMeansRunResult(finalCentroidsFile, iterations, converged, finalMaxShift, metrics);
    }

    /**
     * Loads {@code ksweep_candidates.json} or {@code k_sweep.json}.
     */
    public static List<KSweepCandidate> loadKSweepCandidates(Configuration conf,
                                                             Path ksweepJson) throws IOException {
        String json = readText(conf, ksweepJson);
        KSweepData data = GSON.fromJson(json, KSweepData.class);
        return data != null && data.getCandidates() != null
                ? data.getCandidates()
                : Collections.<KSweepCandidate>emptyList();
    }

    /**
     * Loads optional {@code cluster_labels.json} mapping clusterId strings to human-readable labels.
     */
    public static Map<String, String> loadClusterLabels(Configuration conf, Path labelsJson) throws IOException {
        if (labelsJson == null) {
            return Collections.emptyMap();
        }
        FileSystem fs = FileSystem.get(labelsJson.toUri(), conf);
        if (!fs.exists(labelsJson)) {
            return Collections.emptyMap();
        }
        String json = readText(conf, labelsJson);
        Type mapType = new TypeToken<Map<String, String>>() {}.getType();
        Map<String, String> parsed = GSON.fromJson(json, mapType);
        return parsed != null ? parsed : Collections.<String, String>emptyMap();
    }

    private static double computeDaviesBouldin(double[][] centroids,
                                               List<List<DocAssignment>> docsByCluster,
                                               double[] clusterScatterSum) {
        int k = centroids.length;
        List<Integer> nonEmpty = new ArrayList<>(k);
        double[] avgScatter = new double[k];
        for (int c = 0; c < k; c++) {
            int count = docsByCluster.get(c).size();
            if (count > 0) {
                nonEmpty.add(c);
                avgScatter[c] = clusterScatterSum[c] / count;
            }
        }
        if (nonEmpty.size() < 2) {
            return 0.0;
        }

        double sumMaxRatio = 0.0;
        for (int i : nonEmpty) {
            double maxRatio = 0.0;
            for (int j : nonEmpty) {
                if (i == j) {
                    continue;
                }
                double dist = Math.max(1e-12, CentroidIO.cosineDistance(centroids[i], centroids[j]));
                double ratio = (avgScatter[i] + avgScatter[j]) / dist;
                if (ratio > maxRatio) {
                    maxRatio = ratio;
                }
            }
            sumMaxRatio += maxRatio;
        }
        return sumMaxRatio / nonEmpty.size();
    }

    private static double computeStratifiedSilhouette(Configuration conf,
                                                      Path vectorsSeqDir,
                                                      Map<Integer, DocAssignment> assignMap,
                                                      List<List<DocAssignment>> docsByCluster,
                                                      long seed) throws IOException {
        int totalDocs = assignMap.size();
        if (totalDocs < 2) {
            return 0.0;
        }

        int nonEmptyClusters = 0;
        for (List<DocAssignment> list : docsByCluster) {
            if (!list.isEmpty()) {
                nonEmptyClusters++;
            }
        }
        if (nonEmptyClusters < 2) {
            return 0.0;
        }

        Set<Integer> sampledIds = selectStratifiedSampleIds(docsByCluster, totalDocs, SILHOUETTE_SAMPLE_CAP, seed);
        if (sampledIds.size() < 2) {
            return 0.0;
        }

        List<SampledVector> sample = loadSampledVectors(conf, vectorsSeqDir, assignMap, sampledIds);
        if (sample.size() < 2) {
            return 0.0;
        }

        int k = docsByCluster.size();
        List<List<Integer>> sampleIdxByCluster = new ArrayList<>(k);
        for (int c = 0; c < k; c++) {
            sampleIdxByCluster.add(new ArrayList<Integer>());
        }
        for (int i = 0; i < sample.size(); i++) {
            int cid = sample.get(i).clusterId;
            if (cid >= 0 && cid < k) {
                sampleIdxByCluster.get(cid).add(i);
            }
        }

        double totalSilhouette = 0.0;
        int counted = 0;

        for (int i = 0; i < sample.size(); i++) {
            SampledVector sv = sample.get(i);
            int ownCluster = sv.clusterId;
            List<Integer> ownIndices = sampleIdxByCluster.get(ownCluster);
            if (ownIndices.size() <= 1) {
                counted++;
                continue;
            }

            double aSum = 0.0;
            for (int j : ownIndices) {
                if (j != i) {
                    aSum += Math.max(0.0, 1.0 - sv.vector.dot(sample.get(j).vector));
                }
            }
            double a = aSum / (ownIndices.size() - 1);

            double b = Double.POSITIVE_INFINITY;
            for (int c = 0; c < k; c++) {
                if (c == ownCluster) {
                    continue;
                }
                List<Integer> otherIndices = sampleIdxByCluster.get(c);
                if (otherIndices.isEmpty()) {
                    continue;
                }
                double sum = 0.0;
                for (int j : otherIndices) {
                    sum += Math.max(0.0, 1.0 - sv.vector.dot(sample.get(j).vector));
                }
                double avg = sum / otherIndices.size();
                if (avg < b) {
                    b = avg;
                }
            }

            if (!Double.isInfinite(b)) {
                double denom = Math.max(a, b);
                double s = denom > 0.0 ? (b - a) / denom : 0.0;
                totalSilhouette += s;
            }
            counted++;
        }

        return counted > 0 ? totalSilhouette / counted : 0.0;
    }

    private static Set<Integer> selectStratifiedSampleIds(List<List<DocAssignment>> docsByCluster,
                                                          int totalDocs,
                                                          int cap,
                                                          long seed) {
        Set<Integer> sampled = new HashSet<>(Math.min(totalDocs, cap) * 2);
        if (totalDocs <= cap) {
            for (List<DocAssignment> list : docsByCluster) {
                for (DocAssignment da : list) {
                    sampled.add(da.docId);
                }
            }
            return sampled;
        }

        Random rng = new Random(seed);
        int nonEmptyRemaining = 0;
        for (List<DocAssignment> list : docsByCluster) {
            if (!list.isEmpty()) {
                nonEmptyRemaining++;
            }
        }
        int remaining = cap;
        int k = docsByCluster.size();
        for (int c = 0; c < k && remaining > 0; c++) {
            List<DocAssignment> list = docsByCluster.get(c);
            if (list.isEmpty()) {
                continue;
            }
            nonEmptyRemaining--;
            int maxAllowedForThis = Math.max(1, remaining - nonEmptyRemaining);
            int quota = Math.max(1, (int) Math.round((double) cap * list.size() / totalDocs));
            quota = Math.min(quota, Math.min(list.size(), Math.min(remaining, maxAllowedForThis)));

            List<Integer> ids = new ArrayList<>(list.size());
            for (DocAssignment da : list) {
                ids.add(da.docId);
            }
            Collections.sort(ids);
            Collections.shuffle(ids, rng);
            for (int i = 0; i < quota; i++) {
                sampled.add(ids.get(i));
            }
            remaining -= quota;
        }
        return sampled;
    }

    private static List<SampledVector> loadSampledVectors(Configuration conf,
                                                          Path vectorsSeqDir,
                                                          Map<Integer, DocAssignment> assignMap,
                                                          Set<Integer> sampledIds) throws IOException {
        FileSystem fs = FileSystem.get(vectorsSeqDir.toUri(), conf);
        List<SampledVector> result = new ArrayList<>(sampledIds.size());
        IntWritable key = new IntWritable();
        SparseVectorWritable val = new SparseVectorWritable();

        for (FileStatus st : sortedDataFiles(fs, vectorsSeqDir)) {
            try (SequenceFile.Reader reader = new SequenceFile.Reader(conf, SequenceFile.Reader.file(st.getPath()))) {
                while (reader.next(key, val)) {
                    int docId = key.get();
                    if (!sampledIds.contains(docId)) {
                        continue;
                    }
                    DocAssignment da = assignMap.get(docId);
                    if (da != null) {
                        result.add(new SampledVector(da.clusterId, new SparseVectorWritable(val.getIndices(), val.getValues())));
                    }
                }
            }
        }
        return result;
    }

    private static final class ExternalEvalResult {
        final double purity;
        final double nmi;
        final double ari;
        final double vMeasure;
        final int singleLabelProxyCount;

        ExternalEvalResult(double purity, double nmi, double ari, double vMeasure, int singleLabelProxyCount) {
            this.purity = purity;
            this.nmi = nmi;
            this.ari = ari;
            this.vMeasure = vMeasure;
            this.singleLabelProxyCount = singleLabelProxyCount;
        }
    }

    private static ExternalEvalResult evaluateSingleLabelProxyAndRepTags(Configuration conf,
                                                                        Path docTagsDir,
                                                                        int k,
                                                                        List<String> top12Tags,
                                                                        Set<Integer> repDocIds,
                                                                        Map<Integer, List<String>> repDocTagsOut) throws IOException {
        Map<String, Integer> topTagToIdx = new HashMap<>(top12Tags.size() * 2);
        for (int i = 0; i < top12Tags.size(); i++) {
            topTagToIdx.put(top12Tags.get(i), i);
        }

        int numLabels = top12Tags.size();
        int[][] contingency = new int[k][Math.max(1, numLabels)];
        int proxyCount = 0;

        FileSystem fs = FileSystem.get(docTagsDir.toUri(), conf);
        if (fs.exists(docTagsDir)) {
            for (FileStatus st : sortedDataFiles(fs, docTagsDir)) {
                try (FSDataInputStream in = fs.open(st.getPath());
                     BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.isEmpty()) {
                            continue;
                        }
                        String[] cols = line.split("\t", -1);
                        if (cols.length < 2) {
                            continue;
                        }
                        int docId = Integer.parseInt(cols[0].trim());
                        int clusterId = Integer.parseInt(cols[1].trim());
                        String tagsCol = cols.length >= 3 ? cols[2].trim() : "";

                        List<String> docTags = Collections.emptyList();
                        if (!tagsCol.isEmpty()) {
                            String[] parts = tagsCol.split(",");
                            docTags = new ArrayList<>(parts.length);
                            for (String p : parts) {
                                String t = p.trim();
                                if (!t.isEmpty()) {
                                    docTags.add(t);
                                }
                            }
                        }

                        if (repDocIds.contains(docId)) {
                            repDocTagsOut.put(docId, docTags);
                        }

                        if (numLabels > 0 && clusterId >= 0 && clusterId < k && !docTags.isEmpty()) {
                            int matchedTopTagIdx = -1;
                            int matchCount = 0;
                            for (String t : docTags) {
                                Integer idx = topTagToIdx.get(t);
                                if (idx != null) {
                                    matchedTopTagIdx = idx;
                                    matchCount++;
                                    if (matchCount > 1) {
                                        break;
                                    }
                                }
                            }
                            if (matchCount == 1) {
                                contingency[clusterId][matchedTopTagIdx]++;
                                proxyCount++;
                            }
                        }
                    }
                }
            }
        }

        if (proxyCount == 0 || numLabels == 0) {
            return new ExternalEvalResult(0.0, 0.0, 0.0, 0.0, 0);
        }

        int[] rowSums = new int[k];
        int[] colSums = new int[numLabels];
        for (int c = 0; c < k; c++) {
            for (int t = 0; t < numLabels; t++) {
                int nct = contingency[c][t];
                rowSums[c] += nct;
                colSums[t] += nct;
            }
        }

        // Purity
        int correctSum = 0;
        for (int c = 0; c < k; c++) {
            int maxInCluster = 0;
            for (int t = 0; t < numLabels; t++) {
                if (contingency[c][t] > maxInCluster) {
                    maxInCluster = contingency[c][t];
                }
            }
            correctSum += maxInCluster;
        }
        double purity = (double) correctSum / proxyCount;

        // Entropies, Mutual Information, NMI, and V-Measure
        double n = proxyCount;
        double hClusters = 0.0;
        for (int c = 0; c < k; c++) {
            if (rowSums[c] > 0) {
                double p = rowSums[c] / n;
                hClusters -= p * Math.log(p);
            }
        }
        double hLabels = 0.0;
        for (int t = 0; t < numLabels; t++) {
            if (colSums[t] > 0) {
                double p = colSums[t] / n;
                hLabels -= p * Math.log(p);
            }
        }
        double mi = 0.0;
        for (int c = 0; c < k; c++) {
            if (rowSums[c] == 0) {
                continue;
            }
            for (int t = 0; t < numLabels; t++) {
                int nct = contingency[c][t];
                if (nct > 0) {
                    mi += (nct / n) * Math.log((n * nct) / ((double) rowSums[c] * colSums[t]));
                }
            }
        }

        double homogeneity = hLabels == 0.0 ? 1.0 : clamp01(mi / hLabels);
        double completeness = hClusters == 0.0 ? 1.0 : clamp01(mi / hClusters);
        double vMeasure = (homogeneity + completeness) == 0.0
                ? 0.0
                : clamp01((2.0 * homogeneity * completeness) / (homogeneity + completeness));
        double nmi = (hClusters + hLabels) == 0.0
                ? 1.0
                : clamp01((2.0 * mi) / (hClusters + hLabels));

        // Adjusted Rand Index
        double ari;
        if (proxyCount < 2) {
            ari = 1.0;
        } else {
            double sumCombN = 0.0;
            for (int c = 0; c < k; c++) {
                for (int t = 0; t < numLabels; t++) {
                    sumCombN += comb2(contingency[c][t]);
                }
            }
            double sumCombA = 0.0;
            for (int c = 0; c < k; c++) {
                sumCombA += comb2(rowSums[c]);
            }
            double sumCombB = 0.0;
            for (int t = 0; t < numLabels; t++) {
                sumCombB += comb2(colSums[t]);
            }
            double totalPairs = comb2(proxyCount);
            double expectedIndex = (sumCombA * sumCombB) / totalPairs;
            double maxIndex = 0.5 * (sumCombA + sumCombB);
            double denom = maxIndex - expectedIndex;
            if (denom == 0.0) {
                ari = Math.abs(sumCombN - expectedIndex) < 1e-12 ? 1.0 : 0.0;
            } else {
                ari = (sumCombN - expectedIndex) / denom;
            }
        }

        return new ExternalEvalResult(purity, nmi, ari, vMeasure, proxyCount);
    }

    private static double comb2(int n) {
        return n < 2 ? 0.0 : ((double) n * (n - 1)) / 2.0;
    }

    private static double clamp01(double value) {
        if (value < 0.0) {
            return 0.0;
        }
        return Math.min(1.0, value);
    }

    private static HeatmapData buildHeatmap(List<Integer> clusterIds,
                                            List<String> clusterLabels,
                                            List<String> top12Tags,
                                            Map<Integer, Map<String, Integer>> clusterTagCounts) {
        int k = clusterIds.size();
        int m = top12Tags.size();
        int[][] matrix = new int[k][m];
        double[][] rowNormalized = new double[k][m];

        for (int row = 0; row < k; row++) {
            int cid = clusterIds.get(row);
            Map<String, Integer> counts = clusterTagCounts.getOrDefault(cid, Collections.<String, Integer>emptyMap());
            int rowSum = 0;
            for (int col = 0; col < m; col++) {
                int cnt = counts.getOrDefault(top12Tags.get(col), 0);
                matrix[row][col] = cnt;
                rowSum += cnt;
            }
            if (rowSum > 0) {
                for (int col = 0; col < m; col++) {
                    rowNormalized[row][col] = matrix[row][col] / (double) rowSum;
                }
            }
        }
        return new HeatmapData(clusterIds, clusterLabels, top12Tags, matrix, rowNormalized);
    }

    private static List<KeywordWeight> extractTopKeywords(double[] centroid, String[] idToTerm, int limit) {
        List<Integer> nonZero = new ArrayList<>();
        for (int i = 0; i < centroid.length && i < idToTerm.length; i++) {
            if (centroid[i] > 0.0 && idToTerm[i] != null) {
                nonZero.add(i);
            }
        }
        nonZero.sort(new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                int cmp = Double.compare(centroid[b], centroid[a]);
                return cmp != 0 ? cmp : idToTerm[a].compareTo(idToTerm[b]);
            }
        });
        int take = Math.min(limit, nonZero.size());
        List<KeywordWeight> result = new ArrayList<>(take);
        for (int i = 0; i < take; i++) {
            int idx = nonZero.get(i);
            result.add(new KeywordWeight(idToTerm[idx], centroid[idx]));
        }
        return result;
    }

    private static List<TagCount> extractTopClusterTags(Map<String, Integer> tagCounts, int limit) {
        if (tagCounts == null || tagCounts.isEmpty()) {
            return Collections.emptyList();
        }
        List<TagCount> list = new ArrayList<>(tagCounts.size());
        for (Map.Entry<String, Integer> e : tagCounts.entrySet()) {
            list.add(new TagCount(e.getKey(), e.getValue()));
        }
        list.sort(new Comparator<TagCount>() {
            @Override
            public int compare(TagCount a, TagCount b) {
                int cmp = Integer.compare(b.count, a.count);
                return cmp != 0 ? cmp : a.tag.compareTo(b.tag);
            }
        });
        return new ArrayList<>(list.subList(0, Math.min(limit, list.size())));
    }

    private static List<String> selectTopTags(Map<String, Integer> globalTagCounts, int limit) {
        if (globalTagCounts.isEmpty()) {
            return Collections.emptyList();
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(globalTagCounts.entrySet());
        list.sort(new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                int cmp = Integer.compare(b.getValue(), a.getValue());
                return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
            }
        });
        int take = Math.min(limit, list.size());
        List<String> top = new ArrayList<>(take);
        for (int i = 0; i < take; i++) {
            top.add(list.get(i).getKey());
        }
        return top;
    }

    private static String resolveClusterLabel(int clusterId,
                                              Map<String, String> customLabels,
                                              List<TagCount> topTags,
                                              List<KeywordWeight> topKeywords) {
        String custom = customLabels.get(Integer.toString(clusterId));
        if (custom != null && !custom.trim().isEmpty()) {
            return custom.trim();
        }
        if (!topTags.isEmpty()) {
            return "Cụm " + clusterId + " (" + topTags.get(0).getTag() + ")";
        }
        if (!topKeywords.isEmpty()) {
            return "Cụm " + clusterId + " (" + topKeywords.get(0).getTerm() + ")";
        }
        return "Cụm " + clusterId;
    }

    private static String[] loadVocabTerms(Configuration conf, Path vocabTsv) throws IOException {
        Map<Integer, String> map = new HashMap<>();
        int maxId = -1;
        FileSystem fs = FileSystem.get(vocabTsv.toUri(), conf);
        try (FSDataInputStream in = fs.open(vocabTsv);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length < 2) {
                    continue;
                }
                String term = cols[0];
                int termId = Integer.parseInt(cols[1].trim());
                map.put(termId, term);
                if (termId > maxId) {
                    maxId = termId;
                }
            }
        }
        String[] arr = new String[Math.max(0, maxId + 1)];
        for (Map.Entry<Integer, String> e : map.entrySet()) {
            if (e.getKey() >= 0) {
                arr[e.getKey()] = e.getValue();
            }
        }
        return arr;
    }

    private static Map<Integer, DocAssignment> loadAssignments(Configuration conf, Path assignDir) throws IOException {
        Map<Integer, DocAssignment> map = new HashMap<>();
        FileSystem fs = FileSystem.get(assignDir.toUri(), conf);
        for (FileStatus st : sortedDataFiles(fs, assignDir)) {
            try (FSDataInputStream in = fs.open(st.getPath());
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) {
                        continue;
                    }
                    String[] cols = line.split("\t", -1);
                    if (cols.length < 3) {
                        continue;
                    }
                    int docId = Integer.parseInt(cols[0].trim());
                    int clusterId = Integer.parseInt(cols[1].trim());
                    double cosineSim = Double.parseDouble(cols[2].trim());
                    map.put(docId, new DocAssignment(docId, clusterId, cosineSim));
                }
            }
        }
        return map;
    }

    private static void loadClusterTagCounts(Configuration conf,
                                             Path tagCountsDir,
                                             Map<Integer, Map<String, Integer>> clusterTagCounts,
                                             Map<String, Integer> globalTagCounts) throws IOException {
        FileSystem fs = FileSystem.get(tagCountsDir.toUri(), conf);
        for (FileStatus st : sortedDataFiles(fs, tagCountsDir)) {
            try (FSDataInputStream in = fs.open(st.getPath());
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) {
                        continue;
                    }
                    String[] cols = line.split("\t", -1);
                    if (cols.length < 3) {
                        continue;
                    }
                    int clusterId = Integer.parseInt(cols[0].trim());
                    String tag = cols[1].trim();
                    int count = Integer.parseInt(cols[2].trim());

                    Map<String, Integer> perCluster = clusterTagCounts.get(clusterId);
                    if (perCluster == null) {
                        perCluster = new HashMap<>();
                        clusterTagCounts.put(clusterId, perCluster);
                    }
                    perCluster.merge(tag, count, Integer::sum);
                    globalTagCounts.merge(tag, count, Integer::sum);
                }
            }
        }
    }

    private static Map<Integer, QuestionMeta> loadQuestionMetadata(Configuration conf,
                                                                   Path questionsTsv,
                                                                   Set<Integer> targetIds) throws IOException {
        if (targetIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, QuestionMeta> map = new HashMap<>(targetIds.size() * 2);
        FileSystem fs = FileSystem.get(questionsTsv.toUri(), conf);
        try (FSDataInputStream in = fs.open(questionsTsv);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                int t1 = line.indexOf('\t');
                if (t1 <= 0) {
                    continue;
                }
                int id;
                try {
                    id = Integer.parseInt(line.substring(0, t1).trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                if (!targetIds.contains(id)) {
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length < 4) {
                    continue;
                }
                int year = Integer.parseInt(cols[1].trim());
                int score = Integer.parseInt(cols[2].trim());
                String title = cols[3];
                map.put(id, new QuestionMeta(id, year, score, title));
                if (map.size() == targetIds.size()) {
                    break;
                }
            }
        }
        return map;
    }

    private static String buildKSweepMarkdown(List<KSweepEntry> entries, KSweepEntry bestEntry) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Phase 1 K-Sweep Summary\n\n");
        sb.append("| K | Iterations | Converged | Cosine Inertia | Silhouette | Davies-Bouldin | Purity | NMI | ARI | V-Measure | Proxy Docs | Duration (ms) |\n");
        sb.append("| ---: | ---: | :---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |\n");
        for (KSweepEntry entry : entries) {
            SummaryData s = entry.getEvalMetrics().getSummary();
            sb.append(String.format(
                    Locale.ROOT,
                    "| %d | %d | %s | %.2f | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %d | %d |\n",
                    s.kSelected,
                    s.iterations,
                    s.converged ? "Yes" : "No",
                    s.cosineInertia,
                    s.silhouette,
                    s.daviesBouldin,
                    s.purity,
                    s.nmi,
                    s.ari,
                    s.vMeasure,
                    s.singleLabelProxyCount,
                    entry.getDurationMs()
            ));
        }

        if (bestEntry != null) {
            sb.append("\n**Recommended K by Silhouette:** `K = ")
                    .append(bestEntry.getEvalMetrics().getKSelected())
                    .append("` (Silhouette = ")
                    .append(String.format(Locale.ROOT, "%.4f", bestEntry.getEvalMetrics().getSilhouette()))
                    .append(")\n\n");
        }

        for (KSweepEntry entry : entries) {
            ClustersData cd = entry.getEvalMetrics().getClusters();
            sb.append("## K = ").append(cd.getK()).append("\n\n");
            sb.append("| Cluster | Size | % | Top-10 Keywords | Top-10 Tags |\n");
            sb.append("| ---: | ---: | ---: | :--- | :--- |\n");
            for (ClusterProfile cp : cd.getClusters()) {
                StringBuilder kwSb = new StringBuilder();
                int kwLimit = Math.min(10, cp.getTopKeywords().size());
                for (int i = 0; i < kwLimit; i++) {
                    if (i > 0) {
                        kwSb.append(", ");
                    }
                    kwSb.append(cp.getTopKeywords().get(i).getTerm());
                }
                StringBuilder tagSb = new StringBuilder();
                int tagLimit = Math.min(10, cp.getTopTags().size());
                for (int i = 0; i < tagLimit; i++) {
                    if (i > 0) {
                        tagSb.append(", ");
                    }
                    TagCount tc = cp.getTopTags().get(i);
                    tagSb.append(tc.getTag()).append(" (").append(tc.getCount()).append(")");
                }
                sb.append(String.format(
                        Locale.ROOT,
                        "| %d | %d | %.2f%% | %s | %s |\n",
                        cp.getClusterId(),
                        cp.getSize(),
                        cp.getPercentage(),
                        kwSb.toString(),
                        tagSb.toString()
                ));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private static List<FileStatus> sortedDataFiles(FileSystem fs, Path dir) throws IOException {
        FileStatus[] statuses = fs.listStatus(dir);
        if (statuses == null) {
            return Collections.emptyList();
        }
        List<FileStatus> files = new ArrayList<>();
        for (FileStatus st : statuses) {
            String name = st.getPath().getName();
            if (st.isFile() && !name.startsWith("_") && !name.startsWith(".")) {
                files.add(st);
            }
        }
        files.sort(Comparator.comparing(st -> st.getPath().getName()));
        return files;
    }

    private static void writeJson(Configuration conf, Path outPath, Object payload) throws IOException {
        writeText(conf, outPath, GSON.toJson(payload));
    }

    private static void writeText(Configuration conf, Path outPath, String content) throws IOException {
        FileSystem fs = FileSystem.get(outPath.toUri(), conf);
        Path parent = outPath.getParent();
        if (parent != null && !fs.exists(parent)) {
            fs.mkdirs(parent);
        }
        try (FSDataOutputStream out = fs.create(outPath, true);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.write(content);
        }
    }

    private static String readText(Configuration conf, Path path) throws IOException {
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
        return sb.toString();
    }

    private static void copyFile(Configuration conf, Path src, Path dst) throws IOException {
        FileSystem srcFs = FileSystem.get(src.toUri(), conf);
        FileSystem dstFs = FileSystem.get(dst.toUri(), conf);
        Path parent = dst.getParent();
        if (parent != null && !dstFs.exists(parent)) {
            dstFs.mkdirs(parent);
        }
        byte[] buffer = new byte[16 * 1024];
        try (FSDataInputStream in = srcFs.open(src);
             FSDataOutputStream out = dstFs.create(dst, true)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
        }
    }
}
