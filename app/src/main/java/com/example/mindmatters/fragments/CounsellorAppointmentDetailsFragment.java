package com.example.mindmatters.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mindmatters.R;
import com.example.mindmatters.activities.CounsellorHomeActivity;
import com.example.mindmatters.classes.Appointment;
import com.example.mindmatters.utils.AppointmentHistoryHelper;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.example.mindmatters.utils.StudentBookingUtils;
import com.google.firebase.firestore.FirebaseFirestore;

public class CounsellorAppointmentDetailsFragment extends Fragment {
    private static final String ARG_APPOINTMENT = "arg_appointment";
    private static final String ARG_STUDENT_NAME = "arg_student_name";
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public static CounsellorAppointmentDetailsFragment newInstance(Appointment appointment, String studentName) {
        CounsellorAppointmentDetailsFragment fragment = new CounsellorAppointmentDetailsFragment();
        Bundle args = new Bundle();
        args.putSerializable(ARG_APPOINTMENT, appointment);
        args.putString(ARG_STUDENT_NAME, studentName);
        fragment.setArguments(args);
        return fragment;
    }

    // Required empty constructor for fragment recreation.
    public CounsellorAppointmentDetailsFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_counsellor_appointment_details, container, false);
    }

    @Override
    // Binds the selected appointment into the placeholder detail actions.
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() == null) return;
        Appointment appointment = (Appointment) getArguments().getSerializable(ARG_APPOINTMENT);
        if (appointment == null) return;
        String studentName = getArguments().getString(ARG_STUDENT_NAME, appointment.getStudentId());
        TextView titleText = view.findViewById(R.id.appointment_details_title);
        TextView datetimeText = view.findViewById(R.id.appointment_details_datetime);
        TextView modeText = view.findViewById(R.id.appointment_details_mode);
        Button presessionButton = view.findViewById(R.id.presession_button);
        Button cancelButton = view.findViewById(R.id.cancel_appointment_button);

        String displayStudentName = studentName == null || studentName.isEmpty() ? appointment.getStudentId() : studentName;
        titleText.setText(displayStudentName);
        datetimeText.setText(StudentBookingUtils.buildAppointmentDateTime(
                appointment.getAppointmentDate(),
                appointment.getStartTime(),
                appointment.getEndTime()
        ));
        modeText.setText(appointment.getMeetingMode());

        cancelButton.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("Cancel Appointment")
                .setMessage("Are you sure you want to cancel your appointment with " + displayStudentName + "?")
                .setPositiveButton("Yes", (dialog, which) -> cancelAppointment(appointment))
                .setNegativeButton("Go Back", null)
                .show());

        presessionButton.setText("View pre-session intake form");
        presessionButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getResources().getColor(R.color.counsellor_primary_button, requireContext().getTheme())));
        String appointmentId = appointment.getAppointmentId();
        presessionButton.setOnClickListener(v -> openIntakeForm(appointmentId));
    }

    private void cancelAppointment(Appointment appointment) {
        String appointmentId = appointment.getAppointmentId();
        if (appointmentId == null || appointmentId.isEmpty()) {
            Toast.makeText(requireContext(), "Unable to cancel — appointment ID missing.", Toast.LENGTH_SHORT).show();
            return;
        }

        NotificationLogHelper.createCancellationLog(appointment, "counsellor");
        AppointmentHistoryHelper.archiveAndDelete(appointmentId, "cancelled");
        String studentLockId = appointment.getStudentLockId();
        if (studentLockId != null && !studentLockId.isEmpty()) {
            db.collection("student_booking_locks").document(studentLockId).delete();
        }

        Toast.makeText(requireContext(), "Appointment cancelled.", Toast.LENGTH_SHORT).show();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (getActivity() instanceof CounsellorHomeActivity) {
                ((CounsellorHomeActivity) getActivity()).openAppointmentsTab();
            }
        }, 1500);
    }

    private void openIntakeForm(String appointmentId) {
        if (appointmentId == null || appointmentId.isEmpty()) return;
        db.collection("appointments").document(appointmentId).get()
                .addOnSuccessListener(document -> {
                    String intake = document.getString("intakeForm");
                    new android.app.AlertDialog.Builder(requireContext())
                            .setTitle("Pre-Session Intake Form")
                            .setMessage(intake == null || intake.isEmpty() ? "No intake form submitted yet." : intake)
                            .setPositiveButton("OK", null)
                            .show();
                });
    }
}
