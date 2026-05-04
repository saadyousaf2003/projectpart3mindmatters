package com.example.mindmatters.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import com.example.mindmatters.utils.AppointmentHistoryHelper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mindmatters.R;
import com.example.mindmatters.activities.StudentHomeActivity;
import com.example.mindmatters.classes.Appointment;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.example.mindmatters.utils.StudentBookingUtils;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Detail fragment for a booked appointment and its follow-up actions.
 * Outstanding issues: pre-session form actions are placeholders only. opens to LUMS website for now.
 */
public class StudentAppointmentDetailsFragment extends Fragment
{
    private static final String ARG_COUNSELLOR_NAME = "arg_counsellor_name";
    private static final String ARG_APPOINTMENT_DATE = "arg_appointment_date";
    private static final String ARG_START_TIME = "arg_start_time";
    private static final String ARG_END_TIME = "arg_end_time";
    private static final String ARG_MEETING_MODE = "arg_meeting_mode";
    private static final String ARG_APPOINTMENT_ID = "arg_appointment_id";
    private static final String ARG_STUDENT_LOCK_ID = "arg_student_lock_id";
    private static final String ARG_APPOINTMENT = "arg_appointment";
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public static StudentAppointmentDetailsFragment newInstance(Appointment appointment) {
        StudentAppointmentDetailsFragment fragment = new StudentAppointmentDetailsFragment();
        Bundle args = new Bundle();
        args.putString(ARG_COUNSELLOR_NAME, appointment.getCounsellorName());
        args.putString(ARG_APPOINTMENT_DATE, appointment.getAppointmentDate());
        args.putString(ARG_START_TIME, appointment.getStartTime());
        args.putString(ARG_END_TIME, appointment.getEndTime());
        args.putString(ARG_MEETING_MODE, appointment.getMeetingMode());
        args.putString(ARG_APPOINTMENT_ID, appointment.getAppointmentId());
        args.putString(ARG_STUDENT_LOCK_ID, appointment.getStudentLockId());
        args.putString("arg_counsellor_id", appointment.getCounsellorId());
        args.putSerializable(ARG_APPOINTMENT, appointment);
        fragment.setArguments(args);
        return fragment;
    }

    // Required empty constructor for fragment recreation.
    public StudentAppointmentDetailsFragment() {
    }

