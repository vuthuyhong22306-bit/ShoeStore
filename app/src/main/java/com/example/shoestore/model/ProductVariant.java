package com.example.shoestore.model;

import com.google.firebase.database.IgnoreExtraProperties;

@IgnoreExtraProperties
public class ProductVariant {
    private String size;
    private String color;
    private int stock;

    public ProductVariant() {
    }

    public ProductVariant(String size, String color, int stock) {
        this.size = size;
        this.color = color;
        this.stock = stock;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }
}
