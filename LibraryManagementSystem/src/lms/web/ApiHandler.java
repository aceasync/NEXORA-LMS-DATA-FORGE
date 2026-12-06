package lms.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.time.LocalDate;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import lms.Library;
import lms.ds.DynamicArray;
import lms.ds.HashTable;
import lms.model.Book;
import lms.model.BorrowRecord;
import lms.model.Borrower;
import lms.web.AuthService.User;

/**
 * All /api/... endpoints. Every endpoint answers with JSON.
 * The server handles one request at a time (default single-thread executor),
 * so the Library data structures never need locking.
 */
class ApiHandler implements HttpHandler {
    @SuppressWarnings("serial")
    private static class HttpError extends RuntimeException {
        final int status;
        HttpError(int status, String message) { super(message); this.status = status; }
    }

    private final Library lib;
    private final AuthService auth;

    ApiHandler(Library lib, AuthService auth) { this.lib = lib; this.auth = auth; }

    // ============================================================ request plumbing
    @Override
    public void handle(HttpExchange ex) throws IOException {
        int status = 200;
        String body;
        try {
            HashTable<String> p = new HashTable<>();
            parseParams(ex.getRequestURI().getRawQuery(), p);
            if ("POST".equals(ex.getRequestMethod())) parseParams(readBody(ex.getRequestBody()), p);
            body = route(ex, ex.getRequestURI().getPath(), ex.getRequestMethod(), p);
        } catch (HttpError e) {
            status = e.status;
            body = error(e.getMessage());
        } catch (IllegalArgumentException | IllegalStateException e) {
            status = 400;
            body = error(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            status = 500;
            body = error("Something went wrong on the server.");
        }
        byte[] out = body.getBytes("UTF-8");
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, out.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(out); }
    }

