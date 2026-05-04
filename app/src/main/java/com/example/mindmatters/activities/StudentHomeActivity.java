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
import com.example.mindmatters.classes.Counsellor;
import com.example.mindmatters.fragments.StudentAppointmentDetailsFragment;
import com.example.mindmatters.fragments.StudentAppointmentsFragment;
import com.example.mindmatters.fragments.StudentBookingFragment;
import com.example.mindmatters.fragments.StudentCounsellorDetailsFragment;
import com.example.mindmatters.fragments.StudentHomeFragment;
import com.example.mindmatters.fragments.StudentProfileFragment;
import com.example.mindmatters.fragments.NotificationsFragment;
import com.example.mindmatters.utils.NotificationLogHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Home Page activity from where student can browse through counsellor profiles or navigate to profile or upcoming appointments.
 * Outstanding issues: the profile tab is still a placeholder.
 */
public class StudentHomeActivity extends AppCompatActivity {
    private BottomNavigationView bottomNavigationView;
    private final Handler reminderHandler = new Handler(Looper.getMainLooper());
    private final Runnable reminderRunnable = new Runnable() {
        @Override
        public void run() {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                NotificationLogHelper.createReminderLogsForUser(
                        FirebaseAuth.getInstance().getCurrentUser().getUid(), "student");
            }
            reminderHandler.postDelayed(this, 60_000);
        }
    };

    @Override
    // Sets up the student shell activity and bottom navigation.
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_student_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bottomNavigationView = findViewById(R.id.student_bottom_nav);
        bottomNavigationView.setItemActiveIndicatorEnabled(true);
        bottomNavigationView.setItemActiveIndicatorColor(ColorStateList.valueOf(
                getColor(R.color.student_primary_selected)));
        bottomNavigationView.setItemActiveIndicatorWidth(dp(112));
        bottomNavigationView.setItemActiveIndicatorHeight(dp(72));
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.navigation_appointments) {
                replaceTopLevelFragment(new StudentAppointmentsFragment());
                return true;
            } else if (itemId == R.id.navigation_profile) {
                replaceTopLevelFragment(new StudentProfileFragment());
                return true;
            } else if (itemId == R.id.navigation_home) {
                replaceTopLevelFragment(new StudentHomeFragment());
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
                .replace(R.id.student_fragment_container, fragment)
                .commit();
    }

    // Opens the booking fragment for a counsellor.
    public void openBooking(Counsellor counsellor) {
        openDetailFragment(StudentBookingFragment.newInstance(counsellor));
    }

    public void openRescheduleBooking(Counsellor counsellor, Appointment originalAppointment) {
        openDetailFragment(StudentBookingFragment.newInstanceForReschedule(counsellor, originalAppointment));
    }

    // Opens the counsellor details fragment.
    public void openCounsellorDetails(Counsellor counsellor) {
        openDetailFragment(StudentCounsellorDetailsFragment.newInstance(counsellor));
    }

    // Opens the appointment details fragment.
    public void openAppointmentDetails(Appointment appointment) {
        openDetailFragment(StudentAppointmentDetailsFragment.newInstance(appointment));
    }

    // Switches the UI to the appointments tab.
    public void openAppointmentsTab() {
        bottomNavigationView.setSelectedItemId(R.id.navigation_appointments);
    }

    public void openNotifications() {
        openDetailFragment(NotificationsFragment.newInstance("student"));
    }

    // Opens a detail fragment on the back stack.
    private void openDetailFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.student_fragment_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
