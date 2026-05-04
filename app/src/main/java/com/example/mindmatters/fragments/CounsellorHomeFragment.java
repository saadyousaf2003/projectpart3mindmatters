package com.example.mindmatters.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.activities.CounsellorHomeActivity;
import com.example.mindmatters.adapters.AvailabilityAdapter;
import com.example.mindmatters.classes.AvailableSlot;
import com.example.mindmatters.classes.Counsellor;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CounsellorHomeFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private AvailabilityAdapter adapter;
    private ProgressBar progressBar;
    private TextView emptyText;
    private final List<AvailableSlot> slots = new ArrayList<>();

    public CounsellorHomeFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_counsellor_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RecyclerView recyclerView = view.findViewById(R.id.availability_recycler);
        progressBar = view.findViewById(R.id.availability_progress);
        emptyText = view.findViewById(R.id.empty_availability_text);
        view.findViewById(R.id.notifications_button).setOnClickListener(v -> {
            if (getActivity() instanceof CounsellorHomeActivity) {
                ((CounsellorHomeActivity) getActivity()).openNotifications();
            }
        });
        adapter = new AvailabilityAdapter(new AvailabilityAdapter.AvailabilityActionListener() {
            @Override
            public void onEdit(int index, AvailableSlot slot) {
                if (getActivity() instanceof CounsellorHomeActivity) {
                    ((CounsellorHomeActivity) getActivity()).openAvailabilityEditor(index, slot);
                }
            }

            @Override
            public void onDelete(int index, AvailableSlot slot) {
                confirmDelete(index);
            }
        });
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        view.findViewById(R.id.add_availability_button).setOnClickListener(v -> {
            if (getActivity() instanceof CounsellorHomeActivity) {
                ((CounsellorHomeActivity) getActivity()).openAvailabilityEditor(-1, null);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        loadAvailabilities();
    }

    private void loadAvailabilities() {
        if (auth.getCurrentUser() == null) {
            emptyText.setVisibility(View.VISIBLE);
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);
        db.collection("users").document(auth.getCurrentUser().getUid()).get()
                .addOnSuccessListener(document -> {
                    progressBar.setVisibility(View.GONE);
                    slots.clear();
                    Counsellor counsellor = document.toObject(Counsellor.class);
                    if (counsellor != null) {
                        slots.addAll(counsellor.getSchedule().getAvailableSlots());
                    }
                    slots.sort(Comparator
                            .comparingInt((AvailableSlot slot) -> dayOrder(slot.getDayOfWeek()))
                            .thenComparing(AvailableSlot::getStartTime, Comparator.nullsLast(String::compareTo)));
                    adapter.submitList(slots);
                    emptyText.setVisibility(slots.isEmpty() ? View.VISIBLE : View.GONE);
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    emptyText.setVisibility(View.VISIBLE);
                    Toast.makeText(requireContext(), "Failed to load availabilities.", Toast.LENGTH_SHORT).show();
                });
    }

    private void confirmDelete(int index) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Availability")
                .setMessage("Delete this availability slot?")
                .setPositiveButton("Delete", (dialog, which) -> deleteAvailability(index))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteAvailability(int index) {
        if (auth.getCurrentUser() == null || index < 0 || index >= slots.size()) return;
        List<AvailableSlot> updatedSlots = new ArrayList<>(slots);
        updatedSlots.remove(index);
        Map<String, Object> updates = new HashMap<>();
        updates.put("schedule.availableSlots", updatedSlots);
        updates.put("schedule.supportsOnline", supportsMode(updatedSlots, "Online"));
        updates.put("schedule.supportsInPerson", supportsMode(updatedSlots, "In Person"));
        db.collection("users").document(auth.getCurrentUser().getUid())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(requireContext(), "Availability deleted.", Toast.LENGTH_SHORT).show();
                    loadAvailabilities();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(requireContext(), "Failed to delete availability.", Toast.LENGTH_SHORT).show());
    }

    private boolean supportsMode(List<AvailableSlot> updatedSlots, String mode) {
        for (AvailableSlot slot : updatedSlots) {
            if (slot.getMeetingModes().contains(mode)) return true;
        }
        return false;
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
