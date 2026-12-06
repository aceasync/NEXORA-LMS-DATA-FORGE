package lms.db;

import lms.ds.DynamicArray;
import lms.model.Book;
import lms.model.BorrowRecord;
import lms.model.Borrower;

/** Saves nothing. Used by the console menu and for quick tests: data lives in memory only. */
public class NullStore implements Store {
    private final java.util.HashMap<String, String> settings = new java.util.HashMap<>();
    private String[] librarian;
    private long nextLoanId = 1;

    @Override public void open() {}
    @Override public void close() {}
    @Override public boolean isEmpty() { return true; }
    @Override public DynamicArray<Book> loadBooks() { return new DynamicArray<>(); }
    @Override public DynamicArray<Borrower> loadBorrowers() { return new DynamicArray<>(); }
    @Override public DynamicArray<BorrowRecord> loadLoans() { return new DynamicArray<>(); }
    @Override public DynamicArray<String[]> loadWaitlist() { return new DynamicArray<>(); }
    @Override public void insertBook(Book b) {}
    @Override public void updateBook(Book b) {}
    @Override public void deleteBook(String isbn) {}
    @Override public void insertBorrower(Borrower b) {}
    @Override public void updateBorrower(Borrower b) {}
    @Override public void deleteBorrower(String id) {}
    @Override public void insertLoan(BorrowRecord r) { r.setId(nextLoanId++); }
    @Override public void updateLoan(BorrowRecord r) {}
    @Override public void deleteLoan(BorrowRecord r) {}
    @Override public void saveWaitlist(String isbn, Iterable<String> borrowerIds) {}
    @Override public String getSetting(String key, String d) { return settings.containsKey(key) ? settings.get(key) : d; }
    @Override public void setSetting(String key, String value) { settings.put(key, value); }
    @Override public String[] loadLibrarian() { return librarian; }
    @Override public void saveLibrarian(String email, String name, String salt, String hash) {
        librarian = new String[] {email, name, salt, hash};
    }
}
