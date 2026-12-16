package contact;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

public class ContactTest {

	@Test
	void testCreateContact() {
		Contact contact = new Contact("1", "Joe", "Bob", "7898675309", "369 Test Street");
		assertEquals("1", contact.getContactID());
		assertEquals("Joe", contact.getFirstName());
		assertEquals("Bob", contact.getLastName());
		assertEquals("7898675309", contact.getPhoneNumber());
		assertEquals("369 Test Street", contact.getAddress());
	}

	@Test
	void testNullFirstName() {
		assertThrows(IllegalArgumentException.class, () -> new Contact("1", null, "Bob", "7898675309", "369 Test Street"));
	}

	@Test
	void testNullLastName() {
		assertThrows(IllegalArgumentException.class, () -> new Contact("1", "Joe", null, "7898675309", "369 Test Street"));
	}

	@Test
	void testLongContactID() {
		assertThrows(IllegalArgumentException.class, () -> new Contact("12345678910", "Joe", "Bob", "7898675309", "369 Test Street"));
	}

	@Test
	void testPhoneNumInvalid() {
		assertThrows(IllegalArgumentException.class, () -> new Contact("1", "Joe", "Bob", "7898675a", "369 Test Street"));
	}

	@Test
	void testAddressIncorrect() {
		assertThrows(IllegalArgumentException.class, () -> new Contact("1", "Joe", "Bob", "7898675309", "x".repeat(31)));
	}

	@Test
	void testSetters() {
		Contact c = new Contact("1", "Joe", "Bob", "7898675309", "369 Test Street");
		c.setFirstName("Sam");
		c.setLastName("Lee");
		c.setPhoneNumber("1112223333");
		c.setAddress("5 Elm St");
		assertEquals("Sam", c.getFirstName());
		assertEquals("Lee", c.getLastName());
		assertEquals("1112223333", c.getPhoneNumber());
		assertEquals("5 Elm St", c.getAddress());
	}

}
