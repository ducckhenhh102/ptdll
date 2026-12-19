# Thiết kế Hệ thống Đồ án Big Data: Phân cụm Chủ đề Câu hỏi Lập trình bằng Hadoop MapReduce Thuần Java & Spherical K-Means++

**Ngày lập:** 2026-12-19  
**Đề tài đăng ký:** *Áp dụng mô hình MapReduce vào thuật toán K-means để phân cụm chủ đề các câu hỏi lập trình*  
**Thành viên thực hiện:** Cá nhân (TV4 – Nguyễn Quang Đức, mã nguồn và báo cáo độc lập)  
**Ngôn ngữ & Nền tảng chính:** Java 8 (Hadoop MapReduce API thuần `org.apache.hadoop.mapreduce`), Apache Hadoop 3.3.6 (`HDFS + YARN` trên Docker), Javalin 4.6.8 (Web Demo)  
**Tài liệu gốc tham chiếu:** `docs/MO_TA_BAI_TOAN_4_THANH_VIEN.md`  
**Mẫu chuẩn trình bày báo cáo (chỉ lấy format, viết mới 100% nội dung):** `docs/Big data.docx`

---

## 1. Mục tiêu, Lý do & Phạm vi (Intent & Scope)

### 1.1. Bối cảnh và mục tiêu (Intent & Why)
Hệ thống giải quyết bài toán phân cụm không giám sát các câu hỏi lập trình từ bộ dữ liệu **StackSample (10% Stack Overflow Q&A)** thành `K` cụm chủ đề kỹ thuật có ý nghĩa chỉ dựa trên nội dung văn bản (`Title`, `Body`), vận hành thực tế theo mô hình tính toán phân tán **MapReduce trên Hadoop (HDFS + YARN)**.

Dự án cần tạo ra 3 đầu ra đồng bộ để bảo vệ đồ án cá nhân:
1. **Hệ thống Hadoop MapReduce thuần Java độc lập** chạy thật trên HDFS + YARN (khác biệt rõ rệt với TV1 dùng Hadoop Streaming Python + Spark MLlib).
2. **Hệ thống Demo trực quan** kết hợp giữa việc chạy Job thật trên Hadoop Web UI (`9870`, `8088`) và **Web Demo Java (Javalin)** trực quan hóa kết quả phân cụm + dự đoán chủ đề cho câu hỏi lập trình mới nhập vào.
3. **Báo cáo học thuật hoàn chỉnh định dạng Word (`.docx`) gồm 5 chương** (`docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx`), bám chuẩn định dạng trình bày của `docs/Big data.docx` nhưng biên soạn **100% nội dung mới** theo hướng Hadoop MapReduce Java thuần, kèm đầy đủ số liệu thật, biểu đồ 300 DPI và ảnh chụp Web UI từ lần chạy thực nghiệm trên tập dữ liệu thật 50.000 câu hỏi.

### 1.2. Mục tiêu cần đạt (Goals)
- **Đúng trục đề tài & khác biệt học thuật:** Toàn bộ lõi xử lý phân tán viết bằng **Hadoop MapReduce Java thuần** với kiểu dữ liệu nén tùy biến (`SparseVectorWritable`), định dạng nhị phân `SequenceFile`, phân phát tâm cụm qua `DistributedCache`, và tối ưu Shuffle bằng **`In-Mapper Combining`**.
- **Bảo đảm tuyệt đối Zero Tag Leakage:** Cột `Tag` trong `Tags.csv` tuyệt đối không xuất hiện ở khâu tiền xử lý, xây dựng TF-IDF hay huấn luyện K-Means; chỉ dùng ở bước hậu kiểm sau khi phân cụm kết thúc.
- **Đủ bộ thí nghiệm đối chiếu thuyết phục cho Chương 4:**
  - So sánh kiến trúc MapReduce: `No-Combiner` vs `Standard Combiner` vs `In-Mapper Combining` (đo trực tiếp bằng Hadoop Counters).
  - So sánh thuật toán khởi tạo: `Random Init` vs `K-Means++`.
  - Khảo sát số cụm `K ∈ {8, 10, 12, 15}` theo chỉ số nội bộ và hậu kiểm ngoài.
- **Demo ổn định, dễ hiểu và tái lập:** Cố định `seed = 2026`, dùng 2 mức dữ liệu: **50.000 câu hỏi** làm mốc thực nghiệm chuẩn cho báo cáo/Web Demo (có thể đổi lên 100.000 bằng 1 tham số), kèm chế độ **5.000 câu hỏi** chạy trong ~1 phút để chạy live demo trên YARN UI trước giảng viên.
- **100% không phụ thuộc Python:** Ngay cả biểu đồ báo cáo cũng được kết xuất sắc nét (PNG độ phân giải cao) trực tiếp từ giao diện Web Demo (Chart.js).

### 1.3. Ngoài phạm vi (Non-goals)
- Không sử dụng Apache Spark, Python hay Hadoop Streaming trong pipeline chính.
- Không sử dụng tệp `Answers.csv`.
- Không triển khai trên cụm vật lý nhiều máy (chạy mô hình cụm 4 container Docker trên 1 máy Windows 16 GB RAM và giải thích trung thực trong báo cáo theo đúng yêu cầu nghiệm thu).
- Không xây dựng cơ sở dữ liệu quan hệ, đăng nhập người dùng hay tính năng CRUD phức tạp cho Web Demo.

### 1.4. Tiêu chí thất bại cần tránh (Anti-goals)
- **Rò rỉ nhãn (Tag Leakage):** Đưa dữ liệu từ `Tags.csv` vào đặc trưng văn bản.
- **Hỏng dữ liệu do Multi-line CSV / Encoding:** Đưa thẳng `Questions.csv` (chứa `\n` trong cột `Body` và mã hóa `ISO-8859-1`) vào `TextInputFormat` mặc định của Hadoop.
- **Mất thuật ngữ lập trình quan trọng:** Xóa sạch dấu câu khiến `c++`, `c#`, `.net`, `asp.net`, `node.js` bị biến dạng hoặc gộp nhầm.
- **Tràn bộ nhớ (OOM) trên máy 16 GB RAM:** Biểu diễn tài liệu bằng mảng đặc (dense array) độ dài `V = 15.000` thay vì vector thưa (`SparseVectorWritable`), hoặc cấp phát RAM Docker quá mức khiến máy treo khi demo.
- **Số liệu chắp vá:** Dùng số liệu/ảnh chụp không khớp với lần chạy thật trên máy cá nhân.

