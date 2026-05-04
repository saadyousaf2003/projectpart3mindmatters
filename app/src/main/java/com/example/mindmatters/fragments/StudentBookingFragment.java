package com.example.mindmatters.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.activities.StudentHomeActivity;
import com.example.mindmatters.adapters.BookingSlotAdapter;
import com.example.mindmatters.classes.Appointment;
import com.example.mindmatters.classes.Counsellor;
import com.example.mindmatters.classes.Student;
import com.example.mindmatters.utils.AppointmentHistoryHelper;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.example.mindmatters.utils.StudentBookingUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Student booking fragment that lets a user choose a meeting mode and a weekly time slot for a counsellor.
 * Outstanding issues: rescheduling reuse, loading states, and old Firestore counsellor records are not fully handled.
 */
public class StudentBookingFragment extends Fragment {
    private static final String ARG_COUNSELLOR = "arg_counsellor";
    private static final String ARG_RESCHEDULED_APPOINTMENT = "arg_rescheduled_appointment";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private Counsellor counsellor;
    private Student currentStudent;
    private LocalDate selectedWeekStart;
    private BookingSlotAdapter slotAdapter;
    private Spinner meetingModeSpinner;
    private TextView weekRangeText;
    private TextView noSlotsText;
    private Button confirmBookingButton;
    private Appointment rescheduledAppointment;

    // Packs a counsellor into a booking fragment instance.
    public static StudentBookingFragment newInstance(Counsellor counsellor) {
        StudentBookingFragment fragment = new StudentBookingFragment();
        Bundle args = new Bundle();
        args.putSerializable(ARG_COUNSELLOR, counsellor);
        fragment.setArguments(args);
        return fragment;
    }

    public static StudentBookingFragment newInstanceForReschedule(Counsellor counsellor, Appointment originalAppointment) {
        StudentBookingFragment fragment = new StudentBookingFragment();
        Bundle args = new Bundle();
        args.putSerializable(ARG_COUNSELLOR, counsellor);
        args.putSerializable(ARG_RESCHEDULED_APPOINTMENT, originalAppointment);
        fragment.setArguments(args);
        return fragment;
    }

    // Required empty constructor for fragment recreation.
    public StudentBookingFragment() {
    }

