package com.example.mindmatters.classes;

import java.util.List;

/**
 * Role-specific user model that groups counsellor identity with profile and schedule collaborators.
 */
public class Counsellor extends User {
    private CounsellorSchedule schedule;
    private String bio;
    private String speciality;
    private int yearsExperience;
    private String profileImageUrl;
    private String gender;

    // Required empty constructor for Firestore object mapping.
    public Counsellor() {
        super();
        setType("counsellor");
        setDefaultValues();
    }

    // Creates a counsellor with base user information.
    public Counsellor(String userId, String name, String email) {
        super(userId, name, email, "counsellor");
        setDefaultValues();
    }

    // Initializes top-level profile fields and nested schedule defaults.
    private void setDefaultValues() {
        schedule = new CounsellorSchedule();
        bio = "";
        speciality = "General Support";
        yearsExperience = 0;
        profileImageUrl = "";
        gender = "";
    }

    // Returns or creates the nested schedule object.
    public CounsellorSchedule getSchedule() {
        if (schedule == null) {
            schedule = new CounsellorSchedule();
        }
        return schedule;
    }

    // Replaces the nested schedule object.
    public void setSchedule(CounsellorSchedule schedule) {
        this.schedule = schedule;
    }

    // Convenience wrappers used by the current UI to reach profile and schedule data.
    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getSpeciality() {
        return speciality;
    }

    public void setSpeciality(String speciality) {
        this.speciality = speciality;
    }

    public int getYearsExperience() {
        return yearsExperience;
    }

    public void setYearsExperience(int yearsExperience) {
        this.yearsExperience = yearsExperience;
    }

    public String getProfileImageUrl() {
        return profileImageUrl;
    }

    public void setProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public String getGender() {
        return gender == null ? "" : gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public List<AvailableSlot> getAvailableSlots() {
        return getSchedule().getAvailableSlots();
    }


    public boolean canAcceptBookings() {
        return getSchedule().canAcceptBookings();
    }

    public boolean canTrackAppointment(Appointment appointment) {
        return appointment != null && appointment.belongsToCounsellor(getUserId()) && appointment.isBooked();
    }

    public List<String> getAvailableMeetingModes() {
        return getSchedule().getAvailableMeetingModes();
    }

    public String getMeetingModesText() {
        return getSchedule().getMeetingModesText();
    }

    public String buildAvailableSlotsText() {
        return getSchedule().buildAvailableSlotsText();
    }
}
