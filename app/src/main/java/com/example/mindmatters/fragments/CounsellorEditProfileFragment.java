package com.example.mindmatters.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mindmatters.R;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class CounsellorEditProfileFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private TextInputEditText editName;
    private TextInputEditText editBio;
    private RadioGroup genderGroup;
    private TextInputEditText editExperience;
    private TextInputEditText editSpecialization;
    private Button saveButton;

    public CounsellorEditProfileFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_counsellor_edit_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        editName = view.findViewById(R.id.edit_counsellor_name);
        editBio = view.findViewById(R.id.edit_counsellor_bio);
        genderGroup = view.findViewById(R.id.counsellor_gender_group);
        editExperience = view.findViewById(R.id.edit_counsellor_experience);
        editSpecialization = view.findViewById(R.id.edit_counsellor_specialization);
        saveButton = view.findViewById(R.id.btn_save_counsellor_profile);
        loadProfile();
        saveButton.setOnClickListener(v -> saveProfile());
    }

    private void loadProfile() {
        if (auth.getCurrentUser() == null) return;
        db.collection("users").document(auth.getCurrentUser().getUid()).get()
                .addOnSuccessListener(document -> {
                    editName.setText(stringValue(document, "name", ""));
                    editBio.setText(stringValue(document, "bio", ""));
                    selectGender(stringValue(document, "gender", ""));
                    editExperience.setText(String.valueOf(longValue(document, "yearsExperience", 0)));
                    editSpecialization.setText(stringValue(document, "speciality", ""));
                });
    }

    private void saveProfile() {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(requireContext(), "Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }
        String name = value(editName);
        if (name.isEmpty()) {
            editName.setError("Name cannot be empty");
            return;
        }
        int experience;
        try {
            experience = value(editExperience).isEmpty() ? 0 : Integer.parseInt(value(editExperience));
        } catch (NumberFormatException exception) {
            editExperience.setError("Enter a valid number");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("bio", value(editBio));
        updates.put("gender", selectedGender());
        updates.put("yearsExperience", experience);
        updates.put("speciality", value(editSpecialization));
        updates.put("profile", FieldValue.delete());
        saveButton.setEnabled(false);
        db.collection("users").document(auth.getCurrentUser().getUid())
                .set(updates, SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(), "Profile updated!", Toast.LENGTH_SHORT).show();
                    requireActivity().getSupportFragmentManager().popBackStack();
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(), "Failed to update profile: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private String value(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private void selectGender(String gender) {
        if ("Male".equalsIgnoreCase(gender)) {
            genderGroup.check(R.id.radio_counsellor_gender_male);
        } else if ("Female".equalsIgnoreCase(gender)) {
            genderGroup.check(R.id.radio_counsellor_gender_female);
        } else if ("Other".equalsIgnoreCase(gender)) {
            genderGroup.check(R.id.radio_counsellor_gender_other);
        } else {
            genderGroup.clearCheck();
        }
    }

    private String selectedGender() {
        int checkedId = genderGroup.getCheckedRadioButtonId();
        if (checkedId == R.id.radio_counsellor_gender_male) {
            return "Male";
        }
        if (checkedId == R.id.radio_counsellor_gender_female) {
            return "Female";
        }
        if (checkedId == R.id.radio_counsellor_gender_other) {
            return "Other";
        }
        return "";
    }

    private String stringValue(DocumentSnapshot document, String key, String fallback) {
        String value = document.getString(key);
        return value == null ? fallback : value;
    }

    private long longValue(DocumentSnapshot document, String key, long fallback) {
        Long value = document.getLong(key);
        return value == null ? fallback : value;
    }
}
