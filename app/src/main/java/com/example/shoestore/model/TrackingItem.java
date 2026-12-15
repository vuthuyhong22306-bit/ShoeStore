package com.example.shoestore.model;

import com.google.firebase.database.IgnoreExtraProperties;

@IgnoreExtraProperties
public class TrackingItem {
    private String id;
    private String status;      // cho_xac_nhan, dang_giao, hoan_thanh, da_huy
    private String message;     // Tiêu đề mốc lịch sử (VD: "Đặt hàng thành công")
    private long time;          // Timestamp
    private String description; // Mô tả chi tiết (VD: "Shipper đang trên đường giao hàng")
    private String updatedBy;   // UID hoặc tên/vai trò người cập nhật
    private long updatedAt;     // Timestamp cập nhật

    public TrackingItem() {
    }

    public TrackingItem(String id, String status, String message, long time, String description) {
        this(id, status, message, time, description, null, time);
    }

    public TrackingItem(String id, String status, String message, long time, String description, String updatedBy, long updatedAt) {
        this.id = id;
        this.status = status;
        this.message = message;
        this.time = time;
        this.description = description;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt > 0 ? updatedAt : time;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
