# Java MapReduce Spherical K-Means++ Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a pure-Java Hadoop MapReduce + Spherical K-Means++ topic clustering system for StackSample Q&A (`Questions.csv`, `Tags.csv`), a Javalin 4.6.8 Web Demo with live topic prediction, full 50k two-phase experiments on Docker Hadoop 3.3.6, and a 5-chapter `.docx` academic report matching `docs/Big data.docx` formatting.

**Architecture:** Two-module Maven project (`mr-kmeans` and `web-demo`) compiled with Java 8 inside Docker (`maven:3.9-eclipse-temurin-8`) to match `apache/hadoop:3.3.6`. Data preparation normalizes `ISO-8859-1` multi-line CSV into 1-line TSV on HDFS (`/duckmeans/`), followed by MapReduce TF-IDF (`SequenceFile<IntWritable, SparseVectorWritable>`), iterative Spherical K-Means++ with 3 shuffle modes (`basic`, `combiner`, `inmapper`), Reduce-side `Tags.csv` post-hoc evaluation, JFreeChart/Apache POI `.docx` report generation, and a Javalin Web Demo reusing `TextPreprocessor`.

**Tech Stack:** Java 8, Apache Hadoop 3.3.6 (HDFS + YARN + MapReduce), Apache Commons CSV 1.10.0, Gson 2.10.1, Javalin 4.6.8, Chart.js 4, JFreeChart 1.5.4, Apache POI 5.2.5, JUnit 5.10.2, Docker Compose.

