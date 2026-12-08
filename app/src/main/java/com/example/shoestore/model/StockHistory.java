package com.example.shoestore.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.google.firebase.database.IgnoreExtraProperties;

@IgnoreExtraProperties
@Entity(tableName = "stock_history")
public class StockHistory {
    @PrimaryKey
    @NonNull
    private String id;
    private int productId;
    private String productName;
    private int quantityBefore;
    private int quantityAfter;
    private int changeAmount;
    private String reason;
    private String orderCode;
    private String performedBy;
    private long timestamp;

    public StockHistory() {
        this.id = String.valueOf(System.currentTimeMillis()) + "_" + (int) (Math.random() * 1000);
        this.timestamp = System.currentTimeMillis();
    }

    public StockHistory(@NonNull String id, int productId, String productName, int quantityBefore, int quantityAfter, int changeAmount, String reason, String orderCode, String performedBy, long timestamp) {
        this.id = id;
        this.productId = productId;
        this.productName = productName;
        this.quantityBefore = quantityBefore;
        this.quantityAfter = quantityAfter;
        this.changeAmount = changeAmount;
        this.reason = reason;
        this.orderCode = orderCode;
        this.performedBy = performedBy;
        this.timestamp = timestamp > 0 ? timestamp : System.currentTimeMillis();
    }

    @NonNull
    public String getId() { return id; }
    public void setId(@NonNull String id) { this.id = id; }
    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public int getQuantityBefore() { return quantityBefore; }
    public void setQuantityBefore(int quantityBefore) { this.quantityBefore = quantityBefore; }
    public int getQuantityAfter() { return quantityAfter; }
    public void setQuantityAfter(int quantityAfter) { this.quantityAfter = quantityAfter; }
    public int getChangeAmount() { return changeAmount; }
    public void setChangeAmount(int changeAmount) { this.changeAmount = changeAmount; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getOrderCode() { return orderCode; }
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }
    public String getPerformedBy() { return performedBy; }
    public void setPerformedBy(String performedBy) { this.performedBy = performedBy; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
