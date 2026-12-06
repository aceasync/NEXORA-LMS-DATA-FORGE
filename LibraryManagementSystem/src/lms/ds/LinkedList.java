package lms.ds;

import java.util.Iterator;

/**
 * DSA TOPIC: LINKED LISTS
 * Singly linked list with head and tail pointers.
 * Used for borrowing history (global and per borrower, newest first).
 * It is also the engine underneath our Stack and Queue.
 *
 * addFirst/addLast/removeFirst O(1), remove(value) O(n)
 */
public class LinkedList<T> implements Iterable<T> {
    private static class Node<T> {
        T value;
        Node<T> next;
        Node(T value) { this.value = value; }
    }

    private Node<T> head, tail;
    private int size = 0;

    public void addFirst(T value) {
        Node<T> n = new Node<>(value);
        n.next = head;
        head = n;
        if (tail == null) tail = n;
        size++;
    }

    public void addLast(T value) {
        Node<T> n = new Node<>(value);
        if (tail == null) head = tail = n;
        else { tail.next = n; tail = n; }
        size++;
    }

    public T removeFirst() {
        if (head == null) throw new IllegalStateException("List is empty");
        T v = head.value;
        head = head.next;
        if (head == null) tail = null;
        size--;
        return v;
    }

    public T peekFirst() {
        if (head == null) throw new IllegalStateException("List is empty");
        return head.value;
    }

    /** Removes the first node whose value equals the argument. */
    public boolean remove(T value) {
        Node<T> prev = null, cur = head;
        while (cur != null) {
            if (cur.value == value || cur.value.equals(value)) {
                if (prev == null) head = cur.next; else prev.next = cur.next;
                if (cur == tail) tail = prev;
                size--;
                return true;
            }
            prev = cur;
            cur = cur.next;
        }
        return false;
    }

    public boolean contains(T value) {
        for (T v : this) if (v == value || v.equals(value)) return true;
        return false;
    }

    public void clear() { head = tail = null; size = 0; }
    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<T>() {
            private Node<T> cur = head;
            public boolean hasNext() { return cur != null; }
            public T next() { T v = cur.value; cur = cur.next; return v; }
        };
    }
}
