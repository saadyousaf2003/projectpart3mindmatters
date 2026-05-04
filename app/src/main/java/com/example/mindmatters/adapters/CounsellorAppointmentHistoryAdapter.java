package com.example.mindmatters.adapters;

import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;

import java.util.List;
import java.util.Map;

public class CounsellorAppointmentHistoryAdapter extends RecyclerView.Adapter<CounsellorAppointmentHistoryAdapter.ViewHolder> {
    private final List<Map<String, Object>> items;

    public CounsellorAppointmentHistoryAdapter(List<Map<String, Object>> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_counsellor_appointment_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = items.get(position);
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
        String studentName = getStr(item, "studentName", getStr(item, "studentId", "Unknown"));
        holder.time.setText(!start.isEmpty() ? start + " – " + end : "—");
        holder.studentName.setText("Student: " + studentName);
        holder.mode.setText(getStr(item, "meetingMode", "—"));

        holder.viewDetailsButton.setOnClickListener(v -> {
            String intakeForm = getStr(item, "intakeForm", "");
            String details =
                    "Date: " + dateStr + "\n" +
                            "Time: " + start + " – " + end + "\n" +
                            "Student: " + studentName + "\n" +
                            "Mode: " + getStr(item, "meetingMode", "—") + "\n\n" +
                            "Pre-Session Intake Form:\n" +
                            (intakeForm.isEmpty() ? "Not submitted" : intakeForm);

            new AlertDialog.Builder(v.getContext())
                    .setTitle("Appointment Details")
                    .setMessage(details)
                    .setPositiveButton("Close", null)
                    .show();
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String getStr(Map<String, Object> map, String key, String fallback) {
        Object value = map.get(key);
        return (value instanceof String && !((String) value).isEmpty()) ? (String) value : fallback;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView month, day, weekday, time, studentName, mode;
        Button viewDetailsButton;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            month = itemView.findViewById(R.id.history_month);
            day = itemView.findViewById(R.id.history_day);
            weekday = itemView.findViewById(R.id.history_weekday);
            time = itemView.findViewById(R.id.history_time);
            studentName = itemView.findViewById(R.id.history_student_name);
            mode = itemView.findViewById(R.id.history_mode);
            viewDetailsButton = itemView.findViewById(R.id.history_view_details_button);
        }
    }
}
