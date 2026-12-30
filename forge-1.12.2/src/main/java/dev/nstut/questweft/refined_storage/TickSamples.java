package dev.nstut.questweft.refined_storage;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;

/** Server-thread only. Values never hold a reference to a network or block entity. */
final class TickSamples<N> {
    private final Map<N, Map<String, Long>> readings = new WeakHashMap<>();
    private long tick;

    void clear() { readings.clear(); }

    long get(N network, long now, String metric, LongSupplier read) {
        if (now != tick) {
            tick = now;
            readings.clear();
        }
        Map<String, Long> current = readings.computeIfAbsent(network, key -> new HashMap<>());
        return current.computeIfAbsent(metric, key -> read.getAsLong());
    }

    static long add(long total, long next) {
        return total < 0 || next < 0 || total > Long.MAX_VALUE - next ? -1 : total + next;
    }

    static long percent(long used, long capacity) {
        if (capacity <= 0 || used < 0 || used > capacity) return -1;
        if (used <= Long.MAX_VALUE / 100) return used * 100 / capacity;
        return BigInteger.valueOf(used).multiply(BigInteger.valueOf(100))
                .divide(BigInteger.valueOf(capacity)).longValueExact();
    }
}
