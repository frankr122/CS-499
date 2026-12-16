package appointment;

import java.util.Date;

public class Appointment {

    private final String appointmentId;
    private Date appointmentDate;
    private String description;

    // constructor (new appointments must be in the future)
    public Appointment(String appointmentId, Date appointmentDate, String description) {
        this(appointmentId, appointmentDate, description, true);
    }

    private Appointment(String appointmentId, Date appointmentDate, String description, boolean checkDate) {

        // validates appointment ID
        if (appointmentId == null || appointmentId.length() > 10) {
            throw new IllegalArgumentException("Invalid appointment ID");
        }

        // validates appointment date
        if (appointmentDate == null || (checkDate && appointmentDate.before(new Date()))) {
            throw new IllegalArgumentException("Invalid appointment date");
        }

        // validates description
        if (description == null || description.length() > 50) {
            throw new IllegalArgumentException("Invalid description");
        }

        this.appointmentId = appointmentId;
        this.appointmentDate = appointmentDate;
        this.description = description;
    }

    // used when loading from the database; a saved appointment can be
    // in the past by then, so the date check is skipped
    static Appointment fromDatabase(String appointmentId, Date appointmentDate, String description) {
        return new Appointment(appointmentId, appointmentDate, description, false);
    }

    // getters
    public String getAppointmentId() {
        return appointmentId;
    }

    public Date getAppointmentDate() {
        return appointmentDate;
    }

    public String getDescription() {
        return description;
    }

    // setters for updatable fields
    public void setAppointmentDate(Date appointmentDate) {
        if (appointmentDate == null || appointmentDate.before(new Date())) {
            throw new IllegalArgumentException("Invalid appointment date");
        }
        this.appointmentDate = appointmentDate;
    }

    public void setDescription(String description) {
        if (description == null || description.length() > 50) {
            throw new IllegalArgumentException("Invalid description");
        }
        this.description = description;
    }
}