    private String route(HttpExchange ex, String path, String method, HashTable<String> p) {
        switch (path) {
            case "/api/public":
                return publicInfo();
            case "/api/login":
                post(method);
                return login(ex, p);
            case "/api/logout":
                post(method);
                auth.endSession(cookie(ex, "sid"));
                ex.getResponseHeaders().add("Set-Cookie", "sid=; Path=/; Max-Age=0");
                return new Json.Obj().put("ok", true).toString();
            case "/api/me":
                return me(user(ex));

            // ---------- everything below needs the librarian to be signed in ----------
            case "/api/books":
                user(ex);
                return books(p);
            case "/api/categories": {
                user(ex);
                Json.Arr a = new Json.Arr();
                DynamicArray<String> cats = lib.categories();
                for (int i = 0; i < cats.size(); i++) a.addString(cats.get(i));
                return a.toString();
            }
            case "/api/top":        user(ex); return top();
            case "/api/history":    user(ex); return history(p);
            case "/api/stats":      user(ex); return stats();
            case "/api/overdue":    user(ex); return overdue();
            case "/api/borrowers":  user(ex); return borrowers();
            case "/api/waitlists":  user(ex); return waitlists();
            case "/api/books/add":
                user(ex); post(method);
                return bookJson(lib.addBook(v(p, "isbn"), v(p, "title"), v(p, "author"), v(p, "category"), num(p, "copies", "Copies"))).toString();
            case "/api/books/edit":
                user(ex); post(method);
                return bookJson(lib.editBook(v(p, "isbn"), v(p, "title"), v(p, "author"), v(p, "category"),
                        v(p, "copies").isEmpty() ? 0 : num(p, "copies", "Copies"))).toString();
            case "/api/books/delete":
                user(ex); post(method);
                lib.deleteBook(v(p, "isbn"));
                return new Json.Obj().put("ok", true).toString();
            case "/api/borrowers/add": {
                user(ex); post(method);
                Borrower b = lib.registerBorrower(v(p, "name"), v(p, "email"), v(p, "type"));
                return new Json.Obj().put("id", b.getId()).put("message", "Added " + b.getName() + " with ID " + b.getId() + ".").toString();
            }
            case "/api/borrowers/edit":
                user(ex); post(method);
                lib.editBorrower(v(p, "id"), v(p, "name"), v(p, "email"), v(p, "type"));
                return new Json.Obj().put("ok", true).toString();
            case "/api/borrowers/delete":
                user(ex); post(method);
                lib.deleteBorrower(v(p, "id"));
                return new Json.Obj().put("ok", true).toString();
            case "/api/borrow": {
                user(ex); post(method);
                int days = v(p, "days").isEmpty() ? Library.LOAN_DAYS : num(p, "days", "Loan period");
                BorrowRecord r = lib.borrowBook(v(p, "isbn"), v(p, "borrowerId"), days);
                return new Json.Obj().put("message", r.getBorrowerName() + " borrowed \"" + r.getTitle() + "\". Due " + r.getDueDate() + ".").toString();
            }
            case "/api/return": {
                user(ex); post(method);
                BorrowRecord r = lib.returnBook(v(p, "isbn"), v(p, "borrowerId"));
                double fine = r.fine(lib.today(), Library.FINE_PER_DAY);
                String msg = "Returned \"" + r.getTitle() + "\" from " + r.getBorrowerName() + ".";
                if (fine > 0) msg += String.format(" Late by %d day(s), fine P%.2f.", r.daysOverdue(lib.today()), fine);
                Book b = lib.findByIsbn(r.getIsbn());
                if (b != null && !b.getWaitlist().isEmpty()) msg += " Next on the waitlist: " + waitName(b.getWaitlist().peek()) + ".";
                return new Json.Obj().put("message", msg).put("fine", fine).toString();
            }
            case "/api/waitlist": {
                user(ex); post(method);
                lib.joinWaitlist(v(p, "isbn"), v(p, "borrowerId"));
                int pos = lib.findByIsbn(v(p, "isbn")).getWaitlist().size();
                return new Json.Obj().put("message", "Added to the waitlist (position " + pos + ").").toString();
            }
            case "/api/undo":
                user(ex); post(method);
                return new Json.Obj().put("message", lib.undoLast()).toString();
            case "/api/advance": {
                user(ex); post(method);
                int days = num(p, "days", "Days");
                if (days < 1 || days > 365) throw new IllegalArgumentException("Days must be between 1 and 365.");
                lib.advanceDays(days);
                return new Json.Obj().put("message", "Library date is now " + lib.today() + ".").put("today", lib.today().toString()).toString();
            }
            case "/api/resetdate":
                user(ex); post(method);
                lib.resetDate();
                return new Json.Obj().put("message", "Library date is back to today (" + lib.today() + ").").put("today", lib.today().toString()).toString();
            default:
                throw new HttpError(404, "Unknown endpoint.");
        }
    }

    /** The only endpoint that needs no login: totals for the home page. */
    private String publicInfo() {
        DynamicArray<Book> books = lib.allBooks();
        int copies = 0, availableTitles = 0;
        for (int i = 0; i < books.size(); i++) {
            copies += books.get(i).getTotalCopies();
            if (books.get(i).getAvailableCopies() > 0) availableTitles++;
        }
        return new Json.Obj().put("titles", books.size()).put("copies", copies).put("availableTitles", availableTitles).toString();
    }

    private String waitName(String borrowerId) {
        Borrower b = lib.findBorrower(borrowerId);
        return b == null ? borrowerId : b.getName();
    }

    // ============================================================ auth endpoints
    private String login(HttpExchange ex, HashTable<String> p) {
        User u = auth.login(v(p, "email"), v(p, "password"));
        if (u == null) throw new HttpError(401, "Incorrect email or password.");
        String token = auth.createSession(u);
        ex.getResponseHeaders().add("Set-Cookie", "sid=" + token + "; Path=/; HttpOnly; SameSite=Lax");
        return me(u);
    }

    private String me(User u) {
        return new Json.Obj().put("email", u.getEmail()).put("name", u.displayName).put("role", "Librarian")
                .put("today", lib.today().toString()).toString();
    }

