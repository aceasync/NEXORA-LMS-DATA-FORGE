package lms.ds;

/**
 * DSA TOPICS: TREES + RECURSION
 * Binary search tree keyed by String (lower-cased title + ISBN).
 * Every operation is written recursively.
 *
 * insert / remove / find: O(h)  (h = tree height, ~log n when balanced)
 * inOrder: O(n) and returns keys in sorted order.
 * collectPrefix: skips whole subtrees that cannot contain a match.
 */
public class BinarySearchTree<V> {
    private class Node {
        String key;
        V value;
        Node left, right;
        Node(String key, V value) { this.key = key; this.value = value; }
    }

    private Node root;
    private int size = 0;

    public void insert(String key, V value) { root = insert(root, key, value); }

    private Node insert(Node n, String key, V value) {
        if (n == null) { size++; return new Node(key, value); }
        int c = key.compareTo(n.key);
        if (c < 0) n.left = insert(n.left, key, value);
        else if (c > 0) n.right = insert(n.right, key, value);
        else n.value = value;
        return n;
    }

    public void remove(String key) { root = remove(root, key); }

    private Node remove(Node n, String key) {
        if (n == null) return null;
        int c = key.compareTo(n.key);
        if (c < 0) n.left = remove(n.left, key);
        else if (c > 0) n.right = remove(n.right, key);
        else {
            size--;
            if (n.left == null) return n.right;
            if (n.right == null) return n.left;
            Node successor = n.right;               // smallest node in right subtree
            while (successor.left != null) successor = successor.left;
            n.key = successor.key;
            n.value = successor.value;
            n.right = removeMin(n.right);
        }
        return n;
    }

    private Node removeMin(Node n) {
        if (n.left == null) return n.right;
        n.left = removeMin(n.left);
        return n;
    }

    public V find(String key) { return find(root, key); }

    private V find(Node n, String key) {
        if (n == null) return null;
        int c = key.compareTo(n.key);
        if (c == 0) return n.value;
        return c < 0 ? find(n.left, key) : find(n.right, key);
    }

    /** Every value whose key starts with prefix, in alphabetical order. */
    public DynamicArray<V> collectPrefix(String prefix) {
        DynamicArray<V> out = new DynamicArray<>();
        collectPrefix(root, prefix, out);
        return out;
    }

    private void collectPrefix(Node n, String prefix, DynamicArray<V> out) {
        if (n == null) return;
        if (n.key.startsWith(prefix)) {
            collectPrefix(n.left, prefix, out);
            out.add(n.value);
            collectPrefix(n.right, prefix, out);
        } else if (n.key.compareTo(prefix) < 0) {
            collectPrefix(n.right, prefix, out);     // everything on the left is even smaller
        } else {
            collectPrefix(n.left, prefix, out);      // everything on the right is even bigger
        }
    }

    /** All values in sorted key order. */
    public DynamicArray<V> inOrder() {
        DynamicArray<V> out = new DynamicArray<>();
        inOrder(root, out);
        return out;
    }

    private void inOrder(Node n, DynamicArray<V> out) {
        if (n == null) return;
        inOrder(n.left, out);
        out.add(n.value);
        inOrder(n.right, out);
    }

    public int height() { return height(root); }
    private int height(Node n) {
        if (n == null) return 0;
        return 1 + Math.max(height(n.left), height(n.right));
    }

    public int size() { return size; }
}
