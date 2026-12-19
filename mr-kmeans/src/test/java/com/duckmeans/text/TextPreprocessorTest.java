package com.duckmeans.text;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextPreprocessorTest {

    @Test
    void removesPreBlocksAndUrls() {
        String raw = "<p>Caching with Java threads.</p>"
                + "<pre><code>int x = 1; int y = x + 2; secret_pre_token();</code></pre>"
                + "<p>Check https://example.com/a/b?q=1 and http://foo.org/bar for docs.</p>";

        String normalized = TextPreprocessor.cleanHtmlAndNormalize(raw);

        assertFalse(normalized.contains("secret_pre_token"), "<pre> code block must be stripped");
        assertFalse(normalized.contains("example.com"), "HTTPS URL must be stripped");
        assertFalse(normalized.contains("foo.org"), "HTTP URL must be stripped");
        assertTrue(normalized.contains("caching"));
        assertTrue(normalized.contains("java"));
        assertTrue(normalized.contains("threads"));
    }

    @Test
    void keepsShortInlineCodeStripsLongInlineCodeAndUnescapesEntities() {
        String raw = "<p>Use <code>HashMap</code> &amp; &quot;generics&quot; &lt;String&gt; &#39;fast&#39; "
                + "instead of <code>very long inline code snippet exceeding forty chars limit</code>.</p>";

        String normalized = TextPreprocessor.cleanHtmlAndNormalize(raw);

        assertTrue(normalized.contains("hashmap"), "Inline <code> <= 40 chars should be kept");
        assertTrue(normalized.contains("generics"));
        assertTrue(normalized.contains("string"), "Escaped &lt;String&gt; should survive HTML tag stripping");
        assertFalse(normalized.contains("exceeding"), "Inline <code> > 40 chars must be stripped");
        assertFalse(normalized.contains("forty"), "Inline <code> > 40 chars must be stripped");
        assertFalse(normalized.contains("&amp;"));
        assertFalse(normalized.contains("<p>"));
    }

    @Test
    void preservesSpecialTechnicalTermsWithBoundarySafety() {
        String raw = "Comparing C++, C#, F#, ASP.NET, .NET, Node.js, React.js, Angular.js, Vue.js, "
                + "Objective-C, PL/SQL, T-SQL, UTF-8, TCP/IP vs example.net";

        String normalized = TextPreprocessor.cleanHtmlAndNormalize(raw);

        assertTrue(normalized.contains("cpp_lang"));
        assertTrue(normalized.contains("csharp_lang"));
        assertTrue(normalized.contains("fsharp_lang"));
        assertTrue(normalized.contains("aspnet_fw"));
        assertTrue(normalized.contains("dotnet_fw"));
        assertTrue(normalized.contains("nodejs_rt"));
        assertTrue(normalized.contains("reactjs_fw"));
        assertTrue(normalized.contains("angularjs_fw"));
        assertTrue(normalized.contains("vuejs_fw"));
        assertTrue(normalized.contains("objectivec_lang"));
        assertTrue(normalized.contains("plsql_lang"));
        assertTrue(normalized.contains("tsql_lang"));
        assertTrue(normalized.contains("utf8_enc"));
        assertTrue(normalized.contains("tcpip_net"));
        assertTrue(normalized.contains("example.net"), "Domain example.net must not trigger .net replacement");
    }

    @Test
    void weightsTitle2xBody1xCapsBodyAt200TokensAndSeparatesBigrams() {
        String title = "Java Spring";
        StringBuilder body = new StringBuilder("Hibernate JPA query cache");
        for (int i = 0; i < 250; i++) {
            body.append(" tokenword").append(i);
        }

        Map<String, Integer> tf = TextPreprocessor.extractTermFrequencies(title, body.toString());

        assertEquals(2, tf.get("java"));
        assertEquals(2, tf.get("spring"));
        assertEquals(2, tf.get("java_spring"));

        assertEquals(1, tf.get("hibernate"));
        assertEquals(1, tf.get("jpa"));
        assertEquals(1, tf.get("hibernate_jpa"));

        // Title-end ('spring') must not bleed into body-start ('hibernate')
        assertNull(tf.get("spring_hibernate"), "Bigrams must not cross Title/Body boundary");

        // Body has 4 initial tokens + 196 tokenword0..195 = 200 valid tokens; tokenword196+ must be capped
        assertEquals(1, tf.get("tokenword195"));
        assertNull(tf.get("tokenword196"), "Body tokens beyond 200 must be truncated");
    }

    @Test
    void filtersNumericTokensShortTokensAndQaStopwords() {
        String title = "Help please C++ memory leak";
        String body = "Using error 12345 x pointer allocator 999 vector";

        Map<String, Integer> tf = TextPreprocessor.extractTermFrequencies(title, body);

        assertEquals(2, tf.get("cpp_lang"));
        assertEquals(2, tf.get("memory"));
        assertEquals(2, tf.get("leak"));
        assertEquals(2, tf.get("cpp_lang_memory"));
        assertEquals(2, tf.get("memory_leak"));

        assertEquals(1, tf.get("pointer"));
        assertEquals(1, tf.get("allocator"));
        assertEquals(1, tf.get("vector"));
        assertEquals(1, tf.get("pointer_allocator"));
        assertEquals(1, tf.get("allocator_vector"));

        assertNull(tf.get("help"));
        assertNull(tf.get("please"));
        assertNull(tf.get("using"));
        assertNull(tf.get("error"));
        assertNull(tf.get("12345"));
        assertNull(tf.get("999"));
        assertNull(tf.get("x"));
    }

    @Test
    void returnsEmptyMapWhenFewerThanFiveValidUnigramTokens() {
        // 4 valid unigrams total (even though bigrams would exist if not gated)
        Map<String, Integer> tooShort = TextPreprocessor.extractTermFrequencies(
                "Java Spring",
                "Help please hibernate cache 1234"
        );
        assertTrue(tooShort.isEmpty(), "Docs with < 5 valid unigram tokens must return empty map");

        assertTrue(TextPreprocessor.extractTermFrequencies(null, null).isEmpty());
        assertTrue(TextPreprocessor.extractTermFrequencies("", "   ").isEmpty());
    }
}
