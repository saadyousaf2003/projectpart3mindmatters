package com.example.mindmatters.fragments;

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
import com.example.mindmatters.adapters.AppointmentHistoryAdapter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StudentAppointmentHistoryFragment extends Fragment {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView emptyText;

    public StudentAppointmentHistoryFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_student_appointment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        recyclerView = view.findViewById(R.id.history_recycler);
        progressBar = view.findViewById(R.id.history_progress);
        emptyText = view.findViewById(R.id.empty_history_text);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        loadHistory();
    }

    private void loadHistory() {
        if (auth.getCurrentUser() == null) return;
        String uid = auth.getCurrentUser().getUid();

        progressBar.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);

        db.collection("appointment_history")
                .whereEqualTo("studentId", uid)
                .get()
                .addOnSuccessListener(snapshots -> {
                    progressBar.setVisibility(View.GONE);
                    List<Map<String, Object>> items = new ArrayList<>();
                    List<String> docIds = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : snapshots) {
                        String status = doc.getString("status");
                        if ("completed".equals(status)) {
                            items.add(doc.getData());
                            docIds.add(doc.getId()); // store doc ID for feedback writes
                        }
                    }

                    items.sort((a, b) -> {
                        String dateA = (String) a.get("appointmentDate");
                        String dateB = (String) b.get("appointmentDate");
                        if (dateA == null || dateB == null) return 0;
                        return dateB.compareTo(dateA);
                    });

                    if (items.isEmpty()) {
                        emptyText.setVisibility(View.VISIBLE);
                    } else {
                        AppointmentHistoryAdapter adapter =
                                new AppointmentHistoryAdapter(items, docIds);
                        recyclerView.setAdapter(adapter);
                    }
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    emptyText.setVisibility(View.VISIBLE);
                    Toast.makeText(requireContext(),
                            "Failed to load history: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}