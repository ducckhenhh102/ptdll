package com.duckmeans.web;

import com.duckmeans.text.TextPreprocessor;
import com.google.gson.Gson;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Loads {@code vocab.tsv}, {@code centroids_final.tsv}, and {@code clusters.json} at startup
 * and classifies unseen StackOverflow-style questions into the closest Spherical K-Means cluster.
 */
public final class PredictorService {

    private static final int TOP_CLUSTERS_LIMIT = 3;
    private static final int TOP_KEYWORDS_LIMIT = 10;
    private static final int TOP_SIMILAR_QUESTIONS_LIMIT = 3;
    private static final Gson GSON = new Gson();

    private final Map<String, VocabEntry> vocab;
    private final List<CentroidCluster> centroids;
    private final Map<Integer, ClusterMeta> clusterMetaMap;

    // Khởi tạo tầng suy luận trực tuyến (online inference): nạp 1 lần vào RAM 3 tệp kết quả từ Hadoop
    // (vocab.tsv, centroids_final.tsv, clusters.json) để dự đoán câu hỏi mới trong vài mili-giây mà không cần chạy lại YARN.
    public PredictorService(Path dataDir) throws IOException {
        Objects.requireNonNull(dataDir, "dataDir must not be null");
        Path vocabFile = dataDir.resolve("vocab.tsv");
        Path centroidsFile = dataDir.resolve("centroids_final.tsv");
        Path clustersFile = dataDir.resolve("clusters.json");

        VocabLoadResult vocabResult = loadVocab(vocabFile);
        this.vocab = Collections.unmodifiableMap(vocabResult.entries);
        this.clusterMetaMap = Collections.unmodifiableMap(loadClustersMeta(clustersFile));
        this.centroids = Collections.unmodifiableList(
                loadCentroids(centroidsFile, vocabResult.maxTermId + 1)
        );
    }

