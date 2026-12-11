package com.example.shoestore.model;

import java.util.ArrayList;
import java.util.List;

public class OrderDisplayItem {
    private Order order;
    private List<OrderDetail> details;
    private TrackingItem latestTracking;

    public OrderDisplayItem() {
        this.details = new ArrayList<>();
    }

    public OrderDisplayItem(Order order, List<OrderDetail> details, TrackingItem latestTracking) {
        this.order = order;
        this.details = details != null ? details : new ArrayList<>();
        this.latestTracking = latestTracking;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public List<OrderDetail> getDetails() {
        return details;
    }

    public void setDetails(List<OrderDetail> details) {
        this.details = details != null ? details : new ArrayList<>();
    }

    public TrackingItem getLatestTracking() {
        return latestTracking;
    }

    public void setLatestTracking(TrackingItem latestTracking) {
        this.latestTracking = latestTracking;
    }

    public OrderDetail getFirstDetail() {
        if (details != null && !details.isEmpty()) {
            return details.get(0);
        }
        return null;
    }

    public int getTotalQuantity() {
        int sum = 0;
        if (details != null) {
            for (OrderDetail d : details) {
                sum += d.getQuantity();
            }
        }
        return Math.max(1, sum);
    }
}
