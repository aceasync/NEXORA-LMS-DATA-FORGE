package lms.ds;

/**
 * DSA TOPIC: HASHING
 * Hash table with separate chaining (each bucket is a chain of entries).
 * Keys are Strings (ISBN or borrower ID). Gives O(1) average lookup by ISBN.
 * The table doubles and re-hashes when the load factor passes 0.75.
 */
public class HashTable<V> {
    private static class Entry<V> {
        final String key;
        V value;
        Entry<V> next;
        Entry(String key, V value, Entry<V> next) { this.key = key; this.value = value; this.next = next; }
    }

    private Entry<V>[] buckets;
    private int size = 0;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public HashTable() {
        buckets = (Entry<V>[]) new Entry[16];
    }

    /** Polynomial rolling hash: h = h*31 + char. */
    private static int index(String key, int capacity) {
        int h = 0;
        for (int i = 0; i < key.length(); i++) h = 31 * h + key.charAt(i);
        return (h & 0x7fffffff) % capacity;
    }

    public void put(String key, V value) {
        int i = index(key, buckets.length);
        for (Entry<V> e = buckets[i]; e != null; e = e.next) {
            if (e.key.equals(key)) { e.value = value; return; }
        }
        buckets[i] = new Entry<>(key, value, buckets[i]);
        size++;
        if (size > buckets.length * 0.75) resize();
    }

    public V get(String key) {
        int i = index(key, buckets.length);
        for (Entry<V> e = buckets[i]; e != null; e = e.next) {
            if (e.key.equals(key)) return e.value;
        }
        return null;
    }

    public boolean containsKey(String key) { return get(key) != null; }

    public V remove(String key) {
        int i = index(key, buckets.length);
        Entry<V> prev = null;
        for (Entry<V> e = buckets[i]; e != null; prev = e, e = e.next) {
            if (e.key.equals(key)) {
                if (prev == null) buckets[i] = e.next; else prev.next = e.next;
                size--;
                return e.value;
            }
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void resize() {
        Entry<V>[] old = buckets;
        buckets = (Entry<V>[]) new Entry[old.length * 2];
        for (Entry<V> head : old) {
            for (Entry<V> e = head; e != null; e = e.next) {
                int i = index(e.key, buckets.length);
                buckets[i] = new Entry<>(e.key, e.value, buckets[i]);
            }
        }
    }

    public DynamicArray<V> values() {
        DynamicArray<V> out = new DynamicArray<>();
        for (Entry<V> head : buckets)
            for (Entry<V> e = head; e != null; e = e.next) out.add(e.value);
        return out;
    }

    public int size() { return size; }
    public int bucketCount() { return buckets.length; }

    public int longestChain() {
        int max = 0;
        for (Entry<V> head : buckets) {
            int len = 0;
            for (Entry<V> e = head; e != null; e = e.next) len++;
            if (len > max) max = len;
        }
        return max;
    }
}
