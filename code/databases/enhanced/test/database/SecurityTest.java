package database;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import contact.Contact;
import contact.ContactService;
import security.User;

public class SecurityTest {

	TestSetup t;
	ContactService contacts;

	@BeforeEach
	void setUp() {
		t = new TestSetup();
		contacts = new ContactService(t.db, t.crypto, t.admin);
		contacts.addContact(new Contact("1", "Joe", "Bob", "7898675309", "369 Test Street"));
	}

	@AfterEach
	void tearDown() {
		t.close();
	}

	//reads a column straight from the table, like someone with the file would
	private String rawValue(String table, String column, String where, String id) throws Exception {
		String sql = "SELECT " + column + " FROM " + table + " WHERE " + where + " = ?";
		try (PreparedStatement ps = t.db.getConnection().prepareStatement(sql)) {
			ps.setString(1, id);
			ResultSet rs = ps.executeQuery();
			rs.next();
			return rs.getString(1);
		}
	}

	//---- encryption ----

	@Test
	void testDataIsEncryptedInDatabase() throws Exception {
		assertFalse(rawValue("contacts", "phone", "contact_id", "1").contains("7898675309"));
		assertFalse(rawValue("contacts", "address", "contact_id", "1").contains("369"));
	}

	@Test
	void testWrongKeyCannotDecrypt() {
		String stored = t.crypto.encrypt("secret");
		Crypto other = new Crypto("another passphrase");
		assertThrows(IllegalStateException.class, () -> other.decrypt(stored));
	}

	//---- access control and login ----

	@Test
	void testViewerCanReadButNotChange() {
		ContactService v = new ContactService(t.db, t.crypto, t.viewer);
		assertEquals("Joe", v.getContact("1").getFirstName());
		assertThrows(SecurityException.class, () -> v.addContact(new Contact("2", "A", "B", "1112223333", "x")));
		assertThrows(SecurityException.class, () -> v.deleteContact("1"));
		assertThrows(SecurityException.class, () -> v.updateFirstName("1", "Sam"));
		assertEquals("Joe", contacts.getContact("1").getFirstName());
	}

	@Test
	void testLogin() {
		assertTrue(t.db.login("admin", "adminpass1").isAdmin());
		assertNull(t.db.login("admin", "wrongpass"));
		assertNull(t.db.login("nobody", "adminpass1"));
	}

	@Test
	void testPasswordIsNotStoredAsText() throws Exception {
		assertFalse(rawValue("users", "password_hash", "username", "admin").contains("adminpass1"));
	}

	//---- SQL injection ----

	@Test
	void testSqlInjectionInIds() {
		assertNull(contacts.getContact("1' OR '1'='1"));
		assertThrows(IllegalArgumentException.class, () -> contacts.deleteContact("1' OR '1'='1"));
		contacts.getContact("1'; DROP TABLE contacts; --");
		assertEquals("Joe", contacts.getContact("1").getFirstName());
	}

	@Test
	void testSqlInjectionInLogin() {
		assertNull(t.db.login("admin' --", "x"));
		assertNull(t.db.login("' OR '1'='1", "' OR '1'='1"));
	}

	//---- activity log ----

	@Test
	void testLogRecordsActions() {
		t.db.login("admin", "wrongpass");
		ContactService v = new ContactService(t.db, t.crypto, t.viewer);
		assertThrows(SecurityException.class, () -> v.deleteContact("1"));
		String all = String.join("\n", t.db.recentLog(50));
		assertTrue(all.contains("ADD_CONTACT | 1 | OK"));
		assertTrue(all.contains("admin | LOGIN | - | FAILED"));
		assertTrue(all.contains("viewer | DELETE_CONTACT | 1 | DENIED"));
	}

	@Test
	void testLogHasNoPrivateData() {
		contacts.updatePhoneNumber("1", "1112223333");
		String all = String.join("\n", t.db.recentLog(50));
		assertFalse(all.contains("7898675309"));
		assertFalse(all.contains("1112223333"));
		assertFalse(all.contains("adminpass1"));
	}

	//---- backup ----

	@Test
	void testBackupCanBeOpened() throws Exception {
		File dir = Files.createTempDirectory("backuptest").toFile();
		Database live = new Database(new File(dir, "live.db").getPath());
		User admin = new User("admin", true);
		new ContactService(live, t.crypto, admin)
				.addContact(new Contact("1", "Joe", "Bob", "7898675309", "369 Test Street"));

		String backup = live.backup(new File(dir, "backups").getPath());
		live.close();

		Database restored = new Database(backup);
		ContactService cs = new ContactService(restored, t.crypto, admin);
		assertEquals("7898675309", cs.getContact("1").getPhoneNumber());
		restored.close();
	}
}
