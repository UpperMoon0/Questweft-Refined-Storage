package dev.nstut.questweft.refined_storage;

import java.lang.ref.WeakReference;

/** Twenty completed ticks, plus the currently open tick. */
final class TransferWindow {
    private WeakReference<Object> grid = new WeakReference<>(null);
    private final long[] times = new long[21];
    private final long[] amounts = new long[21];

    void add(Object owner, long now, long amount) {
        if (amount <= 0) return;
        if (grid.get() != owner) {
            grid = new WeakReference<>(owner);
            java.util.Arrays.fill(amounts, 0);
        }
        int bucket = (int) Math.floorMod(now, (long) times.length);
        if (times[bucket] != now) {
            times[bucket] = now;
            amounts[bucket] = 0;
        }
        long old = amounts[bucket];
        amounts[bucket] = old < 0 || amount > Long.MAX_VALUE - old ? -1 : old + amount;
    }

    long read(Object owner, long now) {
        if (grid.get() != owner) return 0;
        long total = 0;
        for (int i = 0; i < times.length; i++) {
            if (times[i] >= now || times[i] < now - 20) continue;
            if (amounts[i] < 0 || amounts[i] > Long.MAX_VALUE - total) return -1;
            total += amounts[i];
        }
        return total;
    }
}
