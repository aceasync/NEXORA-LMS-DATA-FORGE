package lms.db;

import lms.ds.DynamicArray;
import lms.model.Book;
import lms.model.BorrowRecord;
import lms.model.Borrower;

/**
 * Where the library's data is saved. The Library keeps everything in our own
 * data structures for speed, and calls this interface to save each change.
 * SqliteStore saves to a SQLite file; NullStore saves nothing (memory only).
 */
public interface Store {
    /** Connect and create the tables if they do not exist yet. */
    void open();
    void close();

    /** True when the database has no books, borrowers or loans (first run). */
    boolean isEmpty();

    // ----- load everything at start-up
    DynamicArray<Book> loadBooks();
    DynamicArray<Borrower> loadBorrowers();
    /** Oldest loan first. */
    DynamicArray<BorrowRecord> loadLoans();
    /** Each entry is {isbn, borrowerId}, oldest first. */
    DynamicArray<String[]> loadWaitlist();

    // ----- books
    void insertBook(Book b);
    void updateBook(Book b);
    void deleteBook(String isbn);

    // ----- borrowers
    void insertBorrower(Borrower b);
    void updateBorrower(Borrower b);
    void deleteBorrower(String id);

    // ----- loans (a loan is one borrowing transaction)
    void insertLoan(BorrowRecord r);          // fills in r.setId(...)
    void updateLoan(BorrowRecord r);          // saves the return date
    void deleteLoan(BorrowRecord r);

    // ----- waitlist
    void saveWaitlist(String isbn, Iterable<String> borrowerIds);

    // ----- settings and the librarian account
    String getSetting(String key, String defaultValue);
    void setSetting(String key, String value);
    /** {email, name, salt, passwordHash} or null when no librarian exists yet. */
    String[] loadLibrarian();
    void saveLibrarian(String email, String name, String salt, String passwordHash);
}
