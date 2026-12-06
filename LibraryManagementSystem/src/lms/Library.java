package lms;

import java.time.LocalDate;
import java.util.Comparator;

import lms.db.NullStore;
import lms.db.SqliteStore;
import lms.db.Store;
import lms.ds.BinarySearchTree;
import lms.ds.DynamicArray;
import lms.ds.HashTable;
import lms.ds.LinkedList;
import lms.ds.MaxHeap;
import lms.ds.Searcher;
import lms.ds.Sorter;
import lms.ds.Stack;
import lms.model.Book;
import lms.model.BorrowRecord;
import lms.model.Borrower;

/**
 * Core library logic. Each field shows which data structure powers which feature.
 * Invalid operations throw IllegalArgumentException / IllegalStateException
 * with a user-friendly message; the menu (Main) prints it.
 */
public class Library {
    public static final int LOAN_DAYS = 7;
    public static final int MAX_LOANS = 3;
    public static final double FINE_PER_DAY = 5.0;     // pesos per overdue day
    /** Loan periods the librarian can choose at the counter (7 days is the default). */
    public static final int[] LOAN_OPTIONS = {7, 14, 21};

    public enum SortBy { CATEGORY, TITLE, AUTHOR, ISBN, POPULARITY, AVAILABLE }

    private enum ActionType { BORROW, RETURN }

    private static class Action {
        final ActionType type;
        final BorrowRecord record;
        final boolean wasOnWaitlist;
        Action(ActionType type, BorrowRecord record, boolean wasOnWaitlist) {
            this.type = type; this.record = record; this.wasOnWaitlist = wasOnWaitlist;
        }
    }

    // ----- data structures -----
    private final DynamicArray<Book> inventory = new DynamicArray<>();              // ARRAY: the inventory
    private final HashTable<Book> isbnIndex = new HashTable<>();                    // HASHING: ISBN -> Book
    private final BinarySearchTree<Book> titleIndex = new BinarySearchTree<>();     // TREE: title search
    private final HashTable<Borrower> borrowers = new HashTable<>();                // HASHING: ID -> Borrower
    private final LinkedList<BorrowRecord> history = new LinkedList<>();            // LINKED LIST: global history
    private final Stack<Action> undoStack = new Stack<>();                          // STACK: undo
    // Book.waitlist                                                                 // QUEUE: waitlist

    private final Store store;                                                       // DATABASE: saves every change
    private int dayOffset = 0;                                                       // demo helper: days added to the real date
    private int borrowerCounter = 0;

    /** Memory-only library (console menu, quick tests). */
    public Library() { this(new NullStore()); }

    /** Library backed by a database. Everything saved earlier is loaded into the data structures. */
    public Library(Store store) {
        this.store = store;
        loadFromStore();
    }

    /** True when the database is empty, so the sample data should be loaded. */
    public boolean isFirstRun() { return store.isEmpty(); }

    private void loadFromStore() {
        try { dayOffset = Integer.parseInt(store.getSetting("day_offset", "0")); } catch (NumberFormatException e) { dayOffset = 0; }

        DynamicArray<Book> books = store.loadBooks();
        for (int i = 0; i < books.size(); i++) {
            Book b = books.get(i);
            inventory.add(b);
            isbnIndex.put(b.getIsbn(), b);
            titleIndex.insert(titleKey(b), b);
        }
        DynamicArray<Borrower> people = store.loadBorrowers();
        for (int i = 0; i < people.size(); i++) {
            Borrower b = people.get(i);
            borrowers.put(b.getId(), b);
            if (b.getId().matches("B\\d+")) borrowerCounter = Math.max(borrowerCounter, Integer.parseInt(b.getId().substring(1)));
        }
        DynamicArray<BorrowRecord> loans = store.loadLoans();           // oldest first, so addFirst leaves newest first
        for (int i = 0; i < loans.size(); i++) {
            BorrowRecord r = loans.get(i);
            history.addFirst(r);
            Borrower br = borrowers.get(r.getBorrowerId());
            if (br != null) {
                br.getHistory().addFirst(r);
                if (r.isActive()) br.setActiveLoans(br.getActiveLoans() + 1);
            }
            Book bk = isbnIndex.get(r.getIsbn());
            if (bk != null && r.isActive()) bk.setAvailableCopies(bk.getAvailableCopies() - 1);
        }
        DynamicArray<String[]> waiting = store.loadWaitlist();
        for (int i = 0; i < waiting.size(); i++) {
            Book bk = isbnIndex.get(waiting.get(i)[0]);
            if (bk != null && borrowers.containsKey(waiting.get(i)[1])) bk.getWaitlist().enqueue(waiting.get(i)[1]);
        }
    }

