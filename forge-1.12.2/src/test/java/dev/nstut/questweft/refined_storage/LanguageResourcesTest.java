package dev.nstut.questweft.refined_storage;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.Test;
import static org.junit.Assert.*;

public class LanguageResourcesTest {
    @Test public void lowercaseLocaleRequiresPackFormatThree() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        try (InputStreamReader meta = new InputStreamReader(loader.getResourceAsStream("pack.mcmeta"), StandardCharsets.UTF_8)) {
            assertEquals(3, new JsonParser().parse(meta).getAsJsonObject()
                    .getAsJsonObject("pack").get("pack_format").getAsInt());
        }
        String name = "assets/questweft_refined_storage/lang/en_us.lang";
        try (InputStreamReader locale = new InputStreamReader(loader.getResourceAsStream(name), StandardCharsets.UTF_8)) {
            Properties labels = new Properties();
            labels.load(locale);
            for (String task : new String[] {"online", "item_stock", "patterns", "internal_craft"}) {
                String label = labels.getProperty("ftbquests.task.questweft_refined_storage." + task);
                assertNotNull(task, label);
                assertFalse(label.trim().isEmpty());
            }
        }
    }
}
