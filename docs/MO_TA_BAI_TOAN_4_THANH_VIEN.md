# MÔ TẢ BÀI TOÁN ĐỒ ÁN BIG DATA (ÁP DỤNG CHO 4 THÀNH VIÊN TV2 – TV5)

**Tên đề tài đã đăng ký:** ***Áp dụng mô hình MapReduce vào thuật toán K-means để phân cụm chủ đề các câu hỏi lập trình***  
**Tình hình hiện tại:** Theo yêu cầu mới của giảng viên, 5 thành viên giữ chung tên đề tài đã đăng ký nhưng **mỗi thành viên tự nghĩ hướng tiếp cận riêng, tự xây dựng mã nguồn (project) độc lập và tự viết báo cáo riêng**.  
**Mục đích tài liệu:** Cung cấp bản đặc tả bài toán bám sát tên đề tài, thông số dữ liệu thực tế, tiêu chuẩn nghiệm thu và phạm vi của TV1 để 4 thành viên còn lại (TV2, TV3, TV4, TV5) làm căn cứ **tự đề xuất và triển khai hướng làm riêng không trùng lặp**.

---

## 1. Mô tả bài toán (Problem Statement)

### 1.1. Bối cảnh và phát biểu bài toán
Trên các diễn đàn hỏi-đáp lập trình quy mô lớn như Stack Overflow, hàng triệu câu hỏi kỹ thuật thuộc nhiều ngôn ngữ, thư viện và công nghệ khác nhau được tạo ra liên tục. Việc phân loại thủ công hoặc chỉ dựa vào thẻ (`Tag`) do người dùng tự gắn thường thiếu đồng nhất (gắn thiếu thẻ, gắn nhiều thẻ chồng chéo, hoặc đặt sai thẻ).

**Hai trụ cột bắt buộc của tên đề tài:**
1. **Phân cụm chủ đề các câu hỏi lập trình (Unsupervised Learning với K-Means):** Tự động gom nhóm các câu hỏi lập trình trong bộ dữ liệu **StackSample** thành `K` cụm chủ đề kỹ thuật có ý nghĩa (ví dụ: Web/JavaScript, Python/Data, Java/Android, SQL/Cơ sở dữ liệu, C/C++/Hệ thống, DevOps...) dựa hoàn toàn trên **nội dung văn bản của câu hỏi**.
2. **Áp dụng mô hình MapReduce vào thuật toán K-Means:** Cài đặt và vận hành quy trình xử lý dữ liệu và/hoặc các vòng lặp của thuật toán K-Means theo mô hình tính toán phân tán **MapReduce (`Map → Shuffle/Combine → Reduce`)** trên hệ sinh thái Apache Hadoop (`HDFS + YARN`).

### 1.2. Cơ chế bài toán MapReduce cho thuật toán K-Means (mức khái niệm)
Trong bài toán phân cụm văn bản quy mô lớn, thuật toán K-Means lặp được ánh xạ vào mô hình MapReduce qua 4 pha cơ bản:
- **Pha Map (Gán cụm):** Mỗi Mapper nạp danh sách `K` tâm cụm hiện tại, đọc từng vector câu hỏi từ khối dữ liệu phân tán trên HDFS, tính khoảng cách (Euclid hoặc Cosine) tới `K` tâm cụm, tìm tâm cụm gần nhất `cluster_id` và phát ra cặp `(cluster_id, thông_tin_điểm)`.
- **Pha Combine / Shuffle (Gom cục bộ & truyền mạng):** Gom nhóm toàn bộ các điểm (hoặc tổng vector và số lượng điểm cục bộ nếu dùng Combiner) theo cùng khóa `cluster_id`.
- **Pha Reduce (Cập nhật tâm cụm):** Mỗi Reducer nhận các bản ghi của một `cluster_id`, cộng dồn tổng tọa độ và tổng số câu hỏi để tính ra tâm cụm mới cho vòng lặp kế tiếp.
- **Điều kiện lặp & hội tụ:** Lặp lại chu trình Map–Reduce cho đến khi các tâm cụm hội tụ (độ dịch chuyển nhỏ hơn ngưỡng `tol`) hoặc đạt số vòng lặp tối đa `max_iter`, sau đó gán nhãn cụm cuối cùng cho từng câu hỏi.

