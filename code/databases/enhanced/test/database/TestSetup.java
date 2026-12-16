package database;

import security.User;

//helper for the tests: in-memory database plus an admin and a viewer
public class TestSetup {
	public Database db;
	public Crypto crypto;
	public User admin;
	public User viewer;

	public TestSetup() {
		try {
			db = new Database(":memory:");
		} catch (java.sql.SQLException e) {
			throw new RuntimeException(e);
		}
		crypto = new Crypto("test passphrase");
		db.addUser("admin", "adminpass1", true);
		db.addUser("viewer", "viewerpass1", false);
		admin = db.login("admin", "adminpass1");
		viewer = db.login("viewer", "viewerpass1");
	}

	public void close() {
		db.close();
	}
}