    @Nullable
    @Override
    // Inflates the appointment details layout.
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_student_appointment_details, container, false);
    }

    @Override
    // Binds the selected appointment into the placeholder detail actions.
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        if (args == null) {
            return;
        }

        TextView titleText = view.findViewById(R.id.appointment_details_title);
        TextView datetimeText = view.findViewById(R.id.appointment_details_datetime);
        TextView modeText = view.findViewById(R.id.appointment_details_mode);
        Button rescheduleButton = view.findViewById(R.id.reschedule_button);
        Button cancelButton = view.findViewById(R.id.cancel_button);
        Button presessionButton = view.findViewById(R.id.presession_button);

        String appointmentId = args.getString(ARG_APPOINTMENT_ID, "");
        String studentLockId = args.getString(ARG_STUDENT_LOCK_ID, "");
        String counsellorName = args.getString(ARG_COUNSELLOR_NAME, "");

        titleText.setText(args.getString(ARG_COUNSELLOR_NAME, ""));
        datetimeText.setText(StudentBookingUtils.buildAppointmentDateTime(
                args.getString(ARG_APPOINTMENT_DATE, ""),
                args.getString(ARG_START_TIME, ""),
                args.getString(ARG_END_TIME, "")
        ));
        modeText.setText("Meeting mode: " + args.getString(ARG_MEETING_MODE, ""));

        cancelButton.setOnClickListener(v ->
        {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Cancel Appointment")
                    .setMessage("Are you sure you want to cancel your appointment with " + counsellorName + "?")
                    .setPositiveButton("Yes", (dialog, which) -> cancelAppointment(appointmentId, studentLockId))
                    .setNegativeButton("Go Back", null)
                    .show();
        });

        rescheduleButton.setOnClickListener(v ->
        {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Reschedule Appointment")
                    .setMessage("This will cancel your current appointment and let you pick a new time. Continue?")
                    .setPositiveButton("Continue", (dialog, which) -> rescheduleAppointment(appointmentId, studentLockId, args))
                    .setNegativeButton("Go Back", null)
                    .show();
        });

        presessionButton.setOnClickListener(v -> openIntakeForm(appointmentId));
    }

    private void cancelAppointment(String appointmentId, String studentLockId) {
        if (appointmentId.isEmpty()) {
            Toast.makeText(requireContext(), "Unable to cancel — appointment ID missing.", Toast.LENGTH_SHORT).show();
            return;
        }
        db.collection("appointments").document(appointmentId).get()
                .addOnSuccessListener(document -> {
                    Appointment appointment = document.toObject(Appointment.class);
                    if (appointment != null) {
                        appointment.setAppointmentId(document.getId());
                        NotificationLogHelper.createCancellationLog(appointment, "student");
                    }
                    finishAppointmentRemoval(appointmentId, studentLockId, "cancelled");
                })
                .addOnFailureListener(e -> finishAppointmentRemoval(appointmentId, studentLockId, "cancelled"));
    }

    private void rescheduleAppointment(String appointmentId, String studentLockId, Bundle args) {
        if (appointmentId.isEmpty()) {
            Toast.makeText(requireContext(), "Unable to reschedule", Toast.LENGTH_SHORT).show();
            return;
        }
        db.collection("appointments").document(appointmentId).get()
                .addOnSuccessListener(document -> {
                    Appointment appointment = document.toObject(Appointment.class);
                    if (appointment != null) {
                        appointment.setAppointmentId(document.getId());
                        openRescheduleBooking(args, appointment);
                    } else {
                        openRescheduleBooking(args, (Appointment) args.getSerializable(ARG_APPOINTMENT));
                    }
                })
                .addOnFailureListener(e -> {
                    openRescheduleBooking(args, (Appointment) args.getSerializable(ARG_APPOINTMENT));
                });
    }

    private void finishAppointmentRemoval(String appointmentId, String studentLockId, String finalStatus) {
        AppointmentHistoryHelper.archiveAndDelete(appointmentId, finalStatus);
        if (!studentLockId.isEmpty()) {
            db.collection("student_booking_locks").document(studentLockId).delete();
        }
        if ("cancelled".equals(finalStatus)) {
            Toast.makeText(requireContext(), "Appointment cancelled.", Toast.LENGTH_SHORT).show();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (getActivity() instanceof StudentHomeActivity) {
                    ((StudentHomeActivity) getActivity()).openAppointmentsTab();
                }
            }, 1500);
        }
    }

    private void openRescheduleBooking(Bundle args, Appointment originalAppointment) {
        String counsellorId = args.getString("arg_counsellor_id", "");
        if (counsellorId.isEmpty()) {
            Toast.makeText(requireContext(), "Unable to reschedule. Please rebook from the home screen.", Toast.LENGTH_LONG).show();
            if (getActivity() instanceof StudentHomeActivity) {
                ((StudentHomeActivity) getActivity()).openAppointmentsTab();
            }
            return;
        }
        db.collection("users").document(counsellorId).get()
                .addOnSuccessListener(doc -> {
                    com.example.mindmatters.classes.Counsellor counsellor =
                            doc.toObject(com.example.mindmatters.classes.Counsellor.class);
                    if (counsellor != null && getActivity() instanceof StudentHomeActivity) {
                        ((StudentHomeActivity) getActivity()).openRescheduleBooking(counsellor, originalAppointment);
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(requireContext(), "Unable to reschedule. Please rebook from the home screen.", Toast.LENGTH_LONG).show();
                    if (getActivity() instanceof StudentHomeActivity) {
                        ((StudentHomeActivity) getActivity()).openAppointmentsTab();
                    }
                });
    }

    private void openIntakeForm(String appointmentId) {
        if (appointmentId.isEmpty()) return;
        db.collection("appointments").document(appointmentId).get()
                .addOnSuccessListener(doc -> {
                    String existing = doc.getString("intakeForm");
                    showIntakeDialog(appointmentId, existing != null ? existing : "");
                })
                .addOnFailureListener(e -> showIntakeDialog(appointmentId, ""));
    }

    private void showIntakeDialog(String appointmentId, String existingText) {
        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setHint("Describe your reason for this appointment...");
        input.setText(existingText);
        input.setMinLines(4);
        input.setMaxLines(8);
        input.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        input.setPadding(32, 24, 32, 24);

        new AlertDialog.Builder(requireContext())
                .setTitle("Pre-Session Intake Form")
                .setMessage(!existingText.isEmpty()
                        ? "Edit Reason for Appointment"
                        : "Reason for Appointment")
                .setView(input)
                .setPositiveButton("Submit", (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(requireContext(), "Please enter a reason.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    submitIntakeForm(appointmentId, reason);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void submitIntakeForm(String appointmentId, String reason) {
        java.util.Map<String, Object> update = new java.util.HashMap<>();
        update.put("intakeForm", reason);
        update.put("intakeSubmittedAt", com.google.firebase.Timestamp.now());

        db.collection("appointments").document(appointmentId)
                .update(update)
                .addOnSuccessListener(unused -> {
                    NotificationLogHelper.createIntakeSubmittedLog(appointmentId);
                    Toast.makeText(requireContext(), "Intake form submitted.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(requireContext(), "Failed to submit: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}