---

## 2. Các hướng tiếp cận đã cân nhắc (Approaches)

Trước khi chốt thiết kế, 3 hướng triển khai bằng Java đã được đánh giá:

| Hướng | Mô tả ngắn | Ưu điểm | Đánh đổi / Hạn chế |
| :--- | :--- | :--- | :--- |
| **Hướng 1 *(Đã chọn)*** | **MapReduce Java thuần tối ưu Shuffle (`In-Mapper Combining` + `SequenceFile` + `SparseVectorWritable`) + Spherical `K-Means++` + Web Demo Javalin** | Cân bằng tốt nhất giữa chiều sâu Big Data (giảm mạnh `Reduce shuffle bytes`), chiều sâu thuật toán (`K-Means++` + Bigram), và demo trực quan, dễ giải thích. | Cần tự viết Custom `Writable` và một web app Javalin nhỏ (~100 dòng Java backend). |
| **Hướng 2** | **MapReduce Java cho Bisecting K-Means** (tách đôi cụm SSE lớn nhất qua `K-1` bước 2-Means) | Học thuật phân cụm hay, giảm nguy cơ kẹt cực tiểu cục bộ và cụm rỗng. | Phải chạy nhiều chuỗi Job nối tiếp (`(K-1) × số vòng`), thời gian chạy dài trên máy 16 GB RAM, khó live demo. |
| **Hướng 3** | **Chuỗi nhiều Job MapReduce Java thuần so sánh Feature Engineering** (`Title` vs `Title+Body`, `Unigram` vs `Bigram`, `Euclidean` vs `Cosine`) | Thuần Java 100%, dễ kiểm soát. | Thiếu điểm nhấn tối ưu kiến trúc MapReduce (Shuffle/Combiner) nếu không ghép thêm. |

**Lý do chọn Hướng 1 (và kết hợp pipeline chuẩn bị TF-IDF bằng MapReduce từ Hướng 3):** Vừa đạt tiêu chuẩn thuần Java 100% từ tiền xử lý đến phân cụm và hậu kiểm, vừa có kết quả đối chiếu Hadoop Counters trực quan (`In-Mapper Combining` giảm mạnh dữ liệu truyền mạng) và Web Demo Javalin gọn nhẹ để bảo vệ.

---

## 3. Ràng buộc Môi trường & Quyết định Kỹ thuật

### 3.1. Hiện trạng máy cá nhân & Dữ liệu (đã khảo sát)
- **Hệ điều hành & Phần cứng:** Windows, **15.9 GB RAM (~16 GB)**.
- **Công cụ có sẵn:** **Docker 29.10.1** (chạy qua Docker Desktop).
- **Dữ liệu thật đã sẵn sàng trong workspace:**
  - `data/raw/Questions.csv`: **1.923.682.009 bytes** (~1,92 GB, ~1,26 triệu câu hỏi).
  - `data/raw/Tags.csv`: **65.475.836 bytes** (~65,5 MB, ~3,75 triệu dòng).
- **Tệp tài liệu đã có trong `docs/`:** `docs/MO_TA_BAI_TOAN_4_THANH_VIEN.md` và `docs/Big data.docx` (bản nháp báo cáo cũ của nhóm theo hướng Spark MLlib — **tuyệt đối không sao chép nội dung**, chỉ trích xuất chuẩn trình bày/format trang và bố cục 5 chương theo quy tắc liêm chính học thuật mục 5.1).
- **Chưa có sẵn trên Windows:** JDK và Maven chưa cài cục bộ.

### 3.2. Các quyết định kỹ thuật (Calls đã chốt)
1. **Phiên bản Java & Build Tool *(My call)*:** Dùng **Java 8** thống nhất cho toàn bộ dự án multi-module Maven (`mr-kmeans` + `web-demo`), biên dịch bằng container Docker **`maven:3.9-eclipse-temurin-8`**. Lý do: khớp 100% với JVM mặc định của image chính thức **`apache/hadoop:3.3.6`** (Java 8), tránh hoàn toàn lỗi lệch bytecode khi nộp JAR lên YARN và không bắt buộc cài đặt thủ công JDK/Maven trên Windows (nếu người dùng cài thêm JDK 8 + IntelliJ/VS Code vẫn mở và build bình thường).
2. **Framework Web Demo *(Người dùng đã chốt)*:** **Javalin 4.6.8** (hỗ trợ Java 8, nhẹ ~80 MB RAM, không có cấu hình ma thuật như Spring Boot, ~100 dòng code server đọc dễ hiểu).
3. **Cấu trúc 2 Module Maven *(Người dùng đã chốt)*:**
   - `mr-kmeans`: Toàn bộ mã nguồn MapReduce Java (chuẩn bị dữ liệu, TF-IDF, K-Means++, 3 chế độ MapReduce, gán cụm, Join `Tags.csv` và tính chỉ số).
   - `web-demo`: Phụ thuộc trực tiếp vào `mr-kmeans` (loại trừ `hadoop-*` dependencies qua `<exclusions>`) để tái sử dụng nguyên bản lớp `TextPreprocessor` và `SparseVector` khi dự đoán câu hỏi mới — bảo đảm khớp 100% logic vector hóa giữa lúc huấn luyện và lúc dự đoán.
