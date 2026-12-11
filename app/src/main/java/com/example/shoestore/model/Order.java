package com.example.shoestore.model;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.util.Map;

@com.google.firebase.database.IgnoreExtraProperties
@Entity(tableName = "orders")
public class Order {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private int userId;
    private String receiverName;
    private String phoneNumber;
    private String deliveryAddress;
    private String paymentMethod;
    private String paymentStatus; // da_thanh_toan / chua_thanh_toan
    private double totalAmount;
    private long orderDate;
    private String status; // Chờ xác nhận, Đang giao, Đã hoàn thành, Đã hủy
    private String note;   // Ghi chú phụ
    private double shippingFee;
    private String discountCode;
    private String couponCode;
    private double discountAmount;
    private String cancelReason;
    private long cancelTime;

    private boolean isReviewed;
    private long reviewedAt;
    private float rating;
    private String reviewComment;

    @Ignore
    private String shippingMethod;
    @Ignore
    private double subtotal;
    @Ignore
    private Map<String, TrackingItem> trackingHistory;

    public Order() {
    }

    public Order(int userId, String receiverName, String phoneNumber, String deliveryAddress, String paymentMethod, double totalAmount, long orderDate, String status) {
        this.userId = userId;
        this.receiverName = receiverName;
        this.phoneNumber = phoneNumber;
        this.deliveryAddress = deliveryAddress;
        this.paymentMethod = paymentMethod;
        this.totalAmount = totalAmount;
        this.orderDate = orderDate;
        this.status = status;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }
    public long getOrderDate() { return orderDate; }
    public void setOrderDate(long orderDate) { this.orderDate = orderDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public double getShippingFee() { return shippingFee; }
    public void setShippingFee(double shippingFee) { this.shippingFee = shippingFee; }
    public String getDiscountCode() { return discountCode; }
    public void setDiscountCode(String discountCode) { this.discountCode = discountCode; }
    public String getCouponCode() { return couponCode != null ? couponCode : discountCode; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; this.discountCode = couponCode; }
    public double getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(double discountAmount) { this.discountAmount = discountAmount; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public long getCancelTime() { return cancelTime; }
    public void setCancelTime(long cancelTime) { this.cancelTime = cancelTime; }

    public boolean isReviewed() { return isReviewed; }
    public void setReviewed(boolean reviewed) { isReviewed = reviewed; }
    public long getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(long reviewedAt) { this.reviewedAt = reviewedAt; }
    public float getRating() { return rating; }
    public void setRating(float rating) { this.rating = rating; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }

    public String getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(String shippingMethod) { this.shippingMethod = shippingMethod; }
    public double getSubtotal() { return subtotal; }
    public void setSubtotal(double subtotal) { this.subtotal = subtotal; }

    public Map<String, TrackingItem> getTrackingHistory() { return trackingHistory; }
    public void setTrackingHistory(Map<String, TrackingItem> trackingHistory) { this.trackingHistory = trackingHistory; }
}
