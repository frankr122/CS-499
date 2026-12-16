package task;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

public class TaskTest {
	@Test
	public void testSuccessfulTaskCreation() {
		Task task = new Task("98765", "TestTask", "TestTaskDescription");
		assertEquals("98765", task.getID());
		assertEquals("TestTask", task.getName());
		assertEquals("TestTaskDescription", task.getDescription());
	}

	@Test
	public void idTooLong() {
		assertThrows(IllegalArgumentException.class, () -> new Task("12345678910", "name", "description"));
	}

	@Test
	public void nameTooLong() {
		assertThrows(IllegalArgumentException.class, () -> new Task("123", "namenamenamenamenamenamename", "description"));
	}

	@Test
	public void descriptionTooLong() {
		assertThrows(IllegalArgumentException.class, () -> new Task("123", "name", "d".repeat(51)));
	}


	@Test
	public void testSetName() {
		Task task = new Task("6454", "TestName", "TestDescription");
		task.setName("NewName");
		assertEquals("NewName", task.getName());
	}

	@Test
	public void testSetDescription() {
		Task task = new Task("6454", "TestName", "TestDescription");
		task.setDescription("NewDescription");
		assertEquals("NewDescription", task.getDescription());
	}
}
