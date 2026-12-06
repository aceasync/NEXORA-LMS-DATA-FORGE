package lms.ds;

/**
 * DSA TOPICS: SEARCHING + RECURSION
 * Recursive binary search on a SORTED DynamicArray.
 * lowerBound returns the first index whose item is >= the target, so we can
 * jump straight to the first book of a category and read forward from there.
 * O(log n).
 */
public final class Searcher {
    private Searcher() {}

    /** Compares an array item against the (hidden) target: negative if item < target. */
    public interface Probe<T> {
        int compareToTarget(T item);
    }

    public static <T> int lowerBound(DynamicArray<T> sorted, Probe<T> probe) {
        return lowerBound(sorted, probe, 0, sorted.size());
    }

    private static <T> int lowerBound(DynamicArray<T> a, Probe<T> p, int lo, int hi) {
        if (lo >= hi) return lo;                    // base case: range is empty
        int mid = (lo + hi) >>> 1;
        if (p.compareToTarget(a.get(mid)) < 0) return lowerBound(a, p, mid + 1, hi);
        return lowerBound(a, p, lo, mid);
    }
}
