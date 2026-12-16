import java.io.IOException;
import java.sql.SQLException;
import java.util.Scanner;

import contact.Contact;
import contact.ContactService;
import database.Crypto;
import database.Database;
import security.User;

//demo: connect, log in, add/get a contact
//needs DB_KEY set (and ADMIN_PASSWORD the first time)
public class Main {

	public static void main(String[] args) {
		Database db;
		try {
			db = new Database("cs320.db");
		} catch (SQLException e) {
			System.out.println("Could not connect to the database");
			return;
		}

		try {
			//backup every time the program starts
			System.out.println("Backup saved: " + db.backup("backups"));
			Crypto crypto = new Crypto(System.getenv("DB_KEY"));

			//first run: make the admin user
			if (!db.hasUsers()) {
				db.addUser("admin", System.getenv("ADMIN_PASSWORD"), true);
				System.out.println("Created the admin user");
			}

			Scanner in = new Scanner(System.in);
			System.out.print("Username: ");
			String name = in.nextLine();
			System.out.print("Password: ");
			User user = db.login(name, in.nextLine());
			if (user == null) {
				System.out.println("Login failed");
				return;
			}

			ContactService contacts = new ContactService(db, crypto, user);
			if (contacts.getContact("1") == null && user.isAdmin()) {
				contacts.addContact(new Contact("1", "Jane", "Doe", "5551234567", "1 Main St"));
			}
			Contact c = contacts.getContact("1");
			if (c != null) {
				System.out.println("Contact 1: " + c.getFirstName() + " " + c.getLastName());
			}

			System.out.println("Last 5 log entries:");
			for (String entry : db.recentLog(5)) {
				System.out.println("  " + entry);
			}
		} catch (IOException | IllegalArgumentException | IllegalStateException | SecurityException e) {
			System.out.println("Error: " + e.getMessage());
		} finally {
			db.close();
		}
	}
}
