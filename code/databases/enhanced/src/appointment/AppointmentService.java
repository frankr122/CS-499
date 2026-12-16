package appointment;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Date;

import database.Crypto;
import database.Database;
import security.User;

//stores appointments in the database (the date is saved as milliseconds)
public class AppointmentService {

    private final Database db;
    private final Crypto crypto;
    private final User user;

    public AppointmentService(Database db, Crypto crypto, User user) {
        if (user == null) {
            throw new IllegalArgumentException("Log in first");
        }
        this.db = db;
        this.crypto = crypto;
        this.user = user;
    }

    // only admins can add or delete
    private void checkAdmin(String action, String id) {
        if (!user.isAdmin()) {
            db.log(user.getUsername(), action, id, "DENIED");
            throw new SecurityException("You do not have permission to do that");
        }
    }

    // add appointment
    public void addAppointment(Appointment appointment) {
        String id = appointment.getAppointmentId();
        checkAdmin("ADD_APPOINTMENT", id);
        if (read(id) != null) {
            db.log(user.getUsername(), "ADD_APPOINTMENT", id, "FAILED");
            throw new IllegalArgumentException("Appointment ID already exists");
        }
        String sql = "INSERT INTO appointments (appointment_id, appointment_date, description) VALUES (?, ?, ?)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setLong(2, appointment.getAppointmentDate().getTime());
            ps.setString(3, crypto.encrypt(appointment.getDescription()));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
        db.log(user.getUsername(), "ADD_APPOINTMENT", id, "OK");
    }

    // delete appointment by ID
    public void deleteAppointment(String appointmentId) {
        checkAdmin("DELETE_APPOINTMENT", appointmentId);
        if (read(appointmentId) == null) {
            db.log(user.getUsername(), "DELETE_APPOINTMENT", appointmentId, "FAILED");
            return;
        }
        String sql = "DELETE FROM appointments WHERE appointment_id = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, appointmentId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
        db.log(user.getUsername(), "DELETE_APPOINTMENT", appointmentId, "OK");
    }

    // returns the appointment, or null if not found
    public Appointment getAppointment(String appointmentId) {
        Appointment appointment = read(appointmentId);
        db.log(user.getUsername(), "GET_APPOINTMENT", appointmentId, appointment == null ? "FAILED" : "OK");
        return appointment;
    }

    // reads and decrypts one appointment (no logging)
    private Appointment read(String appointmentId) {
        String sql = "SELECT appointment_date, description FROM appointments WHERE appointment_id = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, appointmentId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            return Appointment.fromDatabase(appointmentId, new Date(rs.getLong(1)),
                    crypto.decrypt(rs.getString(2)));
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
    }
}