    // ======================================================== BOOKS
    public Book addBook(String isbn, String title, String author, String category, int copies) {
    	isbn = normIsbn(isbn);
        if (isbn.isEmpty()) isbn = nextLibraryCode();      // a book with no ISBN gets a library code such as NX-00001
        requireText(title, "Title");
        requireText(author, "Author");
        requireText(category, "Category");
        if (copies < 1) throw new IllegalArgumentException("Copies must be at least 1.");
        if (isbnIndex.containsKey(isbn)) throw new IllegalArgumentException("A book with ISBN " + isbn + " already exists.");

        Book b = new Book(isbn, title.trim(), author.trim(), category.trim(), copies);
        store.insertBook(b);
        inventory.add(b);
        isbnIndex.put(isbn, b);
        titleIndex.insert(titleKey(b), b);
        return b;
    }

    /** Blank / null arguments mean "keep the current value"; newTotal <= 0 keeps the current total. */
    public Book editBook(String isbn, String newTitle, String newAuthor, String newCategory, int newTotal) {
        Book b = requireBook(isbn);
        if (newTotal > 0 && newTotal < b.getBorrowedCopies())
            throw new IllegalArgumentException("Total copies cannot be lower than the " + b.getBorrowedCopies() + " copies currently borrowed.");

        titleIndex.remove(titleKey(b));                 // key may change, so re-index
        if (!isBlank(newTitle)) b.setTitle(newTitle.trim());
        if (!isBlank(newAuthor)) b.setAuthor(newAuthor.trim());
        if (!isBlank(newCategory)) b.setCategory(newCategory.trim());
        if (newTotal > 0) {
            int borrowed = b.getBorrowedCopies();
            b.setTotalCopies(newTotal);
            b.setAvailableCopies(newTotal - borrowed);
        }
        titleIndex.insert(titleKey(b), b);
        store.updateBook(b);
        return b;
    }

    public void deleteBook(String isbn) {
        Book b = requireBook(isbn);
        if (b.getBorrowedCopies() > 0)
            throw new IllegalStateException("Cannot delete: " + b.getBorrowedCopies() + " copy/copies are still borrowed.");
        store.deleteBook(b.getIsbn());
        inventory.removeAt(inventory.indexOf(b));
        isbnIndex.remove(b.getIsbn());
        titleIndex.remove(titleKey(b));
        undoStack.clear();                              // old undo steps may point at this book
    }

    // ======================================================== SEARCH & SORT
    /** O(1) average via hash table. Returns null if missing. */
    public Book findByIsbn(String isbn) { return isbnIndex.get(normIsbn(isbn)); }

    /** Title prefix search through the BST (skips whole subtrees). */
    public DynamicArray<Book> searchTitlePrefix(String prefix) {
        return titleIndex.collectPrefix(prefix.trim().toLowerCase());
    }

    /** Fallback: linear scan for titles or authors that contain the text anywhere. */
    public DynamicArray<Book> searchContains(String text) {
        String t = text.trim().toLowerCase();
        DynamicArray<Book> out = new DynamicArray<>();
        for (int i = 0; i < inventory.size(); i++) {
            Book b = inventory.get(i);
            if (b.getTitle().toLowerCase().contains(t) || b.getAuthor().toLowerCase().contains(t)) out.add(b);
        }
        return out;
    }

