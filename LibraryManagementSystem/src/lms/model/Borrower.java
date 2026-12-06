package lms.model;

import lms.ds.LinkedList;

public class Borrower {
    public static final String[] TYPES = {"Student", "Professor", "Guest"};

    private final String id;
    private String name;
    private String email;
    private String type;
    /** This borrower's own history, newest first (Linked List). */
    private final LinkedList<BorrowRecord> history = new LinkedList<>();
    private int activeLoans = 0;

    public Borrower(String id, String name, String email, String type) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.type = type;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getType() { return type; }
    public LinkedList<BorrowRecord> getHistory() { return history; }
    public int getActiveLoans() { return activeLoans; }

    public void setName(String name) { this.name = name; }
    public void setEmail(String email) { this.email = email; }
    public void setType(String type) { this.type = type; }
    public void setActiveLoans(int n) { this.activeLoans = n; }

    public static boolean isValidType(String t) {
        for (String x : TYPES) if (x.equals(t)) return true;
        return false;
    }
}
