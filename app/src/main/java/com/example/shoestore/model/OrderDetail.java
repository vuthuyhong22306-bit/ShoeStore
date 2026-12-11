package com.example.shoestore.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@com.google.firebase.database.IgnoreExtraProperties
@Entity(tableName = "order_details")
public class OrderDetail {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private int orderId;
    private int productId;
    private String productName;
    private String productImage;
    private String size;
    private String color;
    private int quantity;
    private double price;

    public OrderDetail() {
    }

    public OrderDetail(int orderId, int productId, String size, String color, int quantity, double price) {
        this.orderId = orderId;
        this.productId = productId;
        this.size = size;
        this.color = color;
        this.quantity = quantity;
        this.price = price;
    }

    public OrderDetail(int orderId, int productId, String productName, String productImage, String size, String color, int quantity, double price) {
        this.orderId = orderId;
        this.productId = productId;
        this.productName = productName;
        this.productImage = productImage;
        this.size = size;
        this.color = color;
        this.quantity = quantity;
        this.price = price;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }
    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getProductImage() { return productImage; }
    public void setProductImage(String productImage) { this.productImage = productImage; }
    public String getSize() { return size; }
    public void setSize(String size) { this.size = size; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
}
