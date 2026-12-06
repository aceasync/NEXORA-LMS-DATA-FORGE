# Nexora Library Management System: DSA Final Project (Group 2, Data Forge)

A Java library system that runs as a website (and as a console menu). The **librarian is the only user**.
Data is saved in a **SQLite** database. All core data structures are written from scratch
(no `java.util` collections for storage), so every DSA topic can be shown in the code.

## 1. How to run in Eclipse

1. Clone the GitHub repository in Eclipse (**Window > Show View > Git Repositories > Clone a Git repository**), then right-click the repo > **Import Projects... > Import existing Eclipse projects**.
2. **Add the SQLite driver** (one time per computer):
   - Download `sqlite-jdbc-3.46.0.0.jar` (https://github.com/xerial/sqlite-jdbc/releases) and `slf4j-api-1.7.36.jar` (https://mvnrepository.com/artifact/org.slf4j/slf4j-api/1.7.36).
   - Copy both into the project's `lib/` folder, right-click the project > **Refresh**.
   - Select both jars > right-click > **Build Path > Add to Build Path**.
   - Commit the jars (`git add lib/*.jar`) so groupmates receive them on pull.
3. Open `src/lms/web/WebMain.java` > right-click > **Run As > Java Application**.
4. Open **http://localhost:8080** (if 8080 is busy, the Console prints the port it used).
5. Sign in with the demo librarian: `librarian@library.edu` / `librarian123`.
6. Stop the server with the red square in the Eclipse Console.

The first run creates `data/nexora.db` and fills it with sample books, borrowers and loans. After that, everything you do is saved. To start over, stop the server and delete the `data/` folder.

The console menu (`src/lms/Main.java`) uses the same database file. If the SQLite jars are missing, it warns you and runs in memory only.

Java 11 or newer is recommended (built and tested on Java 21).

## 2. Requirements coverage

| Requirement | Where it is done |
|---|---|
| Add, edit, delete books | `Library.addBook / editBook / deleteBook`, Books page |
| Search by title or ISBN | ISBN: hash table. Title: BST prefix search, falls back to a linear "contains" scan |
| Track borrowers | `Borrower` records in a hash table, each with its own history list, Borrowers page |
| Sort books by category | Merge sort by category then title (also title, author; quick sort for ISBN, popularity, availability) |
| Maintain borrowing history | Linked lists (global and per borrower) and the `loans` table in SQLite |
| Borrow and return | `borrowBook / returnBook`, Counter page |

**Limitations respected:** no barcode scanner, no online reservations, single branch.
The librarian is the only user: there are no member accounts and no self-registration. Borrowers are records that the librarian creates and manages. All borrowing is processed by the librarian at the counter. The waitlist is a walk-in queue kept by the librarian, not an online reservation.

**Business rules:** loan period 7 days by default (the librarian can choose 14 or 21); a borrower holds at most 3 books; no second active loan of the same ISBN; a borrower with an overdue book cannot borrow until it is returned; fine P5 per overdue day; waitlist is first come, first served; a book cannot be deleted while a copy is out; total copies cannot be set below the number borrowed; a borrower with books out cannot be deleted.

## 3. DSA topics used (10 topics, requirement is 8+)

| # | Topic | Class | Used for | Complexity |
|---|---|---|---|---|
| 1 | **Arrays** | `DynamicArray` | Book inventory, search results (resizable array: doubles when full) | get/set O(1), add amortized O(1), remove O(n) |
| 2 | **Linked Lists** | `LinkedList` | Borrowing history (global and per borrower, newest first) | addFirst O(1), traverse O(n) |
| 3 | **Hashing** | `HashTable` | ISBN to Book, ID to Borrower, email to librarian account, session token to user; separate chaining, resize at load factor 0.75 | average O(1) |
| 4 | **Sorting** | `Sorter` | Merge sort (category, title, author), quick sort (ISBN, popularity, availability) | O(n log n) |
| 5 | **Searching** | `Searcher` + `Library` | Binary search to jump to a category; linear search for "contains" | O(log n) / O(n) |
| 6 | **Stacks** | `Stack` | Undo last borrow/return (LIFO) | O(1) |
| 7 | **Queues** | `Queue` | Waitlist per book (FIFO) | O(1) |
| 8 | **Trees** | `BinarySearchTree` | Title index: prefix search, in-order traversal, delete | O(h) |
| 9 | **Heaps** | `MaxHeap` | Overdue ranking (most overdue first), top borrowed books | O(log n) per op |
| 10 | **Recursion** | `BinarySearchTree`, `Sorter`, `Searcher` | BST insert/remove/traverse, merge/quick sort, recursive binary search | - |

Why each structure fits the library (good answers for Q&A):
- **Hash table for ISBN**: every borrow, return and lookup starts from an ISBN, so O(1) beats scanning the array.
- **BST for titles**: keeps titles in sorted order, so "starts with..." search only visits the part of the tree that can match.
- **Heap for overdue**: the librarian wants the worst offender first without sorting the whole history.
- **Stack for undo**: the last action must be reversed first.
- **Queue for waitlist**: fairness, first in line gets the book.
- **Linked list for history**: records are only ever added at the front and read in order, so no shifting is needed.

## 4. The database (SQLite)

**Why we still use our own data structures:** the database is where data is *kept*; the data structures are how the program *works with it quickly*. When the server starts, every row is loaded from SQLite into the hash tables, tree, lists and queues. Searching, sorting, ranking and undo run on those structures. Every change (add book, borrow, return, ...) is also written to SQLite, so nothing is lost when the server stops.

```
Browser  -->  ApiHandler  -->  Library (data structures)  -->  Store  -->  SqliteStore  -->  data/nexora.db
                                  search, sort, rules            (interface)   (all the SQL)
```

`lms.db.Store` is the interface, `lms.db.SqliteStore` holds all SQL (plain JDBC with prepared statements), and `lms.db.NullStore` saves nothing (used for tests).

| Table | Columns | Holds |
|---|---|---|
| `librarian` | email (PK), name, salt, password_hash | The one account. Password is a salted SHA-256 hash |
| `books` | isbn (PK), title, author, category, total_copies (>= 1), times_borrowed | The inventory |
| `borrowers` | id (PK, like B001), name, email, type (Student / Professor / Guest) | Borrower records |
| `loans` | id (PK), isbn, title, borrower_id, borrower_name, borrowed_on, due_on, returned_on | Every borrowing transaction. `returned_on` is empty while the book is out. Title and name are copied so history survives later edits or deletions |
| `waitlist` | id (PK), isbn, borrower_id | Queue order is the id order |
| `settings` | key (PK), value | The demo date offset |

Available copies are not stored: they are computed on load as `total_copies` minus the active loans, so the two can never disagree. The undo stack lives in memory only (it is cleared when the server restarts).

## 5. Project structure

```
LibraryManagementSystem/
  lib/                         sqlite-jdbc and slf4j-api jars (you add these), README.txt
  data/nexora.db               created on the first run (not committed)
  web/                         the website: index.html, auth.html, dashboard.html, books.html,
                               borrowers.html, counter.html, history.html, style.css, app.js
  src/lms/
    web/WebMain.java           starts the website (run this one)
    web/ApiHandler.java        JSON endpoints; every one except /api/public, /login needs the librarian signed in
    web/AuthService.java       the librarian account + sessions (salted SHA-256, hash tables)
    web/StaticHandler.java     serves the web/ files
    web/Json.java              small JSON writer
    db/Store.java              what the library needs from storage
    db/SqliteStore.java        SQLite implementation (all the SQL)
    db/NullStore.java          no-save implementation for tests
    Main.java                  console menu
    Library.java               all business logic; shows which structure powers which feature
    SampleData.java            demo books, borrowers and loans (first run only)
    model/                     Book, Borrower, BorrowRecord
    ds/                        DynamicArray, LinkedList, Stack, Queue, HashTable,
                               BinarySearchTree, MaxHeap, Sorter, Searcher
```

### Website pages (librarian only)

| Page | What it does |
|---|---|
| Home (`index.html`) | Public landing page with library totals and a "Librarian log in" button |
| Sign in (`auth.html`) | Librarian email and password; wrong details are rejected |
| Dashboard | Totals, latest activity, due soon, overdue ranking (heap), most borrowed (heap), "Under the hood" numbers, "+7/14/30 days" demo buttons |
| Books | Search (shows which method answered: hash, tree or linear), category filter, 7 sort options, add / edit / delete |
| Borrowers | Add, edit, delete, search, filter by type, view a borrower's history |
| Counter | Lend a book (7 / 14 / 21 days), return with fine, waitlist, books currently out, undo last action |
| History | Every transaction with fine and status, searchable |

Every page except the home page and the sign in page sends you back to sign in if you are not logged in, and the server also refuses every data request without a login.

## 6. Suggested task split (5 members, 3 weeks)

| Member | Owns | Presentation part |
|---|---|---|
| Leader | `Library.java` integration, `Main.java`, final testing, demo | Introduction, system overview, live demo |
| Member 2 | `DynamicArray`, `LinkedList`, `Stack`, `Queue` | Arrays, linked lists, stacks, queues |
| Member 3 | `HashTable`, `Searcher`, `db/` package (SQLite) | Hashing, searching, the database |
| Member 4 | `Sorter`, `MaxHeap`, reports (overdue, top borrowed) | Sorting and heaps |
| Member 5 | `BinarySearchTree`, `web/` pages, documentation, slides | Trees, recursion, limitations |

| Week | Goal |
|---|---|
| 1 | Everyone clones the repo, gets it running with the SQLite jars, and understands their structures. |
| 2 | Integration, bug fixing, edge cases (empty library, duplicate ISBN, wrong ID). Start documentation and slides. |
| 3 | Rehearse the demo, finish slides, prepare Q&A. |

Every member must be able to explain their own classes line by line.

## 7. Presentation outline (about 13 slides)

1. Title, group members
2. Problem and requirements
3. Scope and limitations (librarian is the only user)
4. System overview (screenshots)
5. Architecture (browser, server, Library, data structures, SQLite)
6. Arrays and linked lists
7. Hashing
8. Sorting and searching
9. Trees and recursion
10. Stacks, queues and heaps
11. The SQLite database
12. Live demo
13. Conclusion, challenges, future work

## 8. Demo script (about 5 minutes)

1. Sign in as the librarian. Show the **Dashboard** (stats, overdue ranking, "Under the hood").
2. **Books**: search an ISBN (hash), search `intro` (tree), search `hawking` (linear fallback). Sort by category and by popularity.
3. **Borrowers**: add a borrower, open a borrower's history.
4. **Counter**: lend *Clean Code* to the new borrower (both copies are already out, so the waitlist rule appears), join the waitlist, return a copy and see the "next on the waitlist" notice.
5. **Undo last action** (stack).
6. **Dashboard**: press "+14 days", show the overdue ranking (heap), then return a late book at the Counter to show the fine.
7. **Stop the server and run it again** to show the data is still there (SQLite).

## 9. Known limits and future work

- The website is meant for one computer. A real deployment would add HTTPS and password change.
- The server handles one request at a time.
- The BST is not self-balancing, so inserting titles in alphabetical order makes it taller. An AVL tree would fix this.
- Undo covers borrow and return only, and is cleared when the server restarts.
- The librarian password can only be changed in the database (no change-password screen yet).
- Not used from the suggested list: graphs, Dijkstra, MST, BFS/DFS, dynamic programming, greedy. They do not fit a single-branch library naturally.
