package com.example.mindmatters.fragments;

import android.content.res.ColorStateList;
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
import com.example.mindmatters.adapters.NotificationLogAdapter;
import com.example.mindmatters.classes.NotificationLog;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class NotificationsFragment extends Fragment {
    private static final String ARG_ROLE = "arg_role";

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private NotificationLogAdapter adapter;
    private ProgressBar progressBar;
    private TextView emptyText;
    private ListenerRegistration registration;
    private String role;

    public static NotificationsFragment newInstance(String role) {
        NotificationsFragment fragment = new NotificationsFragment();
        Bundle args = new Bundle();
        args.putString(ARG_ROLE, role);
        fragment.setArguments(args);
        return fragment;
    }

    public NotificationsFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        role = getArguments() == null ? "student" : getArguments().getString(ARG_ROLE, "student");
        TextView titleText = view.findViewById(R.id.notifications_title);
        TextView bannerText = view.findViewById(R.id.notifications_banner);
        int accentColor = requireContext().getColor("counsellor".equals(role)
                ? R.color.counsellor_primary
                : R.color.student_primary);
        titleText.setText("Notifications");
        titleText.setTextColor(accentColor);
        bannerText.setBackgroundTintList(ColorStateList.valueOf(accentColor));
        progressBar = view.findViewById(R.id.notifications_progress);
        emptyText = view.findViewById(R.id.empty_notifications_text);
        RecyclerView recyclerView = view.findViewById(R.id.notifications_recycler);
        adapter = new NotificationLogAdapter(accentColor);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        listenForNotifications();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    private void listenForNotifications() {
        if (auth.getCurrentUser() == null) {
            progressBar.setVisibility(View.GONE);
            emptyText.setVisibility(View.VISIBLE);
            return;
        }

        String userId = auth.getCurrentUser().getUid();
        NotificationLogHelper.createReminderLogsForUser(userId, role);
        progressBar.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);

        registration = db.collection("notification_logs")
                .whereEqualTo("recipientId", userId)
                .addSnapshotListener((snapshot, error) -> {
                    progressBar.setVisibility(View.GONE);
                    if (error != null) {
                        emptyText.setVisibility(View.VISIBLE);
                        Toast.makeText(requireContext(), "Failed to load notifications.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    List<NotificationLog> items = new ArrayList<>();
                    if (snapshot != null) {
                        for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                            NotificationLog log = document.toObject(NotificationLog.class);
                            if (log != null) {
                                log.setNotificationId(document.getId());
                                items.add(log);
                            }
                        }
                    }

                    items.sort(Comparator.comparing(NotificationLog::getCreatedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())).reversed());
                    adapter.submitList(items);
                    emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
