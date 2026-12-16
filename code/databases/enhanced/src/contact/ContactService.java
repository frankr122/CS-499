package contact;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import database.Crypto;
import database.Database;
import security.User;

//stores contacts in the database instead of a HashMap
public class ContactService {

	private final Database db;
	private final Crypto crypto;
	private final User user;

	public ContactService(Database db, Crypto crypto, User user) {
		if (user == null) {
			throw new IllegalArgumentException("Log in first");
		}
		this.db = db;
		this.crypto = crypto;
		this.user = user;
	}

	//only admins can add, update or delete
	private void checkAdmin(String action, String id) {
		if (!user.isAdmin()) {
			db.log(user.getUsername(), action, id, "DENIED");
			throw new SecurityException("You do not have permission to do that");
		}
	}

	//adds new contact to the database
	public void addContact(Contact contact) {
		String id = contact.getContactID();
		checkAdmin("ADD_CONTACT", id);
		//checks if id exists
		if (read(id) != null) {
			db.log(user.getUsername(), "ADD_CONTACT", id, "FAILED");
			throw new IllegalArgumentException("Contact Id already exists");
		}
		String sql = "INSERT INTO contacts (contact_id, first_name, last_name, phone, address) VALUES (?, ?, ?, ?, ?)";
		try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
			ps.setString(1, id);
			ps.setString(2, crypto.encrypt(contact.getFirstName()));
			ps.setString(3, crypto.encrypt(contact.getLastName()));
			ps.setString(4, crypto.encrypt(contact.getPhoneNumber()));
			ps.setString(5, crypto.encrypt(contact.getAddress()));
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		db.log(user.getUsername(), "ADD_CONTACT", id, "OK");
	}

	//deletes contact
	public void deleteContact(String contactId) {
		checkAdmin("DELETE_CONTACT", contactId);
		if (read(contactId) == null) {
			db.log(user.getUsername(), "DELETE_CONTACT", contactId, "FAILED");
			throw new IllegalArgumentException("Contact Id not found");
		}
		try (PreparedStatement ps = db.getConnection().prepareStatement("DELETE FROM contacts WHERE contact_id = ?")) {
			ps.setString(1, contactId);
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		db.log(user.getUsername(), "DELETE_CONTACT", contactId, "OK");
	}

	//the update methods load the contact, change it (so the new value is
	//validated), then save the whole row
	public void updateFirstName(String contactId, String firstName) {
		Contact contact = loadForUpdate(contactId);
		contact.setFirstName(firstName);
		save(contact);
	}

	public void updateLastName(String contactId, String lastName) {
		Contact contact = loadForUpdate(contactId);
		contact.setLastName(lastName);
		save(contact);
	}

	public void updatePhoneNumber(String contactId, String phoneNumber) {
		Contact contact = loadForUpdate(contactId);
		contact.setPhoneNumber(phoneNumber);
		save(contact);
	}

	public void updateAddress(String contactId, String address) {
		Contact contact = loadForUpdate(contactId);
		contact.setAddress(address);
		save(contact);
	}

	//checks permission and that the id exists, then loads the contact
	private Contact loadForUpdate(String contactId) {
		checkAdmin("UPDATE_CONTACT", contactId);
		Contact contact = read(contactId);
		if (contact == null) {
			db.log(user.getUsername(), "UPDATE_CONTACT", contactId, "FAILED");
			throw new IllegalArgumentException("Contact Id not found");
		}
		return contact;
	}

	private void save(Contact contact) {
		String sql = "UPDATE contacts SET first_name = ?, last_name = ?, phone = ?, address = ? WHERE contact_id = ?";
		try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
			ps.setString(1, crypto.encrypt(contact.getFirstName()));
			ps.setString(2, crypto.encrypt(contact.getLastName()));
			ps.setString(3, crypto.encrypt(contact.getPhoneNumber()));
			ps.setString(4, crypto.encrypt(contact.getAddress()));
			ps.setString(5, contact.getContactID());
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		db.log(user.getUsername(), "UPDATE_CONTACT", contact.getContactID(), "OK");
	}

	//returns the contact, or null if not found
	public Contact getContact(String contactId) {
		Contact contact = read(contactId);
		db.log(user.getUsername(), "GET_CONTACT", contactId, contact == null ? "FAILED" : "OK");
		return contact;
	}

	//reads and decrypts one contact (no logging)
	private Contact read(String contactId) {
		String sql = "SELECT first_name, last_name, phone, address FROM contacts WHERE contact_id = ?";
		try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
			ps.setString(1, contactId);
			ResultSet rs = ps.executeQuery();
			if (!rs.next()) {
				return null;
			}
			return new Contact(contactId, crypto.decrypt(rs.getString(1)), crypto.decrypt(rs.getString(2)),
					crypto.decrypt(rs.getString(3)), crypto.decrypt(rs.getString(4)));
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
	}
}