    /** Returns a sorted COPY, the inventory order itself is untouched. */
    public DynamicArray<Book> sortedBooks(SortBy by) {
        DynamicArray<Book> copy = inventory.copy();
        sortList(copy, by);
        return copy;
    }

    /** Sorts any list of books in place (used by the web search results too). */
    public void sortList(DynamicArray<Book> list, SortBy by) {
        switch (by) {
            case CATEGORY:   Sorter.mergeSort(list, byCategoryThenTitle()); break;
            case TITLE:      Sorter.mergeSort(list, Comparator.comparing((Book b) -> b.getTitle().toLowerCase())); break;
            case AUTHOR:     Sorter.mergeSort(list, Comparator.comparing((Book b) -> b.getAuthor().toLowerCase())); break;
            case ISBN:       Sorter.quickSort(list, Comparator.comparing(Book::getIsbn)); break;
            case AVAILABLE:  Sorter.quickSort(list, (a, b) -> Integer.compare(b.getAvailableCopies(), a.getAvailableCopies())); break;
            case POPULARITY: Sorter.quickSort(list, (a, b) -> Integer.compare(b.getTimesBorrowed(), a.getTimesBorrowed())); break;
        }
    }

    /** Sort by category (merge sort), binary-search the first book of that category, then read forward. */
    public DynamicArray<Book> booksInCategory(String category) {
        final String cat = category.trim();
        DynamicArray<Book> sorted = sortedBooks(SortBy.CATEGORY);
        int i = Searcher.lowerBound(sorted, b -> b.getCategory().compareToIgnoreCase(cat));
        DynamicArray<Book> out = new DynamicArray<>();
        while (i < sorted.size() && sorted.get(i).getCategory().equalsIgnoreCase(cat)) out.add(sorted.get(i++));
        return out;
    }

    public DynamicArray<String> categories() {
        DynamicArray<Book> sorted = sortedBooks(SortBy.CATEGORY);
        DynamicArray<String> out = new DynamicArray<>();
        for (int i = 0; i < sorted.size(); i++) {
            String c = sorted.get(i).getCategory();
            if (out.isEmpty() || !out.get(out.size() - 1).equalsIgnoreCase(c)) out.add(c);
        }
        return out;
    }

    public DynamicArray<Book> allBooks() { return inventory.copy(); }

    // ======================================================== BORROWERS
    /** Console shortcut: a borrower with no email yet, listed as a Student. */
    public Borrower registerBorrower(String name, String email) { return registerBorrower(name, email, "Student"); }

    public Borrower registerBorrower(String name, String email, String type) {
        requireText(name, "Name");
        String mail = cleanEmail(email);
        String kind = isBlank(type) ? "Student" : type.trim();
        if (!Borrower.isValidType(kind)) throw new IllegalArgumentException("Type must be Student, Professor or Guest.");
        if (emailTaken(mail, null)) throw new IllegalArgumentException("A borrower with this email already exists.");

        String id = String.format("B%03d", borrowerCounter + 1);
        Borrower b = new Borrower(id, name.trim(), mail, kind);
        store.insertBorrower(b);
        borrowerCounter++;
        borrowers.put(id, b);
        return b;
    }

    public Borrower editBorrower(String id, String name, String email, String type) {
        Borrower b = requireBorrower(id);
        requireText(name, "Name");
        String mail = cleanEmail(email);
        String kind = isBlank(type) ? b.getType() : type.trim();
        if (!Borrower.isValidType(kind)) throw new IllegalArgumentException("Type must be Student, Professor or Guest.");
        if (emailTaken(mail, b.getId())) throw new IllegalArgumentException("Another borrower already uses this email.");
        b.setName(name.trim());
        b.setEmail(mail);
        b.setType(kind);
        store.updateBorrower(b);
        return b;
    }

    public void deleteBorrower(String id) {
        Borrower b = requireBorrower(id);
        if (b.getActiveLoans() > 0)
            throw new IllegalStateException("Cannot delete: " + b.getName() + " still has " + b.getActiveLoans() + " book(s) out.");
        store.deleteBorrower(b.getId());
        borrowers.remove(b.getId());
        for (int i = 0; i < inventory.size(); i++) inventory.get(i).getWaitlist().remove(b.getId());
        undoStack.clear();
    }