**Spec:** [2026-12-19-java-mapreduce-kmeans-design.md](file:///d:/bigdata/docs/superpowers/specs/2026-12-19-java-mapreduce-kmeans-design.md)

## Global Constraints

- **Java & Hadoop version:** Java 8 (`<maven.compiler.source>1.8</maven.compiler.source>`, `<target>1.8</target>`) and `hadoop-client` `3.3.6`; built via Docker `maven:3.9-eclipse-temurin-8` (no local Windows JDK/Maven required).
- **Zero Tag Leakage:** `Tags.csv` MUST NEVER enter preprocessing, vocabulary building, TF-IDF vectorization, centroid initialization, or K-Means iterations; it is joined only in post-clustering evaluation (`Task 6`).
- **Sampling & Reproducibility:** Filter `ClosedDate == "NA"` (or empty), `CreationDate` year in `[2013, 2016]`, `Score >= 1`; Stratified Reservoir Sampling across the 4 years with `seed = 2026` (`50,000` standard = `12,500/year`; `5,000` live-demo = `1,250/year`).
- **HDFS Namespace & Memory Budget:** All HDFS paths live under `/duckmeans/`; NodeManager resource limit `4096 MB / 4 vCPU` (`mapreduce.map.memory.mb=1024`, `mapreduce.reduce.memory.mb=1024`, `-Xmx768m`) for 16 GB Windows host stability.
- **Academic Integrity & Attribution:** Independent Git repo (`data/raw/`, `target/`, `output/` ignored), 100% original code/prose (never copy Spark MLlib prose from `docs/Big data.docx`), cite StackSample and `CC BY-SA 3.0`.
- **Two-Phase Real Execution:** Pause after `Phase 1 (K ∈ {8, 10, 12, 15})` for user review to confirm `K*` and Vietnamese cluster labels in `output/cluster_labels.json` before running Phase 2 benchmarks and final `.docx` report generation.

## Review Focus

1. **Multi-line `Body` & `ISO-8859-1` encoding:** `Questions.csv` contains embedded `\n`, `\r`, `\t` inside quoted CSV fields and non-UTF8 Latin-1 bytes; `PrepareDataTool` must preserve record boundaries and sanitize whitespace into 1-line TSV (pinned in Task 2).
2. **Programming tokens & HTML/code noise:** Terms like `c++`, `c#`, `.net`, `asp.net`, `node.js`, `f#`, `objective-c` and inline `<code>` (<=40 chars) must survive while `<pre><code>` blocks and URLs are stripped (pinned in Task 3).
3. **Empty/zero-norm documents & live predictor inputs:** Documents dropping below 5 tokens or matching 0 vocab terms must be skipped in TF-IDF (no `NaN` vectors) and return a clear `no_match` / fallback response in `/api/predict` (pinned in Tasks 3, 4, 7).
4. **Empty cluster edge case during MapReduce K-Means:** When a cluster receives `0` assigned documents in an iteration, `KMeansDriver` must retain the previous iteration's centroid and log a warning instead of producing a zero-vector or dropping a cluster ID (pinned in Task 5).
5. **Single-label proxy & unmapped questions in post-hoc evaluation:** Questions with 0 tags or multiple Top-12 tags must be counted accurately in cluster Top-Tags while excluded cleanly from single-label Purity/NMI/ARI/V-Measure without crashing (pinned in Task 6).

---

### Task 1: Project Scaffolding, Multi-Module Maven & Docker Hadoop 3.3.6 Stack

**Files:**
- Create: `.gitignore`
- Create: `pom.xml`, `mr-kmeans/pom.xml`, `web-demo/pom.xml`
- Create: `docker/docker-compose.yml`
- Create: `docker/hadoop-config/core-site.xml`, `hdfs-site.xml`, `yarn-site.xml`, `mapred-site.xml`
- Create: `scripts/build.ps1`
- Create: `data/smoke/Questions.csv`, `data/smoke/Tags.csv` (synthetic ~400-row StackSample-schema fixture covering years 2013–2016, 4–6 programming topics, multi-line bodies, Latin-1 chars, closed/low-score rows)
- Test: `mr-kmeans/src/test/java/com/duckmeans/SanityTest.java`

**Interfaces:**
- Produces: Parent Maven build producing shaded `mr-kmeans/target/mr-kmeans-1.0.0.jar` and `web-demo/target/web-demo-1.0.0.jar`; runnable Docker Compose services (`namenode`, `datanode`, `resourcemanager`, `nodemanager`, `web-demo`, profile `build` `builder`).

- [ ] **Step 1: Initialize Git repository and create `.gitignore`**

Ignore `data/raw/*.csv`, `**/target/`, `output/`, `.idea/`, `*.iml`, `.DS_Store`, while keeping `data/smoke/`, `docs/`, and `scripts/`.

- [ ] **Step 2: Create parent `pom.xml`, `mr-kmeans/pom.xml`, and `web-demo/pom.xml`**

Configure Java 8, JUnit 5 (`5.10.2`), `hadoop-client` (`3.3.6`, `provided` for shaded MR JAR or excluded in `web-demo`), `commons-csv` (`1.10.0`), `gson` (`2.10.1`), `jfreechart` (`1.5.4`), `poi-ooxml` (`5.2.5`), `javalin` (`4.6.8`), `maven-shade-plugin` (`Main-Class` manifest + `ServicesResourceTransformer`), and `maven-surefire-plugin`. Ensure `web-demo` depends on `mr-kmeans` with `<exclusion>` on `org.apache.hadoop:*` so Javalin stays lightweight.

- [ ] **Step 3: Create `docker/hadoop-config/*`, `docker/docker-compose.yml`, and `scripts/build.ps1`**

Configure `apache/hadoop:3.3.6` 4-node pseudo-distributed cluster (`fs.defaultFS=hdfs://namenode:9000`, `dfs.replication=1`, `yarn.nodemanager.resource.memory-mb=4096`, `yarn.nodemanager.resource.cpu-vcores=4`, `mapreduce.map.memory.mb=1024`, `mapreduce.reduce.memory.mb=1024`, `-Xmx768m`), volume mounts for `/workspace` and `/output`, `web-demo` service on port `8080`, and `builder` service (`maven:3.9-eclipse-temurin-8`) with persistent `m2_cache` volume. Write `scripts/build.ps1` wrapping `docker compose --profile build run --rm builder mvn test package`.

- [ ] **Step 4: Generate `data/smoke/Questions.csv` and `data/smoke/Tags.csv` (~400 questions)**

Include valid rows across `2013–2016`, closed rows (`ClosedDate != "NA"`), negative/zero score rows, multi-line `Body` rows, Latin-1 characters, and distinct topics (`java`, `python`, `javascript`, `c++`, `sql`) for fast end-to-end verification.

- [ ] **Step 5: Write `SanityTest.java` and run build verification**

```java
@Test
void javaVersionAndDependenciesLoad() {
    assertTrue(System.getProperty("java.version").startsWith("1.8"));
    assertNotNull(org.apache.commons.csv.CSVFormat.DEFAULT);
}
```

Run: `.\scripts\build.ps1`
Expected: Docker Maven build downloads dependencies, compiles both modules, and `SanityTest` passes (`BUILD SUCCESS`).

- [ ] **Step 6: Commit**

```bash
git init
git add .gitignore pom.xml mr-kmeans/pom.xml web-demo/pom.xml docker/ scripts/build.ps1 data/smoke/ mr-kmeans/src/test/java/com/duckmeans/SanityTest.java
git commit -m "chore: scaffold multi-module maven project, hadoop 3.3.6 docker stack, and smoke fixtures"
```

---

### Task 2: Data Preparation (`PrepareDataTool`)

**Files:**
- Create: `mr-kmeans/src/main/java/com/duckmeans/prep/PrepareDataTool.java`
- Test: `mr-kmeans/src/test/java/com/duckmeans/prep/PrepareDataToolTest.java`

**Interfaces:**
- Produces:
  - `PrepareDataTool.run(Path questionsCsv, Path tagsCsv, Path outQuestionsTsv, Path outTagsCsv, int sampleSize, long seed, int minYear, int maxYear, int minScore) -> PrepStats`
  - CLI `main(String[] args)` supporting `--questions`, `--tags`, `--out-dir`, `--sample-size` (default `50000`), `--seed` (default `2026`).
  - TSV format per line: `id\tyear\tscore\ttitle\tbody` (all `\t`, `\r`, `\n` collapsed to single spaces).

- [ ] **Step 1: Write failing tests in `PrepareDataToolTest.java`**

Assert:
- Multi-line CSV `Body` with `\n`, `\t`, and `ISO-8859-1` characters (`é`, `£`) produces exact 1-line TSV record per question.
- Rows with `ClosedDate != "NA"` (non-empty), `Score < 1`, or year outside `2013–2016` are excluded.
- Stratified sampling with `sampleSize = 8` (`2` per year `2013..2016`) and `seed = 2026` produces exact per-year counts and identical output across two runs.
- `outTagsCsv` contains only `(Id, Tag)` rows whose `Id` exists in `outQuestionsTsv` (excluding tags of unsampled/filtered questions).

- [ ] **Step 2: Run test to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=PrepareDataToolTest`
Expected: FAIL (class `PrepareDataTool` not found).

- [ ] **Step 3: Implement `PrepareDataTool.java`**

Stream `Questions.csv` with `StandardCharsets.ISO_8859_1` and `CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build()`. Maintain 4 `Reservoir` lists (`year - minYear`) of capacity `sampleSize / (maxYear - minYear + 1)` using `new Random(seed)` (single-pass O(sampleSize) memory even on 1.92 GB file). Sort sampled records by `id` ascending and write UTF-8 TSV `questions.tsv`. Stream `Tags.csv` and write matching `(Id,Tag)` pairs to `tags.csv`.

- [ ] **Step 4: Run tests to verify pass**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=PrepareDataToolTest`
Expected: PASS (4/4 tests green).

- [ ] **Step 5: Commit**

```bash
git add mr-kmeans/src/main/java/com/duckmeans/prep/ mr-kmeans/src/test/java/com/duckmeans/prep/
git commit -m "feat: add PrepareDataTool with ISO-8859-1 multi-line CSV parsing and stratified reservoir sampling"
```

---

### Task 3: Technical Text Preprocessor & Custom Hadoop Writables

**Files:**
- Create: `mr-kmeans/src/main/java/com/duckmeans/text/TextPreprocessor.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/model/SparseVectorWritable.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/model/ClusterPartialSumWritable.java`
- Test: `mr-kmeans/src/test/java/com/duckmeans/text/TextPreprocessorTest.java`
- Test: `mr-kmeans/src/test/java/com/duckmeans/model/WritableTest.java`

**Interfaces:**
- Produces:
  - `TextPreprocessor.extractTermFrequencies(String title, String body) -> Map<String, Integer>` (returns empty map if `< 5` valid tokens total before bigram expansion)
  - `TextPreprocessor.cleanHtmlAndNormalize(String raw) -> String`
  - `SparseVectorWritable(int[] indices, float[] values)` implementing `Writable` with `dot(double[] dense)`, `dot(SparseVectorWritable other)`, `l2Normalize()`, `getIndices()`, `getValues()`, `norm2()`.
  - `ClusterPartialSumWritable(long count, SparseVectorWritable sumVector)` implementing `Writable`.

- [ ] **Step 1: Write failing tests in `TextPreprocessorTest.java` and `WritableTest.java`**

Assert in `TextPreprocessorTest`:
- `<pre><code>int x = 1; ...</code></pre>` and URLs `https://example.com/a` are removed.
- Inline `<code>HashMap</code>` (<=40 chars) keeps `hashmap`; `<code>very long inline code snippet exceeding forty chars limit</code>` is stripped.
- Special tokens survive normalization: `C++` → `cpp_lang`, `C#` → `csharp_lang`, `.NET` → `dotnet_fw`, `ASP.NET` → `aspnet_fw`, `Node.js` → `nodejs_rt`, `F#` → `fsharp_lang`, `Objective-C` → `objectivec_lang`.
- `Title` tokens receive `2x` weight vs `1x` for first `200` `Body` tokens; bigrams `t1_t2` are emitted for adjacent valid tokens; pure numeric tokens and Q&A stopwords (`help`, `error`, `please`, `using`) are filtered; documents with `< 5` tokens return an empty map.

Assert in `WritableTest`:
- `SparseVectorWritable` round-trips through `DataOutputBuffer`/`DataInputBuffer` for both normal vectors and empty `0`-length vectors.
- `l2Normalize()` yields `norm2() ≈ 1.0` (`1e-5`); `dot()` matches manual calculation.
- `ClusterPartialSumWritable` round-trips `count` and `sumVector` accurately.

- [ ] **Step 2: Run tests to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=TextPreprocessorTest,WritableTest`
Expected: FAIL (classes not found).

- [ ] **Step 3: Implement `TextPreprocessor.java`, `SparseVectorWritable.java`, and `ClusterPartialSumWritable.java`**

In `TextPreprocessor`: strip `<pre>...</pre>` first, then conditionally replace `<code>...</code>` (`len <= 40` kept without tags, else removed), unescape common HTML entities (`&lt;`, `&gt;`, `&amp;`, `&quot;`, `&#39;`), strip remaining `<[^>]+>` and `https?://\S+`, lowercase with `Locale.ROOT`, apply special-term boundary replacements, tokenize `[a-z0-9_]+`, drop length `< 2`, pure digits, and stopwords. In `SparseVectorWritable`: serialize sorted `indices` and `values` using `WritableUtils.writeVInt` + `writeFloat`.

- [ ] **Step 4: Run tests to verify pass**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=TextPreprocessorTest,WritableTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mr-kmeans/src/main/java/com/duckmeans/text/ mr-kmeans/src/main/java/com/duckmeans/model/ mr-kmeans/src/test/java/com/duckmeans/text/ mr-kmeans/src/test/java/com/duckmeans/model/
git commit -m "feat: add technical TextPreprocessor and compact SparseVectorWritable/ClusterPartialSumWritable"
```

---

### Task 4: MapReduce TF-IDF Pipeline (`CleanAndDfJob` & `TfIdfVectorizeJob`)

**Files:**
- Create: `mr-kmeans/src/main/java/com/duckmeans/tfidf/CleanAndDfJob.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/tfidf/TfIdfVectorizeJob.java`
- Test: `mr-kmeans/src/test/java/com/duckmeans/tfidf/TfIdfPipelineTest.java`

**Interfaces:**
- Consumes: `questions.tsv` (Task 2), `TextPreprocessor` (Task 3), `SparseVectorWritable` (Task 3).
- Produces:
  - `CleanAndDfJob.run(Configuration conf, Path inputTsv, Path cleanedDocsDir, Path dfTempDir, Path vocabOutFile, int vocabLimit, int minDf) -> long totalValidDocs`
  - `vocab.tsv` format: `term\ttermId\tdf\tidf`
  - `TfIdfVectorizeJob.run(Configuration conf, Path cleanedDocsDir, Path vocabFile, Path vectorsSeqDir, long totalDocs) -> long vectorizedDocs`
  - Binary `SequenceFile<IntWritable, SparseVectorWritable>` in `vectorsSeqDir`.

- [ ] **Step 1: Write failing local MapReduce test in `TfIdfPipelineTest.java`**

Run `PrepareDataTool` on `data/smoke/` (`sampleSize = 80`) into temp dir, then invoke `CleanAndDfJob` (`vocabLimit = 500`, `minDf = 2`) and `TfIdfVectorizeJob` with Hadoop `LocalJobRunner` (`fs.defaultFS=file:///`). Assert:
- `vocab.tsv` has `<= 500` entries, no `df < 2`, no `df > 0.5 * totalValidDocs`, sequential `termId` `0..V-1`.
- Reading generated `SequenceFile` yields `SparseVectorWritable` entries where every vector has `indices.length > 0` and `Math.abs(v.norm2() - 1.0) < 1e-4`.

- [ ] **Step 2: Run test to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=TfIdfPipelineTest`
Expected: FAIL.

- [ ] **Step 3: Implement `CleanAndDfJob.java` and `TfIdfVectorizeJob.java`**

`CleanAndDfJob`: Mapper uses `TextPreprocessor.extractTermFrequencies(title, body)`, skips empty maps, writes `docId\tterm1:tf1,term2:tf2,...` to `MultipleOutputs` named output `"docs"`, and accumulates local DF counts in an in-mapper `HashMap<String, Integer>` flushed in `cleanup()`. Reducer sums DF counts. Driver reads DF part files, filters `[minDf, (int)(0.5 * totalDocs)]`, selects top `vocabLimit` terms (balanced up to 75% unigrams / 25%+ bigrams by DF), computes `idf = ln((N + 1.0) / (df + 1.0))`, and writes `vocab.tsv`.
`TfIdfVectorizeJob`: Map-only job loading `vocab.tsv` via `job.addCacheFile(...)` (with `LocalJobRunner` fallback reading URI path if symlink unavailable), computes `(1 + ln(tf)) * idf`, L2-normalizes, skips zero-length vectors, writes `SequenceFileOutputFormat<IntWritable, SparseVectorWritable>`.

- [ ] **Step 4: Run tests to verify pass**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=TfIdfPipelineTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mr-kmeans/src/main/java/com/duckmeans/tfidf/ mr-kmeans/src/test/java/com/duckmeans/tfidf/
git commit -m "feat: implement MapReduce CleanAndDfJob and TfIdfVectorizeJob with DistributedCache"
```

---

### Task 5: Centroid Initialization & Iterative MapReduce Spherical K-Means

**Files:**
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/CentroidIO.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/CentroidInitTool.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/KMeansCounters.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/KMeansBasicMapper.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/KMeansCombiner.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/KMeansInMapper.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/KMeansReducer.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/kmeans/KMeansDriver.java`
- Test: `mr-kmeans/src/test/java/com/duckmeans/kmeans/KMeansDriverTest.java`

**Interfaces:**
- Consumes: `SequenceFile<IntWritable, SparseVectorWritable>` (Task 4), `vocab.tsv` (for `V` dimension).
- Produces:
  - `CentroidInitTool.initCentroids(Configuration conf, Path vectorsDir, Path outCentroidsFile, int k, String initMethod, int sampleCap, long seed)` (`initMethod` in `{"random", "kmeans++"}`)
  - `KMeansDriver.run(Configuration conf, Path vectorsDir, Path initCentroidsFile, Path runDir, int k, int vocabSize, String mode, double tol, int maxIter) -> KMeansRunResult` (`mode` in `{"basic", "combiner", "inmapper"}`)
  - Outputs `runDir/centroids/iter_N/centroids.tsv` and `runDir/metrics_iter.json` containing per-iteration `iteration`, `sse`, `maxShift`, `durationMs`, `mapInputRecords`, `mapOutputRecords`, `mapOutputBytes`, `combineInputRecords`, `combineOutputRecords`, `reduceShuffleBytes`, `emptyClusters`.

- [ ] **Step 1: Write failing tests in `KMeansDriverTest.java`**

Assert using local `SequenceFile` from `data/smoke/`:
- `CentroidInitTool` (`kmeans++`, `K=4`, `seed=2026`) is deterministic and produces `4` L2-normalized centroids with lower initial SSE than or distinct spread from `random`.
- Running `KMeansDriver` on identical `iter_0/centroids.tsv` with `basic`, `combiner`, and `inmapper` (`K=4`, `tol=1e-4`, `maxIter=10`) converges in the exact same number of iterations with pairwise cosine similarity `> 0.99999` across all final centroids, and `inmapper` has `mapOutputRecords <= K * numMapTasks`.
- Empty cluster guard: initializing `K=6` on a 3-point synthetic `SequenceFile` keeps all `6` centroid IDs (`0..5`), logs `emptyClusters > 0`, and produces no `NaN` values.

- [ ] **Step 2: Run test to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=KMeansDriverTest`
Expected: FAIL.

- [ ] **Step 3: Implement `CentroidIO`, `CentroidInitTool`, `KMeansCounters`, Mappers, Combiner, Reducer, and `KMeansDriver`**

- `CentroidIO`: reads/writes `clusterId\tidx:val,idx:val,...` on HDFS and caches dense `double[K][V]` for fast mapper dot products.
- `CentroidInitTool`: Reservoir-samples up to `10,000` vectors (`seed=2026`), implements `random` and `kmeans++` ($D(x)^2$ weighted sampling with cosine distance $1 - x \cdot c_j$).
- `KMeansBasicMapper` (used by `basic` and `combiner`): finds `bestK` maximizing cosine similarity, increments `KMeansCounters.DOCS_PROCESSED` and `KMeansCounters.SSE_SCALED` (`Math.round(bestDist * 1_000_000L)`), emits `(bestK, ClusterPartialSumWritable(1, docVec))`.
- `KMeansInMapper`: allocates `double[K][V]` and `long[K]` in `setup()`, accumulates vectors in `map()`, emits at most `K` `ClusterPartialSumWritable` objects in `cleanup()`.
- `KMeansCombiner`: sums `ClusterPartialSumWritable` values into one compact `ClusterPartialSumWritable` per key.
- `KMeansReducer`: sums counts and dense `double[V]`, divides by `totalCount`, L2-normalizes, emits `(clusterId, centroidString)`.
- `KMeansDriver`: loops `iter = 1..maxIter`, distributes `iter_{t-1}/centroids.tsv` via `job.addCacheFile`, merges reducer part files into `iter_{t}/centroids.tsv` (retaining `iter_{t-1}` vector for any missing `clusterId`), extracts `TaskCounter` & `KMeansCounters`, writes `metrics_iter.json`, stops when `maxShift < tol` or `iter >= maxIter`.

- [ ] **Step 4: Run tests to verify pass**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=KMeansDriverTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mr-kmeans/src/main/java/com/duckmeans/kmeans/ mr-kmeans/src/test/java/com/duckmeans/kmeans/
git commit -m "feat: implement CentroidInitTool (random/kmeans++) and 3-mode MapReduce KMeansDriver"
```

---

### Task 6: Post-Clustering Evaluation, Tag Join (`Zero Tag Leakage`), & Metrics Exporter

**Files:**
- Create: `mr-kmeans/src/main/java/com/duckmeans/eval/ClusterAssignJob.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/eval/TagJoinEvalJob.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/eval/MetricsExporter.java`
- Test: `mr-kmeans/src/test/java/com/duckmeans/eval/MetricsExporterTest.java`

**Interfaces:**
- Consumes: `vectorsSeqDir`, `questions.tsv`, `vocab.tsv`, `centroids.tsv`, `tags.csv` (ONLY after K-Means finishes).
- Produces:
  - `ClusterAssignJob.run(Configuration conf, Path vectorsDir, Path finalCentroids, Path assignOutDir)` -> `docId\tclusterId\tcosineSim`
  - `TagJoinEvalJob.run(Configuration conf, Path assignDir, Path rawTagsCsv, Path tagCountsOutDir)` -> `clusterId\ttag\tcount` plus doc-level joined tags file for single-label proxy computation.
  - `MetricsExporter.exportRunMetrics(...)` -> `EvalMetrics` + JSON files (`clusters.json`, `heatmap.json`, `summary.json`) + `ksweep_summary.md` & `ksweep_candidates.json` (for Phase 1) + `benchmarks.json` (for Phase 2).
  - Supports optional `output/cluster_labels.json` mapping `"0": "Tên chủ đề"` so Phase 2 injects approved Vietnamese names.

- [ ] **Step 1: Write failing tests in `MetricsExporterTest.java`**

Assert on a deterministic synthetic 2-cluster fixture (10 vectors, 2 ground-truth tags `java` & `python`, plus 1 untagged doc and 1 multi-tag `java+python` doc):
- Purity = `1.0`, NMI = `1.0`, ARI = `1.0`, V-Measure = `1.0` on single-label proxy subset; untagged and multi-tag docs do not crash single-label metrics and are counted properly in Top-Tags distribution.
- Silhouette score in `[-1.0, 1.0]` (> `0.5` for well-separated clusters) and Davies-Bouldin Index `> 0`.
- `ClusterAssignJob` + `TagJoinEvalJob` run cleanly via `LocalJobRunner` on `data/smoke/` and produce `Top-15` keywords, `Top-10` tags, and `Top-5` representative questions per cluster.

- [ ] **Step 2: Run test to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=MetricsExporterTest`
Expected: FAIL.

- [ ] **Step 3: Implement `ClusterAssignJob`, `TagJoinEvalJob`, and `MetricsExporter`**

- `ClusterAssignJob`: Map-only loading final `centroids.tsv` from `DistributedCache`, emits `(docId, clusterId + "\t" + cosineSim)`.
- `TagJoinEvalJob`: Reduce-side Join via `MultipleInputs` (`assignDir` tagged `"C:"`, `tags.csv` tagged `"T:"`); outputs joined per-doc `(docId\tclusterId\ttag1,tag2,...)` and aggregated counts.
- `MetricsExporter`: Computes Cosine Inertia, Silhouette (on stratified sample up to `5,000` vectors using `seed = 2026`), Davies-Bouldin Index, auto-selects Top-12 tags in the sampled dataset, filters single-label proxy docs (containing exactly 1 tag in Top-12), computes Purity, NMI, ARI, V-Measure, Cluster × Top-12 Heatmap matrix, Top-15 centroid weights, Top-5 closest questions per cluster (joined with `questions.tsv` titles/scores/years), and serializes clean JSON via Gson.

- [ ] **Step 4: Run tests to verify pass**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=MetricsExporterTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mr-kmeans/src/main/java/com/duckmeans/eval/ mr-kmeans/src/test/java/com/duckmeans/eval/
git commit -m "feat: add post-hoc ClusterAssignJob, TagJoinEvalJob, and MetricsExporter (Zero Tag Leakage)"
```

---

### Task 7: Javalin 4.6.8 Web Demo & Live Predictor (`web-demo`)

**Files:**
- Create: `web-demo/src/main/java/com/duckmeans/web/PredictorService.java`
- Create: `web-demo/src/main/java/com/duckmeans/web/WebDemoApp.java`
- Create: `web-demo/src/main/resources/public/index.html`
- Create: `web-demo/src/main/resources/public/style.css`
- Create: `web-demo/src/main/resources/public/app.js`
- Test: `web-demo/src/test/java/com/duckmeans/web/WebDemoAppTest.java`

**Interfaces:**
- Consumes: `TextPreprocessor` (from `mr-kmeans`), `output/web-data/{summary.json, k_sweep.json, clusters.json, heatmap.json, benchmarks.json, vocab.tsv, centroids_final.tsv}`.
- Produces:
  - `WebDemoApp.createApp(Path dataDir) -> Javalin`
  - Endpoints: `GET /api/overview`, `GET /api/k-sweep`, `GET /api/clusters`, `GET /api/benchmarks`, `POST /api/predict` (request `{"title":"...","body":"..."}` -> response `{status, predictedClusterId, predictedClusterName, topClusters, matchedKeywords, similarQuestions}`).

- [ ] **Step 1: Write failing integration test in `WebDemoAppTest.java`**

Spin up `WebDemoApp.createApp(fixtureDataDir).start(0)` on ephemeral port. Assert:
- `GET /api/overview`, `/api/k-sweep`, `/api/clusters`, `/api/benchmarks` return HTTP `200` and valid JSON.
- `POST /api/predict` with a Java/Spring question returns HTTP `200` with `status="ok"`, `topClusters.size() <= 3`, non-empty `matchedKeywords`, and `similarQuestions`.
- `POST /api/predict` with blank/gibberish input (`""` or `"aaa bbb"`) returns HTTP `200` with `status="no_match"` and clear Vietnamese explanation (never `500` or `NaN`).

- [ ] **Step 2: Run test to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl web-demo test -Dtest=WebDemoAppTest`
Expected: FAIL.

- [ ] **Step 3: Implement `PredictorService.java`, `WebDemoApp.java`, and Frontend (`index.html`, `style.css`, `app.js`)**

- `PredictorService`: Loads `vocab.tsv`, `centroids_final.tsv`, `clusters.json` on startup; `predict(title, body)` runs `TextPreprocessor.extractTermFrequencies`, maps to vocab IDs with sublinear TF-IDF & L2 norm (returns `status="no_match"` if 0 vocab terms match), ranks all `K` centroids by cosine similarity, returns Top-3 clusters, Top-10 matched terms by weight, and Top-3 representative questions from the winning cluster.
- `WebDemoApp`: Serves static files from `/public`, registers the 5 JSON endpoints, binds port from `PORT` env or `8080`.
- Frontend: Clean responsive Vietnamese UI with 4 tabs (**Tổng quan & Khảo sát K**, **Khám phá Cụm chủ đề**, **Thí nghiệm MapReduce & Khởi tạo**, **Dự đoán Trực tiếp**), Chart.js charts with **"Tải ảnh PNG (300 DPI)"** export buttons, Heatmap table, and 5 quick-fill buttons on the Live Predictor tab.

- [ ] **Step 4: Run tests to verify pass**

Run: `docker compose --profile build run --rm builder mvn -pl web-demo test -Dtest=WebDemoAppTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add web-demo/
git commit -m "feat: add Javalin 4.6.8 Web Demo dashboard and live TF-IDF predictor"
```

---

### Task 8: Chart Exporter (`JFreeChart`), Word Report Generator (`Apache POI`), & Automation Scripts

**Files:**
- Create: `mr-kmeans/src/main/java/com/duckmeans/report/ChartExporter.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/report/DocxReportGenerator.java`
- Create: `mr-kmeans/src/main/java/com/duckmeans/cli/PipelineMain.java` (unified CLI entrypoint dispatching `prepare`, `tfidf`, `init`, `kmeans`, `eval`, `charts`, `report`)
- Create: `scripts/run_phase1_ksweep.ps1`, `scripts/run_phase2_benchmarks.ps1`, `scripts/run_live_demo.ps1`, `scripts/generate_report.ps1`
- Test: `mr-kmeans/src/test/java/com/duckmeans/report/ReportGeneratorTest.java`

**Interfaces:**
- Consumes: `output/web-data/*.json`, `output/charts/*.png`, `output/screenshots/*.png` (optional if captured).
- Produces:
  - `ChartExporter.exportAllCharts(Path webDataDir, Path chartsDir)` -> 5 high-DPI PNG files (`chart_k_sweep.png`, `chart_cluster_sizes.png`, `chart_heatmap.png`, `chart_shuffle_counters.png`, `chart_init_convergence.png`)
  - `DocxReportGenerator.generate(Path webDataDir, Path chartsDir, Path screenshotsDir, Path outDocx)` -> `docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx` formatted on A4 (`11909 x 16834` twips, `1440` twip margins, `Times New Roman`, Chapter 14pt bold, H2 12.5pt bold, H3 12pt bold, Body 12pt) matching `docs/Big data.docx` styling with 100% original MapReduce Java prose, real experiment tables, embedded 300 DPI charts, UI screenshots, and StackSample `CC BY-SA 3.0` citation.

- [ ] **Step 1: Write failing tests in `ReportGeneratorTest.java`**

Provide fixture JSONs (`summary.json`, `k_sweep.json`, `clusters.json`, `heatmap.json`, `benchmarks.json`) in temp dir. Assert:
- `ChartExporter.exportAllCharts` writes all 5 PNG files, each non-empty with valid PNG magic bytes.
- `DocxReportGenerator.generate` produces a valid `.docx` readable by `XWPFDocument` containing all 5 chapters (`CHƯƠNG 1`..`CHƯƠNG 5`), `CC BY-SA 3.0`, fixture metric values, and embedded PNG pictures (`getAllPictures().size() >= 5`).

- [ ] **Step 2: Run test to verify failure**

Run: `docker compose --profile build run --rm builder mvn -pl mr-kmeans test -Dtest=ReportGeneratorTest`
Expected: FAIL.

- [ ] **Step 3: Implement `ChartExporter`, `DocxReportGenerator`, `PipelineMain`, and PowerShell runner scripts**

- `ChartExporter`: Uses JFreeChart (`ChartUtils.saveChartAsPNG(..., 2400, 1400)` or `1800x1200` for crisp 300 DPI print layout, clean fonts/palettes) + custom Java2D heatmap renderer (`BufferedImage` + `ImageIO`) for `chart_heatmap.png`.
- `DocxReportGenerator`: Uses Apache POI `XWPFDocument` with A4 `CTSectPr`, `Times New Roman` runs, dynamic tables populated from Gson-parsed `output/web-data/`, full 5-chapter academic Vietnamese text covering Hadoop MapReduce Java architecture, `SparseVectorWritable`, `SequenceFile`, `DistributedCache`, `In-Mapper Combining`, Spherical K-Means++, Zero Tag Leakage, 4 experiment analyses, Limitations/Future work, References, and Appendix.
- Update `mr-kmeans/pom.xml` `Main-Class` to `com.duckmeans.cli.PipelineMain` and package full shaded JAR via `.\scripts\build.ps1`.
- Write the 4 PowerShell orchestration scripts cleanly managing `docker compose up -d`, `hdfs dfs`, `hadoop jar`, and exporting `output/`.

- [ ] **Step 4: Run full test suite & build JARs**

Run: `.\scripts\build.ps1`
Expected: All unit/integration tests pass across both modules (`mr-kmeans` and `web-demo`) and shaded JARs build cleanly.

- [ ] **Step 5: Commit**

```bash
git add mr-kmeans/ src/ scripts/
git commit -m "feat: add ChartExporter, Apache POI DocxReportGenerator, PipelineMain, and PowerShell runners"
```

---

### Task 9: End-to-End Smoke Verification on Docker Hadoop & Phase 1 Real Execution (50k K-Sweep)

**Files:**
- Modify (only if tuning needed during real run): `docker/hadoop-config/*` or `scripts/*`
- Generated artifacts (gitignored in `output/`): `output/phase1_ksweep/ksweep_summary.md`, `output/phase1_ksweep/ksweep_candidates.json`, `output/cluster_labels.json` (template)

- [ ] **Step 1: Start Docker Hadoop 3.3.6 cluster and verify Web UIs**

Run: `docker compose -f docker/docker-compose.yml up -d namenode datanode resourcemanager nodemanager`
Verify NameNode UI `http://localhost:9870` and YARN ResourceManager UI `http://localhost:8088` respond HTTP 200 and `datanode` + `nodemanager` are registered (`Live Nodes = 1`, `Active Nodes = 1`).

- [ ] **Step 2: Run full end-to-end smoke test on `data/smoke/`**

Verify `PrepareDataTool` -> `hdfs dfs -put` -> `CleanAndDfJob` -> `TfIdfVectorizeJob` -> `CentroidInitTool` -> `KMeansDriver` (`inmapper`) -> `ClusterAssignJob` -> `TagJoinEvalJob` -> `MetricsExporter` succeeds on YARN without OOM or permission errors.

- [ ] **Step 3: Execute Phase 1 (`scripts/run_phase1_ksweep.ps1`) on real `data/raw/` (50,000 stratified sample, `K ∈ {8, 10, 12, 15}`)**

Monitor YARN ResourceManager and logs; confirm `50,000` sampled documents (`12,500` per year `2013–2016`), `vocab.tsv` (`<= 15,000` terms), and all 4 `K` runs + post-hoc tag evaluations complete cleanly.

- [ ] **Step 4: Human Checkpoint — Present Phase 1 results to user**

Present `output/phase1_ksweep/ksweep_summary.md` (Inertia, Silhouette, Davies-Bouldin, Purity, NMI, V-Measure, top keywords, top tags per cluster) and propose `K*` + Vietnamese cluster topic labels for user approval before Phase 2.

---

### Task 10: Phase 2 Benchmarks (50k), Live Demo Verification (5k), UI Screenshots & Final `.docx` Report

**Files:**
- Modify: `output/cluster_labels.json` (with user-approved `K*` cluster names)
- Generated artifacts: `output/web-data/*`, `output/charts/*.png`, `output/screenshots/*.png`, `docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx`

- [ ] **Step 1: Run Phase 2 (`scripts/run_phase2_benchmarks.ps1 -K <K*>`) on real 50k vectors**

Executes:
- Experiment 2: `basic` vs `combiner` vs `inmapper` on identical `kmeans++` `iter_0` centroids (collecting Hadoop Counters).
- Experiment 3: `random` vs `kmeans++` convergence curve (`inmapper`).
- Experiment 4: Applies `output/cluster_labels.json`, exports `output/web-data/*.json`, `vocab.tsv`, `centroids_final.tsv`, and generates 5 PNG charts (`300 DPI`) in `output/charts/`.

- [ ] **Step 2: Start `web-demo` container (`http://localhost:8080`), verify Live Predictor & capture real UI screenshots**

Verify all 4 tabs load real 50k numbers and `POST /api/predict` classifies test questions cleanly. Capture screenshots of NameNode `:9870`, YARN `:8088`, and Web Demo `:8080` into `output/screenshots/` using the browser subagent or local capture.

- [ ] **Step 3: Generate final 5-chapter Word report (`scripts/generate_report.ps1`)**

Produces `docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx` with real 50k tables, 300 DPI charts, and UI screenshots; inspect the `.docx` structure/page count/tables to verify zero placeholders remain.

- [ ] **Step 4: Verify 5k Live Demo script (`scripts/run_live_demo.ps1`)**

Run `.\scripts\run_live_demo.ps1` (5,000 stratified real rows) and confirm end-to-end MapReduce execution on YARN completes in ~1–2 minutes, then re-sync `output/web-data/` back to the 50k canonical dataset so the Web Demo stays ready for presentation.

- [ ] **Step 5: Final Git commit of source, scripts, and report**

```bash
git add docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx scripts/
git commit -m "docs: add complete 5-chapter academic report with verified 50k Hadoop MapReduce results"
```

---

## Self-Review Against Spec

- **Spec Coverage:**
  - Section 1 (Pure Java MR + Zero Tag Leakage + Web Demo + 5-chapter `.docx` report) → Tasks 1–8, 10.
  - Section 3.2 (Java 8 Docker Maven build, Javalin 4.6.8, 2 Maven modules, 50k/5k/smoke, JFreeChart + Apache POI) → Tasks 1, 7, 8.
  - Section 3.3 (Docker Hadoop 3.3.6 4-node + `/duckmeans/` + 4096 MB NodeManager) → Tasks 1, 9.
  - Section 4.2 (Stage 1 `PrepareDataTool`, Stage 2 `CleanAndDfJob`/`TfIdfVectorizeJob`, Stage 3 `SparseVectorWritable`/`CentroidInitTool`, Stage 4 `KMeansDriver` 3 modes + Counters, Stage 5 `ClusterAssignJob`/`TagJoinEvalJob`/`MetricsExporter`, Stage 6 Javalin Web Demo) → Tasks 2–7.
  - Section 5 (2-phase 50k workflow with Human Checkpoint between Phase 1 and Phase 2) → Tasks 9–10.
  - Section 6 (Project layout, 5-chapter report matching `docs/Big data.docx` styling, 7-min live demo script) → Tasks 1, 8, 10.
- **Type & Signature Consistency:** `TextPreprocessor.extractTermFrequencies(title, body)` (Task 3) consumed identically by `CleanAndDfJob` (Task 4) and `PredictorService` (Task 7); `SparseVectorWritable` (Task 3) used in `TfIdfVectorizeJob` (Task 4), `CentroidInitTool`/`KMeansDriver` (Task 5), `ClusterAssignJob`/`MetricsExporter` (Task 6); JSON schema `output/web-data/*.json` (Task 6) matches `WebDemoApp` (Task 7), `ChartExporter`, and `DocxReportGenerator` (Task 8).
- **Review Focus Coverage:** All 5 failure modes explicitly mapped to unit/integration tests in Tasks 2, 3, 4, 5, 6, 7.
