package dev.nstut.questweft.refined_storage;

import java.util.regex.Pattern;

final class StockFilter {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private StockFilter() {}

    static boolean item(String text) {
        return !"minecraft:air".equals(text) && ID.matcher(text).matches();
    }

    static boolean fluid(String text) {
        return !"minecraft:empty".equals(text) && (ID.matcher(text).matches() || LEGACY.matcher(text).matches());
    }

    private static final Pattern LEGACY = Pattern.compile("[a-z0-9_./-]+");
}
