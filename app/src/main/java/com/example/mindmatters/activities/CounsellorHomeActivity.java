package com.example.mindmatters.activities;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.example.mindmatters.R;
import com.example.mindmatters.classes.Appointment;
import com.example.mindmatters.classes.AvailableSlot;
import com.example.mindmatters.fragments.CounsellorAppointmentDetailsFragment;
import com.example.mindmatters.fragments.CounsellorAppointmentsFragment;
import com.example.mindmatters.fragments.CounsellorAvailabilityFragment;
import com.example.mindmatters.fragments.CounsellorHomeFragment;
import com.example.mindmatters.fragments.CounsellorProfileFragment;
import com.example.mindmatters.fragments.NotificationsFragment;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Home Page activity from where counsellors can manage availability or navigate to profile or upcoming appointments.
 */
public class CounsellorHomeActivity extends AppCompatActivity {
    private BottomNavigationView bottomNavigationView;
    private final Handler reminderHandler = new Handler(Looper.getMainLooper());
    private final Runnable reminderRunnable = new Runnable() {
        @Override
        public void run() {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                NotificationLogHelper.createReminderLogsForUser(
                        FirebaseAuth.getInstance().getCurrentUser().getUid(), "counsellor");
            }
            reminderHandler.postDelayed(this, 60_000);
        }
    };

    @Override
    // Sets up the counsellor shell activity and bottom navigation.
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_counsellor_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bottomNavigationView = findViewById(R.id.counsellor_bottom_nav);
        bottomNavigationView.setItemActiveIndicatorEnabled(true);
        bottomNavigationView.setItemActiveIndicatorColor(ColorStateList.valueOf(
                getColor(R.color.counsellor_primary_selected)));
        bottomNavigationView.setItemActiveIndicatorWidth(dp(112));
        bottomNavigationView.setItemActiveIndicatorHeight(dp(72));
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.navigation_appointments) {
                replaceTopLevelFragment(new CounsellorAppointmentsFragment());
                return true;
            } else if (itemId == R.id.navigation_profile) {
                replaceTopLevelFragment(new CounsellorProfileFragment());
                return true;
            } else if (itemId == R.id.navigation_home) {
                replaceTopLevelFragment(new CounsellorHomeFragment());
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            bottomNavigationView.setSelectedItemId(R.id.navigation_home);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        reminderRunnable.run();
    }

    @Override
    protected void onStop() {
        super.onStop();
        reminderHandler.removeCallbacks(reminderRunnable);
    }

    // Replaces the currently selected top-level tab fragment.
    private void replaceTopLevelFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.counsellor_fragment_container, fragment)
                .commit();
    }

    // Opens the availability editor for a counsellor slot.
    public void openAvailabilityEditor(int index, AvailableSlot slot) {
        openDetailFragment(CounsellorAvailabilityFragment.newInstance(index, slot));
    }

    // Opens the appointment details fragment for a booked student appointment.
    public void openAppointmentDetails(Appointment appointment, String studentName) {
        openDetailFragment(CounsellorAppointmentDetailsFragment.newInstance(appointment, studentName));
    }

    // Switches the UI to the appointments tab.
    public void openAppointmentsTab() {
        if (bottomNavigationView.getSelectedItemId() == R.id.navigation_appointments) {
            replaceTopLevelFragment(new CounsellorAppointmentsFragment());
        } else {
            bottomNavigationView.setSelectedItemId(R.id.navigation_appointments);
        }
    }

    public void openNotifications() {
        openDetailFragment(NotificationsFragment.newInstance("counsellor"));
    }

    // Opens a detail fragment on the back stack.
    private void openDetailFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.counsellor_fragment_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
