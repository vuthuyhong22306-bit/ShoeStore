package com.example.shoestore.model;

import com.google.firebase.database.IgnoreExtraProperties;

import java.io.Serializable;

@IgnoreExtraProperties
public class ChatMessage implements Serializable {
    private String id;
    private String senderId;
    private String senderRole; // "customer" | "staff"
    private String senderName;
    private String type;       // "text" | "image" | "product"
    private String content;
    private int productId;
    private String productName;
    private String productImage;
    private double productPrice;
    private long timestamp;
    private boolean read;

    public ChatMessage() {
        this.timestamp = System.currentTimeMillis();
        this.read = false;
        this.type = "text";
    }

    public ChatMessage(String id, String senderId, String senderRole, String senderName, String type, String content, long timestamp) {
        this.id = id;
        this.senderId = senderId;
        this.senderRole = senderRole;
        this.senderName = senderName;
        this.type = type;
        this.content = content;
        this.timestamp = timestamp;
        this.read = false;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getType() { return type != null ? type : "text"; }
    public void setType(String type) { this.type = type; }

    public String getContent() { return content != null ? content : ""; }
    public void setContent(String content) { this.content = content; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getProductImage() { return productImage; }
    public void setProductImage(String productImage) { this.productImage = productImage; }

    public double getProductPrice() { return productPrice; }
    public void setProductPrice(double productPrice) { this.productPrice = productPrice; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
}
