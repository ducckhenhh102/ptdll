package com.duckmeans.web;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Javalin 4.6.8 HTTP server serving the MR-KMeans Vietnamese visualization dashboard
 * and live TF-IDF question predictor API.
 */
public final class WebDemoApp {

    private static final int DEFAULT_PORT = 8080;
    private static final String DEFAULT_DATA_DIR = "output/web-data";
    private static final String JSON_CONTENT_TYPE = "application/json; charset=utf-8";
    private static final Gson GSON = new Gson();

    private WebDemoApp() {
    }

    /**
     * Creates a configured {@link Javalin} instance backed by {@code dataDir} without binding a port yet.
     */
    public static Javalin createApp(Path dataDir) throws IOException {
        Objects.requireNonNull(dataDir, "dataDir must not be null");
        final Path resolvedDir = dataDir.toAbsolutePath().normalize();
        final PredictorService predictor = new PredictorService(resolvedDir);

        // Phục vụ giao diện tĩnh (HTML/CSS/JS + Chart.js offline) đóng gói ngay trong resources/public của JAR.
        Javalin app = Javalin.create(config -> {
            config.addStaticFiles("/public", Location.CLASSPATH);
            config.enableCorsForAllOrigins();
        });

        // Endpoint kiểm tra sức khỏe server (dùng bởi start_demo.ps1 và kiểm thử).
        app.get("/api/health", ctx ->
                ctx.status(200)
                        .contentType(JSON_CONTENT_TYPE)
                        .result(GSON.toJson(Collections.singletonMap("status", "ok")))
        );

        // 5 endpoint GET đọc trực tiếp các tệp JSON kết quả thực nghiệm Hadoop trong output/web-data/.
        app.get("/api/overview", ctx -> serveJsonFile(ctx, resolvedDir.resolve("summary.json")));
        app.get("/api/k-sweep", ctx -> serveJsonFile(ctx, resolvedDir.resolve("k_sweep.json")));
        app.get("/api/clusters", ctx -> serveJsonFile(ctx, resolvedDir.resolve("clusters.json")));
        app.get("/api/heatmap", ctx -> serveJsonFile(ctx, resolvedDir.resolve("heatmap.json")));
        app.get("/api/benchmarks", ctx -> serveJsonFile(ctx, resolvedDir.resolve("benchmarks.json")));

        // Endpoint POST nhận tiêu đề + nội dung câu hỏi mới và gọi PredictorService phân loại trực tiếp.
        app.post("/api/predict", ctx -> handlePredict(ctx, predictor));

        return app;
    }

    private static void serveJsonFile(Context ctx, Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            Map<String, String> err = new LinkedHashMap<>();
            err.put("status", "not_found");
            err.put("message", "Không tìm thấy tệp dữ liệu: " + file.getFileName());
            ctx.status(404).contentType(JSON_CONTENT_TYPE).result(GSON.toJson(err));
            return;
        }
        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        ctx.status(200).contentType(JSON_CONTENT_TYPE).result(json);
    }

    private static void handlePredict(Context ctx, PredictorService predictor) {
        String rawBody = ctx.body();
        if (rawBody == null || rawBody.trim().isEmpty()) {
            PredictorService.PredictResponse resp = predictor.predict("", "");
            ctx.status(200).contentType(JSON_CONTENT_TYPE).result(GSON.toJson(resp));
            return;
        }

        PredictRequest req;
        try {
            req = GSON.fromJson(rawBody, PredictRequest.class);
        } catch (JsonSyntaxException ex) {
            Map<String, String> err = new LinkedHashMap<>();
            err.put("status", "error");
            err.put("message", "Dữ liệu JSON không hợp lệ.");
            ctx.status(400).contentType(JSON_CONTENT_TYPE).result(GSON.toJson(err));
            return;
        }

        String title = req != null ? req.title : "";
        String body = req != null ? req.body : "";
        PredictorService.PredictResponse resp = predictor.predict(title, body);
        ctx.status(200).contentType(JSON_CONTENT_TYPE).result(GSON.toJson(resp));
    }

    public static void main(String[] args) throws IOException {
        int port = parsePort(System.getenv("PORT"), DEFAULT_PORT);
        String envDir = System.getenv("WEB_DATA_DIR");
        String dataDirStr = (envDir != null && !envDir.trim().isEmpty()) ? envDir.trim() : DEFAULT_DATA_DIR;

        if (args != null) {
            for (String arg : args) {
                if (arg.startsWith("--port=")) {
                    port = parsePort(arg.substring("--port=".length()), port);
                } else if (arg.startsWith("--data-dir=")) {
                    dataDirStr = arg.substring("--data-dir=".length()).trim();
                } else if (!arg.startsWith("--") && (envDir == null || envDir.trim().isEmpty())) {
                    dataDirStr = arg;
                }
            }
        }

        Path dataDir = Paths.get(dataDirStr);
        Javalin app = createApp(dataDir);
        app.start(port);
    }

    private static int parsePort(String rawPort, int fallback) {
        if (rawPort == null || rawPort.trim().isEmpty()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(rawPort.trim());
            return (parsed > 0 && parsed <= 65535) ? parsed : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static final class PredictRequest {
        String title;
        String body;
    }
}
