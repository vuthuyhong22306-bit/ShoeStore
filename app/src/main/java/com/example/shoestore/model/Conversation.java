package com.example.shoestore.model;

import com.google.firebase.database.IgnoreExtraProperties;

import java.io.Serializable;

@IgnoreExtraProperties
public class Conversation implements Serializable {
    private String customerId;
    private String customerName;
    private String customerAvatar;
    private String lastMessage;
    private long lastTime;
    private int unreadForStaff;
    private int unreadForCustomer;
    private String status; // "open" | "closed"

    public Conversation() {
        this.status = "open";
        this.lastTime = System.currentTimeMillis();
    }

    public Conversation(String customerId, String customerName, String lastMessage, long lastTime) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.lastMessage = lastMessage;
        this.lastTime = lastTime;
        this.status = "open";
        this.unreadForStaff = 0;
        this.unreadForCustomer = 0;
    }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getCustomerName() { return customerName != null ? customerName : "Khách hàng"; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getCustomerAvatar() { return customerAvatar; }
    public void setCustomerAvatar(String customerAvatar) { this.customerAvatar = customerAvatar; }

    public String getLastMessage() { return lastMessage != null ? lastMessage : ""; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }

    public long getLastTime() { return lastTime; }
    public void setLastTime(long lastTime) { this.lastTime = lastTime; }

    public int getUnreadForStaff() { return unreadForStaff; }
    public void setUnreadForStaff(int unreadForStaff) { this.unreadForStaff = unreadForStaff; }

    public int getUnreadForCustomer() { return unreadForCustomer; }
    public void setUnreadForCustomer(int unreadForCustomer) { this.unreadForCustomer = unreadForCustomer; }

    public String getStatus() { return status != null ? status : "open"; }
    public void setStatus(String status) { this.status = status; }
}