    /**
     * Vectorizes {@code (title, body)} with the exact sublinear TF-IDF &amp; L2 normalization used
     * in {@code TfIdfVectorizeJob}, then ranks all {@code K} centroids by cosine similarity.
     */
    public PredictResponse predict(String title, String body) {
        String safeTitle = title == null ? "" : title;
        String safeBody = body == null ? "" : body;

        // Bước 1: Dùng lại ĐÚNG TextPreprocessor của Hadoop (Title x2 + Body <= 200 token + 14 thuật ngữ đặc biệt).
        Map<String, Integer> termFreqs = TextPreprocessor.extractTermFrequencies(safeTitle, safeBody);
        if (termFreqs.isEmpty()) {
            return PredictResponse.noMatch(
                    "Câu hỏi quá ngắn hoặc chỉ chứa từ dừng/nhiễu (cần ít nhất "
                            + TextPreprocessor.MIN_VALID_TOKENS
                            + " từ khóa kỹ thuật hợp lệ để phân loại)."
            );
        }

        // Bước 2: Tra từ điển vocab.tsv và tính trọng số Sublinear TF-IDF = (1 + ln(tf)) * idf.
        List<WeightedTerm> matched = new ArrayList<>();
        double sumSq = 0.0;
        for (Map.Entry<String, Integer> entry : termFreqs.entrySet()) {
            int tf = entry.getValue();
            if (tf <= 0) {
                continue;
            }
            VocabEntry vocabEntry = vocab.get(entry.getKey());
            if (vocabEntry == null) {
                continue;
            }
            double rawTfIdf = (1.0 + Math.log(tf)) * vocabEntry.idf;
            if (rawTfIdf <= 0.0 || !Double.isFinite(rawTfIdf)) {
                continue;
            }
            matched.add(new WeightedTerm(entry.getKey(), vocabEntry.termId, tf, vocabEntry.idf, rawTfIdf));
            sumSq += rawTfIdf * rawTfIdf;
        }

        if (matched.isEmpty() || sumSq <= 0.0 || !Double.isFinite(sumSq)) {
            return PredictResponse.noMatch(
                    "Không tìm thấy từ khóa nào trong câu hỏi khớp với từ vựng mô hình. "
                            + "Vui lòng nhập thêm thuật ngữ lập trình tiếng Anh (ví dụ: java, spring, pandas, react)."
            );
        }

        if (centroids.isEmpty()) {
            return PredictResponse.noMatch("Mô hình chưa có tâm cụm nào được nạp.");
        }

        // Bước 3: Chuẩn hóa L2 vector câu hỏi (chia cho căn tổng bình phương) rồi tính độ tương đồng Cosine với cả K tâm cụm.
        double norm = Math.sqrt(sumSq);
        List<MatchedKeyword> normalizedKeywords = new ArrayList<>(matched.size());
        for (WeightedTerm wt : matched) {
            double normalizedWeight = wt.rawWeight / norm;
            if (!Double.isFinite(normalizedWeight)) {
                normalizedWeight = 0.0;
            }
            normalizedKeywords.add(new MatchedKeyword(wt.term, wt.termId, normalizedWeight, wt.tf, wt.idf));
        }

        List<ClusterScore> scoredClusters = new ArrayList<>(centroids.size());
        for (CentroidCluster cluster : centroids) {
            double dot = 0.0;
            if (cluster.norm > 0.0) {
                for (MatchedKeyword kw : normalizedKeywords) {
                    if (kw.termId >= 0 && kw.termId < cluster.weights.length) {
                        dot += kw.weight * cluster.weights[kw.termId];
                    }
                }
                dot = dot / cluster.norm;
            }
            double similarity = clampSimilarity(dot);
            ClusterMeta meta = clusterMetaMap.get(cluster.clusterId);
            String name = meta != null && meta.label != null && !meta.label.trim().isEmpty()
                    ? meta.label
                    : ("Cụm " + cluster.clusterId);
            scoredClusters.add(new ClusterScore(cluster.clusterId, name, similarity));
        }

        scoredClusters.sort(new Comparator<ClusterScore>() {
            @Override
            public int compare(ClusterScore a, ClusterScore b) {
                int cmp = Double.compare(b.cosineSimilarity, a.cosineSimilarity);
                return cmp != 0 ? cmp : Integer.compare(a.clusterId, b.clusterId);
            }
        });

        normalizedKeywords.sort(new Comparator<MatchedKeyword>() {
            @Override
            public int compare(MatchedKeyword a, MatchedKeyword b) {
                int cmp = Double.compare(b.weight, a.weight);
                return cmp != 0 ? cmp : a.term.compareTo(b.term);
            }
        });

        List<ClusterScore> topClusters = new ArrayList<>(
                scoredClusters.subList(0, Math.min(TOP_CLUSTERS_LIMIT, scoredClusters.size()))
        );

        List<MatchedKeyword> topKeywords = new ArrayList<>(
                normalizedKeywords.subList(0, Math.min(TOP_KEYWORDS_LIMIT, normalizedKeywords.size()))
        );

        // Bước 4: Lấy cụm có điểm Cosine cao nhất kèm 3 câu hỏi đại diện đầu tiên của cụm đó (từ clusters.json).
        ClusterScore winner = topClusters.get(0);
        ClusterMeta winnerMeta = clusterMetaMap.get(winner.clusterId);
        List<SimilarQuestion> similarQuestions = Collections.emptyList();
        if (winnerMeta != null && winnerMeta.representativeQuestions != null && !winnerMeta.representativeQuestions.isEmpty()) {
            int limit = Math.min(TOP_SIMILAR_QUESTIONS_LIMIT, winnerMeta.representativeQuestions.size());
            similarQuestions = new ArrayList<>(winnerMeta.representativeQuestions.subList(0, limit));
        }

        return PredictResponse.ok(
                winner.clusterId,
                winner.clusterName,
                winner.cosineSimilarity,
                topClusters,
                topKeywords,
                similarQuestions
        );
    }

    private static double clampSimilarity(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        if (value > 1.0) {
            return 1.0;
        }
        if (value < -1.0) {
            return -1.0;
        }
        return value;
    }

