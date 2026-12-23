package dev.liquidcatmofu.resourcereloadguard.lang;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LangFilesTest {
    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

    private Map<String, String> loadLang(String code) throws Exception {
        String resource = "/assets/resource_reload_guard/lang/" + code + ".json";
        try (InputStream stream = getClass().getResourceAsStream(resource)) {
            assertNotNull(stream, "Missing language file: " + resource);
            Map<String, String> map = GSON.fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), MAP_TYPE);
            assertNotNull(map, "Empty language file: " + resource);
            return map;
        }
    }

    @Test void allLanguagesHaveIdenticalNonEmptyKeys() throws Exception {
        Map<String, String> en = loadLang("en_us");
        Map<String, String> ja = loadLang("ja_jp");
        Map<String, String> zh = loadLang("zh_cn");

        assertFalse(en.isEmpty());
        assertEquals(en.keySet(), ja.keySet(), "ja_jp.json keys must match en_us.json");
        assertEquals(en.keySet(), zh.keySet(), "zh_cn.json keys must match en_us.json");

        for (Map.Entry<String, String> entry : zh.entrySet()) {
            assertNotNull(entry.getValue(), "Null zh_cn value for " + entry.getKey());
            assertFalse(entry.getValue().trim().isEmpty(), "Blank zh_cn value for " + entry.getKey());
        }
    }
}
