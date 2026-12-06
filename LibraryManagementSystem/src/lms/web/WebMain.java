package lms.web;

import java.io.IOException;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.sun.net.httpserver.HttpServer;

import lms.Library;
import lms.SampleData;
import lms.db.NullStore;
import lms.db.SqliteStore;
import lms.db.Store;

/**
 * Starts the Library Management System as a website.
 * Run this class, then open http://localhost:8080 in your browser.
 */
public class WebMain {
    public static void main(String[] args) throws IOException {
        Path webDir = findWebFolder();

        // Program arguments: an optional port number, and --memory to run without the database (testing only).
        boolean memoryOnly = false;
        int port = 8080;
        for (String a : args) {
            if (a.equals("--memory")) memoryOnly = true;
            else port = Integer.parseInt(a);
        }

        // The database file is data/nexora.db (created on the first run).
        Store store = memoryOnly ? new NullStore() : new SqliteStore("data/nexora.db");
        store.open();
        Library lib = new Library(store);
        if (lib.isFirstRun()) {
            SampleData.load(lib);                       // only the very first time
            System.out.println("First run: sample books, borrowers and loans were loaded.");
        }
        AuthService auth = new AuthService(store);

        HttpServer server = null;
        for (int tries = 0; tries < 10 && server == null; tries++) {
            try {
                server = HttpServer.create(new InetSocketAddress(port), 0);
            } catch (BindException e) {
                System.out.println("Port " + port + " is busy, trying " + (port + 1) + "...");
                port++;
            }
        }
        if (server == null) throw new IOException("No free port found.");

        server.createContext("/api/", new ApiHandler(lib, auth));
        server.createContext("/", new StaticHandler(webDir));
        server.start();
        final Store toClose = store;
        Runtime.getRuntime().addShutdownHook(new Thread(toClose::close));

        System.out.println("==============================================");
        System.out.println("  NEXORA Library Management System is running");
        System.out.println("  Open:  http://localhost:" + port);
        System.out.println("  Librarian login:  " + AuthService.DEFAULT_EMAIL + " / " + AuthService.DEFAULT_PASSWORD);
        System.out.println(memoryOnly ? "  MEMORY ONLY: nothing is saved (testing mode)" : "  Data is saved in: data/nexora.db (SQLite)");
        System.out.println("  Stop the server with the red square in Eclipse's Console.");
        System.out.println("==============================================");
    }

    /** Eclipse runs from the project folder, but we also check one level up for safety. */
    private static Path findWebFolder() {
        String[] candidates = {"web", "../web", "LibraryManagementSystem/web"};
        for (String c : candidates) {
            Path p = Paths.get(c);
            if (Files.isDirectory(p) && Files.isRegularFile(p.resolve("index.html"))) return p;
        }
        throw new IllegalStateException("Cannot find the 'web' folder with index.html. "
                + "Run the program from the project folder (Eclipse does this by default).");
    }
}
