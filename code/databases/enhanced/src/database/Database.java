package database;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import security.User;

//opens the SQLite database and handles tables, users, the activity log and backups
public class Database {

	private final Connection connection;
	private final String path;

	//path is the database file (":memory:" is used for tests)
	public Database(String path) throws SQLException {
		this.path = path;
		connection = DriverManager.getConnection("jdbc:sqlite:" + path);
		try (Statement st = connection.createStatement()) {
			//private fields are stored encrypted (see Crypto)
			st.execute("CREATE TABLE IF NOT EXISTS contacts (contact_id TEXT PRIMARY KEY, "
					+ "first_name TEXT, last_name TEXT, phone TEXT, address TEXT)");
			st.execute("CREATE TABLE IF NOT EXISTS tasks (task_id TEXT PRIMARY KEY, "
					+ "name TEXT, description TEXT)");
			st.execute("CREATE TABLE IF NOT EXISTS appointments (appointment_id TEXT PRIMARY KEY, "
					+ "appointment_date INTEGER, description TEXT)");
			st.execute("CREATE TABLE IF NOT EXISTS users (username TEXT PRIMARY KEY, "
					+ "salt TEXT, password_hash TEXT, is_admin INTEGER)");
			st.execute("CREATE TABLE IF NOT EXISTS activity_log (id INTEGER PRIMARY KEY AUTOINCREMENT, "
					+ "time TEXT, username TEXT, action TEXT, target TEXT, result TEXT)");
		}
	}

	public Connection getConnection() {
		return connection;
	}

	//---- users ----

	public boolean hasUsers() {
		try (PreparedStatement ps = connection.prepareStatement("SELECT 1 FROM users")) {
			return ps.executeQuery().next();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
	}

	public void addUser(String username, String password, boolean admin) {
		if (username == null || username.isEmpty() || password == null || password.length() < 8) {
			throw new IllegalArgumentException("Invalid username or password (8 characters minimum)");
		}
		//random salt so the same password gives a different hash each time
		byte[] salt = new byte[16];
		new SecureRandom().nextBytes(salt);

		String sql = "INSERT INTO users (username, salt, password_hash, is_admin) VALUES (?, ?, ?, ?)";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setString(1, username);
			ps.setString(2, Base64.getEncoder().encodeToString(salt));
			ps.setString(3, hash(password, salt));
			ps.setInt(4, admin ? 1 : 0);
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalArgumentException("That username already exists", e);
		}
	}

	//returns the user, or null if the username or password is wrong
	public User login(String username, String password) {
		String sql = "SELECT salt, password_hash, is_admin FROM users WHERE username = ?";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setString(1, username);
			ResultSet rs = ps.executeQuery();
			if (rs.next() && password != null) {
				byte[] salt = Base64.getDecoder().decode(rs.getString(1));
				if (hash(password, salt).equals(rs.getString(2))) {
					log(username, "LOGIN", "-", "OK");
					return new User(username, rs.getInt(3) == 1);
				}
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		log(username, "LOGIN", "-", "FAILED");
		return null;
	}

	//hash of the salt and password
	private String hash(String password, byte[] salt) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update(salt);
			md.update(password.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(md.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	//---- activity log ----

	//only ids and actions are logged, never phone numbers, addresses or passwords
	public void log(String username, String action, String target, String result) {
		String sql = "INSERT INTO activity_log (time, username, action, target, result) VALUES (?, ?, ?, ?, ?)";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setString(1, new Date().toString());
			ps.setString(2, username);
			ps.setString(3, action);
			ps.setString(4, target);
			ps.setString(5, result);
			ps.executeUpdate();
		} catch (SQLException e) {
			//a logging problem should not crash the program
			System.err.println("Could not write to the activity log");
		}
	}

	//returns the newest entries first
	public List<String> recentLog(int count) {
		List<String> entries = new ArrayList<>();
		String sql = "SELECT time, username, action, target, result FROM activity_log ORDER BY id DESC LIMIT ?";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setInt(1, count);
			ResultSet rs = ps.executeQuery();
			while (rs.next()) {
				entries.add(rs.getString(1) + " | " + rs.getString(2) + " | " + rs.getString(3)
						+ " | " + rs.getString(4) + " | " + rs.getString(5));
			}
		} catch (SQLException e) {
			System.err.println("Could not read the activity log");
		}
		return entries;
	}

	//---- backup ----

	//copies the database file into the backup folder
	public String backup(String folder) throws IOException {
		new File(folder).mkdirs();
		String name = "backup_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".db";
		File copy = new File(folder, name);
		Files.copy(new File(path).toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
		return copy.getPath();
	}

	public void close() {
		try {
			connection.close();
		} catch (SQLException e) {
			System.err.println("Could not close the database");
		}
	}
}