    @Nullable
    @Override
    // Inflates the booking layout.
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_student_booking, container, false);
    }

    @Override
    // Binds counsellor data, slot navigation, and booking actions.
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            counsellor = (Counsellor) getArguments().getSerializable(ARG_COUNSELLOR);
            rescheduledAppointment = (Appointment) getArguments().getSerializable(ARG_RESCHEDULED_APPOINTMENT);
        }
        if (counsellor == null) {
            Toast.makeText(requireContext(), "Unable to load booking screen.", Toast.LENGTH_SHORT).show();
            requireActivity().onBackPressed();
            return;
        }

        TextView titleText = view.findViewById(R.id.booking_title);
        TextView specialityText = view.findViewById(R.id.booking_speciality);
        meetingModeSpinner = view.findViewById(R.id.meeting_mode_spinner);
        weekRangeText = view.findViewById(R.id.week_range_text);
        noSlotsText = view.findViewById(R.id.no_slots_text);
        Button previousWeekButton = view.findViewById(R.id.previous_week_button);
        Button nextWeekButton = view.findViewById(R.id.next_week_button);
        confirmBookingButton = view.findViewById(R.id.confirm_booking_button);
        RecyclerView slotsRecycler = view.findViewById(R.id.slots_recycler);

        titleText.setText((rescheduledAppointment == null ? "Book with " : "Reschedule with ") + counsellor.getName());
        specialityText.setText("Specialization: " + counsellor.getSpeciality());
        selectedWeekStart = StudentBookingUtils.getStartOfWeek(LocalDate.now());
        currentStudent = new Student();
        if (auth.getCurrentUser() != null) {
            currentStudent.setUserId(auth.getCurrentUser().getUid());
        }

        slotAdapter = new BookingSlotAdapter();
        slotsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        slotsRecycler.setAdapter(slotAdapter);

        setupMeetingModes();
        renderCurrentWeek();

        previousWeekButton.setOnClickListener(v -> {
            LocalDate previousWeek = selectedWeekStart.minusWeeks(1);
            // Don't allow navigating to weeks entirely in the past
            if (!previousWeek.plusDays(6).isBefore(LocalDate.now())) {
                selectedWeekStart = previousWeek;
                renderCurrentWeek();
            } else {
                Toast.makeText(requireContext(), "No past appointments can be booked.", Toast.LENGTH_SHORT).show();
            }
        });

        nextWeekButton.setOnClickListener(v -> {
            selectedWeekStart = selectedWeekStart.plusWeeks(1);
            renderCurrentWeek();
        });

        confirmBookingButton.setOnClickListener(v -> confirmBooking());
    }

    // Populates the meeting mode dropdown from the counsellor schedule.
    private void setupMeetingModes() {
        List<String> meetingModes = new ArrayList<>(counsellor.getSchedule().getAvailableMeetingModes());
        if (meetingModes.isEmpty()) {
            meetingModes.add("No meeting modes available");
            confirmBookingButton.setEnabled(false);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, meetingModes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        meetingModeSpinner.setAdapter(adapter);
    }

    // Rebuilds the visible slots for the selected week.
    private void renderCurrentWeek() {
        weekRangeText.setText(StudentBookingUtils.buildWeekLabel(selectedWeekStart));
        List<StudentBookingUtils.DisplaySlot> allSlots =
                StudentBookingUtils.toDisplaySlots(counsellor.getSchedule().getAvailableSlots(), selectedWeekStart);

        // Filter out any slot whose date+time is in the past
        LocalDate today = LocalDate.now();
        java.time.LocalTime nowTime = java.time.LocalTime.now();
        List<StudentBookingUtils.DisplaySlot> displaySlots = new ArrayList<>();
        for (StudentBookingUtils.DisplaySlot slot : allSlots) {
            try {
                LocalDate slotDate = LocalDate.parse(slot.getAppointmentDate());
                if (slotDate.isAfter(today)) {
                    // Future date — always include
                    displaySlots.add(slot);
                } else if (slotDate.isEqual(today)) {
                    // Today — only include if start time is still in the future
                    java.time.LocalTime slotTime = java.time.LocalTime.parse(slot.getStartTime());
                    if (slotTime.isAfter(nowTime)) {
                        displaySlots.add(slot);
                    }
                }
                // Past dates are skipped entirely
            } catch (Exception e) {
                displaySlots.add(slot); // keep if unparseable to avoid silent data loss
            }
        }

        slotAdapter.submitList(displaySlots);
        noSlotsText.setVisibility(displaySlots.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // Attempts to save a booking and its clash lock in Firestore.
    private void confirmBooking() {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(requireContext(), "Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!currentStudent.canBookAppointmentWith(counsellor)) {
            Toast.makeText(requireContext(), "This counsellor is not accepting bookings yet.", Toast.LENGTH_SHORT).show();
            return;
        }

        StudentBookingUtils.DisplaySlot selectedSlot = slotAdapter.getSelectedSlot();
        if (selectedSlot == null) {
            Toast.makeText(requireContext(), "Select a time slot first.", Toast.LENGTH_SHORT).show();
            return;
        }

        String meetingMode = meetingModeSpinner.getSelectedItem().toString();
        if ("No meeting modes available".equals(meetingMode)) {
            Toast.makeText(requireContext(), "This counsellor is not accepting bookings yet.", Toast.LENGTH_SHORT).show();
            return;
        }

        String studentId = auth.getCurrentUser().getUid();
        String appointmentId = StudentBookingUtils.buildSlotId(
                counsellor.getUserId(),
                selectedSlot.getAppointmentDate(),
                selectedSlot.getStartTime(),
                selectedSlot.getEndTime()
        );
        String studentLockId = StudentBookingUtils.buildStudentLockId(
                studentId,
                selectedSlot.getAppointmentDate(),
                selectedSlot.getStartTime(),
                selectedSlot.getEndTime()
        );

        DocumentReference appointmentRef = db.collection("appointments").document(appointmentId);
        DocumentReference studentLockRef = db.collection("student_booking_locks").document(studentLockId);
        confirmBookingButton.setEnabled(false);

        db.collection("users").document(studentId).get()
                .addOnSuccessListener(document ->
                        saveBooking(appointmentRef, studentLockRef, appointmentId, studentId,
                                document.getString("name"), studentLockId, selectedSlot, meetingMode))
                .addOnFailureListener(e ->
                        saveBooking(appointmentRef, studentLockRef, appointmentId, studentId,
                                "", studentLockId, selectedSlot, meetingMode));
    }

    private void saveBooking(DocumentReference appointmentRef,
                             DocumentReference studentLockRef,
                             String appointmentId,
                             String studentId,
                             String studentName,
                             String studentLockId,
                             StudentBookingUtils.DisplaySlot selectedSlot,
                             String meetingMode) {
        Appointment appointment = new Appointment();
        appointment.setAppointmentId(appointmentId);
        appointment.setStudentId(studentId);
        appointment.setStudentName(studentName);
        appointment.setCounsellorId(counsellor.getUserId());
        appointment.setCounsellorName(counsellor.getName());
        appointment.setCounsellorSpeciality(counsellor.getSpeciality());
        appointment.setCounsellorImageUrl(counsellor.getProfileImageUrl());
        appointment.setAppointmentDate(selectedSlot.getAppointmentDate());
        appointment.setStartTime(selectedSlot.getStartTime());
        appointment.setEndTime(selectedSlot.getEndTime());
        appointment.setMeetingMode(meetingMode);
        appointment.setStatus("BOOKED");
        appointment.setStudentLockId(studentLockId);
        appointment.setCreatedAt(Timestamp.now());

        db.runTransaction(transaction -> {
            if (transaction.get(appointmentRef).exists()) {
                throw new IllegalStateException("This slot has already been booked.");
            }
            if (transaction.get(studentLockRef).exists()) {
                throw new IllegalStateException("You already have an appointment at this time.");
            }

            Map<String, Object> lockData = new HashMap<>();
            lockData.put("appointmentId", appointmentId);
            lockData.put("studentId", studentId);
            lockData.put("appointmentDate", selectedSlot.getAppointmentDate());
            lockData.put("startTime", selectedSlot.getStartTime());
            lockData.put("endTime", selectedSlot.getEndTime());

            transaction.set(appointmentRef, appointment);
            transaction.set(studentLockRef, lockData);
            return null;
        }).addOnSuccessListener(unused -> {
            if (rescheduledAppointment == null) {
                NotificationLogHelper.createBookingLogs(appointment);
            } else {
                finishReschedule(appointment);
            }
            confirmBookingButton.setEnabled(true);
            Toast.makeText(requireContext(),
                    rescheduledAppointment == null ? "Appointment booked successfully." : "Appointment rescheduled successfully.",
                    Toast.LENGTH_SHORT).show();
            if (rescheduledAppointment == null) {
                if (getActivity() instanceof StudentHomeActivity) {
                    ((StudentHomeActivity) getActivity()).openAppointmentsTab();
                }
            } else {
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    if (getActivity() instanceof StudentHomeActivity) {
                        ((StudentHomeActivity) getActivity()).openAppointmentsTab();
                    }
                }, 1500);
            }
        }).addOnFailureListener(e -> {
            confirmBookingButton.setEnabled(true);
            Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void finishReschedule(Appointment newAppointment) {
        NotificationLogHelper.createRescheduleLog(newAppointment);
        if (rescheduledAppointment == null) return;
        String oldAppointmentId = rescheduledAppointment.getAppointmentId();
        if (oldAppointmentId != null && !oldAppointmentId.isEmpty()) {
            AppointmentHistoryHelper.archiveAndDelete(oldAppointmentId, "rescheduled");
        }
        String oldStudentLockId = rescheduledAppointment.getStudentLockId();
        if (oldStudentLockId != null && !oldStudentLockId.isEmpty()) {
            db.collection("student_booking_locks").document(oldStudentLockId).delete();
        }
    }
}