4. **Cỡ mẫu chuẩn, Thực nghiệm thật & chế độ Demo *(Người dùng đã chốt)*:**
   - **Mốc chuẩn thực nghiệm thật (`standard`):** **50.000 câu hỏi** trích từ `data/raw/Questions.csv` (`Stratified Sampling` đều 4 năm `2013–2016`, mỗi năm `12.500` câu, `seed = 2026`). Toàn bộ kế hoạch triển khai bao gồm **chạy thực tế trọn bộ thực nghiệm 50k trên Docker Hadoop theo quy trình 2 nhịp** để nạp số liệu thật vào Web Demo và báo cáo Word. Tham số `--sample-size` vẫn cho phép nâng lên `100.000` nếu muốn.
   - **Mốc Live Demo trên lớp (`live-demo`):** **5.000 câu hỏi** trích từ `data/raw/Questions.csv` (mỗi năm `1.250` câu, `seed = 2026`) để chạy trực tiếp toàn bộ vòng lặp MapReduce trên YARN UI trong ~1 phút khi bảo vệ.
   - **Kiểm thử đơn vị & smoke test (`smoke-test`):** Đóng gói kèm bộ dữ liệu mini tổng hợp (~400 câu) trong `data/smoke/` chỉ phục vụ kiểm thử tự động nhanh khi phát triển code; mọi số liệu trong Web Demo và báo cáo Word bắt buộc xuất phát 100% từ lần chạy thật trên `data/raw/`.
5. **Công cụ xuất Báo cáo Word `.docx` & Biểu đồ 300 DPI *(My call)*:**
   - Biểu đồ phục vụ báo cáo Word được xuất thành ảnh PNG độ phân giải cao (300 DPI) bằng **JFreeChart (Java)** ngay trong bước xuất kết quả thực nghiệm (đồng thời Web Demo Chart.js cũng có nút tải PNG riêng để linh hoạt sử dụng).
   - Tệp Word hoàn chỉnh `docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx` được sinh tự động bằng **Apache POI (`poi-ooxml`) trong Java** (chạy trong cùng container Maven/JDK 8), bám đúng chuẩn định dạng trang/font Times New Roman/heading của `docs/Big data.docx`, tự động nạp bảng số liệu thật từ `output/web-data/` và chèn ảnh biểu đồ + ảnh chụp Web UI, bảo đảm số liệu trong Word khớp 100% với log thực nghiệm.

### 3.3. Hạ tầng Docker Hadoop (`docker/docker-compose.yml`)
Cụm Hadoop 3.3.6 chạy 4 container chính + 1 container Web Demo + 1 container Build theo profile:
- `namenode`: HDFS NameNode, Web UI `http://localhost:9870`, RPC `9000`.
- `datanode`: HDFS DataNode, lưu trữ block trên volume Docker.
- `resourcemanager`: YARN ResourceManager, Web UI `http://localhost:8088`.
- `nodemanager`: YARN NodeManager, cấp phát tối đa **4096 MB RAM / 4 vCPU** cho các container Map/Reduce (`mapreduce.map.memory.mb=1024`, `mapreduce.reduce.memory.mb=1024`, `-Xmx768m`).
- `web-demo`: Chạy `web-demo.jar` (Javalin) tại `http://localhost:8080`, mount thư mục `output/` (chứa JSON kết quả, từ điển và tâm cụm cuối).
- `builder` *(profile `build`)*: `maven:3.9-eclipse-temurin-8` mount repo và volume `.m2` cache để build cực nhanh sau lần đầu.
- **Đường dẫn HDFS riêng:** Toàn bộ dữ liệu nằm dưới `/duckmeans/` (tách biệt với `/stacksample/` của TV1).

---

## 4. Thiết kế Kiến trúc & Pipeline Dữ liệu

### 4.1. Sơ đồ tổng thể (End-to-End Architecture)

```text
[data/raw/Questions.csv + Tags.csv] (ISO-8859-1, Multi-line CSV)
          │
          ▼  (Stage 1: Java CLI - Apache Commons CSV)
   PrepareDataTool: Lọc (2013-2016, ClosedDate=NA, Score>=1)
                    + Stratified Reservoir Sampling (seed=2026, 50k / 5k)
                    + Chuẩn hóa 1 dòng/bản ghi -> TSV
          │
          ▼  (hdfs dfs -put)
[HDFS: /duckmeans/raw/questions.tsv  &  /duckmeans/raw/tags.csv]
          │
          ▼  (Stage 2: Hadoop MapReduce Jobs - Java)
   Job 1 (CleanAndDfJob)     : Làm sạch HTML/code, giữ thuật ngữ (c++, c#, .net...),
                               Unigram + Bigram, Title×2 + 200 từ Body -> vocab.tsv (Top 15k)
   Job 2 (TfIdfVectorizeJob) : Nạp vocab.tsv qua DistributedCache -> TF-IDF + L2 Norm
                               -> HDFS SequenceFile<IntWritable, SparseVectorWritable>
          │
          ▼  (Stage 3: CentroidInitTool - Java)
   Khởi tạo K tâm cụm: Random Init  HOẶC  K-Means++ (Cosine distance, seed=2026)
          │
          ▼  (Stage 4: KMeansDriver - Vòng lặp MapReduce Java trên YARN)
   Nạp centroids qua DistributedCache -> Map (3 chế độ: basic / combiner / inmapper)
   -> Shuffle -> Reduce (cộng tổng vector & chuẩn hóa L2) -> Kiểm tra hội tụ (tol=1e-4)
   -> Ghi log từng vòng & Hadoop Counters (Map output records, Reduce shuffle bytes, SSE)
          │
          ▼  (Stage 5: Hậu kiểm & Đánh giá - Zero Tag Leakage)
   Job 3 (ClusterAssignJob)  : Map-only gán (docId -> clusterId, cosineSim)
   Job 4 (TagJoinEvalJob)    : Reduce-side Join với tags.csv -> Top-10 Tags/cụm, ma trận Heatmap
   MetricsExporter           : Tính Silhouette, Davies-Bouldin, Purity, NMI, ARI, V-Measure
                               + Top-15 từ khóa tâm cụm + Top-5 câu hỏi tiêu biểu -> JSON
          │
          ▼  (hdfs dfs -get -> output/web-data/)
[Stage 6: Javalin Web Demo (:8080)]
   - Dashboard tổng quan & Elbow/Silhouette theo K
   - Cluster Explorer (Từ khóa, Tags hậu kiểm, Câu hỏi tiêu biểu, Heatmap)
   - Benchmark (3 chế độ Combiner + Random vs K-Means++ + nút tải PNG cho báo cáo)
   - Live Predictor (Nhập câu hỏi mới -> Vector hóa TF-IDF -> Dự đoán cụm tức thì)
```

### 4.2. Chi tiết 6 giai đoạn xử lý

