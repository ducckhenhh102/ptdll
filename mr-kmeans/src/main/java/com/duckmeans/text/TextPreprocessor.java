package com.duckmeans.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Technical Q&amp;A text preprocessor shared across Hadoop MapReduce jobs and the Javalin web predictor.
 *
 * <p>Intentionally free of {@code org.apache.hadoop.*} dependencies so {@code web-demo} can reuse the
 * exact same HTML cleaning, special-term preservation, stopword filtering, and bigram logic.
 */
public final class TextPreprocessor {

    // Các ngưỡng tiền xử lý văn bản lập trình (dùng chung 100% giữa Hadoop MapReduce và Web Demo Javalin):
    // - Giữ thẻ inline <code> ngắn <= 40 ký tự (tên hàm/lớp như HashMap, SELECT), bỏ khối <pre> dài gây nhiễu.
    // - Giới hạn 200 token đầu của Body, nhân đôi trọng số Title (x2), bỏ câu có ít hơn 5 token hợp lệ.
    public static final int MAX_INLINE_CODE_LENGTH = 40;
    public static final int MAX_BODY_TOKENS = 200;
    public static final int MIN_VALID_TOKENS = 5;
    public static final int TITLE_WEIGHT = 2;
    public static final int BODY_WEIGHT = 1;

    private static final Pattern PRE_BLOCK_PATTERN =
            Pattern.compile("(?is)<pre\\b[^>]*>.*?</pre>");
    private static final Pattern INLINE_CODE_PATTERN =
            Pattern.compile("(?is)<code\\b[^>]*>(.*?)</code>");
    private static final Pattern HTML_TAG_PATTERN =
            Pattern.compile("<[^>]+>");
    private static final Pattern HTML_ENTITY_PATTERN =
            Pattern.compile("&(lt|gt|amp|quot|#39|apos|nbsp);");
    private static final Pattern URL_PATTERN =
            Pattern.compile("(?i)https?://\\S+");
    private static final Pattern WHITESPACE_PATTERN =
            Pattern.compile("\\s+");
    private static final Pattern TOKEN_PATTERN =
            Pattern.compile("[a-z0-9_]+");

    private static final Map<String, String> HTML_ENTITIES;
    static {
        Map<String, String> entities = new HashMap<>();
        entities.put("lt", "<");
        entities.put("gt", ">");
        entities.put("amp", "&");
        entities.put("quot", "\"");
        entities.put("#39", "'");
        entities.put("apos", "'");
        entities.put("nbsp", " ");
        HTML_ENTITIES = Collections.unmodifiableMap(entities);
    }

    private static final class TermReplacement {
        final Pattern pattern;
        final String replacement;

        TermReplacement(String regex, String replacement) {
            this.pattern = Pattern.compile(regex);
            this.replacement = " " + replacement + " ";
        }
    }

