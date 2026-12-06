package lms.ds;

/**
 * DSA TOPIC: ARRAYS
 * A resizable array built from scratch on top of a plain Object[].
 * Used as the main book inventory and as the result container for searches.
 *
 * add()      amortized O(1)  (array doubles when full)
 * get/set()  O(1)
 * removeAt() O(n)            (elements shift left)
 */
public class DynamicArray<T> {
    private Object[] data = new Object[8];
    private int size = 0;

    public void add(T value) {
        if (size == data.length) {
            Object[] bigger = new Object[data.length * 2];
            for (int i = 0; i < size; i++) bigger[i] = data[i];
            data = bigger;
        }
        data[size++] = value;
    }

    @SuppressWarnings("unchecked")
    public T get(int index) {
        checkIndex(index);
        return (T) data[index];
    }

    public void set(int index, T value) {
        checkIndex(index);
        data[index] = value;
    }

    @SuppressWarnings("unchecked")
    public T removeAt(int index) {
        checkIndex(index);
        T removed = (T) data[index];
        for (int i = index; i < size - 1; i++) data[i] = data[i + 1];
        data[--size] = null;
        return removed;
    }

    /** Linear scan; returns -1 when not found. */
    public int indexOf(T value) {
        for (int i = 0; i < size; i++) {
            if (data[i] == value || (data[i] != null && data[i].equals(value))) return i;
        }
        return -1;
    }

    public DynamicArray<T> copy() {
        DynamicArray<T> c = new DynamicArray<>();
        for (int i = 0; i < size; i++) c.add(get(i));
        return c;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    private void checkIndex(int i) {
        if (i < 0 || i >= size) throw new IndexOutOfBoundsException("Index " + i + ", size " + size);
    }
}
