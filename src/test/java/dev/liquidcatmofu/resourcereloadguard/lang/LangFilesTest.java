package dev.liquidcatmofu.resourcereloadguard.lang;

import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LangFilesTest {
    private Map<String, String> loadLang(String code) throws Exception {
        String resource = "/assets/resource_reload_guard/lang/" + code + ".lang";
        Map<String, String> map = new LinkedHashMap<>();
        try (InputStream stream = getClass().getResourceAsStream(resource)) {
            assertNotNull(stream, "Missing language file: " + resource);
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int eq = line.indexOf('=');
                assertTrue(eq > 0, "Invalid lang line in " + code + ": " + line);
                map.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        return map;
    }

    @Test void allLanguagesHaveIdenticalNonEmptyKeys() throws Exception {
        Map<String, String> en = loadLang("en_us");
        Map<String, String> ja = loadLang("ja_jp");
        Map<String, String> zh = loadLang("zh_cn");

        assertFalse(en.isEmpty());
        assertEquals(en.keySet(), ja.keySet(), "ja_jp.lang keys must match en_us.lang");
        assertEquals(en.keySet(), zh.keySet(), "zh_cn.lang keys must match en_us.lang");

        for (Map.Entry<String, String> entry : zh.entrySet()) {
            assertNotNull(entry.getValue(), "Null zh_cn value for " + entry.getKey());
            assertFalse(entry.getValue().trim().isEmpty(), "Blank zh_cn value for " + entry.getKey());
        }
    }
}