#### Giai đoạn 1: Chuẩn hóa CSV & Lấy mẫu phân tầng (`PrepareDataTool`)
- **Lý do thực hiện trước khi nạp HDFS:** `Questions.csv` là CSV nhiều dòng (ký tự `\n` nằm hợp lệ trong chuỗi ngoặc kép của `Body`) và dùng bảng mã `ISO-8859-1`. Chuẩn hóa sang TSV 1 dòng/bản ghi bằng `Apache Commons CSV` trước khi đưa lên HDFS bảo đảm `TextInputFormat` của Hadoop đọc chính xác 100% số câu hỏi.
- **Quy tắc lọc:**
  - `ClosedDate` bằng `"NA"` (hoặc rỗng).
  - Năm trong `CreationDate` thuộc `[2013, 2016]` (phản ánh công nghệ lập trình hiện đại hơn giai đoạn 2008–2012).
  - `Score >= 1` (loại bỏ câu hỏi điểm âm hoặc chưa được cộng đồng xác nhận chất lượng cơ bản).
- **Chiến lược lấy mẫu:** **Stratified Reservoir Sampling theo năm** (`seed = 2026`) với 4 nhóm năm `2013, 2014, 2015, 2016`, mỗi năm giữ đúng `targetSize / 4` câu hỏi (`12.500` câu/năm cho bộ `50.000`; `1.250` câu/năm cho bộ `5.000`).
- **Đầu ra lên HDFS:**
  - `/duckmeans/raw/questions.tsv`: Định dạng 5 cột phân tách bởi `\t` (`id`, `year`, `score`, `title_clean_ws`, `body_clean_ws`, trong đó mọi `\t`, `\r`, `\n` bên trong văn bản được thay bằng khoảng trắng).
  - `/duckmeans/raw/tags.csv`: Chỉ lọc giữ các dòng `(Id, Tag)` có `Id` thuộc tập câu hỏi đã lấy mẫu (giảm dung lượng từ 65 MB xuống vài MB để Join nhanh, hoàn toàn giữ tách biệt khỏi pipeline huấn luyện).

#### Giai đoạn 2: Tiền xử lý văn bản & Vector hóa TF-IDF (MapReduce Jobs)
- **Bộ tiền xử lý `TextPreprocessor` (dùng chung cho `mr-kmeans` và `web-demo`):**
  1. **Xử lý HTML & Code:**
     - Loại bỏ toàn bộ khối `<pre><code>...</code></pre>` (chứa đoạn code/log dài gây nhiễu).
     - Với thẻ `<code>...</code>` inline: nếu nội dung ≤ 40 ký tự thì giữ nguyên nội dung để bảo tồn tên hàm/API/kiểu dữ liệu (ví dụ `HashMap`, `SELECT`, `flexbox`, `pip install`); nếu dài hơn thì bỏ.
     - Giải mã HTML entities (`&lt;`, `&gt;`, `&amp;`, `&quot;`, `&#39;`), xóa URL (`http://...`, `https://...`) và các thẻ HTML còn lại.
  2. **Bảo toàn thuật ngữ lập trình đặc thù (trước khi tách dấu câu):**
     - Chuyển thường (`Locale.ROOT`) và ánh xạ chuẩn hóa một số thuật ngữ dễ hỏng: `c++` → `cpp_lang`, `c#` → `csharp_lang`, `f#` → `fsharp_lang`, `asp.net` → `aspnet_fw`, `.net` → `dotnet_fw`, `node.js` → `nodejs_rt`, `react.js` → `reactjs_fw`, `angular.js` → `angularjs_fw`, `vue.js` → `vuejs_fw`, `objective-c` → `objectivec_lang`, `pl/sql` → `plsql_lang`, `t-sql` → `tsql_lang`, `utf-8` → `utf8_enc`, `tcp/ip` → `tcpip_net`.
  3. **Tách từ & Lọc nhiễu:**
     - Giữ ký tự `[a-z0-9_]` (độ dài token ≥ 2, loại bỏ token thuần số như `12345`).
     - Loại bỏ stop words tiếng Anh chuẩn + tập stop words nhiễu đặc thù diễn đàn Q&A (`question`, `help`, `problem`, `issue`, `error`, `code`, `using`, `use`, `want`, `need`, `work`, `working`, `try`, `trying`, `thanks`, `thank`, `please`, `example`, `know`, `like`, `make`, `get`, `way`).
  4. **Trọng số & N-gram:**
     - Ghép `Title` (nhân hệ số trọng số **×2** khi đếm `tf`) + tối đa **200 token đầu của `Body`**.
     - Sinh **Unigram** và **Bigram** (ghép 2 token hợp lệ liền kề nhau dạng `t1_t2`, ví dụ `memory_leak`, `sql_query`, `null_pointer`).
     - Bỏ qua câu hỏi còn ít hơn **5 token** có nghĩa sau tiền xử lý.
- **`Job 1 — CleanAndDfJob`:**
  - Map đọc `questions.tsv`, tiền xử lý thành danh sách `(term -> tf)`, dùng `MultipleOutputs` ghi câu hỏi đã tách từ ra `/duckmeans/cleaned/docs/` (`docId \t term1:tf1,term2:tf2,...`) và dùng `In-Mapper Combining` phát `(term, localDf)` để tính Document Frequency toàn cục.
  - Reduce cộng tổng `DF(t)`. Driver đọc kết quả, lọc bỏ từ có `DF < minDf` (mặc định `5` cho 50k, `2` cho 5k) hoặc `DF > 0.5 * N`, ưu tiên giữ **Top `V = 15.000`** thuật ngữ (ưu tiên cân bằng Unigram + Bigram có DF cao nhất) và ghi `/duckmeans/vocab/vocab.tsv` (`term \t termId \t df \t idf`).
- **`Job 2 — TfIdfVectorizeJob`:**
  - Map-only job nạp `vocab.tsv` qua **`DistributedCache`**.
  - Với mỗi tài liệu trong `/duckmeans/cleaned/docs/`, tính trọng số sublinear TF-IDF:
    $$w(t, d) = \big(1 + \ln(\text{tf}_{t,d})\big) \times \ln\left(\frac{N + 1}{\text{df}_t + 1}\right)$$
  - Chuẩn hóa **L2** sao cho $\|v_d\|_2 = 1$ (để khoảng cách Cosine tương đương $1 - v_d \cdot c_k$).
  - Xuất ra định dạng nhị phân **`SequenceFile<IntWritable, SparseVectorWritable>`** tại `/duckmeans/vectors/`.

