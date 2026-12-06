package lms.db;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

import lms.ds.DynamicArray;
import lms.model.Book;
import lms.model.BorrowRecord;
import lms.model.Borrower;

/**
 * Saves the library into a SQLite database file using plain JDBC.
 * Needs the sqlite-jdbc jar (and slf4j-api jar) in the project's lib/ folder.
 * All SQL lives in this one class.
 */
public class SqliteStore implements Store {
    private final String path;
    private Connection db;

    public SqliteStore(String path) { this.path = path; }

    // ------------------------------------------------------------ connect + tables
    @Override
    public void open() {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("SQLite driver not found. Put sqlite-jdbc-3.46.0.0.jar and "
                    + "slf4j-api-1.7.36.jar in the lib/ folder and add them to the Build Path "
                    + "(Eclipse: right-click the jars > Build Path > Add to Build Path).");
        }
        try {
            File file = new File(path);
            File dir = file.getAbsoluteFile().getParentFile();
            if (dir != null && !dir.isDirectory() && !dir.mkdirs())
                throw new IllegalStateException("Cannot create the folder " + dir);
            db = DriverManager.getConnection("jdbc:sqlite:" + path);
            try (Statement st = db.createStatement()) {
                for (String sql : SCHEMA) st.execute(sql);
            }
        } catch (SQLException e) {
            throw fail("open the database", e);
        }
    }

    /** The tables. Kept public so the documentation and tests can show them. */
    public static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS librarian ("
            + " email TEXT PRIMARY KEY, name TEXT NOT NULL, salt TEXT NOT NULL, password_hash TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS books ("
            + " isbn TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL, category TEXT NOT NULL,"
            + " total_copies INTEGER NOT NULL CHECK (total_copies >= 1), times_borrowed INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS borrowers ("
            + " id TEXT PRIMARY KEY, name TEXT NOT NULL, email TEXT NOT NULL, type TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS loans ("
            + " id INTEGER PRIMARY KEY AUTOINCREMENT, isbn TEXT NOT NULL, title TEXT NOT NULL,"
            + " borrower_id TEXT NOT NULL, borrower_name TEXT NOT NULL,"
            + " borrowed_on TEXT NOT NULL, due_on TEXT NOT NULL, returned_on TEXT)",
        "CREATE TABLE IF NOT EXISTS waitlist ("
            + " id INTEGER PRIMARY KEY AUTOINCREMENT, isbn TEXT NOT NULL, borrower_id TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS idx_loans_borrower ON loans (borrower_id)",
        "CREATE INDEX IF NOT EXISTS idx_loans_isbn ON loans (isbn)"
    };

    @Override
    public void close() {
        try { if (db != null) db.close(); } catch (SQLException ignored) { }
    }

    @Override
    public boolean isEmpty() {
        return count("books") == 0 && count("borrowers") == 0 && count("loans") == 0;
    }

    private int count(String table) {
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw fail("count " + table, e);
        }
    }

    // ------------------------------------------------------------ load
    @Override
    public DynamicArray<Book> loadBooks() {
        DynamicArray<Book> out = new DynamicArray<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT isbn, title, author, category, total_copies, times_borrowed FROM books ORDER BY rowid")) {
            while (rs.next()) {
                Book b = new Book(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5));
                b.setTimesBorrowed(rs.getInt(6));
                out.add(b);
            }
        } catch (SQLException e) {
            throw fail("load books", e);
        }
        return out;
    }

    @Override
    public DynamicArray<Borrower> loadBorrowers() {
        DynamicArray<Borrower> out = new DynamicArray<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, email, type FROM borrowers ORDER BY id")) {
            while (rs.next()) out.add(new Borrower(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)));
        } catch (SQLException e) {
            throw fail("load borrowers", e);
        }
        return out;
    }

    @Override
    public DynamicArray<BorrowRecord> loadLoans() {
        DynamicArray<BorrowRecord> out = new DynamicArray<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, isbn, title, borrower_id, borrower_name, borrowed_on, due_on, returned_on"
                     + " FROM loans ORDER BY id")) {
            while (rs.next()) {
                BorrowRecord r = new BorrowRecord(rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        LocalDate.parse(rs.getString(6)), LocalDate.parse(rs.getString(7)));
                r.setId(rs.getLong(1));
                String ret = rs.getString(8);
                if (ret != null) r.setReturnDate(LocalDate.parse(ret));
                out.add(r);
            }
        } catch (SQLException e) {
            throw fail("load loans", e);
        }
        return out;
    }

    @Override
    public DynamicArray<String[]> loadWaitlist() {
        DynamicArray<String[]> out = new DynamicArray<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT isbn, borrower_id FROM waitlist ORDER BY id")) {
            while (rs.next()) out.add(new String[] {rs.getString(1), rs.getString(2)});
        } catch (SQLException e) {
            throw fail("load waitlist", e);
        }
        return out;
    }

    // ------------------------------------------------------------ books
    @Override
    public void insertBook(Book b) {
        run("INSERT INTO books (isbn, title, author, category, total_copies, times_borrowed) VALUES (?,?,?,?,?,?)",
                b.getIsbn(), b.getTitle(), b.getAuthor(), b.getCategory(), b.getTotalCopies(), b.getTimesBorrowed());
    }

    @Override
    public void updateBook(Book b) {
        run("UPDATE books SET title=?, author=?, category=?, total_copies=?, times_borrowed=? WHERE isbn=?",
                b.getTitle(), b.getAuthor(), b.getCategory(), b.getTotalCopies(), b.getTimesBorrowed(), b.getIsbn());
    }

    @Override
    public void deleteBook(String isbn) {
        run("DELETE FROM books WHERE isbn=?", isbn);
        run("DELETE FROM waitlist WHERE isbn=?", isbn);
    }

    // ------------------------------------------------------------ borrowers
    @Override
    public void insertBorrower(Borrower b) {
        run("INSERT INTO borrowers (id, name, email, type) VALUES (?,?,?,?)", b.getId(), b.getName(), b.getEmail(), b.getType());
    }

    @Override
    public void updateBorrower(Borrower b) {
        run("UPDATE borrowers SET name=?, email=?, type=? WHERE id=?", b.getName(), b.getEmail(), b.getType(), b.getId());
    }

    @Override
    public void deleteBorrower(String id) {
        run("DELETE FROM borrowers WHERE id=?", id);
        run("DELETE FROM waitlist WHERE borrower_id=?", id);
    }

    // ------------------------------------------------------------ loans
    @Override
    public void insertLoan(BorrowRecord r) {
        try (PreparedStatement ps = db.prepareStatement(
                "INSERT INTO loans (isbn, title, borrower_id, borrower_name, borrowed_on, due_on, returned_on) VALUES (?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, r.getIsbn());
            ps.setString(2, r.getTitle());
            ps.setString(3, r.getBorrowerId());
            ps.setString(4, r.getBorrowerName());
            ps.setString(5, r.getBorrowDate().toString());
            ps.setString(6, r.getDueDate().toString());
            ps.setString(7, r.getReturnDate() == null ? null : r.getReturnDate().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) r.setId(keys.getLong(1));
            }
        } catch (SQLException e) {
            throw fail("save the loan", e);
        }
    }

    @Override
    public void updateLoan(BorrowRecord r) {
        run("UPDATE loans SET returned_on=? WHERE id=?", r.getReturnDate() == null ? null : r.getReturnDate().toString(), r.getId());
    }

    @Override
    public void deleteLoan(BorrowRecord r) {
        run("DELETE FROM loans WHERE id=?", r.getId());
    }

    // ------------------------------------------------------------ waitlist
    @Override
    public void saveWaitlist(String isbn, Iterable<String> borrowerIds) {
        try {
            db.setAutoCommit(false);
            run("DELETE FROM waitlist WHERE isbn=?", isbn);
            for (String id : borrowerIds) run("INSERT INTO waitlist (isbn, borrower_id) VALUES (?,?)", isbn, id);
            db.commit();
        } catch (SQLException | RuntimeException e) {
            try { db.rollback(); } catch (SQLException ignored) { }
            throw e instanceof RuntimeException ? (RuntimeException) e : fail("save the waitlist", (SQLException) e);
        } finally {
            try { db.setAutoCommit(true); } catch (SQLException ignored) { }
        }
    }

    // ------------------------------------------------------------ settings + librarian
    @Override
    public String getSetting(String key, String defaultValue) {
        try (PreparedStatement ps = db.prepareStatement("SELECT value FROM settings WHERE key=?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : defaultValue; }
        } catch (SQLException e) {
            throw fail("read a setting", e);
        }
    }

    @Override
    public void setSetting(String key, String value) {
        run("INSERT OR REPLACE INTO settings (key, value) VALUES (?,?)", key, value);
    }

    @Override
    public String[] loadLibrarian() {
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT email, name, salt, password_hash FROM librarian LIMIT 1")) {
            return rs.next() ? new String[] {rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)} : null;
        } catch (SQLException e) {
            throw fail("load the librarian", e);
        }
    }

    @Override
    public void saveLibrarian(String email, String name, String salt, String passwordHash) {
        run("DELETE FROM librarian");
        run("INSERT INTO librarian (email, name, salt, password_hash) VALUES (?,?,?,?)", email, name, salt, passwordHash);
    }

    // ------------------------------------------------------------ helpers
    /** Runs one INSERT / UPDATE / DELETE with the given parameters. */
    private void run(String sql, Object... params) {
        try (PreparedStatement ps = db.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw fail("save to the database", e);
        }
    }

    private static IllegalStateException fail(String what, SQLException e) {
        return new IllegalStateException("Could not " + what + ": " + e.getMessage(), e);
    }
}
