package lms;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import lms.model.BorrowRecord;

/** Tests the business rules with an empty in-memory library (no database needed). */
class LibraryRulesTest {

    private Library lib;
    private String student;

    @BeforeEach
    void setUp() {
        lib = new Library();                                   // memory mode, starts empty
        student = lib.registerBorrower("Ana Cruz", "ana@school.edu", "Student").getId();
        lib.addBook("9780000000001", "Book One",   "Author A", "Science", 1);
        lib.addBook("9780000000002", "Book Two",   "Author B", "Science", 1);
        lib.addBook("9780000000003", "Book Three", "Author C", "History", 1);
        lib.addBook("9780000000004", "Book Four",  "Author D", "History", 1);
    }

    @Test
    void addBookWithoutIsbnGetsLibraryCode() {
        assertEquals("NX-00001", lib.addBook("", "No ISBN Book", "Someone", "Misc", 1).getIsbn());
        assertEquals("NX-00002", lib.addBook("", "Another One", "Someone", "Misc", 1).getIsbn());
    }

    @Test
    void searchFindsBookByIsbn() {
        assertNotNull(lib.findByIsbn("9780000000002"));
        assertNull(lib.findByIsbn("9789999999999"));
    }

    @Test
    void borrowReducesAvailableCopiesAndReturnRestoresThem() {
        lib.borrowBook("9780000000001", student);
        assertEquals(0, lib.findByIsbn("9780000000001").getAvailableCopies());
        lib.returnBook("9780000000001", student);
        assertEquals(1, lib.findByIsbn("9780000000001").getAvailableCopies());
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() {
        lib.borrowBook("9780000000001", student);
        lib.borrowBook("9780000000002", student);
        lib.borrowBook("9780000000003", student);
        assertThrows(IllegalStateException.class, () -> lib.borrowBook("9780000000004", student));
    }

    @Test
    void sameBookCannotBeBorrowedTwiceByOneBorrower() {
        lib.addBook("9780000000005", "Two Copies", "Author E", "Misc", 2);
        lib.borrowBook("9780000000005", student);
        assertThrows(IllegalStateException.class, () -> lib.borrowBook("9780000000005", student));
    }

    @Test
    void cannotBorrowWhenNoCopiesLeft() {
        String other = lib.registerBorrower("Ben Reyes", "ben@school.edu", "Student").getId();
        lib.borrowBook("9780000000001", student);
        assertThrows(IllegalStateException.class, () -> lib.borrowBook("9780000000001", other));
    }

    @Test
    void waitlistIsFirstInFirstOut() {
        String ben  = lib.registerBorrower("Ben Reyes", "ben@school.edu", "Student").getId();
        String carl = lib.registerBorrower("Carl Diaz", "carl@school.edu", "Student").getId();
        lib.borrowBook("9780000000001", student);
        lib.joinWaitlist("9780000000001", ben);
        lib.joinWaitlist("9780000000001", carl);
        lib.returnBook("9780000000001", student);
        assertThrows(IllegalStateException.class, () -> lib.borrowBook("9780000000001", carl)); // not next
        lib.borrowBook("9780000000001", ben);                                                   // next in line
    }

    @Test
    void overdueBorrowerIsBlockedAndFineIsFivePesosPerDay() {
        BorrowRecord r = lib.borrowBook("9780000000001", student, 7);
        lib.advanceDays(10);                                   // 3 days overdue
        assertThrows(IllegalStateException.class, () -> lib.borrowBook("9780000000002", student));
        BorrowRecord back = lib.returnBook("9780000000001", student);
        assertEquals(15.0, back.fine(lib.today(), Library.FINE_PER_DAY), 0.001);
        lib.resetDate();
        assertEquals(0, lib.dayOffset());
    }

    @Test
    void cannotDeleteBookWithCopiesOut() {
        lib.borrowBook("9780000000001", student);
        assertThrows(IllegalStateException.class, () -> lib.deleteBook("9780000000001"));
    }

    @Test
    void cannotDeleteBorrowerWithActiveLoan() {
        lib.borrowBook("9780000000001", student);
        assertThrows(IllegalStateException.class, () -> lib.deleteBorrower(student));
    }

    @Test
    void undoReversesTheLastBorrow() {
        lib.borrowBook("9780000000001", student);
        lib.undoLast();
        assertEquals(1, lib.findByIsbn("9780000000001").getAvailableCopies());
    }
}
