package com.example.mindmatters.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.classes.NotificationLog;
import com.google.firebase.Timestamp;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationLogAdapter extends RecyclerView.Adapter<NotificationLogAdapter.ViewHolder> {
    private final List<NotificationLog> items = new ArrayList<>();
    private final int accentColor;

    public NotificationLogAdapter(int accentColor) {
        this.accentColor = accentColor;
    }

    public void submitList(List<NotificationLog> updatedItems) {
        items.clear();
        items.addAll(updatedItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification_log_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        NotificationLog item = items.get(position);
        holder.card.setStrokeColor(accentColor);
        holder.dateStrip.setBackgroundColor(accentColor);
        bindDate(holder, item);
        holder.time.setText(formatTimestamp(item.getCreatedAt()));
        holder.time.setTextColor(accentColor);
        holder.title.setText(fallback(item.getTitle(), "Notification"));
        holder.body.setText(fallback(item.getBody(), ""));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private void bindDate(ViewHolder holder, NotificationLog item) {
        Date date = item.getCreatedAt() != null ? item.getCreatedAt().toDate() : null;
        if (date != null) {
            holder.month.setText(new SimpleDateFormat("MMM", Locale.getDefault()).format(date).toUpperCase());
            holder.day.setText(new SimpleDateFormat("dd", Locale.getDefault()).format(date));
            holder.weekday.setText(new SimpleDateFormat("EEE", Locale.getDefault()).format(date).toUpperCase());
            return;
        }

        try {
            LocalDate appointmentDate = LocalDate.parse(item.getAppointmentDate());
            holder.month.setText(appointmentDate.getMonth()
                    .getDisplayName(TextStyle.SHORT, Locale.getDefault()).toUpperCase());
            holder.day.setText(String.valueOf(appointmentDate.getDayOfMonth()));
            holder.weekday.setText(appointmentDate.getDayOfWeek()
                    .getDisplayName(TextStyle.SHORT, Locale.getDefault()).toUpperCase());
        } catch (Exception e) {
            holder.month.setText("");
            holder.day.setText("--");
            holder.weekday.setText("");
        }
    }

    private String formatTimestamp(Timestamp timestamp) {
        Date date = timestamp != null ? timestamp.toDate() : new Date();
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
    }

    private String fallback(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView month;
        final TextView day;
        final TextView weekday;
        final TextView time;
        final TextView title;
        final TextView body;
        final MaterialCardView card;
        final View dateStrip;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.notification_card);
            dateStrip = itemView.findViewById(R.id.notification_date_strip);
            month = itemView.findViewById(R.id.notification_month);
            day = itemView.findViewById(R.id.notification_day);
            weekday = itemView.findViewById(R.id.notification_weekday);
            time = itemView.findViewById(R.id.notification_time);
            title = itemView.findViewById(R.id.notification_title);
            body = itemView.findViewById(R.id.notification_body);
        }
    }
}