    public Borrower findBorrower(String id) { return borrowers.get(id.trim().toUpperCase()); }

    public DynamicArray<Borrower> allBorrowers() {
        DynamicArray<Borrower> list = borrowers.values();
        Sorter.mergeSort(list, Comparator.comparing(Borrower::getId));
        return list;
    }

    private boolean emailTaken(String email, String exceptId) {
        if (email.isEmpty()) return false;
        DynamicArray<Borrower> all = borrowers.values();
        for (int i = 0; i < all.size(); i++) {
            Borrower b = all.get(i);
            if (!b.getId().equals(exceptId) && b.getEmail().equalsIgnoreCase(email)) return true;
        }
        return false;
    }

    /** Blank email is allowed (stored as empty); anything else must look like an email. */
    private static String cleanEmail(String email) {
        String e = email == null ? "" : email.trim();
        if (!e.isEmpty() && !e.matches("\\S+@\\S+\\.\\S+")) throw new IllegalArgumentException("Please enter a valid email address.");
        return e;
    }

    // ======================================================== BORROW / RETURN
    public BorrowRecord borrowBook(String isbn, String borrowerId) { return borrowBook(isbn, borrowerId, LOAN_DAYS); }

    public BorrowRecord borrowBook(String isbn, String borrowerId, int days) {
        Book book = requireBook(isbn);
        Borrower br = requireBorrower(borrowerId);
        if (days != 7 && days != 14 && days != 21) throw new IllegalArgumentException("Loan period must be 7, 14 or 21 days.");

        if (hasOverdueLoan(br))
            throw new IllegalStateException(br.getName() + " has an overdue book. Return it first.");
        if (br.getActiveLoans() >= MAX_LOANS)
            throw new IllegalStateException(br.getName() + " already has the maximum of " + MAX_LOANS + " books.");
        if (activeLoan(br, book.getIsbn()) != null)
            throw new IllegalStateException(br.getName() + " already borrowed this book.");
        if (book.getAvailableCopies() < 1)
            throw new IllegalStateException("No copies available. You can join the waitlist.");

        boolean wasOnWaitlist = false;
        if (!book.getWaitlist().isEmpty()) {
            if (!book.getWaitlist().peek().equals(br.getId()))
                throw new IllegalStateException("A waitlist is active. Next in line: " + book.getWaitlist().peek() + ".");
            wasOnWaitlist = true;
        }

        BorrowRecord rec = new BorrowRecord(book.getIsbn(), book.getTitle(), br.getId(), br.getName(),
                today(), today().plusDays(days));
        store.insertLoan(rec);                          // save first: if this fails nothing else changes
        if (wasOnWaitlist) {
            book.getWaitlist().dequeue();
            store.saveWaitlist(book.getIsbn(), book.getWaitlist());
        }
        history.addFirst(rec);
        br.getHistory().addFirst(rec);
        br.setActiveLoans(br.getActiveLoans() + 1);
        book.setAvailableCopies(book.getAvailableCopies() - 1);
        book.setTimesBorrowed(book.getTimesBorrowed() + 1);
        store.updateBook(book);
        undoStack.push(new Action(ActionType.BORROW, rec, wasOnWaitlist));
        return rec;
    }

    public BorrowRecord returnBook(String isbn, String borrowerId) {
        Book book = requireBook(isbn);
        Borrower br = requireBorrower(borrowerId);
        BorrowRecord rec = activeLoan(br, book.getIsbn());
        if (rec == null) throw new IllegalStateException(br.getName() + " has no active loan for this book.");

        rec.setReturnDate(today());
        try {
            store.updateLoan(rec);
        } catch (RuntimeException e) {
            rec.setReturnDate(null);
            throw e;
        }
        br.setActiveLoans(br.getActiveLoans() - 1);
        book.setAvailableCopies(book.getAvailableCopies() + 1);
        undoStack.push(new Action(ActionType.RETURN, rec, false));
        return rec;
    }