> **Lưu ý bắt buộc để không lệch đề tài:** Cả 4 thành viên đều cần giữ đúng trục **MapReduce + K-Means** (không tự ý bỏ hẳn MapReduce hoặc thay hoàn toàn K-Means bằng một thuật toán khác, trừ khi trao đổi và được giảng viên đồng ý trực tiếp).

### 1.3. Yêu cầu đầu vào, đầu ra & nguyên tắc không rò rỉ nhãn
- **Đầu vào bắt buộc:**
  - `Questions.csv`: Chứa mã định danh (`Id`), siêu dữ liệu (`OwnerUserId`, `CreationDate`, `ClosedDate`, `Score`) và nội dung văn bản (`Title`, `Body`).
  - `Tags.csv`: Chứa quan hệ nhiều–nhiều `(Id, Tag)` dùng riêng cho bước **hậu kiểm và diễn giải cụm**.
  - *(Tùy chọn)* `Answers.csv`: Chỉ dùng nếu thành viên muốn mở rộng thống kê hoặc phân tích bổ sung ở khâu hậu kiểm; không đưa vào đặc trưng phân cụm câu hỏi.
- **Đầu ra kỳ vọng:**
  1. Dữ liệu đã làm sạch, biểu diễn vector đặc trưng, tâm cụm qua các vòng lặp và bảng gán cụm được lưu trữ trên **HDFS**.
  2. Quy trình **MapReduce K-Means** chạy thực tế trên **YARN**, ghi nhận nhật ký hội tụ qua các vòng lặp.
  3. Hồ sơ diễn giải từng cụm: từ khóa đặc trưng, phân bố thẻ (`Tag`) đối chiếu từ `Tags.csv`, câu hỏi tiêu biểu đại diện và tên chủ đề diễn giải.
  4. Bộ chỉ số đánh giá định lượng (nội bộ và hậu kiểm) kèm biểu đồ trực quan hóa và thí nghiệm đối chiếu.
  5. Hệ thống demo chạy ổn định, tái lập được trên máy cá nhân và báo cáo đồ án hoàn chỉnh.
- **Nguyên tắc học thuật bắt buộc — Không rò rỉ nhãn (Zero Tag Leakage):** Tuyệt đối **không** đưa cột `Tag` từ `Tags.csv` vào đặc trưng văn bản đầu vào của K-Means. `Tags.csv` chỉ được dùng **sau khi phân cụm xong** để diễn giải ngữ nghĩa và đánh giá tham chiếu.

---

## 2. Đặc tả bộ dữ liệu StackSample

### 2.1. Nguồn gốc và điều kiện bản quyền
- **Nguồn:** Bộ dữ liệu **StackSample: 10% of Stack Overflow Q&A** trên Kaggle (`stackoverflow/stacksample`).
- **Quy tắc lấy mẫu của bộ dữ liệu gốc:** Trích xuất 10% các câu hỏi chưa bị xóa trên Stack Overflow có `Id` là bội số của 10, kèm toàn bộ câu trả lời và thẻ tương ứng.
- **Mốc thời gian:** Từ khoảng **tháng 8/2008 đến tháng 10/2016** (trích xuất từ bản dump ngày 13/10/2016).
- **Giấy phép sử dụng:** **CC BY-SA 3.0** (*Creative Commons Attribution-ShareAlike 3.0 Unported*). Mọi báo cáo và mã nguồn cá nhân đều bắt buộc ghi rõ nguồn dữ liệu (*Stack Overflow / Kaggle StackSample*) và trích dẫn giấy phép CC BY-SA 3.0.

### 2.2. Cấu trúc và kích thước thực tế các tệp dữ liệu
| Tệp | Số dòng xấp xỉ | Dung lượng thực tế | Các cột dữ liệu | Trạng thái & Vai trò |
| :--- | :---: | :---: | :--- | :--- |
| **`Questions.csv`** | ~1.264.216 câu hỏi | **`1.923.682.009` bytes** (~1,92 GB / 1,79 GiB) | `Id`, `OwnerUserId`, `CreationDate`, `ClosedDate`, `Score`, `Title`, `Body` | Đã có sẵn trong `data/raw/`. Nguồn dữ liệu văn bản chính. |
| **`Tags.csv`** | ~3.750.994 dòng | **`65.475.836` bytes** (~65,5 MB / 62,4 MiB) | `Id`, `Tag` | Đã có sẵn trong `data/raw/`. Dùng cho hậu kiểm & diễn giải cụm. |
| **`Answers.csv`** | ~2.014.516 dòng | ~1,61 GB (trên Kaggle) | `Id`, `OwnerUserId`, `CreationDate`, `ParentId`, `Score`, `Body` | Chưa tải sẵn trong `data/raw/`. Chỉ tải thêm nếu tự mở rộng phân tích phụ. |

