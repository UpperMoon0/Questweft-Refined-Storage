package dev.nstut.questweft.refined_storage;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class DiskTotals {
    private final Map<UUID, long[]> seen = new HashMap<>();
    private long used, capacity;
    private boolean invalid;

    void add(UUID id, long stored, long size) {
        long[] previous = seen.putIfAbsent(id, new long[]{stored, size});
        if (id == null || stored < 0 || (size >= 0 && stored > size)) invalid = true;
        if (previous != null) {
            if (previous[0] != stored || previous[1] != size) invalid = true;
            return;
        }
        used = TickSamples.add(used, stored);
        capacity = TickSamples.add(capacity, size);
    }

    long read(String metric) {
        if (invalid) return -1;
        switch (metric) {
            case "disks": return seen.size();
            case "disk_used": return used;
            case "disk_capacity": return capacity;
            case "disk_percent": return TickSamples.percent(used, capacity);
            default: return -1;
        }
    }
}