#### Giai đoạn 3: Custom Writables & Khởi tạo tâm cụm (`CentroidInitTool`)
- **`SparseVectorWritable`:**
  - Lưu 2 mảng song song đã sắp xếp tăng dần theo chỉ số từ điển: `int[] indices`, `float[] values`.
  - Ghi/đọc bằng `WritableUtils.writeVInt` cho độ dài và delta-encoding (hoặc VInt trực tiếp) cho `indices`, giúp giảm dung lượng lưu trữ HDFS và dung lượng Shuffle.
- **`ClusterPartialSumWritable`:**
  - Lưu `long count` (số tài liệu đã gộp) và `SparseVectorWritable sumVector` (tổng các vector).
- **Khởi tạo tâm cụm (`CentroidInitTool`):**
  - Đọc mẫu đại diện tối đa `10.000` vector từ `/duckmeans/vectors/` (dùng `seed = 2026`).
  - Hỗ trợ 2 thuật toán chọn qua cờ `--init`:
    - `random`: Chọn ngẫu nhiên `K` vector khác nhau.
    - `kmeans++`: Chọn tâm thứ nhất ngẫu nhiên; từ tâm thứ 2 đến `K`, tính khoảng cách Cosine gần nhất $D(x) = \min_{j} (1 - x \cdot c_j)$ tới các tâm đã chọn và lấy mẫu tâm tiếp theo theo phân phối xác suất tỷ lệ với $D(x)^2$.
  - Ghi tâm ban đầu ra `/duckmeans/runs/<runId>/centroids/iter_0/centroids.tsv` (mỗi dòng: `clusterId \t idx:val,idx:val,...`, sắp xếp theo `idx`).

#### Giai đoạn 4: Lõi MapReduce Iterative Spherical K-Means (`KMeansDriver`)
- **Nạp tâm cụm:** Ở mỗi vòng lặp `t`, file tâm cụm `iter_{t-1}/centroids.tsv` được phát tới tất cả các Mapper bằng **`job.addCacheFile(...)` (`DistributedCache`)**.
- **Pha Map (Hỗ trợ 3 chế độ qua `--mode` để chạy thực nghiệm đối chiếu):**
  - Với mỗi bản ghi `(docId, docVector)` từ `SequenceFileInputFormat`, tính tích vô hướng `sim = docVector · centroid[k]` với mọi `k ∈ [0, K-1]`, tìm `bestK` có `sim` lớn nhất (`bestDist = 1 - bestSim`).
  - Ghi nhận Custom Hadoop Counters: `KMeansCounters.DOCS_PROCESSED` (+1) và `KMeansCounters.SSE_SCALED` (cộng `(long) Math.round(bestDist * 1_000_000)` để tránh sai số số thực vì Hadoop Counter là kiểu `long`).
  - **Chế độ 1 — `basic` (No-Combiner):** Phát trực tiếp `(IntWritable(bestK), ClusterPartialSumWritable(1, docVector))` ngay trong `map()`. Không cấu hình `job.setCombinerClass(...)`.
  - **Chế độ 2 — `combiner` (Standard Combiner):** Phát bản ghi giống `basic`, nhưng cấu hình `job.setCombinerClass(KMeansCombiner.class)` để Hadoop tự gom nhóm từng phần sau khi spill bộ nhớ đệm.
  - **Chế độ 3 — `inmapper` (In-Mapper Combining — Mặc định tối ưu):** Khởi tạo `float[K][V]` (hoặc `Map<Integer, double[]>` chỉ có `K` mảng kích thước `V = 15.000`, với `K = 15` tổng bộ nhớ chỉ tốn `15 × 15.000 × 8 bytes ≈ 1,8 MB RAM`!) và `long[K] counts` trong `setup()`. Trong `map()`, cộng trực tiếp `docVector` vào bộ tích lũy `bestK` ngay trên RAM. Trong `cleanup()`, chuyển từng bộ tích lũy có `count > 0` thành `ClusterPartialSumWritable` (loại bỏ các chiều bằng 0) và phát ra **tối đa `K` cặp khóa-giá trị cho cả một InputSplit**.
- **Pha Reduce (`KMeansReducer`):**
  - Nhận toàn bộ `ClusterPartialSumWritable` có cùng `clusterId`, cộng dồn `totalCount` và tổng vector trên mảng `double[V]`, chia cho `totalCount` và **chuẩn hóa L2** thành tâm cụm mới.
  - Xuất `(clusterId, centroidVectorText)` vào `/duckmeans/runs/<runId>/centroids/iter_{t}/`.
  - Nếu một cụm bị rỗng (`totalCount == 0`, trường hợp biên), Driver phát hiện khi hợp nhất file kết quả `iter_{t}`, giữ nguyên tâm vòng trước và tăng cảnh báo `emptyClusters` trong log.
- **Điều kiện dừng & Ghi nhật ký hội tụ:**
  - Driver đọc tập tâm cũ `iter_{t-1}` và tập tâm mới `iter_{t}`, tính độ dịch chuyển cực đại:
    $$\Delta_{\max}^{(t)} = \max_{0 \le k < K} \big(1 - c_k^{(t)} \cdot c_k^{(t-1)}\big)$$
  - Dừng khi $\Delta_{\max}^{(t)} < \text{tol}$ (mặc định `1e-4`) hoặc `t >= maxIter` (mặc định `20`).
  - Sau mỗi vòng, Driver trích xuất trực tiếp các Hadoop Counters (`MAP_INPUT_RECORDS`, `MAP_OUTPUT_RECORDS`, `MAP_OUTPUT_BYTES`, `COMBINE_INPUT_RECORDS`, `COMBINE_OUTPUT_RECORDS`, `REDUCE_SHUFFLE_BYTES`, `KMeansCounters.SSE_SCALED`, `durationMs`) và lưu ra file `metrics_iter.json`.

