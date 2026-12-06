package lms;

import java.time.LocalDate;

/** Demo data so the system is not empty the first time it runs. Dates are relative to today. */
public final class SampleData {
    private SampleData() {}

    public static void load(Library lib) {
        lib.addBook("978-0-13-468599-1", "Data Structures and Algorithms in Java", "Robert Lafore", "Computer Science", 3);
        lib.addBook("978-0-26-204630-5", "Introduction to Algorithms", "Thomas Cormen", "Computer Science", 2);
        lib.addBook("978-0-13-235088-4", "Clean Code", "Robert C. Martin", "Computer Science", 2);
        lib.addBook("978-0-06-112008-4", "To Kill a Mockingbird", "Harper Lee", "Fiction", 2);
        lib.addBook("978-0-74-327356-5", "The Great Gatsby", "F. Scott Fitzgerald", "Fiction", 2);
        lib.addBook("978-0-14-017739-8", "Noli Me Tangere", "Jose Rizal", "Fiction", 4);
        lib.addBook("978-0-14-303943-3", "Sapiens", "Yuval Noah Harari", "History", 2);
        lib.addBook("978-0-39-333313-7", "Guns, Germs, and Steel", "Jared Diamond", "History", 1);
        lib.addBook("978-0-55-338016-3", "A Brief History of Time", "Stephen Hawking", "Science", 2);
        lib.addBook("978-0-39-335335-7", "Cosmos", "Carl Sagan", "Science", 1);

        lib.registerBorrower("Maya Santos", "maya@university.edu", "Student");
        lib.registerBorrower("Jose Ramirez", "jose@university.edu", "Student");
        lib.registerBorrower("Dr. Elena Cruz", "elena.cruz@university.edu", "Professor");
        lib.registerBorrower("Ana Reyes", "ana.reyes@gmail.com", "Guest");

        LocalDate t = lib.today();
        // loans are saved oldest first, so each borrower's history comes out newest first
        lib.importLoan("9780393353357", "B002", t.minusDays(30), t.minusDays(23), t.minusDays(20));   // returned 3 days late
        lib.importLoan("9780061120084", "B001", t.minusDays(15), t.minusDays(8),  t.minusDays(9));    // returned on time
        lib.importLoan("9780262046305", "B003", t.minusDays(13), t.minusDays(6),  null);              // 6 days overdue
        lib.importLoan("9780132350884", "B001", t.minusDays(2),  t.plusDays(5),   null);              // Clean Code: both copies out
        lib.importLoan("9780132350884", "B002", t.minusDays(1),  t.plusDays(6),   null);
        lib.joinWaitlist("9780132350884", "B004");
    }
}
