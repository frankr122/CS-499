package appointment;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import database.TestSetup;

public class AppointmentServiceTest {

	TestSetup t;
	AppointmentService service;

	@BeforeEach
	void setUp() {
		t = new TestSetup();
		service = new AppointmentService(t.db, t.crypto, t.admin);
	}

	@AfterEach
	void tearDown() {
		t.close();
	}

	private Date future() {
		return new Date(System.currentTimeMillis() + 100000);
	}

	@Test
	void testAddAndGet() {
		Date d = future();
		service.addAppointment(new Appointment("1", d, "Doctor visit"));
		Appointment a = service.getAppointment("1");
		assertEquals(d, a.getAppointmentDate());
		assertEquals("Doctor visit", a.getDescription());
	}

	@Test
	void testDuplicateId() {
		service.addAppointment(new Appointment("1", future(), "A"));
		assertThrows(IllegalArgumentException.class, () -> service.addAppointment(new Appointment("1", future(), "B")));
	}

	@Test
	void testDelete() {
		service.addAppointment(new Appointment("1", future(), "A"));
		service.deleteAppointment("1");
		assertNull(service.getAppointment("1"));
	}

	@Test
	void testDeleteMissingDoesNothing() {
		assertDoesNotThrow(() -> service.deleteAppointment("nope"));
	}

	@Test
	void testPastAppointmentStillLoads() throws InterruptedException {
		service.addAppointment(new Appointment("1", new Date(System.currentTimeMillis() + 50), "Soon"));
		Thread.sleep(120);
		Appointment a = service.getAppointment("1");
		assertNotNull(a);
		assertEquals("Soon", a.getDescription());
	}
}