### 2.3. Các đặc thù và thách thức kỹ thuật của dữ liệu
1. **Lỗi mã hóa ký tự (Encoding):** `Questions.csv` (và `Answers.csv`) thường gây lỗi `UnicodeDecodeError` nếu đọc mặc định bằng `utf-8`; cần xử lý đúng mã hóa `latin1` (`ISO-8859-1`) hoặc cơ chế thay thế ký tự lỗi.
2. **CSV nhiều dòng (Multi-line CSV):** Cột `Body` chứa nhiều ký tự xuống dòng `\n` nằm hợp lệ bên trong chuỗi CSV đóng ngoặc kép `"..."`. Vì vậy, **không thể dùng `wc -l Questions.csv`** để đếm số câu hỏi, và cần chuẩn hóa về định dạng 1 dòng/bản ghi trước khi đưa vào các bộ đọc theo dòng của Hadoop MapReduce.
3. **Thẻ HTML, khối mã nguồn và URL:** `Body` chứa đầy đủ thẻ HTML (`<p>`, `<pre><code>`, `<a>`, ...), HTML entities (`&lt;`, `&amp;`, ...) và các đoạn code/log lỗi dài dễ gây nhiễu chủ đề nếu không tiền xử lý hợp lý.
4. **Thuật ngữ lập trình chứa ký tự đặc biệt:** Các từ khóa quan trọng như `c++`, `c#`, `.net`, `asp.net`, `node.js`, `f#`, `objective-c` dễ bị xóa dấu câu và gộp nhầm (ví dụ `c++` và `c#` cùng thành `c`) nếu tách từ thiếu quy tắc chuẩn hóa.
5. **Câu hỏi đã đóng & nhiễu chất lượng:** Bộ dữ liệu có các câu hỏi đã đóng (`ClosedDate != 'NA'`), câu hỏi điểm âm/chất lượng thấp, hoặc câu hỏi sau khi lọc nhiễu còn quá ít từ có nghĩa.
6. **Bản chất đa nhãn (Multi-label):** Một câu hỏi thực tế thường gắn từ 1 đến 5 thẻ thuộc nhiều khía cạnh cùng lúc (ví dụ `python` + `django` + `postgresql`), gây thách thức khi đối chiếu với phân cụm cứng K-Means.

---

## 3. Yêu cầu chung & Tiêu chuẩn nghiệm thu đồ án cá nhân

1. **Vận hành thực tế mô hình MapReduce + K-Means trên Hadoop/HDFS:**
   - Phải có lưu trữ dữ liệu trên **HDFS** và chạy thực tế trên **YARN**, kèm minh chứng ảnh chụp Web UI (NameNode UI `9870`, ResourceManager UI `8088`, log vòng lặp/Counters).
2. **Tính tái lập và minh bạch phạm vi dữ liệu:**
   - Nêu rõ **tiêu chí lọc, chiến lược lấy mẫu, kích thước mẫu và giá trị `seed` cố định** phù hợp với cấu hình máy cá nhân (8–16 GB RAM).
   - Nếu chạy chế độ cụm 1 máy (Pseudo-Distributed / Docker Compose), cần giải thích trung thực trong báo cáo rằng mục đích là kiểm chứng tính đúng đắn của kiến trúc MapReduce phân tán, không đánh đồng với tốc độ cụm vật lý nhiều máy.
3. **Đánh giá khoa học & có thí nghiệm đối chiếu:**
   - Kết hợp **đánh giá định lượng** (độ đo hội tụ/chi phí, chỉ số nội bộ như Inertia/Silhouette, chỉ số đối chiếu ngoài với `Tags.csv` không rò rỉ nhãn) và **đánh giá định tính** (bảng hồ sơ cụm, từ khóa đặc trưng, câu hỏi tiêu biểu).
   - Thực hiện ít nhất **01 thí nghiệm so sánh / đối chiếu** (ví dụ: có `Combiner` vs không `Combiner`, so sánh cách khởi tạo tâm cụm, so sánh độ đo khoảng cách, so sánh khảo sát số cụm `K`, so sánh đặc trưng văn bản, hoặc so sánh giữa bản cài MapReduce với bản tham chiếu).