#### Giai đoạn 5: Gán cụm cuối, Hậu kiểm `Tags.csv` & Đánh giá (`EvalPipeline`)
Chạy **hoàn toàn sau khi vòng lặp K-Means kết thúc** (bảo đảm Zero Tag Leakage):
1. **`Job 3 — ClusterAssignJob` (Map-only):** Gán nhãn cuối `(docId \t clusterId \t cosineSim)` cho từng câu hỏi.
2. **`Job 4 — TagJoinEvalJob` (Reduce-side Join MapReduce):**
   - Dùng `MultipleInputs` đọc song song kết quả gán cụm `(docId -> "C:" + clusterId)` và `/duckmeans/raw/tags.csv` `(docId -> "T:" + tag)`.
   - Reducer ghép theo `docId`, phát ra danh sách `(clusterId, tag)` cho các câu hỏi thuộc mẫu và tổng hợp đếm tần suất `(clusterId, tag) -> count`.
3. **`MetricsExporter` (Java):**
   - **Chỉ số nội bộ (không dùng Tag):**
     - `Cosine Inertia` (tổng $1 - x \cdot c_{a(x)}$ trên toàn bộ tập mẫu).
     - `Silhouette Score` (khoảng cách Cosine, tính trên mẫu phân tầng 5.000 điểm đại diện để hoàn tất trong vài giây).
     - `Davies-Bouldin Index` (tính từ bán kính nội cụm và khoảng cách giữa các tâm cụm).
   - **Chỉ số hậu kiểm ngoài (đối chiếu `Tags.csv`):**
     - Tự động xác định **Top-12 thẻ ngôn ngữ/công nghệ phổ biến nhất** trong mẫu đã lọc (ví dụ `javascript`, `java`, `c#`, `php`, `android`, `python`, `jquery`, `html`, `c++`, `ios`, `css`, `mysql` — được ghi nhận minh bạch từ dữ liệu thật).
     - Lọc tập con **Single-label Proxy** gồm các câu hỏi chứa **đúng 1 thẻ** thuộc Top-12 để tính chuẩn xác: **Purity**, **NMI**, **ARI**, **V-Measure** và bảng phân bố chéo **Cluster × Top-12 Tags** (vẽ Heatmap).
   - **Hồ sơ diễn giải cụm:** Với mỗi cụm `k ∈ [0, K-1]`, xuất: số lượng câu hỏi, tỷ lệ %, Top-15 từ khóa có trọng số TF-IDF cao nhất ở tâm cụm, Top-10 Tags hậu kiểm từ `Tags.csv`, và Top-5 câu hỏi có độ tương đồng Cosine gần tâm cụm nhất (`Id`, `Title`, `Score`, `CreationDate`, `CosineSim`, danh sách `Tags` thật để đối chiếu).
   - Xuất toàn bộ gói kết quả ra thư mục chia sẻ `output/web-data/` (`summary.json`, `clusters.json`, `benchmarks.json`, `k_sweep.json`, `heatmap.json`, kèm `vocab.tsv` và `centroids_final.tsv` cho Live Predictor).

#### Giai đoạn 6: Web Demo Java (`web-demo` — Javalin 4.6.8)
- **Backend (`WebDemoApp.java`, ~120 dòng):**
  - `GET /api/overview`: Thông tin cấu hình chạy (`50k`, `2013–2016`, `seed=2026`, `K*`), các chỉ số KPI tổng hợp.
  - `GET /api/k-sweep`: Dữ liệu khảo sát `K = 8, 10, 12, 15` (Inertia, Silhouette, Davies-Bouldin, Purity, NMI).
  - `GET /api/clusters`: Hồ sơ đầy đủ của `K*` cụm (từ khóa, top tags, kích thước, câu hỏi tiêu biểu) và dữ liệu ma trận Heatmap.
  - `GET /api/benchmarks`: Dữ liệu thực nghiệm thật từ Hadoop Counters cho 3 chế độ Shuffle (`basic`, `combiner`, `inmapper`) và đường cong hội tụ `Random Init` vs `K-Means++`.
  - `POST /api/predict`: Nhận JSON `{ "title": "...", "body": "..." }`, gọi lại `TextPreprocessor` + `vocab.tsv` + `centroids_final.tsv` tính vector TF-IDF L2 và trả về: cụm dự đoán, Top-3 cụm gần nhất kèm độ tương đồng Cosine, danh sách từ khóa khớp từ điển có trọng số cao nhất, và 3 câu hỏi tiêu biểu gần nhất trong cụm đó.
- **Frontend (`public/index.html`, `app.js`, `style.css` + Chart.js):**
  - 4 tab trực quan: **Tổng quan & Khảo sát K**, **Khám phá Cụm chủ đề**, **Thí nghiệm MapReduce & Khởi tạo**, **Dự đoán Trực tiếp (Live Predictor)**.
  - Tích hợp sẵn nút **"Tải ảnh PNG (300 DPI)"** trên mỗi biểu đồ Chart.js để người dùng lưu trực tiếp ảnh sắc nét chèn vào báo cáo Word mà không cần cài Python.
  - Tab **Live Predictor** có sẵn 5 nút ví dụ nhanh (Java/Spring, Python/Pandas, JavaScript/DOM, SQL/Join, C++/Pointer) để bấm thử mượt mà khi trình chiếu bảo vệ.

---

## 5. Kế hoạch Thực nghiệm 2 Nhịp trên Tập Dữ liệu Thật 50k (Cho Chương 4 Báo cáo)

Toàn bộ thực nghiệm chạy thực tế trên cụm Hadoop Docker với cùng tập mẫu chuẩn **50.000 câu hỏi (`2013–2016`, `seed = 2026`, `Score >= 1`)** trích từ `data/raw/Questions.csv`, tổ chức theo **quy trình 2 nhịp có điểm dừng kiểm tra của người dùng (Human Checkpoint)**:

