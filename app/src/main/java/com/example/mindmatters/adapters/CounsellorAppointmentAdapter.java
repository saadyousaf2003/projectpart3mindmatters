package com.example.mindmatters.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mindmatters.R;
import com.example.mindmatters.classes.Appointment;
import com.example.mindmatters.utils.StudentBookingUtils;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter that renders upcoming counsellor appointments as simple cards.
 */
public class CounsellorAppointmentAdapter extends RecyclerView.Adapter<CounsellorAppointmentAdapter.AppointmentViewHolder> {
    private final List<Appointment> appointments = new ArrayList<>();
    private final AppointmentActionListener listener;

    // Stores the callback used when a card action is pressed.
    public CounsellorAppointmentAdapter(AppointmentActionListener listener) {
        this.listener = listener;
    }

    // Replaces the adapter data with a fresh appointment list.
    public void submitList(List<Appointment> updatedAppointments) {
        appointments.clear();
        appointments.addAll(updatedAppointments);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    // Inflates a single counsellor appointment card row.
    public AppointmentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_counsellor_appointment_card, parent, false);
        return new AppointmentViewHolder(view);
    }

    @Override
    // Binds one appointment into the card row.
    public void onBindViewHolder(@NonNull AppointmentViewHolder holder, int position) {
        Appointment appointment = appointments.get(position);
        LocalDate appointmentDate = LocalDate.parse(appointment.getAppointmentDate());
        String studentName = appointment.getStudentName();
        holder.studentNameText.setText("Student: " + (studentName == null || studentName.isEmpty() ? appointment.getStudentId() : studentName));
        holder.dateText.setText(appointment.getStartTime() + " - " + appointment.getEndTime());
        holder.monthText.setText(appointmentDate.getMonth()
                .getDisplayName(TextStyle.SHORT, Locale.getDefault()).toUpperCase());
        holder.dayNumberText.setText(String.valueOf(appointmentDate.getDayOfMonth()));
        holder.dayNameText.setText(StudentBookingUtils.buildAppointmentDateTime(
                appointment.getAppointmentDate(),
                appointment.getStartTime(),
                appointment.getEndTime()
        ).substring(0, 3).toUpperCase());
        holder.detailsButton.setOnClickListener(v -> listener.onViewDetails(appointment, studentName));
    }

    @Override
    // Returns the number of appointment cards to show.
    public int getItemCount() {
        return appointments.size();
    }

    static class AppointmentViewHolder extends RecyclerView.ViewHolder {
        final TextView studentNameText;
        final TextView monthText;
        final TextView dayNumberText;
        final TextView dayNameText;
        final TextView dateText;
        final Button detailsButton;

        AppointmentViewHolder(@NonNull View itemView) {
            super(itemView);
            studentNameText = itemView.findViewById(R.id.appointment_student_name);
            monthText = itemView.findViewById(R.id.appointment_month);
            dayNumberText = itemView.findViewById(R.id.appointment_day_number);
            dayNameText = itemView.findViewById(R.id.appointment_day_name);
            dateText = itemView.findViewById(R.id.appointment_date);
            detailsButton = itemView.findViewById(R.id.appointment_details_button);
        }
    }

    public interface AppointmentActionListener {
        void onViewDetails(Appointment appointment, String studentName);
    }
}
