package lms.ds;

import java.util.Comparator;

/**
 * DSA TOPIC: HEAPS
 * Array-based binary max-heap (priority queue).
 * Used to rank overdue loans (most overdue first) and the most borrowed books.
 *
 * insert / extractMax: O(log n)    peek: O(1)
 */
public class MaxHeap<T> {
    private Object[] a = new Object[16];
    private int size = 0;
    private final Comparator<? super T> cmp;

    public MaxHeap(Comparator<? super T> cmp) { this.cmp = cmp; }

    public void insert(T value) {
        if (size == a.length) {
            Object[] bigger = new Object[a.length * 2];
            for (int i = 0; i < size; i++) bigger[i] = a[i];
            a = bigger;
        }
        a[size] = value;
        siftUp(size++);
    }

    @SuppressWarnings("unchecked")
    public T peek() {
        if (size == 0) throw new IllegalStateException("Heap is empty");
        return (T) a[0];
    }

    @SuppressWarnings("unchecked")
    public T extractMax() {
        if (size == 0) throw new IllegalStateException("Heap is empty");
        T top = (T) a[0];
        a[0] = a[--size];
        a[size] = null;
        if (size > 0) siftDown(0);
        return top;
    }

    public boolean isEmpty() { return size == 0; }
    public int size() { return size; }

    @SuppressWarnings("unchecked")
    private int compare(int i, int j) { return cmp.compare((T) a[i], (T) a[j]); }

    private void swap(int i, int j) { Object t = a[i]; a[i] = a[j]; a[j] = t; }

    private void siftUp(int i) {
        while (i > 0) {
            int parent = (i - 1) / 2;
            if (compare(i, parent) <= 0) break;
            swap(i, parent);
            i = parent;
        }
    }

    private void siftDown(int i) {
        while (true) {
            int l = 2 * i + 1, r = l + 1, largest = i;
            if (l < size && compare(l, largest) > 0) largest = l;
            if (r < size && compare(r, largest) > 0) largest = r;
            if (largest == i) return;
            swap(i, largest);
            i = largest;
        }
    }
}
