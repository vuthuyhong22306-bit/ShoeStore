package com.example.shoestore.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.google.firebase.database.IgnoreExtraProperties;

@IgnoreExtraProperties
@Entity(tableName = "notifications")
public class NotificationItem {
    @PrimaryKey
    @NonNull
    private String id;
    private String title;
    private String content;
    private String message;
    private int orderId;
    private String targetRole; // "CUSTOMER", "STAFF", "ADMIN"
    private String targetUserId; // "123" or ""
    private long timestamp;
    private boolean read;
    private String type; // "NEW_ORDER", "ORDER_STATUS", "RETURN_REQUEST"
    private java.util.Map<String, Boolean> readBy;
    private java.util.Map<String, Boolean> deletedBy;

    public NotificationItem() {
        this.id = String.valueOf(System.currentTimeMillis());
        this.timestamp = System.currentTimeMillis();
        this.read = false;
        this.targetRole = "CUSTOMER";
        this.targetUserId = "";
        this.type = "GENERAL";
        this.readBy = new java.util.HashMap<>();
        this.deletedBy = new java.util.HashMap<>();
    }

    public NotificationItem(@NonNull String id, String title, String content, int orderId, String targetRole, String targetUserId, long timestamp, boolean read, String type) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.orderId = orderId;
        this.targetRole = targetRole;
        this.targetUserId = targetUserId;
        this.timestamp = timestamp > 0 ? timestamp : System.currentTimeMillis();
        this.read = read;
        this.type = type;
        this.readBy = new java.util.HashMap<>();
        this.deletedBy = new java.util.HashMap<>();
    }

    @NonNull
    public String getId() { return id; }
    public void setId(@NonNull String id) { this.id = id; }
    public String getTitle() { return title != null ? title : ""; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { 
        if (content != null && !content.isEmpty()) return content;
        if (message != null && !message.isEmpty()) return message;
        return "";
    }
    public void setContent(String content) { this.content = content; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }
    public String getTargetRole() { return targetRole; }
    public void setTargetRole(String targetRole) { this.targetRole = targetRole; }
    public String getTargetUserId() { return targetUserId; }
    public void setTargetUserId(String targetUserId) { this.targetUserId = targetUserId; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public java.util.Map<String, Boolean> getReadBy() { return readBy; }
    public void setReadBy(java.util.Map<String, Boolean> readBy) { this.readBy = readBy; }
    public java.util.Map<String, Boolean> getDeletedBy() { return deletedBy; }
    public void setDeletedBy(java.util.Map<String, Boolean> deletedBy) { this.deletedBy = deletedBy; }

    public boolean isReadForUser(String userId) {
        if (userId != null && readBy != null && Boolean.TRUE.equals(readBy.get(userId))) {
            return true;
        }
        return read;
    }

    public boolean isDeletedForUser(String userId) {
        if (userId != null && deletedBy != null && Boolean.TRUE.equals(deletedBy.get(userId))) {
            return true;
        }
        return false;
    }
}
