(function () {
    "use strict";

    const PALETTE = [
        "#1d4ed8",
        "#0f766e",
        "#d97706",
        "#7c3aed",
        "#dc2626",
        "#0284c7",
        "#65a30d",
        "#db2777",
        "#4f46e5",
        "#ea580c",
        "#0d9488",
        "#9333ea"
    ];

    const QUICK_SAMPLES = [
        {
            title: "Spring Boot NullPointerException when injecting service bean with @Autowired",
            body: "I am building a Java Spring Boot REST API with Hibernate JPA repository. When calling my controller method, the autowired service bean is null and throws NullPointerException during unit testing."
        },
        {
            title: "How to filter Pandas DataFrame rows by multiple conditions in Python",
            body: "I have a large CSV dataset loaded into a Python Pandas DataFrame. I want to select rows where column status equals active and score is greater than 10 using vectorized boolean indexing."
        },
        {
            title: "React.js useEffect infinite loop when updating state after async fetch",
            body: "In my JavaScript React component, calling setState inside useEffect after an async fetch API promise triggers repeated re-renders. How should I configure the dependency array cleanly?"
        },
        {
            title: "Optimize slow MySQL SELECT query with multiple LEFT JOIN and GROUP BY",
            body: "My SQL query on MySQL joins three relational tables with 500k rows and uses ORDER BY with GROUP BY. EXPLAIN shows a full table scan. Which composite index should I add?"
        },
        {
            title: "ASP.NET Core dependency injection lifetime Scoped vs Singleton in C#",
            body: "When registering a DbContext and custom repository interface in C# ASP.NET Core Startup ConfigureServices, I get an InvalidOperationException about consuming a scoped service from a singleton."
        }
    ];

    const charts = {};
    let loadedClusters = [];
    let selectedClusterIdx = 0;

    function escapeHtml(str) {
        if (str === null || str === undefined) {
            return "";
        }
        return String(str)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function fmtNum(val, digits) {
        if (typeof val !== "number" || !Number.isFinite(val)) {
            return "—";
        }
        return val.toFixed(digits);
    }

    function fmtInt(val) {
        if (typeof val !== "number" || !Number.isFinite(val)) {
            return "—";
        }
        return Math.round(val).toLocaleString("vi-VN");
    }

    function fmtBytes(bytes) {
        if (typeof bytes !== "number" || !Number.isFinite(bytes)) {
            return "—";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return (bytes / 1024).toFixed(1) + " KB";
        }
        return (bytes / (1024 * 1024)).toFixed(2) + " MB";
    }

    async function fetchJson(url) {
        const res = await fetch(url);
        if (!res.ok) {
            throw new Error("HTTP " + res.status + " khi tải " + url);
        }
        return res.json();
    }

    function showGlobalAlert(msg) {
        const el = document.getElementById("global-alert");
        if (!el) return;
        el.textContent = msg;
        el.classList.remove("hidden");
    }

    function initTabs() {
        const buttons = document.querySelectorAll(".tab-btn");
        const panels = document.querySelectorAll(".tab-panel");
        buttons.forEach(function (btn) {
            btn.addEventListener("click", function () {
                const target = btn.getAttribute("data-tab");
                buttons.forEach(function (b) { b.classList.remove("active"); });
                panels.forEach(function (p) { p.classList.remove("active"); });
                btn.classList.add("active");
                const panel = document.getElementById("tab-" + target);
                if (panel) {
                    panel.classList.add("active");
                }
                Object.keys(charts).forEach(function (k) {
                    if (charts[k]) {
                        charts[k].resize();
                    }
                });
            });
        });
    }

    function exportChartPng300Dpi(chartKey, fileName) {
        const chart = charts[chartKey];
        if (!chart) {
            return;
        }
        const prevDpr = chart.options.devicePixelRatio;
        try {
            // Render chart natively at 300/96 (~3.125x) DPR so text and lines stay razor sharp in Word
            chart.options.devicePixelRatio = 300 / 96;
            chart.resize();
            chart.update("none");

            const srcCanvas = chart.canvas;
            const outCanvas = document.createElement("canvas");
            outCanvas.width = srcCanvas.width;
            outCanvas.height = srcCanvas.height;

            const ctx = outCanvas.getContext("2d");
            ctx.fillStyle = "#ffffff";
            ctx.fillRect(0, 0, outCanvas.width, outCanvas.height);
            ctx.drawImage(srcCanvas, 0, 0);

            const link = document.createElement("a");
            link.download = (fileName || chartKey) + "_300dpi.png";
            link.href = outCanvas.toDataURL("image/png", 1.0);
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
        } finally {
            chart.options.devicePixelRatio = prevDpr;
            chart.resize();
        }
    }

    function initExportButtons() {
        document.querySelectorAll(".btn-export").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const chartKey = btn.getAttribute("data-export-chart");
                const fileName = btn.getAttribute("data-export-name");
                exportChartPng300Dpi(chartKey, fileName);
            });
        });
    }

    function renderOverview(summary) {
        const metaEl = document.getElementById("header-meta");
        if (metaEl) {
            metaEl.innerHTML = [
                "Mẫu: " + fmtInt(summary.sampleSize) + " câu hỏi",
                "Giai đoạn: " + escapeHtml(summary.yearRange || "—"),
                "K = " + escapeHtml(summary.kSelected),
                "Từ vựng: " + fmtInt(summary.vocabSize),
                "Khởi tạo: " + escapeHtml(summary.initMethod || "—"),
                "Shuffle: " + escapeHtml(summary.shuffleMode || "—")
            ].map(function (t) {
                return '<span class="meta-pill">' + t + "</span>";
            }).join("");
        }

        const kpiEl = document.getElementById("kpi-grid");
        if (!kpiEl) return;
        const cards = [
            { label: "Tổng câu hỏi đánh giá", value: fmtInt(summary.totalEvaluatedDocs), sub: "Proxy đơn nhãn: " + fmtInt(summary.singleLabelProxyCount) },
            { label: "Kích thước Từ vựng", value: fmtInt(summary.vocabSize), sub: "Seed: " + escapeHtml(summary.seed) },
            { label: "Số cụm chọn (K)", value: escapeHtml(summary.kSelected), sub: (summary.converged ? "Đã hội tụ" : "Chưa hội tụ") + " · " + escapeHtml(summary.iterations) + " vòng lặp" },
            { label: "Cosine Inertia", value: fmtNum(summary.cosineInertia, 2), sub: "Tổng (1 − cosine_sim)" },
            { label: "Silhouette Score", value: fmtNum(summary.silhouette, 4), sub: "Davies-Bouldin: " + fmtNum(summary.daviesBouldin, 4) },
            { label: "Purity / NMI", value: fmtNum(summary.purity, 4) + " / " + fmtNum(summary.nmi, 4), sub: "ARI: " + fmtNum(summary.ari, 4) + " · V-Measure: " + fmtNum(summary.vMeasure, 4) }
        ];
        kpiEl.innerHTML = cards.map(function (c) {
            return '<div class="kpi-card">' +
                '<div class="kpi-label">' + escapeHtml(c.label) + "</div>" +
                '<div class="kpi-value">' + c.value + "</div>" +
                '<div class="kpi-sub">' + escapeHtml(c.sub) + "</div>" +
                "</div>";
        }).join("");
    }

    function renderKSweep(data, selectedK) {
        const candidates = (data && data.candidates) ? data.candidates.slice() : [];
        candidates.sort(function (a, b) { return a.k - b.k; });

        const labels = candidates.map(function (c) { return "K = " + c.k; });

        const hasChart = typeof Chart !== "undefined";
        const elbowCtx = document.getElementById("elbowChart");
        if (hasChart && elbowCtx) {
            if (charts.elbowChart) charts.elbowChart.destroy();
            charts.elbowChart = new Chart(elbowCtx, {
                type: "line",
                data: {
                    labels: labels,
                    datasets: [{
                        label: "Cosine Inertia",
                        data: candidates.map(function (c) { return c.cosineInertia; }),
                        borderColor: PALETTE[0],
                        backgroundColor: "rgba(29, 78, 216, 0.14)",
                        fill: true,
                        tension: 0.25,
                        pointRadius: 5
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: "top" } },
                    scales: {
                        y: { title: { display: true, text: "Cosine Inertia" } },
                        x: { title: { display: true, text: "Số cụm K" } }
                    }
                }
            });
        }

        const qualityCtx = document.getElementById("qualityChart");
        if (hasChart && qualityCtx) {
            if (charts.qualityChart) charts.qualityChart.destroy();
            charts.qualityChart = new Chart(qualityCtx, {
                type: "line",
                data: {
                    labels: labels,
                    datasets: [
                        {
                            label: "Silhouette",
                            data: candidates.map(function (c) { return c.silhouette; }),
                            borderColor: PALETTE[1],
                            yAxisID: "y",
                            tension: 0.25,
                            pointRadius: 4
                        },
                        {
                            label: "Purity",
                            data: candidates.map(function (c) { return c.purity; }),
                            borderColor: PALETTE[0],
                            yAxisID: "y",
                            tension: 0.25,
                            pointRadius: 4
                        },
                        {
                            label: "NMI",
                            data: candidates.map(function (c) { return c.nmi; }),
                            borderColor: PALETTE[3],
                            yAxisID: "y",
                            tension: 0.25,
                            pointRadius: 4
                        },
                        {
                            label: "Davies-Bouldin (trục phải)",
                            data: candidates.map(function (c) { return c.daviesBouldin; }),
                            borderColor: PALETTE[2],
                            borderDash: [5, 4],
                            yAxisID: "y1",
                            tension: 0.25,
                            pointRadius: 4
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: "top" } },
                    scales: {
                        y: { position: "left", title: { display: true, text: "Silhouette / Purity / NMI" } },
                        y1: { position: "right", grid: { drawOnChartArea: false }, title: { display: true, text: "Davies-Bouldin" } }
                    }
                }
            });
        }

        const tbody = document.querySelector("#ksweep-table tbody");
        if (tbody) {
            tbody.innerHTML = candidates.map(function (c) {
                const cls = c.k === selectedK ? ' class="highlight-row"' : "";
                return "<tr" + cls + ">" +
                    "<td>K = " + escapeHtml(c.k) + (c.k === selectedK ? " ★" : "") + "</td>" +
                    "<td>" + escapeHtml(c.iterations) + "</td>" +
                    "<td>" + (c.converged ? "Có" : "Không") + "</td>" +
                    "<td>" + fmtNum(c.cosineInertia, 2) + "</td>" +
                    "<td>" + fmtNum(c.silhouette, 4) + "</td>" +
                    "<td>" + fmtNum(c.daviesBouldin, 4) + "</td>" +
                    "<td>" + fmtNum(c.purity, 4) + "</td>" +
                    "<td>" + fmtNum(c.nmi, 4) + "</td>" +
                    "<td>" + fmtNum(c.ari, 4) + "</td>" +
                    "<td>" + fmtNum(c.vMeasure, 4) + "</td>" +
                    "<td>" + fmtInt(c.durationMs) + "</td>" +
                    "</tr>";
            }).join("");
        }
    }

    function renderClusters(data) {
        loadedClusters = (data && data.clusters) ? data.clusters : [];
        const ctx = document.getElementById("clusterSizeChart");
        if (typeof Chart !== "undefined" && ctx) {
            if (charts.clusterSizeChart) charts.clusterSizeChart.destroy();
            charts.clusterSizeChart = new Chart(ctx, {
                type: "bar",
                data: {
                    labels: loadedClusters.map(function (c) { return c.label || ("Cụm " + c.clusterId); }),
                    datasets: [{
                        label: "Số câu hỏi",
                        data: loadedClusters.map(function (c) { return c.size; }),
                        backgroundColor: loadedClusters.map(function (_, i) { return PALETTE[i % PALETTE.length]; }),
                        borderRadius: 6
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { display: false } },
                    scales: {
                        y: { beginAtZero: true, title: { display: true, text: "Số lượng câu hỏi" } }
                    }
                }
            });
        }

        const pillsEl = document.getElementById("cluster-pills");
        if (pillsEl) {
            pillsEl.innerHTML = loadedClusters.map(function (c, idx) {
                const active = idx === selectedClusterIdx ? " active" : "";
                return '<button type="button" class="cluster-pill' + active + '" data-cluster-idx="' + idx + '">' +
                    escapeHtml(c.label || ("Cụm " + c.clusterId)) + " (" + fmtNum(c.percentage, 1) + "%)" +
                    "</button>";
            }).join("");

            pillsEl.querySelectorAll(".cluster-pill").forEach(function (btn) {
                btn.addEventListener("click", function () {
                    selectedClusterIdx = parseInt(btn.getAttribute("data-cluster-idx"), 10) || 0;
                    pillsEl.querySelectorAll(".cluster-pill").forEach(function (p) { p.classList.remove("active"); });
                    btn.classList.add("active");
                    renderSelectedClusterDetail();
                });
            });
        }
        renderSelectedClusterDetail();
    }

    function renderSelectedClusterDetail() {
        const container = document.getElementById("cluster-detail-container");
        if (!container) return;
        const cluster = loadedClusters[selectedClusterIdx];
        if (!cluster) {
            container.innerHTML = '<div class="empty-state">Chưa có dữ liệu cụm.</div>';
            return;
        }

        const keywordsHtml = (cluster.topKeywords || []).map(function (kw) {
            return '<span class="chip">' + escapeHtml(kw.term) +
                ' <span class="chip-weight">' + fmtNum(kw.weight, 3) + "</span></span>";
        }).join("");

        const tagsHtml = (cluster.topTags || []).map(function (tg) {
            return '<span class="chip">' + escapeHtml(tg.tag) +
                ' <span class="chip-weight">' + fmtInt(tg.count) + "</span></span>";
        }).join("");

        const repHtml = (cluster.representativeQuestions || []).map(function (q) {
            const tags = (q.tags || []).map(function (t) {
                return '<span class="chip">' + escapeHtml(t) + "</span>";
            }).join(" ");
            return '<div class="rep-item">' +
                '<div class="rep-title">' + escapeHtml(q.title) + "</div>" +
                '<div class="rep-meta">' +
                "<span>ID: #" + escapeHtml(q.id) + "</span>" +
                "<span>Năm: " + escapeHtml(q.year) + "</span>" +
                "<span>Score: " + escapeHtml(q.score) + "</span>" +
                "<span>Cosine Sim: <strong>" + fmtNum(q.cosineSim, 4) + "</strong></span>" +
                tags +
                "</div>" +
                "</div>";
        }).join("");

        container.innerHTML =
            '<div class="cluster-profile-grid">' +
            '  <div class="profile-box">' +
            "    <h3>Top Từ khóa TF-IDF Trọng tâm (" + fmtInt(cluster.size) + " câu hỏi · " + fmtNum(cluster.percentage, 2) + "%)</h3>" +
            '    <div class="tag-cloud">' + (keywordsHtml || "—") + "</div>" +
            "  </div>" +
            '  <div class="profile-box">' +
            "    <h3>Top Tags Thực tế trong Cụm</h3>" +
            '    <div class="tag-cloud">' + (tagsHtml || "—") + "</div>" +
            "  </div>" +
            "</div>" +
            '<div class="rep-list">' +
            "  <h3 style=\"margin: 14px 0 4px; font-size: 14.5px;\">Câu hỏi Đại diện (Gần Tâm cụm Nhất)</h3>" +
            (repHtml || '<div class="empty-state">Chưa có câu hỏi đại diện.</div>') +
            "</div>";
    }

    function renderHeatmap(hm) {
        const container = document.getElementById("heatmap-container");
        if (!container) return;
        const tags = hm.tags || [];
        const labels = hm.clusterLabels || [];
        const matrix = hm.matrix || [];
        const norm = hm.rowNormalized || [];

        if (!tags.length || !matrix.length) {
            container.innerHTML = '<div class="empty-state">Chưa có dữ liệu ma trận nhiệt.</div>';
            return;
        }

        const headerCells = tags.map(function (t) {
            return "<th>" + escapeHtml(t) + "</th>";
        }).join("");

        const rowsHtml = matrix.map(function (row, rIdx) {
            const normRow = norm[rIdx] || [];
            const cells = row.map(function (cnt, cIdx) {
                const ratio = typeof normRow[cIdx] === "number" ? normRow[cIdx] : 0;
                const alpha = Math.min(0.88, Math.max(0.03, ratio * 1.15));
                const textColor = alpha > 0.45 ? "#ffffff" : "#0f172a";
                return '<td style="background: rgba(29, 78, 216, ' + alpha.toFixed(3) + "); color: " + textColor + ';">' +
                    '<span class="hm-pct">' + (ratio * 100).toFixed(1) + "%</span>" +
                    '<span class="hm-cnt">' + fmtInt(cnt) + "</span>" +
                    "</td>";
            }).join("");
            return "<tr><td>" + escapeHtml(labels[rIdx] || ("Cụm " + rIdx)) + "</td>" + cells + "</tr>";
        }).join("");

        container.innerHTML =
            '<table class="heatmap-table">' +
            "  <thead><tr><th>Cụm \\ Tag</th>" + headerCells + "</tr></thead>" +
            "  <tbody>" + rowsHtml + "</tbody>" +
            "</table>";
    }

    function renderBenchmarks(bench) {
        const shuffles = (bench && bench.shuffleComparison) ? bench.shuffleComparison : [];
        const inits = (bench && bench.initComparison) ? bench.initComparison : [];

        const hasChart = typeof Chart !== "undefined";
        const shuffleCtx = document.getElementById("shuffleChart");
        if (hasChart && shuffleCtx) {
            if (charts.shuffleChart) charts.shuffleChart.destroy();
            charts.shuffleChart = new Chart(shuffleCtx, {
                type: "bar",
                data: {
                    labels: shuffles.map(function (s) { return s.mode; }),
                    datasets: [
                        {
                            label: "Map Output Records",
                            data: shuffles.map(function (s) { return s.totalMapOutputRecords; }),
                            backgroundColor: PALETTE[0],
                            yAxisID: "y"
                        },
                        {
                            label: "Reduce Shuffle Bytes (KB)",
                            data: shuffles.map(function (s) { return s.totalReduceShuffleBytes / 1024; }),
                            backgroundColor: PALETTE[2],
                            yAxisID: "y1"
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: "top" } },
                    scales: {
                        y: { position: "left", beginAtZero: true, title: { display: true, text: "Map Output Records" } },
                        y1: { position: "right", beginAtZero: true, grid: { drawOnChartArea: false }, title: { display: true, text: "Shuffle (KB)" } }
                    }
                }
            });
        }

        const durCtx = document.getElementById("shuffleDurationChart");
        if (hasChart && durCtx) {
            if (charts.shuffleDurationChart) charts.shuffleDurationChart.destroy();
            charts.shuffleDurationChart = new Chart(durCtx, {
                type: "bar",
                data: {
                    labels: shuffles.map(function (s) { return s.mode; }),
                    datasets: [{
                        label: "Thời gian chạy (ms)",
                        data: shuffles.map(function (s) { return s.totalDurationMs; }),
                        backgroundColor: [PALETTE[4], PALETTE[2], PALETTE[1]],
                        borderRadius: 6
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { display: false } },
                    scales: { y: { beginAtZero: true, title: { display: true, text: "Thời gian (ms)" } } }
                }
            });
        }

        const shuffleTbody = document.querySelector("#shuffle-table tbody");
        if (shuffleTbody) {
            shuffleTbody.innerHTML = shuffles.map(function (s) {
                return "<tr>" +
                    "<td>" + escapeHtml(s.mode) + "</td>" +
                    "<td>" + escapeHtml(s.iterations) + "</td>" +
                    "<td>" + fmtInt(s.totalDurationMs) + "</td>" +
                    "<td>" + fmtInt(s.totalMapInputRecords) + "</td>" +
                    "<td>" + fmtInt(s.totalMapOutputRecords) + "</td>" +
                    "<td>" + fmtBytes(s.totalMapOutputBytes) + "</td>" +
                    "<td>" + fmtInt(s.totalCombineInputRecords) + " / " + fmtInt(s.totalCombineOutputRecords) + "</td>" +
                    "<td>" + fmtBytes(s.totalReduceShuffleBytes) + "</td>" +
                    "<td>" + fmtNum(s.finalInertia, 2) + "</td>" +
                    "<td>" + (typeof s.maxCentroidCosineDiff === "number" ? s.maxCentroidCosineDiff.toExponential(2) : "—") + "</td>" +
                    "</tr>";
            }).join("");
        }

        const initCtx = document.getElementById("initChart");
        if (hasChart && initCtx) {
            if (charts.initChart) charts.initChart.destroy();
            let maxIters = 0;
            inits.forEach(function (entry) {
                if (entry.sseHistory && entry.sseHistory.length > maxIters) {
                    maxIters = entry.sseHistory.length;
                }
            });
            const iterLabels = [];
            for (let i = 1; i <= maxIters; i++) {
                iterLabels.push("Vòng " + i);
            }

            charts.initChart = new Chart(initCtx, {
                type: "line",
                data: {
                    labels: iterLabels,
                    datasets: inits.map(function (entry, idx) {
                        return {
                            label: entry.initMethod,
                            data: (entry.sseHistory || []).map(function (pt) { return pt.sse; }),
                            borderColor: PALETTE[idx % PALETTE.length],
                            tension: 0.2,
                            pointRadius: 4
                        };
                    })
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: "top" } },
                    scales: {
                        y: { title: { display: true, text: "Cosine SSE" } },
                        x: { title: { display: true, text: "Vòng lặp MapReduce" } }
                    }
                }
            });
        }

        const initTbody = document.querySelector("#init-table tbody");
        if (initTbody) {
            initTbody.innerHTML = inits.map(function (entry) {
                return "<tr>" +
                    "<td>" + escapeHtml(entry.initMethod) + "</td>" +
                    "<td>" + escapeHtml(entry.iterations) + "</td>" +
                    "<td>" + (entry.converged ? "Có" : "Không") + "</td>" +
                    "<td>" + fmtNum(entry.finalInertia, 2) + "</td>" +
                    "<td>" + fmtNum(entry.purity, 4) + "</td>" +
                    "<td>" + fmtNum(entry.nmi, 4) + "</td>" +
                    "<td>" + fmtInt(entry.durationMs) + "</td>" +
                    "</tr>";
            }).join("");
        }
    }

    function initPredictor() {
        const titleInput = document.getElementById("predict-title");
        const bodyInput = document.getElementById("predict-body");
        const form = document.getElementById("predict-form");
        const clearBtn = document.getElementById("predict-clear-btn");
        const submitBtn = document.getElementById("predict-submit-btn");
        const resultEl = document.getElementById("predict-result");

        document.querySelectorAll(".btn-quick").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const idx = parseInt(btn.getAttribute("data-sample"), 10);
                const sample = QUICK_SAMPLES[idx];
                if (sample) {
                    titleInput.value = sample.title;
                    bodyInput.value = sample.body;
                    runPrediction();
                }
            });
        });

        clearBtn.addEventListener("click", function () {
            titleInput.value = "";
            bodyInput.value = "";
            resultEl.innerHTML = '<div class="empty-state">Nhập câu hỏi rồi nhấn <strong>Phân loại Câu hỏi</strong> để xem kết quả.</div>';
        });

        form.addEventListener("submit", function (e) {
            e.preventDefault();
            runPrediction();
        });

        async function runPrediction() {
            submitBtn.disabled = true;
            submitBtn.textContent = "Đang phân loại...";
            try {
                const res = await fetch("/api/predict", {
                    method: "POST",
                    headers: { "Content-Type": "application/json; charset=UTF-8" },
                    body: JSON.stringify({
                        title: titleInput.value || "",
                        body: bodyInput.value || ""
                    })
                });
                const data = await res.json();
                renderPredictResult(data);
            } catch (err) {
                resultEl.innerHTML = '<div class="predict-no-match">Lỗi kết nối máy chủ: ' + escapeHtml(err.message) + "</div>";
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = "Phân loại Câu hỏi";
            }
        }

        function renderPredictResult(data) {
            if (!data || data.status !== "ok") {
                const msg = (data && data.message) ? data.message : "Không thể phân loại câu hỏi.";
                resultEl.innerHTML = '<div class="predict-no-match"><strong>Không đủ cơ sở phân loại:</strong> ' + escapeHtml(msg) + "</div>";
                return;
            }

            const topClustersHtml = (data.topClusters || []).map(function (c) {
                const pct = Math.max(0, Math.min(100, (c.cosineSimilarity || 0) * 100));
                return '<div class="score-bar-row">' +
                    '<div class="score-bar-label">' +
                    "<span>" + escapeHtml(c.clusterName) + " (ID " + escapeHtml(c.clusterId) + ")</span>" +
                    "<span>" + fmtNum(c.cosineSimilarity, 4) + "</span>" +
                    "</div>" +
                    '<div class="score-bar-track"><div class="score-bar-fill" style="width:' + pct.toFixed(1) + '%"></div></div>' +
                    "</div>";
            }).join("");

            const kwHtml = (data.matchedKeywords || []).map(function (kw) {
                return '<span class="chip">' + escapeHtml(kw.term) +
                    ' <span class="chip-weight">w=' + fmtNum(kw.weight, 3) + "</span></span>";
            }).join("");

            const simHtml = (data.similarQuestions || []).map(function (q) {
                const tags = (q.tags || []).map(function (t) {
                    return '<span class="chip">' + escapeHtml(t) + "</span>";
                }).join(" ");
                return '<div class="rep-item">' +
                    '<div class="rep-title">' + escapeHtml(q.title) + "</div>" +
                    '<div class="rep-meta">' +
                    "<span>Năm: " + escapeHtml(q.year) + "</span>" +
                    "<span>Score: " + escapeHtml(q.score) + "</span>" +
                    "<span>Cosine: " + fmtNum(q.cosineSim, 4) + "</span>" +
                    tags +
                    "</div>" +
                    "</div>";
            }).join("");

            resultEl.innerHTML =
                '<div class="predict-winner">' +
                '  <div class="predict-winner-title">Cụm chủ đề dự đoán</div>' +
                '  <div class="predict-winner-name">' + escapeHtml(data.predictedClusterName) + "</div>" +
                "  <div>Độ tương đồng Cosine: <strong>" + fmtNum(data.cosineSimilarity, 4) + "</strong> (Cluster ID: " + escapeHtml(data.predictedClusterId) + ")</div>" +
                "</div>" +
                '<div class="predict-section"><h3>Top-3 Cụm Gần Nhất</h3>' + topClustersHtml + "</div>" +
                '<div class="predict-section"><h3>Top Từ khóa Khớp Từ vựng (TF-IDF L2-Normalized)</h3><div class="tag-cloud">' + kwHtml + "</div></div>" +
                '<div class="predict-section"><h3>Câu hỏi Đại diện Tương tự</h3><div class="rep-list">' +
                (simHtml || '<div class="empty-state">Không có câu hỏi đại diện.</div>') +
                "</div></div>";
        }
    }

    async function bootstrap() {
        initTabs();
        initExportButtons();
        initPredictor();

        try {
            const results = await Promise.allSettled([
                fetchJson("/api/overview"),
                fetchJson("/api/k-sweep"),
                fetchJson("/api/clusters"),
                fetchJson("/api/heatmap"),
                fetchJson("/api/benchmarks")
            ]);

            const summary = results[0].status === "fulfilled" ? results[0].value : null;
            if (summary) {
                renderOverview(summary);
            }
            if (results[1].status === "fulfilled") {
                renderKSweep(results[1].value, summary ? summary.kSelected : null);
            }
            if (results[2].status === "fulfilled") {
                renderClusters(results[2].value);
            }
            if (results[3].status === "fulfilled") {
                renderHeatmap(results[3].value);
            }
            if (results[4].status === "fulfilled") {
                renderBenchmarks(results[4].value);
            }

            const failed = results.filter(function (r) { return r.status === "rejected"; });
            if (failed.length > 0 && failed.length === results.length) {
                showGlobalAlert("Không tải được dữ liệu dashboard từ /api/*. Hãy chạy pipeline tạo output/web-data trước.");
            }
        } catch (err) {
            showGlobalAlert("Lỗi khởi tạo dashboard: " + err.message);
        }
    }

    document.addEventListener("DOMContentLoaded", bootstrap);
})();
