package com.example.mindmatters.fragments;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mindmatters.R;
import com.example.mindmatters.classes.Appointment;
import com.example.mindmatters.classes.AvailableSlot;
import com.example.mindmatters.classes.Counsellor;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CounsellorAvailabilityFragment extends Fragment {
    private static final String ARG_INDEX = "arg_index";
    private static final String ARG_SLOT = "arg_slot";
    private static final DateTimeFormatter STORE_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.US);
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private Spinner daySpinner;
    private Button startButton;
    private Button endButton;
    private CheckBox onlineCheckBox;
    private CheckBox inPersonCheckBox;
    private Button saveButton;
    private LocalTime startTime = LocalTime.of(9, 0);
    private LocalTime endTime = LocalTime.of(10, 0);
    private int editIndex = -1;
    private AvailableSlot editingSlot;

    public static CounsellorAvailabilityFragment newInstance(int index, @Nullable AvailableSlot slot) {
        CounsellorAvailabilityFragment fragment = new CounsellorAvailabilityFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_INDEX, index);
        args.putSerializable(ARG_SLOT, slot);
        fragment.setArguments(args);
        return fragment;
    }

    public CounsellorAvailabilityFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_counsellor_add_availability, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            editIndex = getArguments().getInt(ARG_INDEX, -1);
            editingSlot = (AvailableSlot) getArguments().getSerializable(ARG_SLOT);
        }
        TextView title = view.findViewById(R.id.add_availability_title);
        daySpinner = view.findViewById(R.id.availability_day_spinner);
        startButton = view.findViewById(R.id.start_time_button);
        endButton = view.findViewById(R.id.end_time_button);
        onlineCheckBox = view.findViewById(R.id.mode_online_checkbox);
        inPersonCheckBox = view.findViewById(R.id.mode_in_person_checkbox);
        saveButton = view.findViewById(R.id.save_availability_button);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, days());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        daySpinner.setAdapter(adapter);

        if (editingSlot != null) {
            title.setText("Edit Availability");
            daySpinner.setSelection(Math.max(0, days().indexOf(editingSlot.getDayOfWeek())));
            startTime = parseTime(editingSlot.getStartTime(), startTime);
            endTime = parseTime(editingSlot.getEndTime(), endTime);
            onlineCheckBox.setChecked(editingSlot.getMeetingModes().contains("Online"));
            inPersonCheckBox.setChecked(editingSlot.getMeetingModes().contains("In Person"));
        } else {
            onlineCheckBox.setChecked(true);
        }
        updateTimeButtons();
        startButton.setOnClickListener(v -> showTimePicker(true));
        endButton.setOnClickListener(v -> showTimePicker(false));
        saveButton.setOnClickListener(v -> saveAvailability());
    }

    private void showTimePicker(boolean pickingStart) {
        LocalTime current = pickingStart ? startTime : endTime;
        TimePickerDialog dialog = new TimePickerDialog(requireContext(), (view, hourOfDay, minute) -> {
            if (pickingStart) {
                startTime = LocalTime.of(hourOfDay, minute);
            } else {
                endTime = LocalTime.of(hourOfDay, minute);
            }
            updateTimeButtons();
        }, current.getHour(), current.getMinute(), false);
        dialog.show();
    }

    private void saveAvailability() {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(requireContext(), "Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!onlineCheckBox.isChecked() && !inPersonCheckBox.isChecked()) {
            Toast.makeText(requireContext(), "Choose at least one meeting mode.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!endTime.isAfter(startTime)) {
            Toast.makeText(requireContext(), "End time must be after start time.", Toast.LENGTH_SHORT).show();
            return;
        }

        saveButton.setEnabled(false);
        String uid = auth.getCurrentUser().getUid();
        db.collection("users").document(uid).get()
                .addOnSuccessListener(document -> {
                    Counsellor counsellor = document.toObject(Counsellor.class);
                    List<AvailableSlot> currentSlots = new ArrayList<>();
                    if (counsellor != null) currentSlots.addAll(counsellor.getSchedule().getAvailableSlots());
                    currentSlots.sort(Comparator
                            .comparingInt((AvailableSlot slot) -> dayOrder(slot.getDayOfWeek()))
                            .thenComparing(AvailableSlot::getStartTime, Comparator.nullsLast(String::compareTo)));
                    db.collection("appointments")
                            .whereEqualTo("counsellorId", uid)
                            .whereEqualTo("status", "BOOKED")
                            .get()
                            .addOnSuccessListener(appointments -> saveAfterClashCheck(currentSlots, appointments.toObjects(Appointment.class)))
                            .addOnFailureListener(e -> {
                                saveButton.setEnabled(true);
                                Toast.makeText(requireContext(), "Failed to check appointments.", Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(), "Failed to load profile.", Toast.LENGTH_SHORT).show();
                });
    }

    private void saveAfterClashCheck(List<AvailableSlot> currentSlots, List<Appointment> appointments) {
        String day = (String) daySpinner.getSelectedItem();
        AvailableSlot newSlot = new AvailableSlot(day, startTime.format(STORE_TIME), endTime.format(STORE_TIME));
        newSlot.setMeetingModes(selectedModes());

        for (int i = 0; i < currentSlots.size(); i++) {
            if (i == editIndex) continue;
            AvailableSlot existing = currentSlots.get(i);
            if (sameDay(day, existing.getDayOfWeek())
                    && overlaps(startTime, endTime, parseTime(existing.getStartTime(), null), parseTime(existing.getEndTime(), null))) {
                saveButton.setEnabled(true);
                Toast.makeText(requireContext(), "This availability overlaps with an existing slot.", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        for (Appointment appointment : appointments) {
            if (appointment == null || appointment.getAppointmentDate() == null) continue;
            try {
                DayOfWeek appointmentDay = LocalDate.parse(appointment.getAppointmentDate()).getDayOfWeek();
                if (day.equalsIgnoreCase(appointmentDay.name())
                        && overlaps(startTime, endTime, parseTime(appointment.getStartTime(), null), parseTime(appointment.getEndTime(), null))) {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(), "This availability overlaps with a booked appointment.", Toast.LENGTH_SHORT).show();
                    return;
                }
            } catch (Exception ignored) {
            }
        }

        if (editIndex >= 0 && editIndex < currentSlots.size()) {
            currentSlots.set(editIndex, newSlot);
        } else {
            currentSlots.add(newSlot);
        }
        currentSlots.sort(Comparator
                .comparingInt((AvailableSlot slot) -> dayOrder(slot.getDayOfWeek()))
                .thenComparing(AvailableSlot::getStartTime, Comparator.nullsLast(String::compareTo)));

        Map<String, Object> updates = new HashMap<>();
        updates.put("schedule.availableSlots", currentSlots);
        updates.put("schedule.supportsOnline", supportsMode(currentSlots, "Online"));
        updates.put("schedule.supportsInPerson", supportsMode(currentSlots, "In Person"));
        db.collection("users").document(auth.getCurrentUser().getUid())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(), "Availability saved.", Toast.LENGTH_SHORT).show();
                    requireActivity().getSupportFragmentManager().popBackStack();
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(), "Failed to save availability.", Toast.LENGTH_SHORT).show();
                });
    }

    private List<String> selectedModes() {
        List<String> modes = new ArrayList<>();
        if (onlineCheckBox.isChecked()) modes.add("Online");
        if (inPersonCheckBox.isChecked()) modes.add("In Person");
        return modes;
    }

    private boolean supportsMode(List<AvailableSlot> slots, String mode) {
        for (AvailableSlot slot : slots) {
            if (slot.getMeetingModes().contains(mode)) return true;
        }
        return false;
    }

    private boolean overlaps(LocalTime newStart, LocalTime newEnd, LocalTime existingStart, LocalTime existingEnd) {
        return existingStart != null && existingEnd != null && newStart.isBefore(existingEnd) && newEnd.isAfter(existingStart);
    }

    private boolean sameDay(String first, String second) {
        return first != null && second != null && first.equalsIgnoreCase(second);
    }

    private LocalTime parseTime(String value, LocalTime fallback) {
        try {
            return LocalTime.parse(value, STORE_TIME);
        } catch (Exception exception) {
            return fallback;
        }
    }

    private void updateTimeButtons() {
        startButton.setText(startTime.format(DISPLAY_TIME));
        endButton.setText(endTime.format(DISPLAY_TIME));
    }

    private List<String> days() {
        List<String> values = new ArrayList<>();
        values.add("MONDAY");
        values.add("TUESDAY");
        values.add("WEDNESDAY");
        values.add("THURSDAY");
        values.add("FRIDAY");
        values.add("SATURDAY");
        values.add("SUNDAY");
        return values;
    }

    private int dayOrder(String day) {
        if (day == null) return 99;
        switch (day.toUpperCase(Locale.US)) {
            case "MONDAY": return 1;
            case "TUESDAY": return 2;
            case "WEDNESDAY": return 3;
            case "THURSDAY": return 4;
            case "FRIDAY": return 5;
            case "SATURDAY": return 6;
            case "SUNDAY": return 7;
            default: return 99;
        }
    }
}
