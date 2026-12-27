package dev.nstut.questweft.refined_storage;

import java.util.Collection;
import java.util.function.Function;

/** Read the requested final output once per job. Never inspect intermediate ingredients. */
final class JobRequests {
    private JobRequests() {}

    static <J, T> long count(Collection<J> tasks, T filter, Function<J, T> requestedItem) {
        if (filter == null) return tasks.size();
        long matches = 0;
        for (J task : tasks) {
            if (requestedItem.apply(task) == filter) matches++;
        }
        return matches;
    }
}