    // ============================================================ books
    private String books(HashTable<String> p) {
        String q = v(p, "q"), cat = v(p, "category"), sortParam = v(p, "sort").toLowerCase();
        Library.SortBy sort = parseSort(sortParam);
        DynamicArray<Book> list;
        String method;
        boolean sorted = false;

        if (q.isEmpty()) {
            if (cat.isEmpty()) {
                if (sort == null) { list = lib.allBooks(); method = "Array (inventory order)"; }
                else { list = lib.sortedBooks(sort); method = sortName(sort); sorted = true; }
            } else {
                list = lib.booksInCategory(cat);
                method = "Merge sort + recursive binary search (category)";
            }
        } else {
            Book exact = lib.findByIsbn(q);
            if (exact != null) {
                list = new DynamicArray<>();
                list.add(exact);
                method = "Hash table lookup (ISBN or library code)";
            } else {
                list = lib.searchTitlePrefix(q);
                method = "Binary search tree (title prefix)";
                if (list.isEmpty()) { list = lib.searchContains(q); method = "Linear scan (title/author contains)"; }
            }
            if (!cat.isEmpty()) {
                DynamicArray<Book> filtered = new DynamicArray<>();
                for (int i = 0; i < list.size(); i++)
                    if (list.get(i).getCategory().equalsIgnoreCase(cat)) filtered.add(list.get(i));
                list = filtered;
            }
        }
        if (sort != null && !sorted) { lib.sortList(list, sort); method += " + " + sortName(sort); }

        Json.Arr arr = new Json.Arr();
        for (int i = 0; i < list.size(); i++) arr.add(bookJson(list.get(i)));
        return new Json.Obj().put("method", method).put("count", list.size()).putRaw("books", arr).toString();
    }

    private static Library.SortBy parseSort(String s) {
        switch (s) {
            case "category":   return Library.SortBy.CATEGORY;
            case "title":      return Library.SortBy.TITLE;
            case "author":     return Library.SortBy.AUTHOR;
            case "available":  return Library.SortBy.AVAILABLE;
            case "isbn":       return Library.SortBy.ISBN;
            case "popularity": return Library.SortBy.POPULARITY;
            default:           return null;
        }
    }

    private static String sortName(Library.SortBy s) {
        switch (s) {
            case CATEGORY: return "Merge sort (category)";
            case TITLE:    return "Merge sort (title)";
            case AUTHOR:   return "Merge sort (author)";
            case AVAILABLE: return "Quick sort (most available)";
            case ISBN:     return "Quick sort (ISBN)";
            default:       return "Quick sort (popularity)";
        }
    }

    private Json.Obj bookJson(Book b) {
        return new Json.Obj().put("isbn", b.getIsbn()).put("title", b.getTitle()).put("author", b.getAuthor())
                .put("category", b.getCategory()).put("total", b.getTotalCopies()).put("available", b.getAvailableCopies())
                .put("timesBorrowed", b.getTimesBorrowed()).put("waiting", b.getWaitlist().size());
    }

    private String top() {
        Json.Arr arr = new Json.Arr();
        DynamicArray<Book> top = lib.mostBorrowed(5);
        for (int i = 0; i < top.size(); i++) arr.add(bookJson(top.get(i)));
        return arr.toString();
    }

    // ============================================================ borrowers
    private String borrowers() {
        Json.Arr arr = new Json.Arr();
        DynamicArray<Borrower> list = lib.allBorrowers();
        for (int i = 0; i < list.size(); i++) {
            Borrower b = list.get(i);
            boolean late = false;
            for (BorrowRecord r : b.getHistory()) if (r.isActive() && r.daysOverdue(lib.today()) > 0) late = true;
            arr.add(new Json.Obj().put("id", b.getId()).put("name", b.getName()).put("email", b.getEmail())
                    .put("type", b.getType()).put("activeLoans", b.getActiveLoans()).put("maxLoans", Library.MAX_LOANS)
                    .put("hasOverdue", late));
        }
        return arr.toString();
    }

    private String waitlists() {
        Json.Arr arr = new Json.Arr();
        DynamicArray<Book> books = lib.booksWithWaitlist();
        for (int i = 0; i < books.size(); i++) {
            Book b = books.get(i);
            Json.Arr who = new Json.Arr();
            for (String id : b.getWaitlist())
                who.add(new Json.Obj().put("id", id).put("name", waitName(id)));
            arr.add(new Json.Obj().put("isbn", b.getIsbn()).put("title", b.getTitle()).putRaw("waiting", who));
        }
        return arr.toString();
    }