    private static VocabLoadResult loadVocab(Path vocabFile) throws IOException {
        if (!Files.isRegularFile(vocabFile)) {
            throw new IOException("Missing vocabulary file: " + vocabFile);
        }
        Map<String, VocabEntry> entries = new HashMap<>();
        int maxTermId = -1;
        try (BufferedReader reader = Files.newBufferedReader(vocabFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length < 4) {
                    continue;
                }
                String term = cols[0];
                int termId = Integer.parseInt(cols[1].trim());
                double idf = Double.parseDouble(cols[3].trim());
                if (termId >= 0 && Double.isFinite(idf)) {
                    entries.put(term, new VocabEntry(termId, idf));
                    if (termId > maxTermId) {
                        maxTermId = termId;
                    }
                }
            }
        }
        return new VocabLoadResult(entries, maxTermId);
    }

    private static List<CentroidCluster> loadCentroids(Path centroidsFile, int minDim) throws IOException {
        if (!Files.isRegularFile(centroidsFile)) {
            throw new IOException("Missing centroids file: " + centroidsFile);
        }

        List<RawCentroid> rawList = new ArrayList<>();
        int maxIdx = Math.max(0, minDim - 1);

        try (BufferedReader reader = Files.newBufferedReader(centroidsFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                int tabIdx = line.indexOf('\t');
                if (tabIdx <= 0) {
                    continue;
                }
                int clusterId = Integer.parseInt(line.substring(0, tabIdx).trim());
                String encoded = line.substring(tabIdx + 1).trim();
                List<Integer> indices = new ArrayList<>();
                List<Double> values = new ArrayList<>();

                if (!encoded.isEmpty()) {
                    String[] parts = encoded.split(",");
                    for (String part : parts) {
                        if (part.isEmpty()) {
                            continue;
                        }
                        int colonIdx = part.indexOf(':');
                        if (colonIdx <= 0 || colonIdx == part.length() - 1) {
                            continue;
                        }
                        int idx = Integer.parseInt(part.substring(0, colonIdx).trim());
                        double val = Double.parseDouble(part.substring(colonIdx + 1).trim());
                        if (idx >= 0 && Double.isFinite(val)) {
                            indices.add(idx);
                            values.add(val);
                            if (idx > maxIdx) {
                                maxIdx = idx;
                            }
                        }
                    }
                }
                rawList.add(new RawCentroid(clusterId, indices, values));
            }
        }

        int dim = maxIdx + 1;
        List<CentroidCluster> result = new ArrayList<>(rawList.size());
        for (RawCentroid raw : rawList) {
            double[] weights = new double[dim];
            double sumSq = 0.0;
            for (int i = 0; i < raw.indices.size(); i++) {
                int idx = raw.indices.get(i);
                double val = raw.values.get(i);
                weights[idx] = val;
                sumSq += val * val;
            }
            double norm = sumSq > 0.0 && Double.isFinite(sumSq) ? Math.sqrt(sumSq) : 0.0;
            result.add(new CentroidCluster(raw.clusterId, weights, norm));
        }

        result.sort(Comparator.comparingInt(c -> c.clusterId));
        return result;
    }

    private static Map<Integer, ClusterMeta> loadClustersMeta(Path clustersFile) throws IOException {
        if (!Files.isRegularFile(clustersFile)) {
            return Collections.emptyMap();
        }
        String json = new String(Files.readAllBytes(clustersFile), StandardCharsets.UTF_8);
        ClustersFile file = GSON.fromJson(json, ClustersFile.class);
        if (file == null || file.clusters == null) {
            return Collections.emptyMap();
        }
        Map<Integer, ClusterMeta> map = new LinkedHashMap<>();
        for (ClusterMeta meta : file.clusters) {
            if (meta != null) {
                map.put(meta.clusterId, meta);
            }
        }
        return map;
    }

    private static final class VocabEntry {
        final int termId;
        final double idf;

        VocabEntry(int termId, double idf) {
            this.termId = termId;
            this.idf = idf;
        }
    }

    private static final class VocabLoadResult {
        final Map<String, VocabEntry> entries;
        final int maxTermId;

        VocabLoadResult(Map<String, VocabEntry> entries, int maxTermId) {
            this.entries = entries;
            this.maxTermId = maxTermId;
        }
    }

    private static final class RawCentroid {
        final int clusterId;
        final List<Integer> indices;
        final List<Double> values;

        RawCentroid(int clusterId, List<Integer> indices, List<Double> values) {
            this.clusterId = clusterId;
            this.indices = indices;
            this.values = values;
        }
    }

    private static final class CentroidCluster {
        final int clusterId;
        final double[] weights;
        final double norm;

        CentroidCluster(int clusterId, double[] weights, double norm) {
            this.clusterId = clusterId;
            this.weights = weights;
            this.norm = norm;
        }
    }

    private static final class WeightedTerm {
        final String term;
        final int termId;
        final int tf;
        final double idf;
        final double rawWeight;

        WeightedTerm(String term, int termId, int tf, double idf, double rawWeight) {
            this.term = term;
            this.termId = termId;
            this.tf = tf;
            this.idf = idf;
            this.rawWeight = rawWeight;
        }
    }

    private static final class ClustersFile {
        List<ClusterMeta> clusters;
    }

    private static final class ClusterMeta {
        int clusterId;
        String label;
        List<SimilarQuestion> representativeQuestions;
    }

    public static final class ClusterScore {
        private final int clusterId;
        private final String clusterName;
        private final double cosineSimilarity;

        public ClusterScore(int clusterId, String clusterName, double cosineSimilarity) {
            this.clusterId = clusterId;
            this.clusterName = clusterName;
            this.cosineSimilarity = cosineSimilarity;
        }

        public int getClusterId() { return clusterId; }
        public String getClusterName() { return clusterName; }
        public double getCosineSimilarity() { return cosineSimilarity; }
    }

    public static final class MatchedKeyword {
        private final String term;
        private final transient int termId;
        private final double weight;
        private final int tf;
        private final double idf;

        public MatchedKeyword(String term, int termId, double weight, int tf, double idf) {
            this.term = term;
            this.termId = termId;
            this.weight = weight;
            this.tf = tf;
            this.idf = idf;
        }

        public String getTerm() { return term; }
        public double getWeight() { return weight; }
        public int getTf() { return tf; }
        public double getIdf() { return idf; }
    }

    public static final class SimilarQuestion {
        private int id;
        private String title;
        private int score;
        private int year;
        private double cosineSim;
        private List<String> tags;

        public int getId() { return id; }
        public String getTitle() { return title; }
        public int getScore() { return score; }
        public int getYear() { return year; }
        public double getCosineSim() { return cosineSim; }
        public List<String> getTags() { return tags; }
    }

    public static final class PredictResponse {
        private final String status;
        private final String message;
        private final Integer predictedClusterId;
        private final String predictedClusterName;
        private final double cosineSimilarity;
        private final List<ClusterScore> topClusters;
        private final List<MatchedKeyword> matchedKeywords;
        private final List<SimilarQuestion> similarQuestions;

        private PredictResponse(String status,
                                String message,
                                Integer predictedClusterId,
                                String predictedClusterName,
                                double cosineSimilarity,
                                List<ClusterScore> topClusters,
                                List<MatchedKeyword> matchedKeywords,
                                List<SimilarQuestion> similarQuestions) {
            this.status = status;
            this.message = message;
            this.predictedClusterId = predictedClusterId;
            this.predictedClusterName = predictedClusterName;
            this.cosineSimilarity = cosineSimilarity;
            this.topClusters = topClusters;
            this.matchedKeywords = matchedKeywords;
            this.similarQuestions = similarQuestions;
        }

        public static PredictResponse ok(int predictedClusterId,
                                         String predictedClusterName,
                                         double cosineSimilarity,
                                         List<ClusterScore> topClusters,
                                         List<MatchedKeyword> matchedKeywords,
                                         List<SimilarQuestion> similarQuestions) {
            return new PredictResponse(
                    "ok",
                    "Phân loại thành công.",
                    predictedClusterId,
                    predictedClusterName,
                    cosineSimilarity,
                    Collections.unmodifiableList(new ArrayList<>(topClusters)),
                    Collections.unmodifiableList(new ArrayList<>(matchedKeywords)),
                    Collections.unmodifiableList(new ArrayList<>(similarQuestions))
            );
        }

        public static PredictResponse noMatch(String message) {
            return new PredictResponse(
                    "no_match",
                    message,
                    null,
                    null,
                    0.0,
                    Collections.<ClusterScore>emptyList(),
                    Collections.<MatchedKeyword>emptyList(),
                    Collections.<SimilarQuestion>emptyList()
            );
        }

        public String getStatus() { return status; }
        public String getMessage() { return message; }
        public Integer getPredictedClusterId() { return predictedClusterId; }
        public String getPredictedClusterName() { return predictedClusterName; }
        public double getCosineSimilarity() { return cosineSimilarity; }
        public List<ClusterScore> getTopClusters() { return topClusters; }
        public List<MatchedKeyword> getMatchedKeywords() { return matchedKeywords; }
        public List<SimilarQuestion> getSimilarQuestions() { return similarQuestions; }
    }
}
