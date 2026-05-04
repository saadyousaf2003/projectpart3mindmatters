package com.example.mindmatters.adapters;

import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppointmentHistoryAdapter extends RecyclerView.Adapter<AppointmentHistoryAdapter.ViewHolder> {
    private final List<Map<String, Object>> items;
    // Store doc IDs separately so we can update feedback in Firestore
    private final List<String> docIds;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public AppointmentHistoryAdapter(List<Map<String, Object>> items, List<String> docIds) {
        this.items = items;
        this.docIds = docIds;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_student_appointment_history, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = items.get(position);
        String docId = docIds.get(position);

        // Parse appointmentDate "2026-05-05" into parts
        String dateStr = getStr(item, "appointmentDate", "");
        if (!dateStr.isEmpty()) {
            try {
                java.time.LocalDate date = java.time.LocalDate.parse(dateStr);
                holder.month.setText(date.getMonth().getDisplayName(
                        java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()).toUpperCase());
                holder.day.setText(String.valueOf(date.getDayOfMonth()));
                holder.weekday.setText(date.getDayOfWeek().getDisplayName(
                        java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()).toUpperCase());
            } catch (Exception e) {
                holder.month.setText("");
                holder.day.setText("—");
                holder.weekday.setText("");
            }
        }

        String start = getStr(item, "startTime", "");
        String end = getStr(item, "endTime", "");
        holder.time.setText(!start.isEmpty() ? start + " – " + end : "—");
        holder.counsellorName.setText("Counsellor: " + getStr(item, "counsellorName", "Unknown"));
        holder.mode.setText(getStr(item, "meetingMode", "—"));

        // View Details button — shows a dialog with all info + intake form if present
        holder.viewDetailsButton.setOnClickListener(v -> {
            String intakeForm = getStr(item, "intakeForm", "");
            String details =
                    "Date: " + dateStr + "\n" +
                            "Time: " + start + " – " + end + "\n" +
                            "Counsellor: " + getStr(item, "counsellorName", "—") + "\n" +
                            "Mode: " + getStr(item, "meetingMode", "—") + "\n\n" +
                            "Pre-Session Intake Form:\n" +
                            (intakeForm.isEmpty() ? "Not submitted" : intakeForm);

            new AlertDialog.Builder(v.getContext())
                    .setTitle("Appointment Details")
                    .setMessage(details)
                    .setPositiveButton("Close", null)
                    .show();
        });

        // Feedback button — submit or view existing feedback
        holder.feedbackButton.setOnClickListener(v -> {
            String existing = getStr(item, "feedback", "");
            showFeedbackDialog(v, docId, existing, item, position);
        });
    }

    private void showFeedbackDialog(View anchor, String docId,
                                    String existingFeedback,
                                    Map<String, Object> item, int position) {
        EditText input = new EditText(anchor.getContext());
        input.setHint("How was your session?");
        input.setText(existingFeedback);
        input.setMinLines(4);
        input.setMaxLines(8);
        input.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        input.setPadding(32, 24, 32, 24);

        new AlertDialog.Builder(anchor.getContext())
                .setTitle("Session Feedback")
                .setMessage(!existingFeedback.isEmpty()
                        ? "Your feedback (you may edit)"
                        : "Share how your session went")
                .setView(input)
                .setPositiveButton("Submit", (dialog, which) -> {
                    String feedback = input.getText().toString().trim();
                    if (feedback.isEmpty()) {
                        Toast.makeText(anchor.getContext(),
                                "Please enter feedback.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Map<String, Object> update = new HashMap<>();
                    update.put("feedback", feedback);
                    update.put("feedbackSubmittedAt", Timestamp.now());

                    db.collection("appointment_history").document(docId)
                            .update(update)
                            .addOnSuccessListener(unused -> {
                                item.put("feedback", feedback);
                                NotificationLogHelper.createFeedbackSubmittedLog(docId, item);
                                Toast.makeText(anchor.getContext(),
                                        "Feedback submitted.", Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(anchor.getContext(),
                                            "Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public int getItemCount() { return items.size(); }

    private String getStr(Map<String, Object> map, String key, String fallback) {
        Object val = map.get(key);
        return (val instanceof String && !((String) val).isEmpty()) ? (String) val : fallback;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView month, day, weekday, time, counsellorName, mode;
        Button viewDetailsButton, feedbackButton;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            month = itemView.findViewById(R.id.history_month);
            day = itemView.findViewById(R.id.history_day);
            weekday = itemView.findViewById(R.id.history_weekday);
            time = itemView.findViewById(R.id.history_time);
            counsellorName = itemView.findViewById(R.id.history_counsellor_name);
            mode = itemView.findViewById(R.id.history_mode);
            viewDetailsButton = itemView.findViewById(R.id.history_view_details_button);
            feedbackButton = itemView.findViewById(R.id.history_feedback_button);
        }
    }
}
