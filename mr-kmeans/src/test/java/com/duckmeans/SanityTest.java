package com.duckmeans;

import com.google.gson.Gson;
import org.apache.commons.csv.CSVFormat;
import org.apache.hadoop.io.Text;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.jfree.chart.ChartFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SanityTest {

    @Test
    void javaVersionAndDependenciesLoad() throws Exception {
        assertTrue(System.getProperty("java.version").startsWith("1.8"));
        assertNotNull(CSVFormat.DEFAULT);
        assertNotNull(new Gson());
        assertNotNull(new Text("duckmeans"));
        assertNotNull(ChartFactory.class);
        try (XWPFDocument doc = new XWPFDocument()) {
            assertNotNull(doc);
        }
    }
}
