package com.example.mindmatters.fragments;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mindmatters.R;
import com.example.mindmatters.activities.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class CounsellorProfileFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private TextView profileName;

    public CounsellorProfileFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_counsellor_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        profileName = view.findViewById(R.id.counsellor_profile_name);

        // Show saved name instantly, no flash
        SharedPreferences prefs = requireActivity().getPreferences(Context.MODE_PRIVATE);
        String savedName = prefs.getString("counsellor_name", "");
        profileName.setText(savedName);

        View editProfile = view.findViewById(R.id.menu_edit_profile);
        View appointmentHistory = view.findViewById(R.id.menu_appointment_history);
        View settings = view.findViewById(R.id.menu_settings);
        View help = view.findViewById(R.id.menu_help);
        View logout = view.findViewById(R.id.menu_logout);

        if (editProfile != null) {
            editProfile.setOnClickListener(v -> openEditProfile());
        }
        if (appointmentHistory != null) {
            appointmentHistory.setOnClickListener(v -> openAppointmentHistory());
        }
        if (settings != null) {
            settings.setOnClickListener(v ->
                    Toast.makeText(requireContext(), "Settings coming soon", Toast.LENGTH_SHORT).show());
        }
        if (help != null) {
            help.setOnClickListener(v ->
                    Toast.makeText(requireContext(), "Help & Support coming soon", Toast.LENGTH_SHORT).show());
        }
        if (logout != null) {
            logout.setOnClickListener(v -> {
                FirebaseAuth.getInstance().signOut();
                Intent intent = new Intent(requireActivity(), LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadName();
    }

    private void loadName() {
        if (auth.getCurrentUser() == null) return;
        SharedPreferences prefs = requireActivity().getPreferences(Context.MODE_PRIVATE);
        db.collection("users").document(auth.getCurrentUser().getUid()).get()
                .addOnSuccessListener(document -> {
                    if (document.exists() && profileName != null) {
                        String name = document.getString("name");
                        if (name != null && !name.isEmpty()) {
                            prefs.edit().putString("counsellor_name", name).apply();
                            profileName.setText(name);
                        }
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(requireContext(), "Could not load profile.", Toast.LENGTH_SHORT).show());
    }

    private void openEditProfile() {
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.counsellor_fragment_container, new CounsellorEditProfileFragment())
                .addToBackStack(null)
                .commit();
    }

    private void openAppointmentHistory() {
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.counsellor_fragment_container, new CounsellorAppointmentHistoryFragment())
                .addToBackStack(null)
                .commit();
    }
}
