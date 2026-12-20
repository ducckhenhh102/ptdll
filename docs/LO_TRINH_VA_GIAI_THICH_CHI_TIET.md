# Lộ trình Triển khai & Giải thích Chi tiết Toàn bộ Hệ thống MR-KMeans

> **Mục đích tài liệu:** Đây là tài liệu tra cứu kỹ thuật chi tiết từ đầu đến cuối cho đồ án **MR-KMeans** (*Áp dụng mô hình MapReduce vào thuật toán K-Means để phân cụm chủ đề các câu hỏi lập trình* — Sinh viên Nguyễn Quang Đức, MSV `2351160512`, Trường ĐH Thủy Lợi). Tài liệu giải thích **tại sao thiết kế như vậy**, **hạ tầng vận hành ra sao**, **từng dòng code lõi làm gì**, và **ý nghĩa thật của mọi con số thực nghiệm**.

---

## Mục lục
1. [Bức tranh tổng thể & Nguyên tắc thiết kế](#1-bức-tranh-tổng-thể--nguyên-tắc-thiết-kế)
2. [Cấu trúc thư mục & Kiến trúc Maven đa module](#2-cấu-trúc-thư-mục--kiến-trúc-maven-đa-module)
3. [Hạ tầng Docker Apache Hadoop 3.3.6 (HDFS + YARN)](#3-hạ-tầng-docker-apache-hadoop-336-hdfs--yarn)
4. [Đi sâu từng giai đoạn & từng file Java lõi (Stage 1 → Stage 6)](#4-đi-sâu-từng-giai-đoạn--từng-file-java-lõi-stage-1--stage-6)
   - [4.1. Stage 1 — Tiền lọc & chuẩn hóa dữ liệu gốc (`PrepareDataTool`)](#41-stage-1--tiền-lọc--chuẩn-hóa-dữ-liệu-gốc-preparedatatool)
   - [4.2. Kiểu dữ liệu nhị phân tự viết (`SparseVectorWritable` & `ClusterPartialSumWritable`)](#42-kiểu-dữ-liệu-nhị-phân-tự-viết-sparsevectorwritable--clusterpartialsumwritable)
   - [4.3. Tiền xử lý văn bản lập trình dùng chung (`TextPreprocessor`)](#43-tiền-xử-lý-văn-bản-lập-trình-dùng-chung-textpreprocessor)
   - [4.4. Stage 2 — MapReduce TF-IDF & chuẩn hóa L2 (`CleanAndDfJob` & `TfIdfVectorizeJob`)](#44-stage-2--mapreduce-tf-idf--chuẩn-hóa-l2-cleananddfjob--tfidfvectorizejob)
   - [4.5. Stage 3 — Khởi tạo tâm cụm (`CentroidInitTool`)](#45-stage-3--khởi-tạo-tâm-cụm-centroidinittool)
   - [4.6. Stage 4 — Spherical K-Means MapReduce & 3 chiến lược Shuffle](#46-stage-4--spherical-k-means-mapreduce--3-chiến-lược-shuffle)
   - [4.7. Stage 5 — Gán cụm, Reduce-side Join & Đánh giá 7 chỉ số](#47-stage-5--gán-cụm-reduce-side-join--đánh-giá-7-chỉ-số)
   - [4.8. Stage 6 — Web Demo Javalin & Tự động hóa Biểu đồ / Báo cáo / Slide](#48-stage-6--web-demo-javalin--tự-động-hóa-biểu-đồ--báo-cáo--slide)
5. [Giải thích ý nghĩa toàn bộ 4 Thí nghiệm & mọi con số](#5-giải-thích-ý-nghĩa-toàn-bộ-4-thí-nghiệm--mọi-con-số)
6. [Hệ thống kiểm thử tự động (27/27 JUnit 5 trên 9 lớp)](#6-hệ-thống-kiểm-thử-tự-động-2727-junit-5-trên-9-lớp)
7. [Toàn bộ kịch bản PowerShell (`scripts/`) & Quy trình chạy trên mọi máy](#7-toàn-bộ-kịch-bản-powershell-scripts--quy-trình-chạy-trên-mọi-máy)

---

## 1. Bức tranh tổng thể & Nguyên tắc thiết kế

### 1.1. Bài toán giải quyết cái gì?
Bộ dữ liệu **StackSample** (Stack Overflow, giấy phép CC BY-SA 3.0) chứa hàng trăm nghìn câu hỏi lập trình bằng tiếng Anh. Mỗi câu có `Title` (tiêu đề), `Body` (nội dung lẫn HTML + đoạn code) và tệp riêng `Tags.csv` chứa các thẻ công nghệ do người dùng gắn (`java`, `python`, `javascript`, `android`...).

Hệ thống **MR-KMeans** giải quyết đồng thời 2 yêu cầu cốt lõi:
1. **Bài toán Khai phá Dữ liệu (Học không giám sát):** Tự động gom toàn bộ **335.535 câu hỏi hợp lệ** (giai đoạn 2013–2016) thành **15 nhóm chủ đề** *chỉ dựa trên nội dung văn bản (`Title + Body`)*.
2. **Bài toán Kỹ thuật Dữ liệu lớn (Big Data / MapReduce):** Cài đặt toàn bộ đường ống bằng **Apache Hadoop 3.3.6 MapReduce thuần Java 8** (`org.apache.hadoop.mapreduce.*`, không dùng Spark/Python), đồng thời thiết kế và đo kiểm định lượng 3 chiến lược tối ưu **pha Shuffle** (`basic`, `combiner`, `inmapper`) qua Hadoop Counters thật.

### 1.2. Bốn nguyên tắc kiến trúc xuyên suốt đồ án
1. **Zero Tag Leakage (Không rò rỉ nhãn):** Tệp `Tags.csv` bị cách ly tuyệt đối khỏi Stage 1 → Stage 4 (các gói `text`, `tfidf`, `kmeans` không có bất kỳ dòng code nào mở `Tags.csv`). Chỉ sau khi K-Means đã hội tụ ở Stage 5, `TagJoinEvalJob` mới nối Reduce-side với `Tags.csv` để hậu kiểm khách quan.
2. **Spherical K-Means trên mặt cầu đơn vị L2:** Văn bản lập trình có độ dài rất chênh lệch (câu ngắn 10 từ, câu dài 500 từ). Khi chuẩn hóa L2 mọi vector về độ dài `‖x‖₂ = 1`, khoảng cách Euclid bình phương quy về tuyến tính theo khoảng cách cosine: `‖x − c‖₂² = 2(1 − x · c) = 2 · d_cos`. Nhờ đó tìm tâm gần nhất chỉ cần tính tích vô hướng lớn nhất `argmax(x · c)`.
3. **Nén nhị phân `Writable` + `SequenceFile`:** Không dùng chuỗi văn bản cồng kềnh giữa các vòng lặp K-Means. Tự thiết kế `SparseVectorWritable` nén bằng `delta + VInt`, lưu vào `SequenceFile` (`62,62 MiB` cho `335.443` vector 15.000 chiều).
4. **Một bộ tiền xử lý duy nhất (Single Source of Truth):** Lớp `TextPreprocessor` hoàn toàn không phụ thuộc thư viện Hadoop, nên cả Hadoop MapReduce lúc huấn luyện lẫn Web Demo Javalin lúc dự đoán câu hỏi mới đều chạy chung đúng 1 logic tách từ và tính TF-IDF.

### 1.3. Sơ đồ dòng chảy dữ liệu 6 giai đoạn

```text
Questions.csv (1,79 GiB, 1.264.216 câu)           Tags.csv (1.035.128 lượt thẻ)
        │                                                    │
        ▼  [Stage 1: PrepareDataTool]                        │ (CÁCH LY HOÀN TOÀN
HDFS /duckmeans/raw/questions.tsv (335.535 câu, 521 MiB)     │  KHỎI STAGE 2–4)
        │                                                    │
        ▼  [Stage 2a: CleanAndDfJob (MapReduce)]             │
HDFS /duckmeans/cleaned/docs/ + vocab.tsv (15.000 từ)        │
        │                                                    │
        ▼  [Stage 2b: TfIdfVectorizeJob (Map-only)]          │
HDFS /duckmeans/vectors/ (335.443 vector L2, 62,62 MiB,      │
                          SequenceFile, 4 InputSplits)       │
        │                                                    │
        ▼  [Stage 3: CentroidInitTool]                       │
iter_0/centroids.tsv (K tâm ban đầu: random / kmeans++)      │
        │                                                    │
        ▼  [Stage 4: KMeansDriver — 20 vòng YARN]            │
           (basic | combiner | inmapper)                     │
iter_20/centroids.tsv + metrics_iter.json (Hadoop Counters)  │
        │                                                    │
────────┼────────── RANH GIỚI ZERO TAG LEAKAGE ──────────────┤
        ▼                                                    ▼
[Stage 5a: ClusterAssignJob] ──► [Stage 5b: TagJoinEvalJob (Reduce-side Join)]
                                          │
                                          ▼  [Stage 5c: MetricsExporter]
                            output/web-data/ (7 tệp JSON/TSV, 5,64 MB)
                                    ├──► [Stage 6a] Web Demo Javalin (:18080)
                                    └──► [Stage 6b] 9 Biểu đồ PNG + Word (.docx) + Slide (.pptx)
```

---

## 2. Cấu trúc thư mục & Kiến trúc Maven đa module

```text
d:\bigdata\
├── pom.xml                                  # Maven Parent (Java 8, UTF-8, quản lý phiên bản)
├── docker/
│   ├── docker-compose.yml                   # Định nghĩa 5 container chạy thật + 1 builder Maven
│   └── hadoop-config/                       # 4 file XML cấu hình HDFS / YARN / MapReduce
│       ├── core-site.xml
│       ├── hdfs-site.xml
│       ├── yarn-site.xml
│       └── mapred-site.xml
├── mr-kmeans/                               # MODULE 1: Toàn bộ lõi Hadoop MapReduce + Báo cáo
│   ├── pom.xml                              # Hadoop 3.3.6 (provided), Commons CSV, Gson, JFreeChart, Apache POI
│   └── src/main/java/com/duckmeans/
│       ├── cli/PipelineMain.java            # Điểm vào CLI duy nhất (10 subcommands)
│       ├── prep/PrepareDataTool.java        # Stage 1: Lọc CSV -> TSV + Tags
│       ├── text/TextPreprocessor.java       # Làm sạch HTML/code + 14 thuật ngữ + Bigram (KHÔNG dùng Hadoop)
│       ├── model/
│       │   ├── SparseVectorWritable.java    # Vector thưa nén delta + VInt
│       │   └── ClusterPartialSumWritable.java # Cặp (count, sumVector) cho Shuffle
│       ├── tfidf/
│       │   ├── CleanAndDfJob.java           # Stage 2a: Tách từ + Đếm DF + Chọn từ điển 15.000 từ
│       │   └── TfIdfVectorizeJob.java       # Stage 2b: Map-only tạo SequenceFile TF-IDF L2
│       ├── kmeans/
│       │   ├── CentroidIO.java              # Đọc/ghi tâm cụm, DistributedCache, tính dot/cosine
│       │   ├── CentroidInitTool.java        # Stage 3: Khởi tạo Random & Biến thể K-Means++
│       │   ├── KMeansCounters.java          # Enum Counter (DOCS_PROCESSED, SSE_SCALED)
│       │   ├── KMeansBasicMapper.java       # Mapper chế độ basic & combiner
│       │   ├── KMeansCombiner.java          # Standard Combiner
│       │   ├── KMeansInMapper.java          # In-Mapper Combining (cộng dồn trong RAM)
│       │   ├── KMeansReducer.java           # Cộng tổng vector -> chia count -> chuẩn hóa L2
│       │   └── KMeansDriver.java            # Stage 4: Vòng lặp YARN, chống cụm rỗng, thu Counters
│       ├── eval/
│       │   ├── ClusterAssignJob.java        # Stage 5a: Map-only gán cụm cuối
│       │   ├── TagJoinEvalJob.java          # Stage 5b: Reduce-side Join với Tags.csv
│       │   └── MetricsExporter.java         # Stage 5c: Tính 7 chỉ số + Heatmap + Xuất JSON/TSV
│       └── report/
│           ├── ChartExporter.java           # Xuất 9 hình/biểu đồ PNG 300 DPI
│           ├── DocxReportGenerator.java     # Sinh báo cáo Word (.docx)
│           └── PptxSlideGenerator.java      # Sinh 13 slide PowerPoint (.pptx)
├── web-demo/                                # MODULE 2: Ứng dụng Web Demo siêu nhẹ (5,68 MiB)
│   ├── pom.xml                              # Javalin 4.6.8 + Gson + chỉ trích xuất TextPreprocessor
│   └── src/main/
│       ├── java/com/duckmeans/web/
│       │   ├── WebDemoApp.java              # HTTP Server + 7 REST endpoints
│       │   └── PredictorService.java        # Nạp mô hình vào RAM + Dự đoán trực tiếp
│       └── resources/public/
│           ├── index.html                   # Giao diện 4 tab tiếng Việt
│           ├── app.js                       # Vẽ biểu đồ + gọi /api/predict
│           ├── styles.css                   # Giao diện hiện đại
│           └── vendor/chart.umd.min.js      # Chart.js đóng gói offline (không cần Internet)
├── scripts/                                 # 7 script PowerShell tự động hóa
├── data/
│   ├── raw/                                 # Questions.csv + Tags.csv gốc (1,90 GB - không đẩy Git)
│   └── staged/live_demo/                    # Bộ mẫu thật 5.000 câu (8,07 MB - có sẵn trên Git)
├── output/
│   └── web-data/                            # 7 tệp mô hình 335k (5,64 MB - có sẵn trên Git)
└── docs/report/                             # Báo cáo Word (.docx) & Slide (.pptx) hoàn chỉnh
```

**Vì sao tách 2 module `mr-kmeans` và `web-demo`?**
- `mr-kmeans` khai báo thư viện Hadoop ở phạm vi `provided` (vì khi chạy lệnh `hadoop jar`, cụm Hadoop 3.3.6 đã cung cấp sẵn thư viện Hadoop trên classpath), còn khi đóng gói fat-JAR chỉ kèm các thư viện phụ (Commons CSV, Gson, JFreeChart, POI).
- `web-demo` chạy trên container nhẹ `eclipse-temurin:8-jre` không có Hadoop; nhờ tách `TextPreprocessor` không dính phụ thuộc Hadoop, `web-demo-1.0.0.jar` chỉ nặng **5,68 MiB** và khởi động Javalin trong **~119 ms**.

---

## 3. Hạ tầng Docker Apache Hadoop 3.3.6 (HDFS + YARN)

### 3.1. Vì sao dùng Docker thay vì cài Hadoop thẳng lên Windows?
Hadoop được viết và tối ưu cho nhân Linux. Cài trực tiếp lên Windows thường vướng lỗi thư viện native (`winutils.exe`, `hadoop.dll`, phân quyền POSIX của YARN NodeManager) và khó tách biệt từng daemon. Dùng `docker/docker-compose.yml` với image chính thức **`apache/hadoop:3.3.6`** giúp chạy đúng Hadoop Linux thật, cô lập rõ từng vai trò và tái lập y hệt trên mọi máy Windows/macOS/Linux.

### 3.2. Vai trò từng container & cổng truy cập

| Container | Image | Cổng Host → Container | Nhiệm vụ cụ thể |
|---|---|---|---|
| `duckmeans-namenode` | `apache/hadoop:3.3.6` | `9870 → 9870` | Quản lý cây thư mục & metadata HDFS (`/duckmeans/`), là nơi chạy CLI `hadoop jar`. |
| `duckmeans-datanode` | `apache/hadoop:3.3.6` | Nội bộ mạng `duckmeans` | Lưu trữ các khối dữ liệu vật lý (blocks) của HDFS. |
| `duckmeans-resourcemanager` | `apache/hadoop:3.3.6` | `18088 → 8088` | Điều phối tài nguyên cụm YARN, hiển thị lịch sử toàn bộ job MapReduce. |
| `duckmeans-nodemanager` | `apache/hadoop:3.3.6` | Nội bộ mạng `duckmeans` | Khởi chạy các container JVM thực thi `ApplicationMaster`, `Mapper`, `Reducer`. |
| `duckmeans-web-demo` | `eclipse-temurin:8-jre` | `18080 → 8080` | Chạy Web Demo Javalin đọc `output/web-data/` (mount vào `/output`). |
| `builder` (profile `build`) | `maven:3.9-eclipse-temurin-8` | Chỉ chạy khi build | Biên dịch mã nguồn Java 8 & chạy 27 unit tests, không cần cài JDK/Maven trên máy host. |

### 3.3. Giải thích các tham số cấu hình quan trọng trong `docker/hadoop-config/`
- **`core-site.xml`:** Đặt `fs.defaultFS = hdfs://namenode:9000` để mọi thao tác HDFS đi qua NameNode.
- **`hdfs-site.xml`:** Đặt `dfs.replication = 1` (vì môi trường 1 DataNode Pseudo-Distributed) và block size chuẩn 128 MB.
- **`yarn-site.xml`:**
  - `yarn.nodemanager.resource.memory-mb = 4096` và `cpu-vcores = 4`: cấp tối đa 4 GB RAM và 4 nhân CPU ảo cho NodeManager.
  - `yarn.nodemanager.aux-services = mapreduce_shuffle`: bật dịch vụ Shuffle để Reducer kéo dữ liệu trung gian từ các Mapper.
  - `yarn.nodemanager.vmem-check-enabled = false`: tắt kiểm tra virtual memory trên Linux/Docker (vì JVM Java 8 thường cấp vùng địa chỉ ảo lớn hơn RAM vật lý thực dùng, nếu bật sẽ dễ bị YARN kill oan).
- **`mapred-site.xml`:**
  - `mapreduce.framework.name = yarn`: bắt buộc mọi job MapReduce chạy trên cụm YARN thật (không phải LocalJobRunner).
  - `mapreduce.map.memory.mb = 1024`, `mapreduce.map.java.opts = -Xmx768m` (tương tự cho Reduce): mỗi container Map/Reduce có trần 1 GB, heap JVM 768 MB (phần dư 256 MB cho off-heap/metaspace tránh OOM).
  - `yarn.app.mapreduce.am.resource.mb = 512`, `-Xmx384m`: tiết kiệm RAM cho ApplicationMaster để có thể chạy song song nhiều Mapper cùng lúc trong giới hạn 4 GB.

### 3.4. Tổ chức thư mục trên HDFS (`/duckmeans/`)
- `/duckmeans/raw/`: `questions.tsv` (`521,12 MiB`) + `tags.csv` (`17,59 MiB`) → tổng `538,7 MiB`.
- `/duckmeans/cleaned/`: `docs/` (`315,8 MiB` tài liệu đã làm sạch) + `df_tmp/` (`98,6 MiB` thống kê DF).
- `/duckmeans/vocab/`: `vocab.tsv` (`15.000` từ vựng kèm `termId`, `df`, `idf`).
- `/duckmeans/vectors/`: `part-m-00000..00003` — `335.443` vector L2 dạng `SequenceFile` (`62,62 MiB`, `4` InputSplits).
- `/duckmeans/runs/`: Lưu kết quả các lần chạy K-Sweep (`K=8, 10, 12, 15`), Shuffle benchmarks (`basic`, `combiner`, `inmapper`), Init benchmarks (`random`, `kmeans++`) → khoảng `1,1 GiB`.
- `/duckmeans/live/`: Nhánh riêng cho kịch bản Live Demo rút gọn `5.000` câu (`25,1 MiB`), hoàn toàn tách biệt để không làm hỏng dữ liệu full `335.535` câu.

---

## 4. Đi sâu từng giai đoạn & từng file Java lõi (Stage 1 → Stage 6)

### 4.1. Stage 1 — Tiền lọc & chuẩn hóa dữ liệu gốc (`PrepareDataTool`)
- **File:** `mr-kmeans/src/main/java/com/duckmeans/prep/PrepareDataTool.java`
- **Vấn đề thực tế:** File `Questions.csv` gốc nặng `1,79 GiB`, mã hóa `ISO-8859-1`, cột `Body` chứa nhiều ký tự xuống dòng `\n` nằm bên trong dấu ngoặc kép `"..."`. Nếu đẩy thẳng file CSV gốc lên HDFS cho `TextInputFormat` cắt theo dòng, một câu hỏi sẽ bị xé làm hàng chục mảnh lỗi.
- **Cách code xử lý:**
  1. Đọc luồng (streaming) bằng **Apache Commons CSV** (`ISO-8859-1`) để tôn trọng chuỗi nhiều dòng trong dấu ngoặc kép mà không nạp cả 1,79 GiB vào RAM.
  2. Lọc giữ các câu thỏa 3 điều kiện: năm tạo `2013–2016`, chưa bị đóng (`ClosedDate == "NA"`), và `Score >= 1`.
  3. Thay mọi ký tự `\r`, `\n`, `\t` thành khoảng trắng để mỗi câu hỏi nằm gọn trên **đúng 1 dòng UTF-8** với 5 cột cách nhau bởi Tab: `Id\tYear\tScore\tTitle\tBody`.
  4. Hỗ trợ 2 chế độ: lấy mẫu phân tầng theo năm (`--sample-size N`) hoặc lấy toàn bộ (`--sample-size 0` → thu được đúng **335.535 câu**).
  5. Duyệt qua `Tags.csv` chỉ giữ những dòng thẻ có `Id` nằm trong tập `Set<Integer>` câu hỏi vừa chọn → thu được **1.035.128 lượt gắn thẻ** (trung bình ~`3,08` thẻ/câu).

### 4.2. Kiểu dữ liệu nhị phân tự viết (`SparseVectorWritable` & `ClusterPartialSumWritable`)
- **File 1:** `mr-kmeans/src/main/java/com/duckmeans/model/SparseVectorWritable.java`
  - **Cấu trúc trong RAM:** Hai mảng song song `int[] indices` (chỉ số từ `0..14999`, **luôn sắp xếp tăng dần chặt**) và `float[] values` (trọng số TF-IDF khác 0 tương ứng). Constructor kiểm tra không có chỉ số âm, không trùng lặp và tự động sắp xếp nếu đầu vào chưa có thứ tự.
  - **Cơ chế nén nhị phân (`write()` / `readFields()`):**
    - Ghi số phần tử khác 0 bằng `WritableUtils.writeVInt(out, indices.length)`.
    - Với từng phần tử `i`, thay vì ghi thẳng `idx` (tốn cố định 4 byte), code ghi hiệu số `delta = idx - prev` bằng `writeVInt` (chỉ tốn 1 byte nếu `delta ≤ 127`, 2 byte nếu `delta ≤ 32.767`) xen kẽ `out.writeFloat(values[i])` (4 byte).
    - **Ví dụ thực tế:** Một vector 4 chiều `{3: 0.5, 10: 0.4, 25: 0.6, 500: 0.2}`:
      - `VInt(4)` = 1 byte.
      - 4 cặp `(delta, float)`: `(3→1B + 4B) + (7→1B + 4B) + (15→1B + 4B) + (475→3B + 4B)` = 22–24 byte (tùy giá trị delta; ví dụ delta nhỏ đều 1–2 byte tốn đúng **25 byte**, so với mảng đặc 15.000 float tốn `60.000 byte`).
  - **Tích vô hướng tối ưu:**
    - `dot(double[] dense)`: Chỉ duyệt `O(nnz)` phần tử khác 0 của vector tài liệu, tra trực tiếp `dense[indices[i]]` trong `O(1)`.
    - `dot(SparseVectorWritable other)`: Duyệt 2 con trỏ `i, j` song song trên hai mảng `indices` đã sắp xếp trong `O(nnzA + nnzB)`.
  - **`l2Normalize()`:** Tính `norm = sqrt(sum(v²))`, chia từng phần tử cho `norm` để vector có độ dài `‖v‖₂ = 1`.

- **File 2:** `mr-kmeans/src/main/java/com/duckmeans/model/ClusterPartialSumWritable.java`
  - Gói cặp `(long count, SparseVectorWritable sumVector)` truyền làm **Value** từ Mapper → Combiner → Reducer.
  - Khi ghi: `WritableUtils.writeVLong(out, count)` rồi gọi `sumVector.write(out)`.

### 4.3. Tiền xử lý văn bản lập trình dùng chung (`TextPreprocessor`)
- **File:** `mr-kmeans/src/main/java/com/duckmeans/text/TextPreprocessor.java`
- **Thứ tự xử lý một cặp `(title, body)` trong `extractTermFrequencies()`:**
  1. **Xóa khối code dài `<pre>...</pre>`:** Tránh rác từ biến cục bộ (`foo`, `bar`, `i`, `x`, log stacktrace dài).
  2. **Chọn lọc inline `<code>...</code>`:** Nếu đoạn bên trong dài `≤ 40` ký tự (`MAX_INLINE_CODE_LENGTH`), giữ lại vì thường là tên lớp/hàm/lệnh đắt giá (`HashMap`, `SELECT`, `NullPointerException`); nếu dài hơn thì bỏ.
  3. **Xóa thẻ HTML, giải mã thực thể (`&lt;`, `&gt;`, `&amp;`...), xóa URL `http(s)://...`, chuyển chữ thường.**
  4. **Ánh xạ 14 thuật ngữ có ký tự đặc biệt (`SPECIAL_TERM_REPLACEMENTS`):** Xếp từ cụm dài tới ngắn để tránh khớp cắt ngang (`asp.net → aspnet_fw` trước `.net → dotnet_fw`, `c++ → cpp_lang`, `c# → csharp_lang`, `f# → fsharp_lang`, `objective-c → objectivec_lang`, `node.js → nodejs_rt`, `angular.js`, `react.js`, `vue.js`, `pl/sql`, `t-sql`, `tcp/ip`, `utf-8`).
  5. **Tách token `[a-z0-9_]+`:** Loại bỏ số thuần, từ ngắn `< 2` ký tự (trừ trường hợp đặc biệt), từ dừng tiếng Anh và từ nhiễu diễn đàn (`question`, `help`, `problem`, `error`, `code`, `using`, `please`, `thanks`...).
  6. **Cân bằng tiêu đề & nội dung:** Cắt `Body` tối đa `200` token đầu (`MAX_BODY_TOKENS`), nhân trọng số `Title × 2` (`TITLE_WEIGHT = 2`, `BODY_WEIGHT = 1`), và sinh thêm **bigram** (`từ1_từ2`) cho các cặp từ kề nhau (như `spring_boot`, `null_pointer`, `sql_server`). Nếu tổng số token hợp lệ `< 5` (`MIN_VALID_TOKENS`), trả về rỗng (loại câu quá ngắn).

### 4.4. Stage 2 — MapReduce TF-IDF & chuẩn hóa L2 (`CleanAndDfJob` & `TfIdfVectorizeJob`)
- **Stage 2a — `CleanAndDfJob.java`:**
  - **Mapper (`CleanAndDfMapper`):** Đọc từng dòng `questions.tsv`, gọi `TextPreprocessor.extractTermFrequencies(cols[3], cols[4])`.
    - Dùng `MultipleOutputs` ghi tài liệu đã làm sạch dạng `docId\tterm1:tf1,term2:tf2,...` ra nhánh `docs`.
    - Đồng thời dùng **In-Mapper Combining** tích lũy DF cục bộ vào `HashMap<String, Integer> localDf` trong RAM (tự flush khi vượt `200.000` khóa để tránh tràn RAM) rồi mới phát `(term, localDf)` sang Reducer.
  - **Reducer:** Cộng tổng DF toàn cục cho mỗi từ.
  - **Bước chọn từ điển (Driver):** Loại từ xuất hiện `< minDf` (mặc định `5`) hoặc quá phổ biến `> 50%` số tài liệu (`MAX_DF_RATIO = 0.5`). Chia hạn ngạch **75% Unigram (`11.250` từ) + 25% Bigram (`3.750` từ)** theo DF giảm dần (luôn ưu tiên giữ 14 thuật ngữ đặc biệt) → xuất `vocab.tsv` gồm `15.000` dòng dạng `term\ttermId\tdf\tidf` với:
    $$\text{idf}(t) = \ln\!\left(\frac{N + 1}{\text{df}(t) + 1}\right)$$
- **Stage 2b — `TfIdfVectorizeJob.java`:**
  - Là **Job Map-only (`setNumReduceTasks(0)`)**: không cần pha Shuffle.
  - Trong `setup()`, nạp `vocab.tsv` (`15.000` từ) vào `HashMap` qua DistributedCache.
  - Trong `map()`, với mỗi tài liệu tính trọng số **Sublinear TF-IDF**:
    $$w(t, d) = (1 + \ln(\text{tf}(t, d))) \cdot \text{idf}(t)$$
    đóng gói thành `SparseVectorWritable`, gọi `vector.l2Normalize()` rồi ghi thẳng ra **`SequenceFile<IntWritable, SparseVectorWritable>`**.
  - Kết quả thực tế trên tập full: `335.535` câu → **335.443 vector hợp lệ** (`99,97%`, `92` câu bị loại vì không còn từ nào thuộc từ điển `15.000` từ).

### 4.5. Stage 3 — Khởi tạo tâm cụm (`CentroidInitTool`)
- **File:** `mr-kmeans/src/main/java/com/duckmeans/kmeans/CentroidInitTool.java`
- Đọc mẫu tối đa `10.000` vector (`--sample-cap 10000`) từ HDFS `SequenceFile` bằng Reservoir Sampling (lấy mẫu đều, cố định `seed = 2026` để tái lập được).
- Hỗ trợ 2 chế độ:
  1. **`--init random`:** Trộn ngẫu nhiên (Fisher–Yates) chọn `K` vector khác nhau làm tâm `iter_0`.
  2. **`--init kmeans++` (Biến thể Spherical K-Means++):**
     - Chọn tâm đầu tiên ngẫu nhiên.
     - Cập nhật khoảng cách cosine nhỏ nhất của từng điểm tới các tâm đã chọn: `d_cos(x, C) = min_{c ∈ C}(1 − x · c)`.
     - Lấy mẫu tâm tiếp theo với xác suất tỷ lệ theo **`w = d * d` (`d_cos²`)** (dòng 157 trong code).
     - **Lưu ý học thuật quan trọng:** Trên mặt cầu đơn vị, bình phương khoảng cách Euclid `‖x − c‖₂² = 2 · d_cos` (tuyến tính theo `d_cos`), còn code dùng `d_cos²` (tương đương bậc 4 khoảng cách Euclid). Do đó cận kỳ vọng `O(log K)` của K-Means++ Euclid kinh điển (Arthur & Vassilvitskii, 2007) không tự động áp dụng cho biến thể này — đây là điểm phản biện rất đắt giá ở Thí nghiệm 3.

### 4.6. Stage 4 — Spherical K-Means MapReduce & 3 chiến lược Shuffle
Đây là **trọng tâm Big Data** của đồ án, nằm trong gói `com.duckmeans.kmeans`:

- **Tiện ích dùng chung (`CentroidIO.java`):**
  - `loadCentroidsFromContext()`: Nạp ma trận tâm `double[K][V]` từ DistributedCache (có fallback URI cho `LocalJobRunner` khi chạy unit test).
  - `findNearestCluster(vec, centroids, bestDistScratch)`: Duyệt `c = 0..K-1`, tính tích vô hướng `sim = vec.dot(centroids[c])`, chọn cụm có `sim` lớn nhất, ghi khoảng cách cosine `1.0 - sim` vào `bestDistScratch[0]`.
  - `accumulateSparseIntoDense(vec, denseRow)`: Cộng trực tiếp các chiều khác 0 của `vec` vào mảng `double[V]` trong RAM.
  - `denseToSparse(denseRow)`: Lọc các chiều có `|val| > 1e-7` chuyển lại thành `SparseVectorWritable`.

- **So sánh tận gốc 3 chế độ Shuffle trong code:**
  1. **Chế độ `basic` (`KMeansBasicMapper.java`, không Combiner):**
     - Mỗi lần `map()` đọc 1 câu → gọi `context.write(bestK, PartialSum(1, vec))`.
     - Trong 20 vòng lặp trên `335.443` vector: phát ra đúng `335.443 × 20 = 6.708.860` bản ghi (`1.207,43 MiB` Map Output), đẩy toàn bộ **1.225,72 MiB** qua mạng Shuffle về Reducer.
  2. **Chế độ `combiner` (`KMeansBasicMapper.java` + `KMeansCombiner.java`):**
     - `KMeansBasicMapper` **vẫn phải gọi `context.write()` cho từng câu một** → nên `MAP_OUTPUT_RECORDS` vẫn y nguyên **6.708.860 bản ghi** (`1.207,43 MiB`) ghi vào bộ đệm vòng (circular buffer) và spill/sort ra đĩa cục bộ.
     - Sau bước spill/sort, Hadoop gọi `KMeansCombiner.reduce()` gộp các bản ghi cùng `clusterId` lại thành 1 `ClusterPartialSumWritable` trước khi gửi qua mạng → kéo `REDUCE_SHUFFLE_BYTES` xuống còn **60,38 MiB (`-95,07%`)**.
  3. **Chế độ `inmapper` (`KMeansInMapper.java` — tối ưu nhất):**
     - Trong `setup()`: cấp phát sẵn mảng tích lũy `double[K][V]` + `long[K]` trong RAM. Với `K = 15, V = 15.000`, mảng `double[15][15000]` chỉ chiếm `15 × 15.000 × 8 byte = 1.800.000 byte ≈ 1,72 MiB` RAM (nhỏ hơn nhiều so với heap `-Xmx768m`).
     - Trong `map()`: **hoàn toàn KHÔNG gọi `context.write()`** — chỉ tăng `localCounts[bestK]++` và cộng thẳng vector vào `localSums[bestK]`.
     - Trong `cleanup()` (chạy đúng 1 lần khi đọc xong toàn bộ InputSplit): chuyển tối đa `K` hàng tổng thành `SparseVectorWritable` và gọi `context.write()`.
     - Với `4` InputSplits, `K = 15`, `20` vòng: tổng số bản ghi phát ra tối đa chỉ là `4 × 15 × 20 = 1.200` bản ghi (**giảm 99,98%** so với `6.708.860`), Map Output Bytes giảm **95,00%** (`1.207,43 → 60,38 MiB`), Reduce Shuffle Bytes giảm **95,07%** (`1.225,72 → 60,38 MiB`), thời gian chạy giảm **7,04%** (`420,0s → 390,4s`).

- **Reducer (`KMeansReducer.java`):**
  - Chạy với `1` Reducer (`setNumReduceTasks(1)` vì dữ liệu sau gộp tối đa chỉ `4 × 15 = 60` bản ghi/vòng).
  - Cộng toàn bộ `PartialSum` của cụm `clusterId` vào `sumBuffer`, chia cho `totalCount`, gọi `CentroidIO.l2Normalize(sumBuffer)` để chiếu tâm mới trở lại mặt cầu đơn vị, xuất ra dạng `clusterId\tidx1:val1,idx2:val2,...`.

- **Điều phối vòng lặp (`KMeansDriver.java`):**
  - Mỗi vòng `iter = 1..maxIter`: nộp 1 YARN job mới, đính kèm tâm vòng trước `iter_(t-1)` qua `job.addCacheFile()`.
  - **Chống cụm rỗng:** Nếu cụm nào không có điểm nào trong vòng hiện tại (`!seen[c]`), giữ nguyên tâm chuẩn L2 của vòng trước (`System.arraycopy`).
  - **Đo hội tụ:** Tính `maxShift = max_c d_cos(c_mới, c_cũ)`. Nếu `maxShift < tol` (`10⁻⁴`) thì dừng sớm; ngược lại chạy hết `maxIter = 20` vòng.
  - **Ghi nhật ký Counters:** Đọc trực tiếp từ `job.getCounters()` (`SSE_SCALED / 1e6`, `MAP_OUTPUT_RECORDS`, `MAP_OUTPUT_BYTES`, `COMBINE_INPUT_RECORDS`, `COMBINE_OUTPUT_RECORDS`, `REDUCE_SHUFFLE_BYTES`) và ghi thành `metrics_iter.json`.

### 4.7. Stage 5 — Gán cụm, Reduce-side Join & Đánh giá 7 chỉ số
- **Stage 5a — `ClusterAssignJob.java`:** Job Map-only đọc `SequenceFile` vector và tâm cuối qua DistributedCache, xuất từng câu dạng `docId\tclusterId\tcosineSim`.
- **Stage 5b — `TagJoinEvalJob.java` (Reduce-side Join Zero Tag Leakage):**
  - Dùng `MultipleInputs` đọc song song 2 đường dẫn khác định dạng với chung khóa nối `docId` (`LongWritable`):
    - `AssignMapper` đọc kết quả gán cụm → phát `(docId, "C:<clusterId>")`.
    - `TagCsvMapper` đọc `tags.csv` → phát `(docId, "T:<tag>")`.
  - `JoinReducer` gom tất cả bản ghi cùng `docId`, tách mã cụm (`C:`) và gom danh sách thẻ (`T:`) vào `Set<String>`, xuất đồng thời ma trận đếm `(clusterId, tag, count)` và danh sách `docId\tclusterId\ttag1,tag2,...`.
- **Stage 5c — `MetricsExporter.java` (Giải thích 7 chỉ số đánh giá):**
  - **3 chỉ số nội bộ (KHÔNG dùng nhãn `Tags.csv`):**
    1. **Cosine Inertia (Tổng khoảng cách cosine):** $J = \sum_{i=1}^{N}(1 - x_i \cdot c_{a(i)})$ — càng nhỏ cụm càng chặt.
       - *Lưu ý kỹ thuật giữa 2 con số:* Bộ đếm `SSE_SCALED` ở vòng 20 của Mapper (`285.487,76`) tính khoảng cách đến **tâm đầu vòng 20** (có làm tròn `×10⁶`), còn `Cosine Inertia` ở bước đánh giá cuối (`285.461,63`) tính lại sau khi gán theo **tâm cuối sau vòng 20** nên thấp hơn một chút.
    2. **Silhouette Score (trên mẫu phân tầng 5.000 vector):** $s(i) = \frac{b(i) - a(i)}{\max(a(i), b(i))} \in [-1, 1]$ dùng khoảng cách cosine — càng lớn cụm càng tách biệt.
    3. **Davies–Bouldin Index (DBI):** Tỷ số giữa độ phân tán nội cụm và khoảng cách giữa các tâm cụm — càng nhỏ càng tốt.
  - **4 chỉ số ngoại kiểm (dùng `Tags.csv` hậu kiểm trên tập đơn nhãn Single-Label Proxy):**
    - **Single-Label Proxy là gì?** Vì 1 câu hỏi có trung bình `3,08` thẻ, các công thức bảng chéo đơn nhãn (Purity, NMI, V-Measure, ARI) đòi hỏi mỗi câu chỉ có đúng 1 nhãn thực. Do đó ta lọc tập con gồm những câu chứa **đúng 1 thẻ thuộc Top-12 thẻ phổ biến nhất** → thu được **161.313 câu** (ví dụ: câu `30277770` có cả `javascript` và `python` ∈ Top-12 nên được tính vào cả 2 cột Heatmap nhưng bị loại khỏi Proxy; còn câu `27137960` có 5 thẻ nhưng chỉ duy nhất `c++` ∈ Top-12 nên được giữ lại với nhãn `c++`).
    4. **Purity:** Tỷ lệ câu hỏi khớp nhãn chiếm đa số trong từng cụm — đạt `0,3997`.
    5. **NMI & V-Measure:** Chuẩn hóa thông tin tương hỗ theo trung bình cộng entropy `0,5 × (H(U) + H(V))`. Về mặt toán học, công thức NMI trung bình cộng **tương đương tuyệt đối** với V-Measure (trung bình điều hòa của Homogeneity và Completeness) → cả hai đều bằng `0,2502`.
    6. **ARI (Adjusted Rand Index):** Độ tương đồng phân hoạch đã hiệu chỉnh yếu tố ngẫu nhiên — đạt `0,1467`.
  - **Xuất gói 7 tệp cho Web Demo (`output/web-data/`):** `summary.json`, `k_sweep.json`, `benchmarks.json`, `clusters.json`, `heatmap.json`, `vocab.tsv`, `centroids_final.tsv` (tổng chỉ `5,64 MB`).

### 4.8. Stage 6 — Web Demo Javalin & Tự động hóa Biểu đồ / Báo cáo / Slide
- **Web Server (`WebDemoApp.java`):**
  - Chạy **Javalin 4.6.8** phục vụ file tĩnh (`index.html`, `app.js`, `styles.css`, `chart.umd.min.js` offline) và 7 API:
    - `GET /api/health` → `{"status":"ok"}`
    - `GET /api/overview`, `/api/k-sweep`, `/api/clusters`, `/api/heatmap`, `/api/benchmarks` → trả trực tiếp 5 file JSON trong `output/web-data/`.
    - `POST /api/predict` → nhận JSON `{"title": "...", "body": "..."}` và gọi `PredictorService`.
- **Suy luận trực tuyến (`PredictorService.java`):**
  - Lúc server bật lên, nạp 1 lần `vocab.tsv`, `centroids_final.tsv`, `clusters.json` vào RAM.
  - Khi nhận câu hỏi mới: gọi đúng `TextPreprocessor.extractTermFrequencies()` → tính `(1 + ln(tf)) * idf` → chuẩn hóa L2 → nhân vô hướng với cả 15 tâm cụm trong RAM → trả về **Top-3 cụm gần nhất**, **Top-10 từ khóa đóng góp mạnh nhất**, và **3 câu hỏi đại diện đầu tiên của cụm thắng** trong vài mili-giây (không cần nộp job Hadoop).
- **Tự động hóa đầu ra học thuật (`com.duckmeans.report`):**
  - `ChartExporter.java`: Đọc JSON kết quả thật và vẽ 9 hình/biểu đồ PNG 300 DPI (JFreeChart + Java2D).
  - `DocxReportGenerator.java`: Sinh báo cáo Word `.docx` bằng Apache POI XWPF.
  - `PptxSlideGenerator.java`: Sinh 13 slide PowerPoint `16:9` (`.pptx`) bằng Apache POI XSLF kèm ghi chú thuyết trình tiếng Việt (lưu ý kỹ thuật: tránh gọi `XSLFTableCell.clearText()` và chỉ gọi `cell.setText()` đúng 1 lần trên mỗi ô bảng để đảm bảo tương thích 100% với Microsoft PowerPoint 16.0).

---

## 5. Giải thích ý nghĩa toàn bộ 4 Thí nghiệm & mọi con số

Tất cả số liệu dưới đây đều đo trực tiếp trên cụm Docker Hadoop 3.3.6 với toàn bộ **335.535 câu hỏi hợp lệ** (`335.443` vector L2, từ điển `15.000` từ, `seed = 2026`, `maxIter = 20`), tổng **180 / 180 ứng dụng YARN SUCCEEDED**, **0 lỗi OOM**, `2,22 GB` HDFS / `1.524` blocks.

### Thí nghiệm 1 — Khảo sát số cụm `K ∈ {8, 10, 12, 15}` (20 vòng, `inmapper`, biến thể K-Means++)

| K | Cosine Inertia ↓ | Silhouette ↑ | DBI ↓ | Purity ↑ | NMI = V-Measure ↑ | ARI ↑ |
|---:|---:|---:|---:|---:|---:|---:|
| 8 | 290.916,58 | 0,0057 | 3,9142 | 0,3383 | 0,2129 | 0,1309 |
| 10 | 289.373,83 | 0,0059 | 3,5571 | 0,3224 | 0,2145 | 0,1360 |
| 12 | 287.456,67 | 0,0064 | 3,5221 | 0,3777 | 0,2370 | 0,1452 |
| **15 ★** | **285.461,63** | **0,0074** | **3,2766** | **0,3997** | **0,2502** | **0,1467** |

- **Cách đọc trung thực:** Trong 4 mức khảo sát, `K = 15` tốt nhất cả về Silhouette (`0,0074`), DBI (`3,2766`) lẫn các chỉ số hậu kiểm. Tuy nhiên Silhouette vẫn gần 0 vì dữ liệu văn bản TF-IDF 15.000 chiều rất thưa và bản chất câu hỏi lập trình đa nhãn nên các cụm còn chồng lấn theo cosine; đồng thời cả 4 cấu hình đều dừng ở trần 20 vòng trước ngưỡng `tol = 10⁻⁴` (cần mở rộng thử `K > 15` trong hướng phát triển).

### Thí nghiệm 2 — Đối chiếu 3 chiến lược pha Shuffle (`K* = 15`, 20 vòng) — **Trọng tâm Big Data**

| Chế độ | Map Out Recs | Map Out MiB | Reduce Shuffle MiB | Thời gian (1 máy) | Sai khác tâm tối đa |
|---|---:|---:|---:|---:|---:|
| `basic` | 6.708.860 | 1.207,43 | 1.225,72 | 420,0s | Mốc gốc (0) |
| `combiner` | 6.708.860 | 1.207,43 | **60,38 (-95,07%)** | 407,6s (-2,95%) | `≤ 1,01 × 10⁻¹⁴` |
| **`inmapper`** | **1.200 (-99,98%)** | **60,38 (-95,00%)** | **60,38 (-95,07%)** | **390,4s (-7,04%)** | **`≤ 1,01 × 10⁻¹⁴`** |

- **Điểm đắt giá nhất:** Cả `combiner` và `inmapper` đều giảm `95,07%` dung lượng mạng Shuffle (`60,38 MiB`), **nhưng chỉ `inmapper` giảm được `99,98%` số bản ghi Mapper phát ra** (`6.708.860 → 1.200`). Điều này chứng minh vì sao bắt buộc phải đo cả hai bộ đếm `MAP_OUTPUT_RECORDS` và `REDUCE_SHUFFLE_BYTES`.
- **Giới hạn trung thực:** Thời gian trung bình `390,4 / 20 ≈ 19,5s/vòng` đo trên cụm Docker 1 máy (có chi phí cố định khởi tạo container/JVM mỗi vòng), chưa đo trực tiếp speedup mạng trên cụm nhiều máy chủ vật lý.

### Thí nghiệm 3 — So sánh khởi tạo: Random Init vs Biến thể K-Means++ (`K* = 15`, `seed = 2026`, 20 vòng)

| Phương pháp | Cosine Inertia (tâm cuối) ↓ | MaxShift vòng 20 | Purity ↑ | NMI = V-Measure ↑ |
|---|---:|---:|---:|---:|
| **Random Init** | **284.985,93** | **5,11e-04** | **0,4217** | **0,2729** |
| Biến thể K-Means++ (`d_cos²`) | 285.461,63 | 1,74e-03 | 0,3997 | 0,2502 |

- **Cách lý giải khách quan:** Tại hạt giống duy nhất `seed = 2026`, Random Init đạt Inertia thấp hơn `475,70` đơn vị và Purity cao hơn `2,20` điểm phần trăm. Một lần chạy chưa đủ kết luận phương pháp nào ổn định hơn; cần lặp trên nhiều seed và so sánh trọng số `d_cos` (chuẩn Euclid) với `d_cos²` (biến thể hiện tại).

### Thí nghiệm 4 — Hồ sơ 15 cụm & Heatmap hậu kiểm Tags
- Cụm lớn nhất là **C0** (`57.137` câu — `17,03%`, Cấu trúc dữ liệu, Giải thuật & C++ với token `cpp_lang`), cụm nhỏ nhất là **C4** (`4.982` câu — `1,49%`, Môi trường Visual Studio & C#).
- Nhiều miền công nghệ tách rất rõ dù không dùng nhãn khi huấn luyện: **C9** Hệ sinh thái Java Enterprise, **C6** Di động (`android` 13.067 + `ios` 3.972), **C7** Frontend (`jquery/css/html`), **C12** SQL (`mysql/sql`), **C8** Dữ liệu bảng (`pandas/r/excel`).
- **Phân biệt 2 tỷ lệ (Ví dụ Cụm C9 Java):**
  - Trong `14.279` **lượt gắn thẻ thuộc Top-12** của C9, thẻ `java` chiếm `11.604 / 14.279 = 81,3%` (đây là giá trị hiển thị trên ô Heatmap).
  - Trong `18.582` **câu hỏi** của C9, tỷ lệ câu hỏi có gắn thẻ `java` là `11.604 / 18.582 = 62,4%`.

---

## 6. Hệ thống kiểm thử tự động (27/27 JUnit 5 trên 9 lớp)

Toàn bộ kiểm thử chạy qua `mvn test` (trong `scripts/build.ps1`), xác nhận `0` lỗi, `0` thất bại, `0` bỏ qua:

| STT | Lớp kiểm thử | Số bài | Kiểm tra chức năng gì? |
|---:|---|---:|---|
| 1 | `SanityTest` | 1 | Kiểm tra môi trường Maven/JUnit 5 và cấu hình cơ bản. |
| 2 | `PrepareDataToolTest` | 5 | Lọc năm/score/closed, xử lý CSV đa dòng, phân tầng & lọc `Tags.csv`. |
| 3 | `TextPreprocessorTest` | 6 | Xóa `<pre>`, giữ inline `<code> ≤ 40`, bảo toàn 14 thuật ngữ đặc biệt (`c++`, `c#`, `.net`), Title×2, Bigram, stopwords. |
| 4 | `WritableTest` | 3 | Tuần tự hóa/giải tuần tự hóa delta+VInt của `SparseVectorWritable` & `ClusterPartialSumWritable`, `dot()`, `l2Normalize()`. |
| 5 | `TfIdfPipelineTest` | 2 | Chạy `CleanAndDfJob` + `TfIdfVectorizeJob` trên `LocalJobRunner` tạo `vocab.tsv` & `SequenceFile` L2. |
| 6 | `KMeansDriverTest` | 3 | So sánh 3 chế độ `basic`, `combiner`, `inmapper` ra tâm trùng khớp nhau, chống cụm rỗng, đọc Counters. |
| 7 | `MetricsExporterTest` | 2 | Chạy `ClusterAssignJob` + `TagJoinEvalJob` (Reduce-side Join) + tính 7 chỉ số & xuất JSON. |
| 8 | `ReportGeneratorTest` | 2 | Kiểm thử `ChartExporter` (9 PNG), `DocxReportGenerator` (Word) và `PptxSlideGenerator` (13 slide `960×540` kèm notes). |
| 9 | `WebDemoAppTest` | 3 | Khởi động Javalin, kiểm thử `/api/health`, 5 endpoint GET dữ liệu và `POST /api/predict`. |
| | **Tổng cộng** | **27** | **100% đạt (BUILD SUCCESS)** |

---

## 7. Toàn bộ kịch bản PowerShell (`scripts/`) & Quy trình chạy trên mọi máy

| Script | Mục đích | Khi nào dùng? |
|---|---|---|
| `scripts/start_demo.ps1` | Tự build nhanh `web-demo` (nếu thiếu JAR) và mở **Web Demo `http://localhost:18080`** (thêm `-WithHadoop` để bật đủ 5 container). | Mở demo nhanh trên laptop trong 1 lệnh. |
| `scripts/run_live_demo.ps1` | Chạy trọn bộ MapReduce thật trên tập mẫu `5.000` câu (`K=10`, `8` vòng `inmapper`, ~5–6 phút) vào HDFS `/duckmeans/live/`, tự dùng sẵn `data/staged/live_demo/` nếu chưa có `data/raw/`. | Chứng minh HDFS (`:9870`) + YARN (`:18088`) chạy thật trên lớp (không ghi đè Web Demo 335k). |
| `scripts/build.ps1` | Biên dịch toàn bộ 2 module Maven và chạy đủ 27 bài test JUnit 5 trong Docker. | Chạy sau khi sửa mã nguồn Java. |
| `scripts/run_phase1_ksweep.ps1` | Chạy thực nghiệm Pha 1 khảo sát `K ∈ {8, 10, 12, 15}` trên tập dữ liệu đầy đủ. | Tái lập kết quả khảo sát K. |
| `scripts/run_phase2_benchmarks.ps1` | Chạy thực nghiệm Pha 2 đối chiếu `basic / combiner / inmapper` và `random / kmeans++`. | Tái lập bảng đối chiếu Shuffle & Khởi tạo. |
| `scripts/generate_slides.ps1` | Sinh lại bộ 13 slide PowerPoint `docs/report/Slide_BigData_MapReduce_KMeans_Java.pptx`. | Khi cần cập nhật lại file `.pptx`. |
| `scripts/generate_report.ps1` | Sinh lại báo cáo Word từ code mẫu Java. | ⚠️ **Cảnh báo:** Không chạy đè lên đường dẫn mặc định vì sẽ ghi đè trang bìa bạn đã tự chỉnh trong `Bao_cao_BigData_MapReduce_KMeans_Java.docx`. |

### Lệnh chạy nhanh trên laptop (Git Bash / PowerShell)
- **Chỉ bật Web Demo (dữ liệu 335k có sẵn trên Git):**
  ```bash
  powershell -ExecutionPolicy Bypass -File ./scripts/start_demo.ps1
  ```
- **Bật cả cụm Hadoop HDFS + YARN + Web Demo:**
  ```bash
  powershell -ExecutionPolicy Bypass -File ./scripts/start_demo.ps1 -WithHadoop
  ```
- **Chạy thật các job MapReduce (5.000 câu) để nạp dữ liệu lên HDFS & YARN trên laptop:**
  ```bash
  powershell -ExecutionPolicy Bypass -File ./scripts/run_live_demo.ps1
  ```
