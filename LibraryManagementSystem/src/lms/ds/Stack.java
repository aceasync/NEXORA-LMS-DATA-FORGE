package lms.ds;

/**
 * DSA TOPIC: STACKS (LIFO)
 * Used for the "Undo last borrow/return" feature: the most recent
 * transaction is always the first one to be reversed.
 * push / pop / peek are all O(1) (backed by our LinkedList).
 */
public class Stack<T> {
    private final LinkedList<T> list = new LinkedList<>();

    public void push(T value) { list.addFirst(value); }
    public T pop() {
        if (list.isEmpty()) throw new IllegalStateException("Stack is empty");
        return list.removeFirst();
    }
    public T peek() {
        if (list.isEmpty()) throw new IllegalStateException("Stack is empty");
        return list.peekFirst();
    }
    public boolean isEmpty() { return list.isEmpty(); }
    public int size() { return list.size(); }
    public void clear() { list.clear(); }
}
