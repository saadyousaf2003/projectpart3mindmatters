package com.example.mindmatters.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.activities.StudentHomeActivity;
import com.example.mindmatters.adapters.CounsellorAdapter;
import com.example.mindmatters.classes.Counsellor;
import com.example.mindmatters.classes.Student;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class StudentHomeFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private CounsellorAdapter adapter;
    private ProgressBar progressBar;
    private TextView emptyText;
    private EditText searchBox;
    private LinearLayout chipsContainer;
    private View chipsScroll;

    private final List<Counsellor> allCounsellors = new ArrayList<>();

    private boolean filterOnline = false;
    private boolean filterInPerson = false;
    private String filterGender = ""; // "", "Male", "Female", or "Other"
    private int filterMinExperience = 0; // 0 = no filter

    public StudentHomeFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_student_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView recyclerView = view.findViewById(R.id.counsellors_recycler);
        progressBar = view.findViewById(R.id.counsellors_progress);
        emptyText = view.findViewById(R.id.empty_counsellors_text);
        searchBox = view.findViewById(R.id.search_counsellor);
        chipsContainer = view.findViewById(R.id.filter_chips_container);
        chipsScroll = view.findViewById(R.id.filter_chips_scroll);
        Button filterButton = view.findViewById(R.id.filter_button);
        view.findViewById(R.id.notifications_button).setOnClickListener(v -> {
            if (getActivity() instanceof StudentHomeActivity) {
                ((StudentHomeActivity) getActivity()).openNotifications();
            }
        });

        adapter = new CounsellorAdapter(new CounsellorAdapter.CounsellorActionListener() {
            @Override
            public void onBookSession(Counsellor counsellor) {
                if (getActivity() instanceof StudentHomeActivity) {
                    ((StudentHomeActivity) getActivity()).openBooking(counsellor);
                }
            }
            @Override
            public void onViewDetails(Counsellor counsellor) {
                if (getActivity() instanceof StudentHomeActivity) {
                    ((StudentHomeActivity) getActivity()).openCounsellorDetails(counsellor);
                }
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        //filter and search generated with help of claude

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { applyFilters(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        filterButton.setOnClickListener(v -> showFilterDialog());

        loadCounsellors();
    }

    private void loadCounsellors() {
        Student currentStudent = new Student();
        if (auth.getCurrentUser() != null) {
            currentStudent.setUserId(auth.getCurrentUser().getUid());
        }
        if (!currentStudent.canViewCounsellors()) {
            emptyText.setVisibility(View.VISIBLE);
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);

        db.collection("users")
                .whereEqualTo("type", "counsellor")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    progressBar.setVisibility(View.GONE);
                    allCounsellors.clear();
                    for (com.google.firebase.firestore.DocumentSnapshot document
                            : queryDocumentSnapshots.getDocuments()) {
                        Counsellor counsellor = document.toObject(Counsellor.class);
                        if (counsellor != null) {
                            allCounsellors.add(counsellor);
                        }
                    }
                    applyFilters();
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    emptyText.setVisibility(View.VISIBLE);
                    Toast.makeText(requireContext(),
                            "Failed to load counsellors.", Toast.LENGTH_SHORT).show();
                });
    }

    private void showFilterDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_student_filter_counsellors, null);

        CheckBox cbOnline = dialogView.findViewById(R.id.filter_online);
        CheckBox cbInPerson = dialogView.findViewById(R.id.filter_in_person);
        CheckBox cbMale = dialogView.findViewById(R.id.filter_male);
        CheckBox cbFemale = dialogView.findViewById(R.id.filter_female);
        CheckBox cbOther = dialogView.findViewById(R.id.filter_gender_other);
        EditText etMinExp = dialogView.findViewById(R.id.filter_min_experience);

        // Pre-fill current filter state
        cbOnline.setChecked(filterOnline);
        cbInPerson.setChecked(filterInPerson);
        cbMale.setChecked("Male".equals(filterGender));
        cbFemale.setChecked("Female".equals(filterGender));
        cbOther.setChecked("Other".equals(filterGender));
        if (filterMinExperience > 0) {
            etMinExp.setText(String.valueOf(filterMinExperience));
        }

        // Only one gender can be selected at a time
        cbMale.setOnCheckedChangeListener((b, checked) -> { if (checked) { cbFemale.setChecked(false); cbOther.setChecked(false); }});
        cbFemale.setOnCheckedChangeListener((b, checked) -> { if (checked) { cbMale.setChecked(false); cbOther.setChecked(false); }});
        cbOther.setOnCheckedChangeListener((b, checked) -> { if (checked) { cbMale.setChecked(false); cbFemale.setChecked(false); }});

        new AlertDialog.Builder(requireContext())
                .setTitle("Filter Counsellors")
                .setView(dialogView)
                .setPositiveButton("Apply", (dialog, which) -> {
                    filterOnline = cbOnline.isChecked();
                    filterInPerson = cbInPerson.isChecked();
                    if (cbMale.isChecked()) filterGender = "Male";
                    else if (cbFemale.isChecked()) filterGender = "Female";
                    else if (cbOther.isChecked()) filterGender = "Other";
                    else filterGender = "";
                    try {
                        String expStr = etMinExp.getText().toString().trim();
                        filterMinExperience = expStr.isEmpty() ? 0 : Integer.parseInt(expStr);
                    } catch (NumberFormatException e) {
                        filterMinExperience = 0;
                    }
                    applyFilters();
                    updateFilterChips();
                })
                .setNeutralButton("Clear All", (dialog, which) -> {
                    filterOnline = false;
                    filterInPerson = false;
                    filterGender = "";
                    filterMinExperience = 0;
                    applyFilters();
                    updateFilterChips();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyFilters() {
        String query = searchBox.getText().toString().trim().toLowerCase();
        List<Counsellor> filtered = new ArrayList<>();

        for (Counsellor c : allCounsellors) {
            // Name search
            if (!query.isEmpty()) {
                String name = c.getName() == null ? "" : c.getName().toLowerCase();
                if (!name.contains(query)) continue;
            }

            // Mode filter — if either mode checked, counsellor must support at least the checked ones
            if (filterOnline && !c.getSchedule().isSupportsOnline()) continue;
            if (filterInPerson && !c.getSchedule().isSupportsInPerson()) continue;

            // Gender filter
            if (!filterGender.isEmpty()) {
                String g = c.getGender();
                if (!filterGender.equalsIgnoreCase(g)) continue;
            }

            // Experience filter — parse "5 years" → 5
            if (filterMinExperience > 0) {
                int exp = parseExperience(c.getYearsExperience());
                if (exp < filterMinExperience) continue;
            }

            filtered.add(c);
        }

        adapter.submitList(filtered);
        emptyText.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // Parses int stored in DB.
    private int parseExperience(int yearsExperience) {
        return yearsExperience;
    }

    private void updateFilterChips() {
        chipsContainer.removeAllViews();
        boolean hasFilters = filterOnline || filterInPerson
                || !filterGender.isEmpty() || filterMinExperience > 0;

        chipsScroll.setVisibility(hasFilters ? View.VISIBLE : View.GONE);
        if (!hasFilters) return;

        if (filterOnline) addChip("Online");
        if (filterInPerson) addChip("In Person");
        if (!filterGender.isEmpty()) addChip(filterGender);
        if (filterMinExperience > 0) addChip(filterMinExperience + "+ yrs exp");
    }

    private void addChip(String label) {
        TextView chip = new TextView(requireContext());
        chip.setText(label + "  ✕");
        chip.setTextSize(12f);
        chip.setTextColor(android.graphics.Color.WHITE);
        chip.setBackgroundResource(R.drawable.round_banner);
        chip.setPadding(20, 8, 20, 8);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMarginEnd(8);
        chip.setLayoutParams(params);
        // Tapping a chip clears that specific filter
        chip.setOnClickListener(v -> {
            if (label.equals("Online")) filterOnline = false;
            else if (label.equals("In Person")) filterInPerson = false;
            else if (label.equals(filterGender)) filterGender = "";
            else filterMinExperience = 0;
            applyFilters();
            updateFilterChips();
        });
        chipsContainer.addView(chip);
    }
}