    public void joinWaitlist(String isbn, String borrowerId) {
        Book book = requireBook(isbn);
        Borrower br = requireBorrower(borrowerId);
        if (book.getAvailableCopies() > 0)
            throw new IllegalStateException("Copies are available, just borrow the book.");
        if (activeLoan(br, book.getIsbn()) != null)
            throw new IllegalStateException(br.getName() + " already has this book.");
        if (book.getWaitlist().contains(br.getId()))
            throw new IllegalStateException(br.getName() + " is already on the waitlist.");
        book.getWaitlist().enqueue(br.getId());
        store.saveWaitlist(book.getIsbn(), book.getWaitlist());
    }

    /** Reverses the most recent borrow or return (Stack, LIFO). Returns a description. */
    public String undoLast() {
        if (undoStack.isEmpty()) throw new IllegalStateException("Nothing to undo.");
        Action a = undoStack.pop();
        BorrowRecord rec = a.record;
        Book book = isbnIndex.get(rec.getIsbn());
        Borrower br = borrowers.get(rec.getBorrowerId());

        if (a.type == ActionType.BORROW) {
            store.deleteLoan(rec);
            history.remove(rec);
            br.getHistory().remove(rec);
            br.setActiveLoans(br.getActiveLoans() - 1);
            book.setAvailableCopies(book.getAvailableCopies() + 1);
            book.setTimesBorrowed(book.getTimesBorrowed() - 1);
            store.updateBook(book);
            if (a.wasOnWaitlist) {
                book.getWaitlist().enqueueFront(br.getId());
                store.saveWaitlist(book.getIsbn(), book.getWaitlist());
            }
            return "Undid borrow: " + rec.getTitle() + " by " + rec.getBorrowerName();
        } else {
            if (book.getAvailableCopies() < 1) {
                undoStack.push(a);
                throw new IllegalStateException("Cannot undo this return: no copy is on the shelf.");
            }
            rec.setReturnDate(null);
            store.updateLoan(rec);
            br.setActiveLoans(br.getActiveLoans() + 1);
            book.setAvailableCopies(book.getAvailableCopies() - 1);
            return "Undid return: " + rec.getTitle() + " by " + rec.getBorrowerName();
        }
    }

    /** Used only to fill the sample data: records a past loan without touching the undo stack. */
    public void importLoan(String isbn, String borrowerId, LocalDate borrowed, LocalDate due, LocalDate returned) {
        Book book = requireBook(isbn);
        Borrower br = requireBorrower(borrowerId);
        BorrowRecord rec = new BorrowRecord(book.getIsbn(), book.getTitle(), br.getId(), br.getName(), borrowed, due);
        rec.setReturnDate(returned);
        store.insertLoan(rec);
        history.addFirst(rec);
        br.getHistory().addFirst(rec);
        if (rec.isActive()) {
            br.setActiveLoans(br.getActiveLoans() + 1);
            book.setAvailableCopies(book.getAvailableCopies() - 1);
        }
        book.setTimesBorrowed(book.getTimesBorrowed() + 1);
        store.updateBook(book);
    }

    private boolean hasOverdueLoan(Borrower br) {
        for (BorrowRecord r : br.getHistory()) if (r.isActive() && r.daysOverdue(today()) > 0) return true;
        return false;
    }

    // ======================================================== REPORTS
    public LinkedList<BorrowRecord> fullHistory() { return history; }

    /** Max-heap keyed on days overdue: the worst offender comes out first. */
    public DynamicArray<BorrowRecord> overdueReport() {
        MaxHeap<BorrowRecord> heap = new MaxHeap<>((a, b) -> Integer.compare(a.daysOverdue(today()), b.daysOverdue(today())));
        for (BorrowRecord r : history) if (r.isActive() && r.daysOverdue(today()) > 0) heap.insert(r);
        DynamicArray<BorrowRecord> out = new DynamicArray<>();
        while (!heap.isEmpty()) out.add(heap.extractMax());
        return out;
    }

