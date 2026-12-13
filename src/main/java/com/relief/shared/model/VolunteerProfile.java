package com.relief.shared.model;

/**
 * Represents a registered volunteer and their current availability.
 */
public final class VolunteerProfile {
    private final String id;
    private final String fullName;
    private final String phone;
    private String availabilityWindow;
    private String assignedZone;
    private boolean available;

    public VolunteerProfile(String id, String fullName, String phone, String availabilityWindow, String assignedZone, boolean available) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
        this.availabilityWindow = availabilityWindow;
        this.assignedZone = assignedZone;
        this.available = available;
    }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getAvailabilityWindow() { return availabilityWindow; }
    public void setAvailabilityWindow(String availabilityWindow) { this.availabilityWindow = availabilityWindow; }
    public String getAssignedZone() { return assignedZone; }
    public void setAssignedZone(String assignedZone) { this.assignedZone = assignedZone; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    @Override
    public String toString() {
        return fullName + " (" + assignedZone + ", " + (available ? "Available" : "Busy") + ")";
    }
}
