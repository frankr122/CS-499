package contact;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import database.TestSetup;

public class ContactServiceTest {

	TestSetup t;
	ContactService service;

	@BeforeEach
	void setUp() {
		t = new TestSetup();
		service = new ContactService(t.db, t.crypto, t.admin);
	}

	@AfterEach
	void tearDown() {
		t.close();
	}

	private Contact sample() {
		return new Contact("1", "Joe", "Bob", "7898675309", "369 Test Street");
	}

	@Test
	void testAddAndGet() {
		service.addContact(sample());
		Contact c = service.getContact("1");
		assertEquals("Joe", c.getFirstName());
		assertEquals("Bob", c.getLastName());
		assertEquals("7898675309", c.getPhoneNumber());
		assertEquals("369 Test Street", c.getAddress());
	}

	@Test
	void testDuplicateId() {
		service.addContact(sample());
		assertThrows(IllegalArgumentException.class, () -> service.addContact(sample()));
	}

	@Test
	void testGetMissingReturnsNull() {
		assertNull(service.getContact("nope"));
	}

	@Test
	void testDelete() {
		service.addContact(sample());
		service.deleteContact("1");
		assertNull(service.getContact("1"));
	}

	@Test
	void testDeleteMissing() {
		assertThrows(IllegalArgumentException.class, () -> service.deleteContact("nope"));
	}

	@Test
	void testUpdates() {
		service.addContact(sample());
		service.updateFirstName("1", "Sam");
		service.updateLastName("1", "Lee");
		service.updatePhoneNumber("1", "1112223333");
		service.updateAddress("1", "5 Elm St");
		Contact c = service.getContact("1");
		assertEquals("Sam", c.getFirstName());
		assertEquals("Lee", c.getLastName());
		assertEquals("1112223333", c.getPhoneNumber());
		assertEquals("5 Elm St", c.getAddress());
	}

	@Test
	void testUpdateMissing() {
		assertThrows(IllegalArgumentException.class, () -> service.updateFirstName("nope", "Sam"));
		assertThrows(IllegalArgumentException.class, () -> service.updateLastName("nope", "Sam"));
		assertThrows(IllegalArgumentException.class, () -> service.updatePhoneNumber("nope", "1112223333"));
		assertThrows(IllegalArgumentException.class, () -> service.updateAddress("nope", "5 Elm St"));
	}

	@Test
	void testInvalidUpdateKeepsOldValue() {
		service.addContact(sample());
		assertThrows(IllegalArgumentException.class, () -> service.updatePhoneNumber("1", "abc"));
		assertEquals("7898675309", service.getContact("1").getPhoneNumber());
	}

	@Test
	void testSurvivesNewServiceObject() {
		service.addContact(sample());
		ContactService other = new ContactService(t.db, t.crypto, t.viewer);
		assertEquals("Joe", other.getContact("1").getFirstName());
	}
}