    /** Max-heap keyed on times borrowed; returns up to n books. */
    public DynamicArray<Book> mostBorrowed(int n) {
        MaxHeap<Book> heap = new MaxHeap<>((a, b) -> Integer.compare(a.getTimesBorrowed(), b.getTimesBorrowed()));
        for (int i = 0; i < inventory.size(); i++) if (inventory.get(i).getTimesBorrowed() > 0) heap.insert(inventory.get(i));
        DynamicArray<Book> out = new DynamicArray<>();
        while (!heap.isEmpty() && out.size() < n) out.add(heap.extractMax());
        return out;
    }

    // ======================================================== STATS / DATE (demo helpers)
    /** The library's current date: the real date plus any days skipped with the demo buttons. */
    public LocalDate today() { return LocalDate.now().plusDays(dayOffset); }
    public void advanceDays(int days) {
        dayOffset += days;
        store.setSetting("day_offset", String.valueOf(dayOffset));
    }
    /** Demo helper: go back to the real date. Loans keep the dates they were saved with. */
    public void resetDate() {
        dayOffset = 0;
        store.setSetting("day_offset", "0");
    }
    public int dayOffset() { return dayOffset; }
    public String storageLabel() { return store instanceof SqliteStore ? "SQLite" : "Memory only"; }
    public Store store() { return store; }

    /** Books that have people waiting, for the waitlist panel. */
    public DynamicArray<Book> booksWithWaitlist() {
        DynamicArray<Book> out = new DynamicArray<>();
        for (int i = 0; i < inventory.size(); i++) if (!inventory.get(i).getWaitlist().isEmpty()) out.add(inventory.get(i));
        return out;
    }
    public int bookCount() { return inventory.size(); }
    public int borrowerCount() { return borrowers.size(); }
    public int undoDepth() { return undoStack.size(); }
    public int hashBuckets() { return isbnIndex.bucketCount(); }
    public int hashLongestChain() { return isbnIndex.longestChain(); }
    public int treeHeight() { return titleIndex.height(); }

    // ======================================================== helpers
    private BorrowRecord activeLoan(Borrower br, String isbn) {
        for (BorrowRecord r : br.getHistory()) if (r.isActive() && r.getIsbn().equals(isbn)) return r;
        return null;
    }

    private Book requireBook(String isbn) {
        Book b = findByIsbn(isbn);
        if (b == null) throw new IllegalArgumentException("No book with ISBN " + isbn.trim() + ".");
        return b;
    }

    private Borrower requireBorrower(String id) {
        Borrower b = findBorrower(id);
        if (b == null) throw new IllegalArgumentException("No borrower with ID " + id.trim() + ".");
        return b;
    }

    private static Comparator<Book> byCategoryThenTitle() {
        return (a, b) -> {
            int c = a.getCategory().compareToIgnoreCase(b.getCategory());
            return c != 0 ? c : a.getTitle().compareToIgnoreCase(b.getTitle());
        };
    }

    private static String titleKey(Book b) { return b.getTitle().toLowerCase() + "|" + b.getIsbn(); }
    /** Library codes (NX-00001) keep their dash. Real ISBNs lose dashes and spaces. */
    private static String normIsbn(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.toUpperCase().startsWith("NX-")) return t.toUpperCase();
        return t.replace("-", "").replace(" ", "");
    }

    /** For books without an ISBN: the next free library code, one higher than the biggest NX- number in use. */
    private String nextLibraryCode() {
        int max = 0;
        DynamicArray<Book> all = isbnIndex.values();
        for (int i = 0; i < all.size(); i++) {
            String key = all.get(i).getIsbn();
            if (key.startsWith("NX-")) {
                try { max = Math.max(max, Integer.parseInt(key.substring(3))); } catch (NumberFormatException ignored) { }
            }
        }
        return String.format("NX-%05d", max + 1);
    }
    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
    private static void requireText(String s, String field) {
        if (isBlank(s)) throw new IllegalArgumentException(field + " cannot be empty.");
    }
}
