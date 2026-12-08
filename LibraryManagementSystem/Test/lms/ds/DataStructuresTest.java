package lms.ds;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Comparator;
import org.junit.jupiter.api.Test;

class DataStructuresTest {

    // ---------------- Stack (LIFO) ----------------
    @Test
    void stackPopsLastPushedFirst() {
        Stack<Integer> s = new Stack<>();
        s.push(1);
        s.push(2);
        s.push(3);
        assertEquals(3, s.pop());
        assertEquals(2, s.pop());
        assertEquals(1, s.pop());
        assertTrue(s.isEmpty());
    }

    // ---------------- Queue (FIFO) ----------------
    @Test
    void queueServesFirstInFirstOut() {
        Queue<String> q = new Queue<>();
        q.enqueue("B001");
        q.enqueue("B002");
        q.enqueue("B003");
        assertEquals("B001", q.dequeue());
        assertEquals("B002", q.peek());
        assertEquals(2, q.size());
    }

    // ---------------- Linked list ----------------
    @Test
    void linkedListAddFirstAndLast() {
        LinkedList<String> list = new LinkedList<>();
        list.addLast("b");
        list.addFirst("a");
        list.addLast("c");
        assertEquals(3, list.size());
        assertEquals("a", list.peekFirst());
        assertTrue(list.contains("c"));
        assertTrue(list.remove("b"));
        assertFalse(list.contains("b"));
    }

    // ---------------- Dynamic array ----------------
    @Test
    void dynamicArrayGrowsBeyondInitialSize() {
        DynamicArray<Integer> a = new DynamicArray<>();
        for (int i = 0; i < 100; i++) a.add(i);
        assertEquals(100, a.size());
        assertEquals(0, a.get(0));
        assertEquals(99, a.get(99));
        assertEquals(50, a.removeAt(50));
        assertEquals(99, a.size());
    }

    // ---------------- Hash table ----------------
    @Test
    void hashTablePutGetRemove() {
        HashTable<String> h = new HashTable<>();
        h.put("9780132350884", "Clean Code");
        assertEquals("Clean Code", h.get("9780132350884"));
        assertNull(h.get("0000000000000"));
        h.remove("9780132350884");
        assertFalse(h.containsKey("9780132350884"));
    }

    @Test
    void hashTableKeepsEveryKeyAfterResize() {
        HashTable<Integer> h = new HashTable<>();
        int startBuckets = h.bucketCount();
        for (int i = 0; i < 500; i++) h.put("key" + i, i);   // forces collisions and resizing
        assertEquals(500, h.size());
        assertTrue(h.bucketCount() > startBuckets, "table should have resized");
        for (int i = 0; i < 500; i++) assertEquals(i, h.get("key" + i));
    }

    // ---------------- Binary search tree ----------------
    @Test
    void bstInOrderIsSorted() {
        BinarySearchTree<String> t = new BinarySearchTree<>();
        String[] keys = {"mango", "apple", "zebra", "banana", "cherry"};
        for (String k : keys) t.insert(k, k);
        DynamicArray<String> out = t.inOrder();
        String[] expected = {"apple", "banana", "cherry", "mango", "zebra"};
        assertEquals(expected.length, out.size());
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], out.get(i));
        assertEquals("cherry", t.find("cherry"));
    }

    // ---------------- Max heap ----------------
    @Test
    void heapExtractsLargestFirst() {
        MaxHeap<Integer> heap = new MaxHeap<>(Comparator.naturalOrder());
        int[] values = {5, 1, 9, 3, 7};
        for (int v : values) heap.insert(v);
        assertEquals(9, heap.extractMax());
        assertEquals(7, heap.extractMax());
        assertEquals(5, heap.extractMax());
    }

    // ---------------- Sorting ----------------
    private static DynamicArray<Integer> sample() {
        DynamicArray<Integer> a = new DynamicArray<>();
        int[] v = {42, 7, 19, 3, 88, 1, 56, 7};
        for (int x : v) a.add(x);
        return a;
    }

    private static void assertSorted(DynamicArray<Integer> a) {
        for (int i = 1; i < a.size(); i++) assertTrue(a.get(i - 1) <= a.get(i), "not sorted at " + i);
    }

    @Test
    void mergeSortSortsAscending() {
        DynamicArray<Integer> a = sample();
        Sorter.mergeSort(a, Comparator.naturalOrder());
        assertSorted(a);
        assertEquals(8, a.size());
    }

    @Test
    void quickSortSortsAscending() {
        DynamicArray<Integer> a = sample();
        Sorter.quickSort(a, Comparator.naturalOrder());
        assertSorted(a);
        assertEquals(8, a.size());
    }

    // ---------------- Recursive binary search ----------------
    @Test
    void lowerBoundFindsFirstIndexNotLessThanTarget() {
        DynamicArray<Integer> a = new DynamicArray<>();
        int[] v = {10, 20, 30, 30, 40};
        for (int x : v) a.add(x);
        assertEquals(2, Searcher.lowerBound(a, item -> Integer.compare(item, 30)));
        assertEquals(0, Searcher.lowerBound(a, item -> Integer.compare(item, 5)));
        assertEquals(5, Searcher.lowerBound(a, item -> Integer.compare(item, 99)));
    }
}
