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
    private boolean stockRestored;

    private String billImageUrl;
    private long billUploadedAt;
    private String confirmedBy;
    private long paymentConfirmedAt;
    private String rejectReason;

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

    public String getBillImageUrl() { return billImageUrl; }
    public void setBillImageUrl(String billImageUrl) { this.billImageUrl = billImageUrl; }
    public long getBillUploadedAt() { return billUploadedAt; }
    public void setBillUploadedAt(long billUploadedAt) { this.billUploadedAt = billUploadedAt; }

    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public long getPaymentConfirmedAt() { return paymentConfirmedAt; }
    public void setPaymentConfirmedAt(long paymentConfirmedAt) { this.paymentConfirmedAt = paymentConfirmedAt; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }

    @com.google.firebase.database.Exclude
    @Ignore
    public boolean isBankTransferWithBill() {
        if (paymentMethod == null) return false;
        String pm = paymentMethod.trim();
        boolean isBank = "Chuyển khoản".equalsIgnoreCase(pm) || "bank_transfer".equalsIgnoreCase(pm);
        return isBank && billImageUrl != null && !billImageUrl.trim().isEmpty();
    }

    @com.google.firebase.database.Exclude
    @Ignore
    public boolean isPendingBillCheck() {
        if (!isBankTransferWithBill()) return false;
        if (isFinalStatus(status)) return false;
        if (paymentStatus == null || paymentStatus.trim().isEmpty()) return true;
        String ps = paymentStatus.trim();
        return "Chờ kiểm tra bill".equalsIgnoreCase(ps) || "Chờ xác nhận thanh toán".equalsIgnoreCase(ps);
    }

    @com.google.firebase.database.Exclude
    @Ignore
    public boolean isBillRejected() {
        if (!isBankTransferWithBill()) return false;
        if (paymentStatus == null) return false;
        String ps = paymentStatus.trim();
        return "Bill bị từ chối".equalsIgnoreCase(ps) || "Từ chối bill".equalsIgnoreCase(ps);
    }

    @com.google.firebase.database.Exclude
    @Ignore
    public boolean isPaymentConfirmed() {
        if (!isBankTransferWithBill()) return true;
        if (isFinalStatus(status)) return true;
        if (paymentStatus == null) return false;
        String ps = paymentStatus.trim();
        return "Đã thanh toán".equalsIgnoreCase(ps) || "da_thanh_toan".equalsIgnoreCase(ps);
    }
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

    public boolean isStockRestored() { return stockRestored; }
    public void setStockRestored(boolean stockRestored) { this.stockRestored = stockRestored; }

    public enum ReturnStatus {
        PENDING("Chờ duyệt"),
        ACCEPTED("Đã chấp nhận"),
        RECEIVED("Đã nhận hàng trả"),
        REFUNDED("Đã hoàn tiền"),
        REJECTED("Đã từ chối"),
        NONE("Không thuộc trả hàng");

        private final String displayName;

        ReturnStatus(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public static String removeAccents(String src) {
        if (src == null) return "";
        String normalized = java.text.Normalizer.normalize(src, java.text.Normalizer.Form.NFD);
        return java.util.regex.Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
                .matcher(normalized)
                .replaceAll("")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    public static ReturnStatus getReturnStatus(Order order) {
        if (order == null) return ReturnStatus.NONE;
        return getReturnStatus(order.getStatus());
    }

    public static ReturnStatus getReturnStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return ReturnStatus.NONE;
        }
        String s = removeAccents(status.trim().toLowerCase(java.util.Locale.ROOT));

        // 0. Exclude standard non-return order statuses
        if (s.equals("cho xac nhan") || s.equals("dang giao") || s.equals("da hoan thanh")
                || s.equals("hoan thanh") || s.equals("da huy") || s.equals("cho thanh toan")
                || s.equals("cho kiem tra bill") || s.contains("xac nhan thanh toan")) {
            return ReturnStatus.NONE;
        }

        // 1. Rejected
        if (s.contains("tu choi")) {
            return ReturnStatus.REJECTED;
        }

        // 2. Pending approval
        if (s.contains("yeu cau") || s.contains("cho duyet") || s.contains("cho xu ly")) {
            return ReturnStatus.PENDING;
        }

        // 3. Refunded
        if (s.contains("da hoan tien") || s.contains("hoan tien") || s.contains("da hoan tra") || s.contains("hoan tra")) {
            return ReturnStatus.REFUNDED;
        }

        // 4. Goods received
        if (s.contains("nhan hang")) {
            return ReturnStatus.RECEIVED;
        }

        // 5. Accepted
        if (s.contains("chap nhan")) {
            return ReturnStatus.ACCEPTED;
        }

        // 6. Generic return request keywords
        if (s.contains("tra hang") || s.contains("tra")) {
            return ReturnStatus.PENDING;
        }

        return ReturnStatus.NONE;
    }

    public static boolean isReturnPending(String status) {
        return getReturnStatus(status) == ReturnStatus.PENDING;
    }

    public static boolean isLockedStatus(String status) {
        if (status == null) return false;
        String s = status.trim();
        return "Đã hủy".equalsIgnoreCase(s)
                || "Đã hoàn tiền".equalsIgnoreCase(s)
                || "Đã hoàn trả".equalsIgnoreCase(s);
    }

    public static boolean isReturnOrderStatus(String status) {
        return getReturnStatus(status) != ReturnStatus.NONE;
    }

    public static boolean isFinalStatus(String status) {
        if (status == null) return false;
        String s = status.trim();
        return "Đã hoàn thành".equalsIgnoreCase(s)
                || "Hoàn thành".equalsIgnoreCase(s)
                || "Đã hoàn tiền".equalsIgnoreCase(s)
                || "Đã hoàn trả".equalsIgnoreCase(s)
                || "Đã hủy".equalsIgnoreCase(s)
                || "Đã từ chối".equalsIgnoreCase(s)
                || "Từ chối".equalsIgnoreCase(s)
                || "Từ chối trả".equalsIgnoreCase(s);
    }

    @com.google.firebase.database.Exclude
    public String getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(String shippingMethod) { this.shippingMethod = shippingMethod; }
    @com.google.firebase.database.Exclude
    public double getSubtotal() { return subtotal; }
    public void setSubtotal(double subtotal) { this.subtotal = subtotal; }

    @com.google.firebase.database.Exclude
    public Map<String, TrackingItem> getTrackingHistory() { return trackingHistory; }
    public void setTrackingHistory(Map<String, TrackingItem> trackingHistory) { this.trackingHistory = trackingHistory; }
}
