Database Enhancement

The contact, task and appointment services now save their data in a SQLite database instead of HashMaps.

New files:
Database.java - connects to SQLite, makes the tables, handles users/login, the activity log and backups
Crypto.java - encrypts the private fields before they are saved
User.java - the logged in user (admin or not)
Main.java - small demo that connects, logs in and adds/gets a contact

To run it you need the sqlite-jdbc, slf4j-api and slf4j-nop jars (and JUnit 5 for the tests) on the classpath.
Set the DB_KEY environment variable to a passphrase. The first time you run it, also set ADMIN_PASSWORD (at least 8 characters) to create the admin user.
Keep using the same DB_KEY, a different one can not read the saved data.

The tests are in the test folder and use an in-memory database.

Limits: only the private fields are encrypted, there is one shared key, there is no limit on login attempts, and backups are only made when the program starts.
