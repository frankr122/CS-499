package task;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import database.Crypto;
import database.Database;
import security.User;

//stores tasks in the database, same as ContactService
public class TaskService {

	private final Database db;
	private final Crypto crypto;
	private final User user;

	public TaskService(Database db, Crypto crypto, User user) {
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

	//add task
	public void addTask(Task task) {
		checkAdmin("ADD_TASK", task.getID());
		if (read(task.getID()) != null) {
			db.log(user.getUsername(), "ADD_TASK", task.getID(), "FAILED");
			throw new IllegalArgumentException("Task ID already exists.");
		}
		String sql = "INSERT INTO tasks (task_id, name, description) VALUES (?, ?, ?)";
		try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
			ps.setString(1, task.getID());
			ps.setString(2, task.getName());
			ps.setString(3, crypto.encrypt(task.getDescription()));
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		db.log(user.getUsername(), "ADD_TASK", task.getID(), "OK");
	}

	//delete task
	public void deleteTask(String taskID) {
		checkAdmin("DELETE_TASK", taskID);
		if (read(taskID) == null) {
			db.log(user.getUsername(), "DELETE_TASK", taskID, "FAILED");
			return;
		}
		try (PreparedStatement ps = db.getConnection().prepareStatement("DELETE FROM tasks WHERE task_id = ?")) {
			ps.setString(1, taskID);
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		db.log(user.getUsername(), "DELETE_TASK", taskID, "OK");
	}

	//update task name
	public void updateTaskName(String taskID, String newName) {
		checkAdmin("UPDATE_TASK", taskID);
		Task task = read(taskID);
		if (task == null) {
			db.log(user.getUsername(), "UPDATE_TASK", taskID, "FAILED");
			return;
		}
		task.setName(newName);
		save(task);
	}

	//update task description
	public void updateTaskDescription(String taskID, String newDescription) {
		checkAdmin("UPDATE_TASK", taskID);
		Task task = read(taskID);
		if (task == null) {
			db.log(user.getUsername(), "UPDATE_TASK", taskID, "FAILED");
			return;
		}
		task.setDescription(newDescription);
		save(task);
	}

	private void save(Task task) {
		String sql = "UPDATE tasks SET name = ?, description = ? WHERE task_id = ?";
		try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
			ps.setString(1, task.getName());
			ps.setString(2, crypto.encrypt(task.getDescription()));
			ps.setString(3, task.getID());
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
		db.log(user.getUsername(), "UPDATE_TASK", task.getID(), "OK");
	}

	//returns the task, or null if not found
	public Task getTask(String taskID) {
		Task task = read(taskID);
		db.log(user.getUsername(), "GET_TASK", taskID, task == null ? "FAILED" : "OK");
		return task;
	}

	//reads and decrypts one task (no logging)
	private Task read(String taskID) {
		String sql = "SELECT name, description FROM tasks WHERE task_id = ?";
		try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
			ps.setString(1, taskID);
			ResultSet rs = ps.executeQuery();
			if (!rs.next()) {
				return null;
			}
			return new Task(taskID, rs.getString(1), crypto.decrypt(rs.getString(2)));
		} catch (SQLException e) {
			throw new IllegalStateException("Database error", e);
		}
	}
}
