package lms.ds;

import java.util.Comparator;

/**
 * DSA TOPICS: SORTING + RECURSION
 *  - mergeSort: stable, always O(n log n). Used for category / title sorting.
 *  - quickSort: average O(n log n), in place. Used for ISBN and popularity sorting.
 * Both are recursive and work on our own DynamicArray.
 */
public final class Sorter {
    private Sorter() {}

    // ---------------------------------------------------------------- merge sort
    @SuppressWarnings("unchecked")
    public static <T> void mergeSort(DynamicArray<T> list, Comparator<? super T> cmp) {
        int n = list.size();
        if (n < 2) return;
        Object[] a = toObjects(list);
        Object[] tmp = new Object[n];
        mergeSort(a, tmp, 0, n - 1, (Comparator<Object>) cmp);
        fromObjects(list, a);
    }

    private static void mergeSort(Object[] a, Object[] tmp, int lo, int hi, Comparator<Object> cmp) {
        if (lo >= hi) return;                       // base case: 0 or 1 element
        int mid = (lo + hi) >>> 1;
        mergeSort(a, tmp, lo, mid, cmp);
        mergeSort(a, tmp, mid + 1, hi, cmp);
        int i = lo, j = mid + 1, k = lo;
        while (i <= mid && j <= hi) {
            if (cmp.compare(a[i], a[j]) <= 0) tmp[k++] = a[i++];   // <= keeps it stable
            else tmp[k++] = a[j++];
        }
        while (i <= mid) tmp[k++] = a[i++];
        while (j <= hi) tmp[k++] = a[j++];
        for (k = lo; k <= hi; k++) a[k] = tmp[k];
    }

    // ---------------------------------------------------------------- quick sort
    @SuppressWarnings("unchecked")
    public static <T> void quickSort(DynamicArray<T> list, Comparator<? super T> cmp) {
        int n = list.size();
        if (n < 2) return;
        Object[] a = toObjects(list);
        quickSort(a, 0, n - 1, (Comparator<Object>) cmp);
        fromObjects(list, a);
    }

    private static void quickSort(Object[] a, int lo, int hi, Comparator<Object> cmp) {
        if (lo >= hi) return;
        Object pivot = a[(lo + hi) >>> 1];          // middle pivot avoids worst case on sorted input
        int i = lo, j = hi;
        while (i <= j) {
            while (cmp.compare(a[i], pivot) < 0) i++;
            while (cmp.compare(a[j], pivot) > 0) j--;
            if (i <= j) {
                Object t = a[i]; a[i] = a[j]; a[j] = t;
                i++; j--;
            }
        }
        quickSort(a, lo, j, cmp);
        quickSort(a, i, hi, cmp);
    }

    // ---------------------------------------------------------------- helpers
    private static <T> Object[] toObjects(DynamicArray<T> list) {
        Object[] a = new Object[list.size()];
        for (int i = 0; i < a.length; i++) a[i] = list.get(i);
        return a;
    }

    @SuppressWarnings("unchecked")
    private static <T> void fromObjects(DynamicArray<T> list, Object[] a) {
        for (int i = 0; i < a.length; i++) list.set(i, (T) a[i]);
    }
}
