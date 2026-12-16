package task;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import database.TestSetup;

public class TaskServiceTest {

	TestSetup t;
	TaskService service;

	@BeforeEach
	void setUp() {
		t = new TestSetup();
		service = new TaskService(t.db, t.crypto, t.admin);
	}

	@AfterEach
	void tearDown() {
		t.close();
	}

	@Test
	void testAddAndGet() {
		service.addTask(new Task("1", "Name", "Description"));
		Task task = service.getTask("1");
		assertEquals("Name", task.getName());
		assertEquals("Description", task.getDescription());
	}

	@Test
	void testDuplicateId() {
		service.addTask(new Task("1", "Name", "Description"));
		assertThrows(IllegalArgumentException.class, () -> service.addTask(new Task("1", "Other", "Other")));
	}

	@Test
	void testDelete() {
		service.addTask(new Task("1", "Name", "Description"));
		service.deleteTask("1");
		assertNull(service.getTask("1"));
	}

	@Test
	void testDeleteMissingDoesNothing() {
		assertDoesNotThrow(() -> service.deleteTask("nope"));
	}

	@Test
	void testUpdates() {
		service.addTask(new Task("1", "Name", "Description"));
		service.updateTaskName("1", "New name");
		service.updateTaskDescription("1", "New description");
		Task task = service.getTask("1");
		assertEquals("New name", task.getName());
		assertEquals("New description", task.getDescription());
	}

	@Test
	void testUpdateMissingDoesNothing() {
		assertDoesNotThrow(() -> service.updateTaskName("nope", "x"));
		assertDoesNotThrow(() -> service.updateTaskDescription("nope", "x"));
		assertNull(service.getTask("nope"));
	}

	@Test
	void testInvalidUpdateKeepsOldValue() {
		service.addTask(new Task("1", "Name", "Description"));
		assertThrows(IllegalArgumentException.class, () -> service.updateTaskName("1", "n".repeat(21)));
		assertEquals("Name", service.getTask("1").getName());
	}
}