4. **Báo cáo học thuật & demo cá nhân:**
   - Báo cáo theo cấu trúc 5 chương chuẩn mực (Chương 1: Tổng quan; Chương 2: Cơ sở lý thuyết & công nghệ; Chương 3: Khảo sát dữ liệu & Thiết kế hệ thống; Chương 4: Cài đặt thực nghiệm & Đánh giá kết quả; Chương 5: Kết luận & Hướng phát triển) kèm Tài liệu tham khảo và Phụ lục.
   - Mọi số liệu, biểu đồ, ảnh chụp phải xuất phát trực tiếp từ lần chạy thực nghiệm của chính mình.

---

## 4. Phạm vi của TV1 (Nguyễn Thái Anh) để tránh trùng lặp

**TV1 (Nguyễn Thái Anh)** giữ lại hệ thống trong `stacksample-hadoop-spark` và đang bổ sung mô-đun **MapReduce K-Means** để khớp tuyệt đối với tên đề tài đã đăng ký. Để tránh trùng lặp, 4 thành viên còn lại cần nắm rõ phạm vi TV1 đã chốt:

| Hạng mục | Phạm vi của TV1 (Mốc đối chiếu để không lặp lại) |
| :--- | :--- |
| **Hạ tầng & Lưu trữ** | Docker 5 container: `HDFS 3.3.6 + YARN + Spark 3.5.3`, gốc `/stacksample/` (Parquet + TSV thưa cho MapReduce) |
| **Lấy mẫu dữ liệu** | Reservoir Sampling đều toàn giai đoạn 2008–2016, `ClosedDate == 'NA'`, `seed=42`, `50k/100k` |
| **Tiền xử lý & Đặc trưng** | `Title×2 + 150 từ đầu Body` (bỏ `<pre><code>`), TF-IDF Unigram + chuẩn hóa L2 |
| **MapReduce & K-Means** | Đang chốt bổ sung cài đặt **Hadoop Streaming Python (Iterative Spherical K-Means, Cosine, có Combiner)** và dùng `Spark MLlib KMeans` làm bản đối chứng |
| **Hậu kiểm `Tags.csv`** | Join `Tags.csv`, Top-10 Tags/cụm, tính Purity / NMI / ARI / V-measure trên 12 proxy tags đơn nhãn |
| **Trực quan hóa** | Bộ biểu đồ PNG 300 DPI (`matplotlib`/`seaborn`): Elbow+Silhouette, kích thước cụm, Heatmap, `TruncatedSVD` 2D & đồ thị hội tụ |

### Các khía cạnh mở để TV2 – TV5 tự suy nghĩ hướng khác biệt (trong khuôn khổ MapReduce + K-Means)
4 thành viên tự do lựa chọn và kết hợp sự khác biệt trên các khía cạnh sau sao cho không trùng với TV1 và không trùng lẫn nhau:
- **Nền tảng / ngôn ngữ cài đặt MapReduce:** Hadoop MapReduce thuần Java, Hadoop Streaming (Python/Shell), hoặc cài đặt thuật toán theo mô hình Map–Reduce trên Spark RDD (`map`/`reduceByKey`) nếu được giảng viên chấp nhận.
- **Biến thể K-Means, độ đo khoảng cách & khởi tạo tâm:** K-Means chuẩn (Euclid) vs Spherical K-Means (Cosine), khởi tạo ngẫu nhiên vs K-Means++ / Canopy / Bisecting K-Means / Mini-Batch.
- **Kỹ thuật tối ưu trong mô hình MapReduce:** So sánh dùng `Combiner` vs không `Combiner`, `In-Mapper Combining`, `DistributedCache`, tùy biến `Partitioner`, hoặc cấu trúc định dạng trung gian (`Text` vs `SequenceFile`).
- **Tiền xử lý & biểu diễn đặc trưng văn bản:** Unigram vs Bigram/N-gram, TF-IDF thưa vs TF-IDF + giảm chiều, trọng số `Title` vs `Title + Body`, chiến lược giữ/bỏ `<code>` inline.
- **Phạm vi lọc dữ liệu, đánh giá & trực quan hóa:** Lọc theo giai đoạn năm (ví dụ `2012–2016`), lọc theo ngưỡng `Score`, lấy mẫu phân tầng theo năm, `seed` riêng, các chỉ số bổ sung (`Calinski-Harabasz`, `Davies-Bouldin`), hoặc thiết kế dashboard/trực quan hóa riêng.