    // ============================================================ history & reports
    private String history(HashTable<String> p) {
        Iterable<BorrowRecord> records;
        if (!v(p, "borrowerId").isEmpty()) {
            Borrower b = lib.findBorrower(v(p, "borrowerId"));
            if (b == null) throw new IllegalArgumentException("No borrower with that ID.");
            records = b.getHistory();
        } else {
            records = lib.fullHistory();
        }
        Json.Arr arr = new Json.Arr();
        for (BorrowRecord r : records) arr.add(recordJson(r));
        return arr.toString();
    }

    private String overdue() {
        Json.Arr arr = new Json.Arr();
        DynamicArray<BorrowRecord> list = lib.overdueReport();
        for (int i = 0; i < list.size(); i++) arr.add(recordJson(list.get(i)));
        return arr.toString();
    }

    private Json.Obj recordJson(BorrowRecord r) {
        LocalDate today = lib.today();
        int late = r.daysOverdue(today);
        String status = !r.isActive() ? "returned" : (late > 0 ? "overdue" : "out");
        return new Json.Obj().put("id", r.getId()).put("isbn", r.getIsbn()).put("title", r.getTitle()).put("borrowerId", r.getBorrowerId())
                .put("borrowerName", r.getBorrowerName()).put("borrowDate", r.getBorrowDate().toString())
                .put("dueDate", r.getDueDate().toString())
                .put("returnDate", r.getReturnDate() == null ? null : r.getReturnDate().toString())
                .put("daysOverdue", late).put("fine", r.fine(today, Library.FINE_PER_DAY)).put("status", status);
    }

    private String stats() {
        DynamicArray<Book> books = lib.allBooks();
        int copies = 0, available = 0;
        for (int i = 0; i < books.size(); i++) { copies += books.get(i).getTotalCopies(); available += books.get(i).getAvailableCopies(); }
        int active = 0, overdue = 0;
        for (BorrowRecord r : lib.fullHistory()) {
            if (r.isActive()) { active++; if (r.daysOverdue(lib.today()) > 0) overdue++; }
        }
        return new Json.Obj().put("titles", lib.bookCount()).put("copies", copies).put("available", available)
                .put("borrowers", lib.borrowerCount()).put("activeLoans", active).put("overdue", overdue)
                .put("today", lib.today().toString()).put("hashBuckets", lib.hashBuckets())
                .put("hashLongestChain", lib.hashLongestChain()).put("treeHeight", lib.treeHeight())
                .put("undoDepth", lib.undoDepth()).put("loanDays", Library.LOAN_DAYS).put("database", lib.storageLabel())
                .put("dayOffset", lib.dayOffset())
                .put("maxLoans", Library.MAX_LOANS).put("finePerDay", Library.FINE_PER_DAY).toString();
    }

    // ============================================================ helpers
    private User user(HttpExchange ex) {
        User u = auth.getSession(cookie(ex, "sid"));
        if (u == null) throw new HttpError(401, "Please sign in.");
        return u;
    }

    private static void post(String method) {
        if (!"POST".equals(method)) throw new HttpError(405, "Use POST for this action.");
    }

    private static String error(String msg) { return new Json.Obj().put("error", msg).toString(); }

    private static String v(HashTable<String> p, String key) {
        String s = p.get(key);
        return s == null ? "" : s.trim();
    }

    private static int num(HashTable<String> p, String key, String label) {
        try { return Integer.parseInt(v(p, key)); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(label + " must be a whole number."); }
    }

    private static String cookie(HttpExchange ex, String name) {
        String header = ex.getRequestHeaders().getFirst("Cookie");
        if (header == null) return null;
        for (String part : header.split(";")) {
            String s = part.trim();
            if (s.startsWith(name + "=")) return s.substring(name.length() + 1);
        }
        return null;
    }

    private static void parseParams(String raw, HashTable<String> out) {
        if (raw == null || raw.isEmpty()) return;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            try {
                String k = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), "UTF-8");
                String val = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                out.put(k, val);
            } catch (IOException | IllegalArgumentException e) {
                // ignore malformed pair
            }
        }
    }

    private static String readBody(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) {
            buf.write(chunk, 0, n);
            if (buf.size() > 100_000) throw new HttpError(413, "Request too large.");
        }
        return buf.toString("UTF-8");
    }
}