    // Bảo toàn 14 thuật ngữ công nghệ chứa ký tự đặc biệt (+, #, ., /, -) trước khi tách token [a-z0-9_]+.
    // Xếp từ cụm dài nhất đến ngắn nhất (ví dụ asp.net trước .net) để tránh thay thế cắt ngang nhầm cụm.
    // Ordered from most specific to shortest so compound terms (e.g. asp.net) match before .net.
    private static final List<TermReplacement> SPECIAL_TERM_REPLACEMENTS = Collections.unmodifiableList(
            Arrays.asList(
                    new TermReplacement("(?<![a-z0-9_])asp\\.net(?![a-z0-9_])", "aspnet_fw"),
                    new TermReplacement("(?<![a-z0-9_])\\.net(?![a-z0-9_])", "dotnet_fw"),
                    new TermReplacement("(?<![a-z0-9_])objective-c(?![a-z0-9_])", "objectivec_lang"),
                    new TermReplacement("(?<![a-z0-9_])angular\\.js(?![a-z0-9_])", "angularjs_fw"),
                    new TermReplacement("(?<![a-z0-9_])react\\.js(?![a-z0-9_])", "reactjs_fw"),
                    new TermReplacement("(?<![a-z0-9_])node\\.js(?![a-z0-9_])", "nodejs_rt"),
                    new TermReplacement("(?<![a-z0-9_])vue\\.js(?![a-z0-9_])", "vuejs_fw"),
                    new TermReplacement("(?<![a-z0-9_])pl/sql(?![a-z0-9_])", "plsql_lang"),
                    new TermReplacement("(?<![a-z0-9_])t-sql(?![a-z0-9_])", "tsql_lang"),
                    new TermReplacement("(?<![a-z0-9_])tcp/ip(?![a-z0-9_])", "tcpip_net"),
                    new TermReplacement("(?<![a-z0-9_])utf-8(?![a-z0-9_])", "utf8_enc"),
                    new TermReplacement("(?<![a-z0-9_])c\\+\\+(?![a-z_])", "cpp_lang"),
                    new TermReplacement("(?<![a-z0-9_])c#(?![a-z_])", "csharp_lang"),
                    new TermReplacement("(?<![a-z0-9_])f#(?![a-z_])", "fsharp_lang")
            )
    );

