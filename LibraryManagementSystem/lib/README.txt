PUT THE TWO SQLITE JAR FILES IN THIS FOLDER
===========================================
Nexora saves its data in a SQLite database. Java talks to SQLite through a "driver"
jar file. Download these two files and copy them into this lib/ folder:

  1. sqlite-jdbc-3.46.0.0.jar     https://github.com/xerial/sqlite-jdbc/releases  (Assets > the .jar file)
  2. slf4j-api-1.7.36.jar         https://mvnrepository.com/artifact/org.slf4j/slf4j-api/1.7.36  (Files > jar)

Then, in Eclipse:
  - Right-click the project > Refresh (F5) so the jars show up under lib/
  - Select BOTH jars > right-click > Build Path > Add to Build Path
  - A "Referenced Libraries" entry appears in the Package Explorer

Commit the two jars to GitHub (git add lib/*.jar) so your groupmates get them when they pull.
The database file itself (data/nexora.db) is created automatically the first time you run
lms.web.WebMain, and is NOT committed (each computer keeps its own copy).
