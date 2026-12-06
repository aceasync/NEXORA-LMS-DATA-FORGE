package lms.model;

import lms.ds.Queue;

public class Book {
    private final String isbn;
    private String title;
    private String author;
    private String category;
    private int totalCopies;
    private int availableCopies;
    private int timesBorrowed = 0;
    /** Borrower IDs waiting for a copy (Queue, first come first served). */
    private final Queue<String> waitlist = new Queue<>();

    public Book(String isbn, String title, String author, String category, int totalCopies) {
        this.isbn = isbn;
        this.title = title;
        this.author = author;
        this.category = category;
        this.totalCopies = totalCopies;
        this.availableCopies = totalCopies;
    }

    public String getIsbn() { return isbn; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getCategory() { return category; }
    public int getTotalCopies() { return totalCopies; }
    public int getAvailableCopies() { return availableCopies; }
    public int getTimesBorrowed() { return timesBorrowed; }
    public Queue<String> getWaitlist() { return waitlist; }
    public int getBorrowedCopies() { return totalCopies - availableCopies; }

    public void setTitle(String title) { this.title = title; }
    public void setAuthor(String author) { this.author = author; }
    public void setCategory(String category) { this.category = category; }
    public void setTotalCopies(int totalCopies) { this.totalCopies = totalCopies; }
    public void setAvailableCopies(int n) { this.availableCopies = n; }
    public void setTimesBorrowed(int n) { this.timesBorrowed = n; }
}