    private static final Set<String> STOPWORDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            // Standard English stopwords (length >= 2)
            "about", "above", "after", "again", "against", "all", "almost", "alone", "along",
            "already", "also", "although", "always", "am", "among", "an", "and", "another",
            "any", "anybody", "anyone", "anything", "anywhere", "are", "aren", "around", "as",
            "at", "be", "because", "been", "before", "being", "below", "between", "both", "but",
            "by", "can", "cannot", "could", "couldn", "did", "didn", "do", "does", "doesn",
            "doing", "don", "done", "down", "during", "each", "either", "else", "enough",
            "etc", "even", "ever", "every", "everyone", "everything", "few", "for", "from",
            "further", "had", "hadn", "has", "hasn", "have", "haven", "having", "he", "her",
            "here", "hers", "herself", "him", "himself", "his", "how", "however", "if", "in",
            "into", "is", "isn", "it", "its", "itself", "just", "ll", "many", "may", "me",
            "might", "more", "most", "much", "must", "mustn", "my", "myself", "neither", "no",
            "none", "nor", "not", "nothing", "now", "of", "off", "often", "on", "once", "one",
            "only", "or", "other", "others", "our", "ours", "ourselves", "out", "over", "own",
            "per", "re", "same", "shall", "she", "should", "shouldn", "since", "so", "some",
            "somebody", "someone", "something", "somewhere", "still", "such", "than", "that",
            "the", "their", "theirs", "them", "themselves", "then", "there", "these", "they",
            "this", "those", "though", "through", "to", "too", "two", "under", "until", "up",
            "upon", "us", "ve", "very", "was", "wasn", "we", "well", "were", "weren", "what",
            "whatever", "when", "whenever", "where", "wherever", "whether", "which", "while",
            "who", "whom", "whose", "why", "will", "with", "within", "without", "won", "would",
            "wouldn", "yet", "you", "your", "yours", "yourself", "yourselves",
            // Q&A forum noise stopwords
            "question", "questions", "help", "problem", "problems", "issue", "issues",
            "error", "errors", "code", "using", "use", "used", "uses", "want", "wanted",
            "wants", "need", "needs", "needed", "work", "works", "worked", "working",
            "try", "tries", "tried", "trying", "thanks", "thank", "please", "example",
            "examples", "know", "like", "make", "makes", "made", "get", "gets", "got",
            "getting", "way", "ways"
    )));

    private TextPreprocessor() {
    }

    /**
     * Strips HTML blocks and URLs, keeps short inline code snippets, unescapes common HTML
     * entities, lowercases with {@link Locale#ROOT}, and replaces boundary-safe special
     * programming terms before punctuation stripping.
     */
    public static String cleanHtmlAndNormalize(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }

        String text = PRE_BLOCK_PATTERN.matcher(raw).replaceAll(" ");
        text = replaceInlineCode(text);
        text = HTML_TAG_PATTERN.matcher(text).replaceAll(" ");
        text = unescapeHtmlEntities(text);
        text = URL_PATTERN.matcher(text).replaceAll(" ");
        text = text.toLowerCase(Locale.ROOT);

        for (TermReplacement rule : SPECIAL_TERM_REPLACEMENTS) {
            text = rule.pattern.matcher(text).replaceAll(rule.replacement);
        }

        return WHITESPACE_PATTERN.matcher(text).replaceAll(" ").trim();
    }

    /**
     * Extracts weighted unigram and bigram term frequencies from a question's title and body.
     *
     * <p>Title tokens receive weight {@code 2}; up to the first {@code 200} valid body tokens
     * receive weight {@code 1}. Adjacent valid tokens form {@code t1_t2} bigrams separately
     * within title and body. Returns an empty map if fewer than {@code 5} valid unigram tokens
     * are present in total.
     */
    public static Map<String, Integer> extractTermFrequencies(String title, String body) {
        List<String> titleTokens = extractValidTokens(cleanHtmlAndNormalize(title), Integer.MAX_VALUE);
        List<String> bodyTokens = extractValidTokens(cleanHtmlAndNormalize(body), MAX_BODY_TOKENS);

        if (titleTokens.size() + bodyTokens.size() < MIN_VALID_TOKENS) {
            return Collections.emptyMap();
        }

        Map<String, Integer> tf = new LinkedHashMap<>();
        accumulateTerms(titleTokens, TITLE_WEIGHT, tf);
        accumulateTerms(bodyTokens, BODY_WEIGHT, tf);
        return tf;
    }

    private static String replaceInlineCode(String text) {
        Matcher matcher = INLINE_CODE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer(text.length());
        while (matcher.find()) {
            String inner = matcher.group(1);
            String replacement = inner.trim().length() <= MAX_INLINE_CODE_LENGTH
                    ? " " + inner + " "
                    : " ";
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String unescapeHtmlEntities(String text) {
        Matcher matcher = HTML_ENTITY_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer(text.length());
        while (matcher.find()) {
            String entity = matcher.group(1);
            String replacement = HTML_ENTITIES.getOrDefault(entity, matcher.group(0));
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static List<String> extractValidTokens(String normalized, int limit) {
        if (normalized == null || normalized.isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(normalized);
        while (matcher.find() && tokens.size() < limit) {
            String token = matcher.group();
            if (isValidToken(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private static boolean isValidToken(String token) {
        if (token.length() < 2 || STOPWORDS.contains(token)) {
            return false;
        }
        boolean hasLetter = false;
        boolean allDigits = true;
        for (int i = 0; i < token.length(); i++) {
            char ch = token.charAt(i);
            if (ch >= 'a' && ch <= 'z') {
                hasLetter = true;
                allDigits = false;
            } else if (ch < '0' || ch > '9') {
                // Underscore or other valid token char: not pure digits
                allDigits = false;
            }
        }
        // Drop pure numeric tokens and underscore-only noise tokens
        return !allDigits && (hasLetter || containsDigit(token));
    }

    private static boolean containsDigit(String token) {
        for (int i = 0; i < token.length(); i++) {
            char ch = token.charAt(i);
            if (ch >= '0' && ch <= '9') {
                return true;
            }
        }
        return false;
    }

    private static void accumulateTerms(List<String> tokens, int weight, Map<String, Integer> tf) {
        for (int i = 0; i < tokens.size(); i++) {
            String unigram = tokens.get(i);
            tf.merge(unigram, weight, Integer::sum);
            if (i + 1 < tokens.size()) {
                String bigram = unigram + "_" + tokens.get(i + 1);
                tf.merge(bigram, weight, Integer::sum);
            }
        }
    }
}