---

## 5. Nguyên tắc chống trùng lặp & Bảng đăng ký hướng tự đề xuất

### 5.1. 5 quy tắc liêm chính học thuật
1. **Repository Git độc lập:** Mỗi thành viên tự tạo một repository mới trên tài khoản cá nhân để lưu mã nguồn và lịch sử làm việc của riêng mình (TV1 sẽ chuyển repository chung cũ `DarkDragonF/PTDLL` sang chế độ Private để tránh nhầm lẫn lịch sử commit trước đây).
2. **Không sao chép mã nguồn & cấu hình:** Tự thiết kế cấu trúc thư mục, cấu hình Docker/Hadoop, tên thư mục HDFS, schema dữ liệu và tự viết lại toàn bộ mã nguồn theo thiết kế riêng.
3. **Dữ liệu mẫu & seed riêng:** Mỗi thành viên tự chạy khâu chuẩn bị dữ liệu với bộ lọc và hạt giống ngẫu nhiên (`seed`) riêng của mình.
4. **Minh chứng & báo cáo độc lập:** Tự chạy thực nghiệm trên máy cá nhân, tự chụp ảnh Web UI, tự xuất bảng số liệu/biểu đồ và tự biên soạn toàn bộ báo cáo Word.
5. **Đăng ký & rà soát chéo trước khi làm:** Sau khi tự suy nghĩ xong hướng tiếp cận MapReduce + K-Means của mình, 4 thành viên điền vào bảng dưới đây để cả nhóm kiểm tra không trùng lặp.

### 5.2. Bảng đăng ký hướng đề xuất cá nhân (TV2 – TV5 tự điền)

| STT | Thành viên | Cách cài đặt MapReduce cho K-Means | Biến thể K-Means & Đặc trưng văn bản | Phạm vi mẫu, Tối ưu & Điểm khác biệt chính |
| :---: | :--- | :--- | :--- | :--- |
| **TV1** | **Nguyễn Thái Anh** | Hadoop Streaming Python (`mapper/combiner/reducer`), đối chứng Spark MLlib | TF-IDF Unigram + L2, Spherical K-Means (Cosine) | Uniform `2008–2016` (`seed=42`), so sánh `MR vs Spark` & `Combiner` *(Đang chốt)* |
| **TV2** | **Nguyễn Văn Hiếu** | *(Tự đề xuất)* | *(Tự đề xuất)* | *(Tự đề xuất)* |
| **TV3** | **Nguyễn Thế Nguyên** | *(Tự đề xuất)* | *(Tự đề xuất)* | *(Tự đề xuất)* |
| **TV4** | **Nguyễn Quang Đức** | *(Tự đề xuất)* | *(Tự đề xuất)* | *(Tự đề xuất)* |
| **TV5** | **Nguyễn Tài Tân** | *(Tự đề xuất)* | *(Tự đề xuất)* | *(Tự đề xuất)* |

---

## 6. Tài liệu tham khảo nền tảng

1. **Kaggle – StackSample (10% of Stack Overflow Q&A):** <https://www.kaggle.com/datasets/stackoverflow/stacksample>
2. **Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0):** <https://creativecommons.org/licenses/by-sa/3.0/>
3. **Dean, J., & Ghemawat, S. (2004/2008).** *MapReduce: Simplified Data Processing on Large Clusters*. OSDI '04 / Communications of the ACM.
4. **Apache Hadoop Documentation (HDFS, YARN, MapReduce & Hadoop Streaming):** <https://hadoop.apache.org/docs/stable/>
5. **Manning, C. D., Raghavan, P., & Schütze, H. (2008).** *Introduction to Information Retrieval* (Chương 6: TF-IDF & Cosine; Chương 16: Flat Clustering / K-Means). Cambridge University Press — <https://nlp.stanford.edu/IR-book/>
