package com.example.shoestore.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@com.google.firebase.database.IgnoreExtraProperties
@Entity(tableName = "users")
public class User {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private String fullName;
    private String email;
    private String password;
    private String phoneNumber;
    private String address;
    private String role; // CUSTOMER, STAFF, ADMIN

    private boolean isLocked;
    private String status; // "active" / "locked"
    private String lockReason;
    private long lockedAt;
    private String lockedBy;
    private long createdAt;

    private String gender; // Nam / Nữ / Khác
    private String dateOfBirth; // dd/MM/yyyy

    public User() {
    }

    public User(String fullName, String email, String password, String phoneNumber, String address, String role) {
        this.fullName = fullName;
        this.email = email;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.role = role;
        this.isLocked = false;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    @androidx.room.Ignore
    public void setId(long id) { this.id = (int) id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public boolean isLocked() { 
        if ("locked".equalsIgnoreCase(status)) return true;
        return isLocked; 
    }
    public void setLocked(boolean locked) { 
        this.isLocked = locked;
        this.status = locked ? "locked" : "active";
    }

    public String getStatus() {
        if (status != null && !status.trim().isEmpty()) return status;
        return isLocked ? "locked" : "active";
    }
    public void setStatus(String status) {
        this.status = status;
        if ("locked".equalsIgnoreCase(status)) {
            this.isLocked = true;
        } else if ("active".equalsIgnoreCase(status)) {
            this.isLocked = false;
        }
    }

    public String getLockReason() { return lockReason; }
    public void setLockReason(String lockReason) { this.lockReason = lockReason; }

    public long getLockedAt() { return lockedAt; }
    public void setLockedAt(long lockedAt) { this.lockedAt = lockedAt; }

    public String getLockedBy() { return lockedBy; }
    public void setLockedBy(String lockedBy) { this.lockedBy = lockedBy; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    // Fallback getter/setter for Firebase field "locked"
    @androidx.room.Ignore
    public boolean getLocked() { return isLocked(); }
    @androidx.room.Ignore
    public void setLocked(Boolean locked) { if (locked != null) setLocked(locked.booleanValue()); }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    // Firebase mappings for "gioiTinh" and "ngaySinh"
    @androidx.room.Ignore
    @com.google.firebase.database.PropertyName("gioiTinh")
    public String getGioiTinh() { return gender; }

    @androidx.room.Ignore
    @com.google.firebase.database.PropertyName("gioiTinh")
    public void setGioiTinh(String gioiTinh) { this.gender = gioiTinh; }

    @androidx.room.Ignore
    @com.google.firebase.database.PropertyName("ngaySinh")
    public String getNgaySinh() { return dateOfBirth; }

    @androidx.room.Ignore
    @com.google.firebase.database.PropertyName("ngaySinh")
    public void setNgaySinh(String ngaySinh) { this.dateOfBirth = ngaySinh; }
}
