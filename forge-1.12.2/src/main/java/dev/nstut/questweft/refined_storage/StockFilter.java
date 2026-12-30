package dev.nstut.questweft.refined_storage;

import java.util.regex.Pattern;

final class StockFilter {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private StockFilter() {}

    static int metadata(String filter) {
        int separator = filter.indexOf('@');
        if (separator < 0) return 0;
        String value = filter.substring(separator + 1);
        if (!value.matches("[0-9]{1,5}")) return -1;
        int metadata = Integer.parseInt(value);
        return metadata <= 32767 ? metadata : -1;
    }

    static boolean disk(String filter) {
        MediumFilter selection = MediumFilter.parse(filter);
        if (selection == null) return false;
        filter = selection.id;
        int tier = metadata(filter);
        if (tier < 0 || tier > 4) return false;
        String id = filter.split("@", -1)[0];
        return id.equals("refinedstorage:storage_disk") || id.equals("refinedstorage:fluid_storage_disk");
    }

    static boolean item(String text) {
        return !"minecraft:air".equals(text) && ID.matcher(text).matches();
    }

    static boolean fluid(String text) {
        return !"minecraft:empty".equals(text) && (ID.matcher(text).matches() || LEGACY.matcher(text).matches());
    }

    private static final Pattern LEGACY = Pattern.compile("[a-z0-9_./-]+");
}
