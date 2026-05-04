package com.example.mindmatters.utils;

import com.example.mindmatters.classes.Appointment;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Creates Firestore-backed in-app notification logs for both app roles.
 */
public final class NotificationLogHelper {
    private static final String COLLECTION = "notification_logs";
    private static final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private NotificationLogHelper() {
    }

    public static void createBookingLogs(Appointment appointment) {
        if (appointment == null) return;
        writeLog(appointment.getStudentId(), "student", "system", appointment,
                "Appointment booked",
                "Your appointment with " + fallback(appointment.getCounsellorName(), "your counsellor")
                        + " was booked.",
                "booking", null);
        writeLog(appointment.getCounsellorId(), "counsellor", "student", appointment,
                "New booking",
                fallback(appointment.getStudentName(), "A student")
                        + " booked an appointment with you.",
                "booking", null);
    }

    public static void createCancellationLog(Appointment appointment, String actorType) {
        if (appointment == null) return;
        if ("student".equals(actorType)) {
            writeLog(appointment.getCounsellorId(), "counsellor", "student", appointment,
                    "Appointment cancelled",
                    fallback(appointment.getStudentName(), "A student")
                            + " cancelled their appointment with you.",
                    "cancellation", null);
        } else {
            writeLog(appointment.getStudentId(), "student", "counsellor", appointment,
                    "Appointment cancelled",
                    fallback(appointment.getCounsellorName(), "Your counsellor")
                            + " cancelled your appointment.",
                    "cancellation", null);
        }
    }

    public static void createRescheduleLog(Appointment appointment) {
        if (appointment == null) return;
        writeLog(appointment.getCounsellorId(), "counsellor", "student", appointment,
                "Appointment rescheduled",
                fallback(appointment.getStudentName(), "A student")
                        + " rescheduled their appointment.",
                "reschedule", null);
    }

    public static void createIntakeSubmittedLog(String appointmentId) {
        if (appointmentId == null || appointmentId.isEmpty()) return;
        db.collection("appointments").document(appointmentId).get()
                .addOnSuccessListener(document -> {
                    Appointment appointment = document.toObject(Appointment.class);
                    if (appointment != null) {
                        appointment.setAppointmentId(document.getId());
                        writeLog(appointment.getCounsellorId(), "counsellor", "student", appointment,
                                "Intake form submitted",
                                fallback(appointment.getStudentName(), "A student")
                                        + " submitted their pre-session intake form.",
                                "intake", null);
                    }
                });
    }

    public static void createFeedbackSubmittedLog(String historyDocId, Map<String, Object> item) {
        if (item == null) return;
        Appointment appointment = appointmentFromMap(historyDocId, item);
        writeLog(stringValue(item, "counsellorId"), "counsellor", "student", appointment,
                "Feedback submitted",
                fallback(stringValue(item, "studentName"), "A student")
                        + " submitted feedback for a completed appointment.",
                "feedback", null);
    }

    public static void createReminderLogsForUser(String userId, String recipientType) {
        if (userId == null || userId.isEmpty()) return;
        String ownerField = "counsellor".equals(recipientType) ? "counsellorId" : "studentId";
        db.collection("appointments")
                .whereEqualTo(ownerField, userId)
                .whereEqualTo("status", "BOOKED")
                .get()
                .addOnSuccessListener(query -> {
                    LocalDateTime now = LocalDateTime.now();
                    for (com.google.firebase.firestore.DocumentSnapshot document : query.getDocuments()) {
                        Appointment appointment = document.toObject(Appointment.class);
                        if (appointment == null) continue;
                        appointment.setAppointmentId(document.getId());
                        if (isInReminderWindow(appointment, now)) {
                            String logId = document.getId() + "_" + userId + "_60_minute_reminder";
                            String otherName = "counsellor".equals(recipientType)
                                    ? fallback(appointment.getStudentName(), "your student")
                                    : fallback(appointment.getCounsellorName(), "your counsellor");
                            writeLog(userId, recipientType, "system", appointment,
                                    "Appointment starts soon",
                                    "Your appointment with " + otherName + " starts in 60 minutes.",
                                    "reminder", logId);
                        }
                    }
                });
    }

    private static boolean isInReminderWindow(Appointment appointment, LocalDateTime now) {
        try {
            LocalDate date = LocalDate.parse(appointment.getAppointmentDate());
            LocalTime time = LocalTime.parse(appointment.getStartTime());
            LocalDateTime startsAt = LocalDateTime.of(date, time);
            LocalDateTime reminderStartsAt = startsAt.minusMinutes(60);
            return !now.isBefore(reminderStartsAt) && now.isBefore(startsAt);
        } catch (Exception e) {
            return false;
        }
    }

    private static Appointment appointmentFromMap(String appointmentId, Map<String, Object> item) {
        Appointment appointment = new Appointment();
        appointment.setAppointmentId(appointmentId);
        appointment.setStudentId(stringValue(item, "studentId"));
        appointment.setStudentName(stringValue(item, "studentName"));
        appointment.setCounsellorId(stringValue(item, "counsellorId"));
        appointment.setCounsellorName(stringValue(item, "counsellorName"));
        appointment.setAppointmentDate(stringValue(item, "appointmentDate"));
        appointment.setStartTime(stringValue(item, "startTime"));
        appointment.setEndTime(stringValue(item, "endTime"));
        return appointment;
    }

    private static void writeLog(String recipientId,
                                 String recipientType,
                                 String actorType,
                                 Appointment appointment,
                                 String title,
                                 String body,
                                 String type,
                                 String fixedDocId) {
        if (recipientId == null || recipientId.isEmpty() || appointment == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("recipientId", recipientId);
        data.put("recipientType", recipientType);
        data.put("actorType", actorType);
        data.put("appointmentId", appointment.getAppointmentId());
        data.put("appointmentDate", appointment.getAppointmentDate());
        data.put("startTime", appointment.getStartTime());
        data.put("endTime", appointment.getEndTime());
        data.put("title", title);
        data.put("body", body);
        data.put("type", type);
        data.put("read", false);
        data.put("createdAt", Timestamp.now());

        if (fixedDocId == null) {
            db.collection(COLLECTION).add(data);
        } else {
            db.collection(COLLECTION).document(fixedDocId).get()
                    .addOnSuccessListener(document -> {
                        if (!document.exists()) {
                            document.getReference().set(data);
                        }
                    });
        }
    }

    private static String fallback(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private static String stringValue(Map<String, Object> item, String key) {
        Object value = item.get(key);
        return value instanceof String ? ((String) value).trim() : "";
    }
}
