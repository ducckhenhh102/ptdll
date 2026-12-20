package com.duckmeans.web;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebDemoAppTest {

    private static final Gson GSON = new Gson();

    @TempDir
    Path tempDir;

    private Javalin app;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        writeFixtures(tempDir);
        app = WebDemoApp.createApp(tempDir).start(0);
        baseUrl = "http://localhost:" + app.port();
    }

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    void shouldServeAllDashboardJsonEndpointsAndStaticIndex() throws Exception {
        HttpResult indexResp = get("/");
        assertEquals(200, indexResp.status);
        assertTrue(indexResp.body.contains("MR-KMeans"));

        HttpResult overviewResp = get("/api/overview");
        assertEquals(200, overviewResp.status);
        JsonObject overview = JsonParser.parseString(overviewResp.body).getAsJsonObject();
        assertEquals(3, overview.get("kSelected").getAsInt());
        assertEquals(12, overview.get("vocabSize").getAsInt());
        assertEquals(1000, overview.get("sampleSize").getAsInt());

        HttpResult kSweepResp = get("/api/k-sweep");
        assertEquals(200, kSweepResp.status);
        JsonObject kSweep = JsonParser.parseString(kSweepResp.body).getAsJsonObject();
        assertEquals(2, kSweep.getAsJsonArray("candidates").size());

        HttpResult clustersResp = get("/api/clusters");
        assertEquals(200, clustersResp.status);
        JsonObject clusters = JsonParser.parseString(clustersResp.body).getAsJsonObject();
        assertEquals(3, clusters.get("k").getAsInt());
        assertEquals(3, clusters.getAsJsonArray("clusters").size());

        HttpResult heatmapResp = get("/api/heatmap");
        assertEquals(200, heatmapResp.status);
        JsonObject heatmap = JsonParser.parseString(heatmapResp.body).getAsJsonObject();
        assertEquals(3, heatmap.getAsJsonArray("tags").size());
        assertEquals(3, heatmap.getAsJsonArray("matrix").size());

        HttpResult benchmarksResp = get("/api/benchmarks");
        assertEquals(200, benchmarksResp.status);
        JsonObject benchmarks = JsonParser.parseString(benchmarksResp.body).getAsJsonObject();
        assertEquals(3, benchmarks.getAsJsonArray("shuffleComparison").size());
        assertEquals(2, benchmarks.getAsJsonArray("initComparison").size());
    }

    @Test
    void shouldPredictJavaSpringQuestionWithTopClustersKeywordsAndSimilarQuestions() throws Exception {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("title", "Spring Boot NullPointerException when injecting bean");
        payload.put("body", "How to autowire Java service in Spring Boot with Hibernate JPA repository?");

        HttpResult resp = postJson("/api/predict", GSON.toJson(payload));
        assertEquals(200, resp.status);
        assertFalse(resp.body.contains("NaN"));

        JsonObject json = JsonParser.parseString(resp.body).getAsJsonObject();
        assertEquals("ok", json.get("status").getAsString());
        assertEquals(0, json.get("predictedClusterId").getAsInt());
        assertEquals("Cụm 0 (java)", json.get("predictedClusterName").getAsString());

        double cos = json.get("cosineSimilarity").getAsDouble();
        assertTrue(cos > 0.0 && cos <= 1.0 + 1e-9);

        JsonArray topClusters = json.getAsJsonArray("topClusters");
        assertNotNull(topClusters);
        assertTrue(topClusters.size() >= 1 && topClusters.size() <= 3);
        assertEquals(0, topClusters.get(0).getAsJsonObject().get("clusterId").getAsInt());
        for (int i = 1; i < topClusters.size(); i++) {
            double prev = topClusters.get(i - 1).getAsJsonObject().get("cosineSimilarity").getAsDouble();
            double curr = topClusters.get(i).getAsJsonObject().get("cosineSimilarity").getAsDouble();
            assertTrue(prev >= curr);
        }

        JsonArray matchedKeywords = json.getAsJsonArray("matchedKeywords");
        assertNotNull(matchedKeywords);
        assertFalse(matchedKeywords.size() == 0);
        assertTrue(matchedKeywords.size() <= 10);
        for (int i = 1; i < matchedKeywords.size(); i++) {
            double prev = matchedKeywords.get(i - 1).getAsJsonObject().get("weight").getAsDouble();
            double curr = matchedKeywords.get(i).getAsJsonObject().get("weight").getAsDouble();
            assertTrue(prev >= curr);
        }

        JsonArray similarQuestions = json.getAsJsonArray("similarQuestions");
        assertNotNull(similarQuestions);
        assertEquals(3, similarQuestions.size());
        assertEquals("Spring Boot Bean Injection Guide",
                similarQuestions.get(0).getAsJsonObject().get("title").getAsString());
    }

    @Test
    void shouldReturnNoMatchForBlankShortOrUnknownInputWithoutErrors() throws Exception {
        String[] badInputs = new String[]{
                "{\"title\":\"\",\"body\":\"\"}",
                "{\"title\":\"aaa bbb\",\"body\":\"\"}",
                "{\"title\":\"zyxwvutsrqpon mlkjihgfedcba qwertyuiopasdf\",\"body\":\"asdfghjklzxcvbn zyxwvut123\"}"
        };

        for (String body : badInputs) {
            HttpResult resp = postJson("/api/predict", body);
            assertEquals(200, resp.status);
            assertFalse(resp.body.contains("NaN"));

            JsonObject json = JsonParser.parseString(resp.body).getAsJsonObject();
            assertEquals("no_match", json.get("status").getAsString());
            assertTrue(json.has("message") && !json.get("message").getAsString().trim().isEmpty());
            assertEquals(0, json.getAsJsonArray("topClusters").size());
            assertEquals(0, json.getAsJsonArray("matchedKeywords").size());
            assertEquals(0, json.getAsJsonArray("similarQuestions").size());
        }
    }

    private HttpResult get(String path) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        conn.setRequestMethod("GET");
        return readResponse(conn);
    }

    private HttpResult postJson(String path, String jsonBody) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        try (OutputStream out = conn.getOutputStream()) {
            out.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        return readResponse(conn);
    }

    private static HttpResult readResponse(HttpURLConnection conn) throws IOException {
        int status = conn.getResponseCode();
        InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
        }
        return new HttpResult(status, sb.toString());
    }

    private static final class HttpResult {
        final int status;
        final String body;

        HttpResult(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    private static void writeFixtures(Path dir) throws IOException {
        // 1. summary.json
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("sampleSize", 1000);
        summary.put("yearRange", "2010-2016");
        summary.put("seed", 42L);
        summary.put("vocabSize", 12);
        summary.put("kSelected", 3);
        summary.put("initMethod", "kmeans++");
        summary.put("shuffleMode", "inmapper");
        summary.put("iterations", 8);
        summary.put("converged", true);
        summary.put("cosineInertia", 420.5);
        summary.put("silhouette", 0.2145);
        summary.put("daviesBouldin", 1.85);
        summary.put("purity", 0.72);
        summary.put("nmi", 0.58);
        summary.put("ari", 0.51);
        summary.put("vMeasure", 0.59);
        summary.put("singleLabelProxyCount", 650);
        summary.put("totalEvaluatedDocs", 1000);
        summary.put("top12Tags", Arrays.asList("java", "python", "javascript"));
        writeUtf8(dir.resolve("summary.json"), GSON.toJson(summary));

        // 2. k_sweep.json
        Map<String, Object> cand1 = new LinkedHashMap<>();
        cand1.put("k", 2);
        cand1.put("iterations", 6);
        cand1.put("converged", true);
        cand1.put("cosineInertia", 510.2);
        cand1.put("silhouette", 0.18);
        cand1.put("daviesBouldin", 2.1);
        cand1.put("purity", 0.61);
        cand1.put("nmi", 0.48);
        cand1.put("ari", 0.42);
        cand1.put("vMeasure", 0.49);
        cand1.put("durationMs", 4200L);

        Map<String, Object> cand2 = new LinkedHashMap<>();
        cand2.put("k", 3);
        cand2.put("iterations", 8);
        cand2.put("converged", true);
        cand2.put("cosineInertia", 420.5);
        cand2.put("silhouette", 0.2145);
        cand2.put("daviesBouldin", 1.85);
        cand2.put("purity", 0.72);
        cand2.put("nmi", 0.58);
        cand2.put("ari", 0.51);
        cand2.put("vMeasure", 0.59);
        cand2.put("durationMs", 5100L);

        Map<String, Object> kSweep = Collections.singletonMap("candidates", Arrays.asList(cand1, cand2));
        writeUtf8(dir.resolve("k_sweep.json"), GSON.toJson(kSweep));

        // 3. clusters.json (4 rep questions in cluster 0 to verify top-3 slicing)
        Map<String, Object> c0 = new LinkedHashMap<>();
        c0.put("clusterId", 0);
        c0.put("label", "Cụm 0 (java)");
        c0.put("size", 350);
        c0.put("percentage", 35.0);
        c0.put("topKeywords", Arrays.asList(
                kv("spring", 0.55), kv("java", 0.52), kv("hibernate", 0.41)
        ));
        c0.put("topTags", Arrays.asList(tc("java", 280), tc("spring", 140)));
        c0.put("representativeQuestions", Arrays.asList(
                repQ(101, "Spring Boot Bean Injection Guide", 42, 2015, 0.91, Arrays.asList("java", "spring")),
                repQ(102, "Hibernate JPA LazyInitializationException", 31, 2014, 0.87, Arrays.asList("java", "hibernate")),
                repQ(103, "NullPointerException in Autowired Service", 19, 2016, 0.84, Arrays.asList("java", "spring-boot")),
                repQ(104, "Fourth Question Should Be Truncated", 5, 2013, 0.79, Arrays.asList("java"))
        ));

        Map<String, Object> c1 = new LinkedHashMap<>();
        c1.put("clusterId", 1);
        c1.put("label", "Cụm 1 (python)");
        c1.put("size", 340);
        c1.put("percentage", 34.0);
        c1.put("topKeywords", Arrays.asList(
                kv("python", 0.61), kv("pandas", 0.49), kv("dataframe", 0.44)
        ));
        c1.put("topTags", Arrays.asList(tc("python", 300), tc("pandas", 160)));
        c1.put("representativeQuestions", Arrays.asList(
                repQ(201, "Filter pandas dataframe by column value", 55, 2015, 0.93, Arrays.asList("python", "pandas"))
        ));

        Map<String, Object> c2 = new LinkedHashMap<>();
        c2.put("clusterId", 2);
        c2.put("label", "Cụm 2 (javascript)");
        c2.put("size", 310);
        c2.put("percentage", 31.0);
        c2.put("topKeywords", Arrays.asList(
                kv("javascript", 0.59), kv("reactjs_fw", 0.48), kv("async", 0.41)
        ));
        c2.put("topTags", Arrays.asList(tc("javascript", 270), tc("reactjs", 120)));
        c2.put("representativeQuestions", Arrays.asList(
                repQ(301, "Async await with React state update", 48, 2016, 0.89, Arrays.asList("javascript", "reactjs"))
        ));

        Map<String, Object> clusters = new LinkedHashMap<>();
        clusters.put("k", 3);
        clusters.put("clusters", Arrays.asList(c0, c1, c2));
        writeUtf8(dir.resolve("clusters.json"), GSON.toJson(clusters));

        // 4. heatmap.json
        Map<String, Object> heatmap = new LinkedHashMap<>();
        heatmap.put("clusterIds", Arrays.asList(0, 1, 2));
        heatmap.put("clusterLabels", Arrays.asList("Cụm 0 (java)", "Cụm 1 (python)", "Cụm 2 (javascript)"));
        heatmap.put("tags", Arrays.asList("java", "python", "javascript"));
        heatmap.put("matrix", new int[][]{
                {280, 5, 3},
                {4, 300, 6},
                {2, 8, 270}
        });
        heatmap.put("rowNormalized", new double[][]{
                {0.97, 0.02, 0.01},
                {0.01, 0.97, 0.02},
                {0.01, 0.03, 0.96}
        });
        writeUtf8(dir.resolve("heatmap.json"), GSON.toJson(heatmap));

        // 5. benchmarks.json
        Map<String, Object> benchmarks = new LinkedHashMap<>();
        benchmarks.put("k", 3);
        benchmarks.put("shuffleComparison", Arrays.asList(
                shuffle("basic", 8, 12000L, 8000L, 8000L, 160000L, 0L, 0L, 180000L, 420.5, 0.0),
                shuffle("combiner", 8, 9500L, 8000L, 8000L, 160000L, 8000L, 2400L, 62000L, 420.5, 1e-7),
                shuffle("inmapper", 8, 7200L, 8000L, 480L, 12000L, 0L, 0L, 14000L, 420.5, 1e-7)
        ));
        benchmarks.put("initComparison", Arrays.asList(
                initBench("random", 12, true, 435.0, 0.65, 0.51, 9800L),
                initBench("kmeans++", 8, true, 420.5, 0.72, 0.58, 7200L)
        ));
        writeUtf8(dir.resolve("benchmarks.json"), GSON.toJson(benchmarks));

        // 6. vocab.tsv (term\ttermId\tdf\tidf)
        String vocabContent = String.join("\n",
                "java\t0\t120\t2.12",
                "spring\t1\t80\t2.52",
                "boot\t2\t60\t2.81",
                "hibernate\t3\t45\t3.10",
                "bean\t4\t40\t3.21",
                "nullpointerexception\t5\t50\t2.99",
                "python\t6\t130\t2.04",
                "pandas\t7\t70\t2.65",
                "dataframe\t8\t55\t2.90",
                "javascript\t9\t115\t2.16",
                "reactjs_fw\t10\t65\t2.73",
                "async\t11\t50\t2.99"
        ) + "\n";
        writeUtf8(dir.resolve("vocab.tsv"), vocabContent);

        // 7. centroids_final.tsv (clusterId\tidx:val,...)
        String centroidsContent = String.join("\n",
                "0\t0:0.45,1:0.50,2:0.35,3:0.40,4:0.38,5:0.34",
                "1\t6:0.60,7:0.58,8:0.55",
                "2\t9:0.60,10:0.58,11:0.55"
        ) + "\n";
        writeUtf8(dir.resolve("centroids_final.tsv"), centroidsContent);
    }

    private static Map<String, Object> kv(String term, double weight) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("term", term);
        m.put("weight", weight);
        return m;
    }

    private static Map<String, Object> tc(String tag, int count) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tag", tag);
        m.put("count", count);
        return m;
    }

    private static Map<String, Object> repQ(int id, String title, int score, int year, double cos, java.util.List<String> tags) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("score", score);
        m.put("year", year);
        m.put("cosineSim", cos);
        m.put("tags", tags);
        return m;
    }

    private static Map<String, Object> shuffle(String mode, int iters, long dur, long mapIn, long mapOut, long mapOutB,
                                               long combIn, long combOut, long shufB, double inertia, double diff) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", mode);
        m.put("iterations", iters);
        m.put("totalDurationMs", dur);
        m.put("totalMapInputRecords", mapIn);
        m.put("totalMapOutputRecords", mapOut);
        m.put("totalMapOutputBytes", mapOutB);
        m.put("totalCombineInputRecords", combIn);
        m.put("totalCombineOutputRecords", combOut);
        m.put("totalReduceShuffleBytes", shufB);
        m.put("finalInertia", inertia);
        m.put("maxCentroidCosineDiff", diff);
        return m;
    }

    private static Map<String, Object> initBench(String method, int iters, boolean conv, double inertia,
                                                 double purity, double nmi, long dur) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("initMethod", method);
        m.put("iterations", iters);
        m.put("converged", conv);
        m.put("finalInertia", inertia);
        m.put("purity", purity);
        m.put("nmi", nmi);
        m.put("durationMs", dur);
        Map<String, Object> pt1 = new LinkedHashMap<>();
        pt1.put("iteration", 1);
        pt1.put("sse", inertia + 80.0);
        pt1.put("maxShift", 0.25);
        Map<String, Object> pt2 = new LinkedHashMap<>();
        pt2.put("iteration", 2);
        pt2.put("sse", inertia);
        pt2.put("maxShift", 0.0005);
        m.put("sseHistory", Arrays.asList(pt1, pt2));
        return m;
    }

    private static void writeUtf8(Path path, String content) throws IOException {
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }
}
