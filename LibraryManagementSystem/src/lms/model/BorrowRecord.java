package lms.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class BorrowRecord {
    private long id;                       // row id in the database (0 until saved)
    private final String isbn;
    private final String title;
    private final String borrowerId;
    private final String borrowerName;
    private final LocalDate borrowDate;
    private final LocalDate dueDate;
    private LocalDate returnDate;          // null while the book is still out

    public BorrowRecord(String isbn, String title, String borrowerId, String borrowerName,
                        LocalDate borrowDate, LocalDate dueDate) {
        this.isbn = isbn;
        this.title = title;
        this.borrowerId = borrowerId;
        this.borrowerName = borrowerName;
        this.borrowDate = borrowDate;
        this.dueDate = dueDate;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getIsbn() { return isbn; }
    public String getTitle() { return title; }
    public String getBorrowerId() { return borrowerId; }
    public String getBorrowerName() { return borrowerName; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public LocalDate getDueDate() { return dueDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate d) { this.returnDate = d; }
    public boolean isActive() { return returnDate == null; }

    /** Days late, measured to the return date, or to asOf if still out. 0 if on time. */
    public int daysOverdue(LocalDate asOf) {
        LocalDate end = (returnDate != null) ? returnDate : asOf;
        long late = ChronoUnit.DAYS.between(dueDate, end);
        return late > 0 ? (int) late : 0;
    }

    public double fine(LocalDate asOf, double perDay) {
        return daysOverdue(asOf) * perDay;
    }
}
