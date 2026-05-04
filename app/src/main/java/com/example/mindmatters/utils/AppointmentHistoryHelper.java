package com.example.mindmatters.utils;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

public class AppointmentHistoryHelper {
    private static final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public static void archiveAndDelete(String appointmentDocId, String finalStatus) {
        db.collection("appointments").document(appointmentDocId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) return;
                    Map<String, Object> data = new HashMap<>(doc.getData());
                    data.put("status", finalStatus);
                    data.put("archivedAt", Timestamp.now());
                    data.put("originalAppointmentId", appointmentDocId);

                    Object studentId = data.get("studentId");
                    if (studentId instanceof String && !((String) studentId).isEmpty()) {
                        db.collection("users").document((String) studentId).get()
                                .addOnSuccessListener(userDoc -> {
                                    String studentName = userDoc.getString("name");
                                    if (studentName != null && !studentName.isEmpty()) {
                                        data.put("studentName", studentName);
                                    }
                                    saveHistoryAndDeleteAppointment(appointmentDocId, data);
                                })
                                .addOnFailureListener(e -> saveHistoryAndDeleteAppointment(appointmentDocId, data));
                    } else {
                        saveHistoryAndDeleteAppointment(appointmentDocId, data);
                    }
                });
    }

    private static void saveHistoryAndDeleteAppointment(String appointmentDocId, Map<String, Object> data) {
        db.collection("appointment_history")
                .add(data)
                .addOnSuccessListener(ref ->
                        db.collection("appointments")
                                .document(appointmentDocId)
                                .delete());
    }

    /**
     * Checks fields: appointmentDate (yyyy-MM-dd) + endTime (HH:mm) to check if they have passed
     */
    public static boolean isPast(DocumentSnapshot doc) {
        try {
            String dateStr = doc.getString("appointmentDate");
            String endTimeStr = doc.getString("endTime");
            if (dateStr == null || endTimeStr == null) return false;

            LocalDate date = LocalDate.parse(dateStr); // "2026-05-05" — fine

            // Parse 12-hour format: "10:00 AM" or "9:00 AM"
            java.time.format.DateTimeFormatter fmt =
                    java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US);
            LocalTime endTime = LocalTime.parse(endTimeStr.trim().toUpperCase(java.util.Locale.US), fmt);

            LocalDate today = LocalDate.now();
            LocalTime now = LocalTime.now();

            if (date.isBefore(today)) return true;
            if (date.isEqual(today)) return endTime.isBefore(now);
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
