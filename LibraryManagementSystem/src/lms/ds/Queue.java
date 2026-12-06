package lms.ds;

import java.util.Iterator;

/**
 * DSA TOPIC: QUEUES (FIFO)
 * Used for the per-book waitlist at the counter: when every copy is
 * borrowed, walk-in borrowers line up and are served first come, first served.
 * enqueue / dequeue / peek are O(1) (backed by our LinkedList).
 */
public class Queue<T> implements Iterable<T> {
    private final LinkedList<T> list = new LinkedList<>();

    public void enqueue(T value) { list.addLast(value); }
    /** Put someone back at the very front (used when an undo restores their place). */
    public void enqueueFront(T value) { list.addFirst(value); }
    public T dequeue() {
        if (list.isEmpty()) throw new IllegalStateException("Queue is empty");
        return list.removeFirst();
    }
    public T peek() {
        if (list.isEmpty()) throw new IllegalStateException("Queue is empty");
        return list.peekFirst();
    }
    public boolean remove(T value) { return list.remove(value); }
    public boolean contains(T value) { return list.contains(value); }
    public boolean isEmpty() { return list.isEmpty(); }
    public int size() { return list.size(); }

    @Override
    public Iterator<T> iterator() { return list.iterator(); }
}