### Nhịp 1 (`scripts/run_phase1_ksweep.ps1`) — Chuẩn bị dữ liệu & Khảo sát `K`
1. Chạy `PrepareDataTool` lọc & lấy mẫu phân tầng 50.000 câu hỏi (`12.500` câu/năm) + lọc `tags.csv` tương ứng, đưa lên `/duckmeans/raw/`.
2. Chạy chuỗi MapReduce TF-IDF (`CleanAndDfJob` → `TfIdfVectorizeJob`) sinh `vocab.tsv` (Top 15k) và `SequenceFile` vector chuẩn hóa L2.
3. **Thí nghiệm 1 — Khảo sát số cụm `K`:** Chạy chế độ tối ưu (`inmapper` + `kmeans++`) lần lượt với **`K ∈ {8, 10, 12, 15}`**, kèm bước hậu kiểm `TagJoinEvalJob` + `MetricsExporter`.
4. Xuất báo cáo tóm tắt `output/phase1_ksweep/ksweep_summary.md` và `ksweep_candidates.json` (gồm bảng Inertia, Silhouette, Davies-Bouldin, Purity, NMI, V-Measure và Top từ khóa + Top Tags của từng cụm cho từng giá trị `K`).

> **Điểm dừng kiểm tra (Human Checkpoint giữa Nhịp 1 và Nhịp 2):**  
> Người dùng xem kết quả Nhịp 1 để cùng chốt số cụm tối ưu **`K*`** và điền tên chủ đề tiếng Việt chuẩn xác cho `K*` cụm vào tệp `output/cluster_labels.json` (ví dụ: Cụm 0 → *"Phát triển Web Frontend (JavaScript/HTML/CSS)"*, Cụm 1 → *"Lập trình Java & Hệ sinh thái Android"*...).

### Nhịp 2 (`scripts/run_phase2_benchmarks.ps1 -K <K*>`) — Thực nghiệm Đối chiếu, Xuất Web Demo & Báo cáo
1. **Thí nghiệm 2 — Tối ưu Shuffle trong MapReduce (Điểm nhấn Big Data):** Tại `K*`, chạy 3 lần với cùng tập tâm khởi tạo (`kmeans++`, cùng `seed = 2026`) theo 3 chế độ `basic` (No-Combiner), `combiner` (Standard Combiner), và `inmapper` (In-Mapper Combining). So sánh trực tiếp từ **Hadoop Counters**:
   - `Map output records` (kỳ vọng `inmapper` giảm từ ~50.000 xuống còn ~`K* × số splits`).
   - `Reduce shuffle bytes` (kỳ vọng giảm mạnh).
   - Tổng thời gian chạy & xác nhận sai khác tâm cụm cuối ≈ 0 (chứng minh tối ưu không làm sai lệch toán học).
2. **Thí nghiệm 3 — So sánh khởi tạo tâm cụm:** Tại `K*` (chế độ `inmapper`), so sánh `random` vs `kmeans++` trên đồ thị SSE theo từng vòng lặp, số vòng tới khi hội tụ, Inertia cuối và Purity/NMI.
3. **Thí nghiệm 4 — Diễn giải định tính & Hậu kiểm `Tags.csv`:** Áp nhãn chủ đề tiếng Việt từ `output/cluster_labels.json` vào hồ sơ `K*` cụm (từ khóa TF-IDF, Top Tags, 5 câu hỏi đại diện), phân tích Heatmap Cluster × Tags và bàn luận trường hợp câu hỏi đa nhãn (ví dụ `python + django + postgresql`).
4. Xuất gói JSON hoàn chỉnh vào `output/web-data/` (phục vụ **Web Demo Javalin**), xuất bộ biểu đồ PNG 300 DPI vào `output/charts/` (Elbow+Silhouette, Kích thước cụm, Heatmap Cluster×Tags, So sánh Shuffle Counters, Đường cong hội tụ Random vs K-Means++), và biên dịch tệp Word báo cáo hoàn chỉnh `docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx`.

---

## 6. Cấu trúc Dự án, Khung Báo cáo & Kịch bản Demo

### 6.1. Cấu trúc thư mục dự án (`d:\bigdata\`)
```text
d:\bigdata\
├── pom.xml                           # Parent POM (Java 8, quản lý 2 module)
├── mr-kmeans/                        # Module 1: Hadoop MapReduce Java thuần
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/duckmeans/
│       │   ├── prep/                 # PrepareDataTool (Commons CSV + Stratified Sampling)
│       │   ├── text/                 # TextPreprocessor (HTML/code/thuật ngữ/N-gram)
│       │   ├── model/                # SparseVectorWritable, ClusterPartialSumWritable
│       │   ├── tfidf/                # CleanAndDfJob, TfIdfVectorizeJob
│       │   ├── kmeans/               # CentroidInitTool, KMeansDriver, Mappers (3 mode),
│       │   │                         # KMeansCombiner, KMeansReducer, KMeansCounters
│       │   ├── eval/                 # ClusterAssignJob, TagJoinEvalJob, MetricsExporter
│   │       └── report/               # ChartExporter (JFreeChart 300 DPI) & DocxReportGenerator (Apache POI)
│       └── test/java/com/duckmeans/  # Unit tests (preprocessor, writable, cosine, kmeans++)
├── web-demo/                         # Module 2: Javalin 4.6.8 Web Demo
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/duckmeans/web/   # WebDemoApp, PredictorService
│       └── resources/public/         # index.html, style.css, app.js
├── docker/
│   ├── docker-compose.yml            # 4 Hadoop containers + web-demo + maven builder
│   └── hadoop-config/                # core-site.xml, hdfs-site.xml, yarn-site.xml, mapred-site.xml
├── data/
│   ├── smoke/                        # Bộ mini ~400 câu tổng hợp cho unit/smoke test
│   └── raw/                          # (gitignored) Đã có sẵn Questions.csv (1,92 GB) & Tags.csv (65,5 MB)
├── output/                           # Kết quả phase1_ksweep/, cluster_labels.json, web-data/, charts/, screenshots/
├── scripts/                          # build.ps1, run_phase1_ksweep.ps1, run_phase2_benchmarks.ps1, run_live_demo.ps1
└── docs/
    ├── MO_TA_BAI_TOAN_4_THANH_VIEN.md
    ├── Big data.docx                 # Chỉ dùng tham chiếu định dạng trang/font/bố cục
    ├── superpowers/specs/            # Tài liệu thiết kế này
    └── report/                       # Bao_cao_BigData_MapReduce_KMeans_Java.docx (thành phẩm Mức 3)
```

