package com.example.mindmatters.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.classes.AvailableSlot;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AvailabilityAdapter extends RecyclerView.Adapter<AvailabilityAdapter.AvailabilityViewHolder> {
    private static final DateTimeFormatter STORE_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.US);
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private final List<AvailableSlot> slots = new ArrayList<>();
    private final AvailabilityActionListener listener;

    public AvailabilityAdapter(AvailabilityActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<AvailableSlot> updatedSlots) {
        slots.clear();
        slots.addAll(updatedSlots);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AvailabilityViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_counsellor_availability_card, parent, false);
        return new AvailabilityViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AvailabilityViewHolder holder, int position) {
        AvailableSlot slot = slots.get(position);
        String day = slot.getDayOfWeek() == null ? "" : slot.getDayOfWeek().toUpperCase(Locale.US);
        holder.dayText.setText(day);
        holder.dayShortText.setText(day.length() >= 3 ? day.substring(0, 3) : day);
        holder.timeText.setText(formatTime(slot.getStartTime()) + " - " + formatTime(slot.getEndTime()));
        holder.modesText.setText("Modes: " + slot.getMeetingModesText());
        holder.editButton.setOnClickListener(v -> listener.onEdit(position, slot));
        holder.deleteButton.setOnClickListener(v -> listener.onDelete(position, slot));
    }

    @Override
    public int getItemCount() {
        return slots.size();
    }

    private String formatTime(String value) {
        try {
            return LocalTime.parse(value, STORE_TIME).format(DISPLAY_TIME);
        } catch (Exception exception) {
            return value == null ? "" : value;
        }
    }

    static class AvailabilityViewHolder extends RecyclerView.ViewHolder {
        final TextView dayShortText;
        final TextView dayText;
        final TextView timeText;
        final TextView modesText;
        final Button editButton;
        final Button deleteButton;

        AvailabilityViewHolder(@NonNull View itemView) {
            super(itemView);
            dayShortText = itemView.findViewById(R.id.availability_day_short);
            dayText = itemView.findViewById(R.id.availability_day);
            timeText = itemView.findViewById(R.id.availability_time);
            modesText = itemView.findViewById(R.id.availability_modes);
            editButton = itemView.findViewById(R.id.availability_edit_button);
            deleteButton = itemView.findViewById(R.id.availability_delete_button);
        }
    }

    public interface AvailabilityActionListener {
        void onEdit(int index, AvailableSlot slot);
        void onDelete(int index, AvailableSlot slot);
    }
}
