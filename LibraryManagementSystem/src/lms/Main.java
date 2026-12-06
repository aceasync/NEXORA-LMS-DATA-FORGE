package lms;

import java.time.LocalDate;
import java.util.Scanner;

import lms.db.SqliteStore;
import lms.ds.DynamicArray;
import lms.model.Book;
import lms.model.BorrowRecord;
import lms.model.Borrower;

/** Console menu for the Library Management System. */
public class Main {
    private static final Scanner in = new Scanner(System.in);
    private static Library lib;

    public static void main(String[] args) {
        System.out.println("==============================================");
        System.out.println("   NEXORA LIBRARY MANAGEMENT SYSTEM  (DSA Project)");
        System.out.println("==============================================");
        lib = openLibrary();
        if (lib.isFirstRun() && askYesNo("The library is empty. Load sample data?")) {
            SampleData.load(lib);
            System.out.println("Loaded " + lib.bookCount() + " books and " + lib.borrowerCount() + " borrowers.");
        }
        System.out.println("Storage: " + lib.storageLabel());

        while (true) {
            printMenu();
            String choice = prompt("Choose");
            if (choice == null) break;                       // end of input
            try {
                if (!handle(choice.trim())) break;
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
        System.out.println("Goodbye!");
    }

    /** Uses the same SQLite file as the website; falls back to memory if the driver jar is missing. */
    private static Library openLibrary() {
        try {
            SqliteStore store = new SqliteStore("data/nexora.db");
            store.open();
            return new Library(store);
        } catch (IllegalStateException e) {
            System.out.println("  ! " + e.getMessage());
            System.out.println("  Continuing without a database: data will be lost when you exit.");
            return new Library();
        }
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("---------------- MAIN MENU  (date: " + lib.today() + ") ----------------");
        System.out.println(" BOOKS                      BORROWERS                TRANSACTIONS");
        System.out.println("  1  Add book                10  Register borrower     12  Borrow book");
        System.out.println("  2  Edit book               11  List borrowers        13  Return book");
        System.out.println("  3  Delete book             21  Borrower history      14  Join waitlist");
        System.out.println("  4  Search by ISBN                                    15  Undo last action");
        System.out.println("  5  Search by title        REPORTS");
        System.out.println("  6  List all books          16  Full borrowing history");
        System.out.println("  7  Sort books              17  Overdue books (heap)");
        System.out.println("  8  Browse by category      18  Most borrowed (heap)");
        System.out.println("                             19  Data structure stats");
        System.out.println("                             20  Advance date (demo)      0  Exit");
    }

    private static boolean handle(String c) {
        switch (c) {
            case "1":  addBook(); break;
            case "2":  editBook(); break;
            case "3":  deleteBook(); break;
            case "4":  searchIsbn(); break;
            case "5":  searchTitle(); break;
            case "6":  printBooks(lib.allBooks(), "ALL BOOKS (inventory order)"); break;
            case "7":  sortBooks(); break;
            case "8":  browseCategory(); break;
            case "10": registerBorrower(); break;
            case "11": listBorrowers(); break;
            case "12": borrow(); break;
            case "13": giveBack(); break;
            case "14": waitlist(); break;
            case "15": System.out.println("  " + lib.undoLast()); break;
            case "16": printHistory(lib.fullHistory(), "FULL BORROWING HISTORY (newest first)"); break;
            case "17": overdue(); break;
            case "18": mostBorrowed(); break;
            case "19": stats(); break;
            case "20": advance(); break;
            case "21": borrowerHistory(); break;
            case "0":  return false;
            default:   System.out.println("  ! Unknown option.");
        }
        return true;
    }

    // ------------------------------------------------------------ books
    private static void addBook() {
        String isbn = prompt("ISBN");
        String title = prompt("Title");
        String author = prompt("Author");
        String category = prompt("Category");
        int copies = promptInt("Copies");
        Book b = lib.addBook(isbn, title, author, category, copies);
        System.out.println("  Added: " + b.getTitle());
    }

    private static void editBook() {
        String isbn = prompt("ISBN of book to edit");
        Book cur = lib.findByIsbn(isbn);
        if (cur == null) throw new IllegalArgumentException("No book with that ISBN.");
        System.out.println("  (press Enter to keep the current value)");
        String title = prompt("Title [" + cur.getTitle() + "]");
        String author = prompt("Author [" + cur.getAuthor() + "]");
        String category = prompt("Category [" + cur.getCategory() + "]");
        String copies = prompt("Total copies [" + cur.getTotalCopies() + "]");
        int total = 0;
        if (copies != null && !copies.trim().isEmpty()) total = parseInt(copies);
        lib.editBook(isbn, title, author, category, total);
        System.out.println("  Book updated.");
    }

    private static void deleteBook() {
        String isbn = prompt("ISBN of book to delete");
        Book b = lib.findByIsbn(isbn);
        if (b == null) throw new IllegalArgumentException("No book with that ISBN.");
        if (askYesNo("Delete \"" + b.getTitle() + "\"?")) {
            lib.deleteBook(isbn);
            System.out.println("  Deleted.");
        }
    }

    private static void searchIsbn() {
        Book b = lib.findByIsbn(prompt("ISBN"));
        if (b == null) System.out.println("  No book found.");
        else { DynamicArray<Book> one = new DynamicArray<>(); one.add(b); printBooks(one, "RESULT (hash table lookup)"); }
    }

    private static void searchTitle() {
        String q = prompt("Title (or start of title)");
        DynamicArray<Book> res = lib.searchTitlePrefix(q);
        String how = "tree prefix search";
        if (res.isEmpty()) { res = lib.searchContains(q); how = "linear 'contains' search on title/author"; }
        printBooks(res, "RESULTS (" + how + ")");
    }

    private static void sortBooks() {
        System.out.println("  1 Category (merge sort)   2 Title (merge sort)   3 ISBN (quick sort)   4 Most popular (quick sort)");
        String c = prompt("Sort by");
        if (c == null) return;
        switch (c.trim()) {
            case "1": printBooks(lib.sortedBooks(Library.SortBy.CATEGORY), "SORTED BY CATEGORY"); break;
            case "2": printBooks(lib.sortedBooks(Library.SortBy.TITLE), "SORTED BY TITLE"); break;
            case "3": printBooks(lib.sortedBooks(Library.SortBy.ISBN), "SORTED BY ISBN"); break;
            case "4": printBooks(lib.sortedBooks(Library.SortBy.POPULARITY), "SORTED BY POPULARITY"); break;
            default:  System.out.println("  ! Unknown option.");
        }
    }

    private static void browseCategory() {
        DynamicArray<String> cats = lib.categories();
        if (cats.isEmpty()) { System.out.println("  No books yet."); return; }
        StringBuilder sb = new StringBuilder("  Categories: ");
        for (int i = 0; i < cats.size(); i++) sb.append(i == 0 ? "" : ", ").append(cats.get(i));
        System.out.println(sb);
        String cat = prompt("Category");
        printBooks(lib.booksInCategory(cat), "CATEGORY: " + cat + " (binary search)");
    }

    // ------------------------------------------------------------ borrowers
    private static void registerBorrower() {
        String name = prompt("Name");
        String email = prompt("Email (optional)");
        String type = prompt("Type: Student, Professor or Guest [Student]");
        Borrower b = lib.registerBorrower(name, email, type);
        System.out.println("  Registered " + b.getName() + " with ID " + b.getId());
    }

    private static void listBorrowers() {
        DynamicArray<Borrower> list = lib.allBorrowers();
        if (list.isEmpty()) { System.out.println("  No borrowers yet."); return; }
        System.out.println();
        System.out.printf("  %-6s %-22s %-26s %s%n", "ID", "Name", "Email", "Active loans");
        for (int i = 0; i < list.size(); i++) {
            Borrower b = list.get(i);
            System.out.printf("  %-6s %-22s %-26s %d/%d%n", b.getId(), b.getName(), b.getEmail(), b.getActiveLoans(), Library.MAX_LOANS);
        }
    }

    private static void borrowerHistory() {
        Borrower b = lib.findBorrower(prompt("Borrower ID"));
        if (b == null) throw new IllegalArgumentException("No borrower with that ID.");
        printHistory(b.getHistory(), "HISTORY OF " + b.getName() + " (newest first)");
    }

    // ------------------------------------------------------------ transactions
    private static void borrow() {
        BorrowRecord r = lib.borrowBook(prompt("ISBN"), prompt("Borrower ID"));
        System.out.println("  " + r.getBorrowerName() + " borrowed \"" + r.getTitle() + "\". Due " + r.getDueDate() + ".");
    }

    private static void giveBack() {
        BorrowRecord r = lib.returnBook(prompt("ISBN"), prompt("Borrower ID"));
        System.out.println("  Returned \"" + r.getTitle() + "\" by " + r.getBorrowerName() + ".");
        double fine = r.fine(lib.today(), Library.FINE_PER_DAY);
        if (fine > 0) System.out.printf("  LATE by %d day(s). Fine: P%.2f%n", r.daysOverdue(lib.today()), fine);
        Book b = lib.findByIsbn(r.getIsbn());
        if (!b.getWaitlist().isEmpty()) System.out.println("  Next on the waitlist: " + b.getWaitlist().peek() + " (can borrow now).");
    }

    private static void waitlist() {
        String isbn = prompt("ISBN");
        lib.joinWaitlist(isbn, prompt("Borrower ID"));
        System.out.println("  Added to the waitlist (position " + lib.findByIsbn(isbn).getWaitlist().size() + ").");
    }

    // ------------------------------------------------------------ reports
    private static void overdue() {
        DynamicArray<BorrowRecord> list = lib.overdueReport();
        if (list.isEmpty()) { System.out.println("  No overdue books."); return; }
        System.out.println();
        System.out.println("  OVERDUE (most overdue first, via max-heap)");
        System.out.printf("  %-6s %-18s %-36s %-11s %-5s %s%n", "ID", "Borrower", "Title", "Due", "Days", "Fine");
        for (int i = 0; i < list.size(); i++) {
            BorrowRecord r = list.get(i);
            System.out.printf("  %-6s %-18s %-36s %-11s %-5d P%.2f%n", r.getBorrowerId(), cut(r.getBorrowerName(), 18),
                    cut(r.getTitle(), 36), r.getDueDate(), r.daysOverdue(lib.today()), r.fine(lib.today(), Library.FINE_PER_DAY));
        }
    }

    private static void mostBorrowed() {
        DynamicArray<Book> top = lib.mostBorrowed(5);
        if (top.isEmpty()) { System.out.println("  No borrowing yet."); return; }
        System.out.println();
        System.out.println("  TOP BORROWED BOOKS (max-heap)");
        for (int i = 0; i < top.size(); i++)
            System.out.printf("  %d. %-40s %d time(s)%n", i + 1, cut(top.get(i).getTitle(), 40), top.get(i).getTimesBorrowed());
    }

    private static void stats() {
        System.out.println();
        System.out.println("  DATA STRUCTURE STATS");
        System.out.println("  Array inventory size ........ " + lib.bookCount());
        System.out.println("  Hash table buckets / longest chain: " + lib.hashBuckets() + " / " + lib.hashLongestChain());
        System.out.println("  Title BST height ............ " + lib.treeHeight());
        System.out.println("  Undo stack depth ............ " + lib.undoDepth());
        System.out.println("  Borrowers (hash table) ...... " + lib.borrowerCount());
    }

    private static void advance() {
        int d = promptInt("Days to advance");
        lib.advanceDays(d);
        System.out.println("  Library date is now " + lib.today() + ".");
    }

    // ------------------------------------------------------------ printing
    private static void printBooks(DynamicArray<Book> list, String title) {
        System.out.println();
        System.out.println("  " + title);
        if (list.isEmpty()) { System.out.println("  (no books)"); return; }
        System.out.printf("  %-14s %-38s %-22s %-17s %-7s %s%n", "ISBN", "Title", "Author", "Category", "Avail", "Wait");
        for (int i = 0; i < list.size(); i++) {
            Book b = list.get(i);
            System.out.printf("  %-14s %-38s %-22s %-17s %-7s %d%n", b.getIsbn(), cut(b.getTitle(), 38), cut(b.getAuthor(), 22),
                    cut(b.getCategory(), 17), b.getAvailableCopies() + "/" + b.getTotalCopies(), b.getWaitlist().size());
        }
        System.out.println("  " + list.size() + " book(s).");
    }

    private static void printHistory(Iterable<BorrowRecord> records, String title) {
        System.out.println();
        System.out.println("  " + title);
        int n = 0;
        System.out.printf("  %-6s %-26s %-30s %-11s %-11s %-11s %s%n", "ID", "Borrower", "Title", "Borrowed", "Due", "Returned", "Fine");
        for (BorrowRecord r : records) {
            LocalDate ret = r.getReturnDate();
            System.out.printf("  %-6s %-26s %-30s %-11s %-11s %-11s P%.2f%n", r.getBorrowerId(), cut(r.getBorrowerName(), 16),
                    cut(r.getTitle(), 30), r.getBorrowDate(), r.getDueDate(), ret == null ? "(out)" : ret.toString(),
                    r.fine(lib.today(), Library.FINE_PER_DAY));
            n++;
        }
        if (n == 0) System.out.println("  (no records)");
    }

    // ------------------------------------------------------------ input helpers
    private static String prompt(String label) {
        System.out.print("  " + label + ": ");
        return in.hasNextLine() ? in.nextLine() : null;
    }

    private static int promptInt(String label) {
        String s = prompt(label);
        return parseInt(s == null ? "" : s);
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Please enter a whole number."); }
    }

    private static boolean askYesNo(String q) {
        String s = prompt(q + " (y/n)");
        return s != null && s.trim().equalsIgnoreCase("y");
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "~";
    }
}