### 6.2. Báo cáo học thuật hoàn chỉnh 5 chương — Định dạng `.docx` (Thành phẩm Mức 3)
- **Tệp bàn giao:** `docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx`.
- **Nguyên tắc trình bày & liêm chính:**
  - Khớp chuẩn trình bày học thuật của `docs/Big data.docx` (bìa, mục lục, danh mục hình/bảng, font Times New Roman, đánh số chương/mục/hình/bảng chuẩn, Tài liệu tham khảo & Phụ lục).
  - **100% văn phong & nội dung viết mới hoàn toàn** cho kiến trúc **Hadoop MapReduce thuần Java + `In-Mapper Combining` + `SequenceFile` + Spherical `K-Means++` + Javalin Web Demo** — tuyệt đối không sao chép nội dung Spark MLlib từ `docs/Big data.docx`.
  - Trích dẫn đầy đủ nguồn dữ liệu *Stack Overflow / Kaggle StackSample* và giấy phép **CC BY-SA 3.0**.
  - Mọi bảng số liệu và biểu đồ (300 DPI) nạp trực tiếp từ kết quả chạy thật 50k (`output/web-data/` và `output/charts/`), kèm các ảnh chụp thật của NameNode UI (`:9870`), YARN ResourceManager UI (`:8088`), log Hadoop Counters và giao diện Web Demo (`:8080`) lưu tại `output/screenshots/`.
- **Cấu trúc 5 chương:**
  - **Chương 1 — Tổng quan đề tài:** Bối cảnh phân loại chủ đề trên Stack Overflow, hạn chế của gắn thẻ thủ công, mục tiêu & phạm vi bài toán (`2013–2016`, `50k`), điểm khác biệt của hướng Hadoop MapReduce thuần Java + `In-Mapper Combining` + `K-Means++`, bố cục báo cáo.
  - **Chương 2 — Cơ sở lý thuyết và Công nghệ:** Kiến trúc HDFS/YARN/MapReduce, kỹ thuật tối ưu Shuffle (`Combiner` vs `In-Mapper Combining`), Custom `Writable`, `SequenceFile` & `DistributedCache`, biểu diễn văn bản TF-IDF Unigram+Bigram, thuật toán Spherical K-Means & K-Means++, các độ đo đánh giá (Inertia, Silhouette, Davies-Bouldin, Purity, NMI, ARI, V-Measure).
  - **Chương 3 — Khảo sát dữ liệu và Thiết kế hệ thống:** Thống kê bộ StackSample & trích dẫn giấy phép **CC BY-SA 3.0**, các thách thức kỹ thuật (encoding `ISO-8859-1`, Multi-line CSV, HTML/code, `c++/c#/.net`, đa nhãn), chiến lược Stratified Sampling `2013–2016` (`seed=2026`), thiết kế chi tiết `SparseVectorWritable`, chuỗi 4 MapReduce Jobs và kiến trúc Web Demo Javalin.
  - **Chương 4 — Cài đặt thực nghiệm, Kết quả và Đánh giá:** Cấu hình môi trường Docker 4 container Pseudo-Distributed (giải thích trung thực giới hạn 1 máy), minh chứng ảnh chụp NameNode `:9870`, ResourceManager `:8088`, log Hadoop Counters; trình bày trọn bộ 4 thí nghiệm đối chiếu 50k kèm bảng số liệu & biểu đồ PNG 300 DPI; bảng hồ sơ diễn giải `K*` cụm (với tên chủ đề tiếng Việt người dùng đã duyệt) & kiểm chứng Zero Tag Leakage; minh họa giao diện Web Demo Javalin.
  - **Chương 5 — Kết luận và Hướng phát triển:** Tổng kết kết quả đạt được, đánh giá ưu/nhược điểm (bản chất phân cụm cứng với câu hỏi đa nhãn, giới hạn phần cứng 1 máy), hướng phát triển (cụm vật lý nhiều node, Soft Clustering/LDA, kết hợp embedding ngữ nghĩa).
  - **Tài liệu tham khảo & Phụ lục:** Trích dẫn chuẩn các nguồn nền tảng và hướng dẫn tái lập chạy thực nghiệm / kịch bản demo.

### 6.3. Kịch bản Demo bảo vệ (~7 phút)
1. **Phút 1–2 (Kiến trúc & HDFS):** Mở Docker Desktop / terminal, mở NameNode UI (`localhost:9870`) chỉ thư mục `/duckmeans/raw/`, `/duckmeans/vectors/`, `/duckmeans/runs/`.
2. **Phút 2–4 (Live Run MapReduce Java trên YARN):** Chạy 1 lệnh `.\scripts\run_live_demo.ps1` (tập 5.000 câu, chế độ `inmapper`) và mở YARN UI (`localhost:8088`) cho giảng viên xem Job MapReduce Java thật đang chạy qua từng vòng lặp và in Counters.
3. **Phút 4–6 (Kết quả thực nghiệm 50k trên Web Demo):** Mở `http://localhost:8080`, trình bày nhanh tab Khảo sát `K`, tab Khám phá Cụm (từ khóa + Tags hậu kiểm + câu hỏi tiêu biểu + Heatmap), và tab Benchmark chứng minh `In-Mapper Combining` giảm mạnh `Reduce shuffle bytes`.
4. **Phút 6–7 (Tương tác Live Predictor):** Chuyển sang tab Dự đoán trực tiếp, nhập một câu hỏi lập trình (hoặc mời giảng viên đọc 1 câu hỏi bất kỳ) để hệ thống phân cụm ngay lập tức.

---

## 7. Phần để lại cho giai đoạn Lập kế hoạch & Cài đặt (Left to the Builder)
- Chi tiết danh sách stop words đầy đủ và các quy tắc regex cụ thể trong `TextPreprocessor`.
- Bố cục chi tiết CSS, màu sắc biểu đồ và cấu trúc DOM của giao diện Web Demo.
- Tinh chỉnh chi tiết các tham số phụ của `yarn-site.xml` / `mapred-site.xml` nếu cần tối ưu thêm khi chạy trên máy thật.
- Chi tiết kịch bản unit test và integration test cho từng module.
- Khởi tạo Git repository độc lập (`.gitignore` bỏ qua `data/raw/`, `target/`, `output/` nặng) theo quy tắc liêm chính học thuật mục 5.1.
