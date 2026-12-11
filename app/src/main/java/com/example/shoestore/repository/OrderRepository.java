package com.example.shoestore.repository;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.shoestore.dao.CartItemDao;
import com.example.shoestore.dao.OrderDao;
import com.example.shoestore.dao.OrderDetailDao;
import com.example.shoestore.dao.ProductDao;
import com.example.shoestore.database.AppDatabase;
import com.example.shoestore.model.CartItem;
import com.example.shoestore.model.Order;
import com.example.shoestore.model.OrderDetail;
import com.example.shoestore.model.OrderWithCount;
import com.example.shoestore.model.Product;
import com.example.shoestore.model.RevenueByDate;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;

public class OrderRepository {
    private static final String TAG = "OrderRepository";
    private final Application context;
    private final OrderDao orderDao;
    private final OrderDetailDao orderDetailDao;
    private final CartItemDao cartItemDao;
    private final ProductDao productDao;
    private final NotificationRepository notificationRepository;
    private final ExecutorService executor;

    public OrderRepository(Application application) {
        this.context = application;
        AppDatabase db = AppDatabase.getDatabase(application);
        orderDao = db.orderDao();
        orderDetailDao = db.orderDetailDao();
        cartItemDao = db.cartItemDao();
        productDao = db.productDao();
        notificationRepository = new NotificationRepository(application);
        executor = AppDatabase.databaseWriteExecutor;

        initFirebaseRealtimeSync();
    }

    /**
     * Listen to Firebase Realtime Database and Firestore for all orders & order details in real time.
     * Synchronize every change directly into the local Room Database so all observers (Staff, Customer, Admin)
     * receive instant updates.
     */
    private void initFirebaseRealtimeSync() {
        // 1. Firebase Realtime Database Sync for Orders
        DatabaseReference ordersRef = FirebaseDatabase.getInstance().getReference("orders");
        ordersRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                executor.execute(() -> {
                    List<Order> syncedOrders = new ArrayList<>();
                    for (DataSnapshot child : snapshot.getChildren()) {
                        try {
                            Order order = child.getValue(Order.class);
                            if (order != null) {
                                if (order.getId() <= 0 && child.getKey() != null) {
                                    try {
                                        order.setId(Integer.parseInt(child.getKey()));
                                    } catch (Exception ignored) {}
                                }
                                syncedOrders.add(order);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing order snapshot: " + e.getMessage());
                        }
                    }
                    if (!syncedOrders.isEmpty()) {
                        orderDao.insertOrders(syncedOrders);
                    }
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Orders Firebase listener cancelled: " + error.getMessage());
            }
        });

        // 2. Firebase Realtime Database Sync for Order Details
        DatabaseReference detailsRef = FirebaseDatabase.getInstance().getReference("order_details");
        detailsRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                executor.execute(() -> {
                    for (DataSnapshot orderChild : snapshot.getChildren()) {
                        try {
                            int orderId = Integer.parseInt(orderChild.getKey());
                            List<OrderDetail> syncedDetails = new ArrayList<>();
                            int idx = 1;
                            for (DataSnapshot detailChild : orderChild.getChildren()) {
                                OrderDetail detail = detailChild.getValue(OrderDetail.class);
                                if (detail != null) {
                                    detail.setOrderId(orderId);
                                    if (detail.getId() <= 0) {
                                        detail.setId(Math.abs(orderId * 10000 + idx));
                                    }
                                    syncedDetails.add(detail);
                                    idx++;
                                }
                            }
                            if (!syncedDetails.isEmpty()) {
                                orderDetailDao.deleteOrderDetailsByOrderId(orderId);
                                orderDetailDao.insertOrderDetails(syncedDetails);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing order detail snapshot: " + e.getMessage());
                        }
                    }
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "OrderDetails Firebase listener cancelled: " + error.getMessage());
            }
        });

        // 3. Cloud Firestore Realtime Sync fallback
        try {
            FirebaseFirestore.getInstance().collection("orders").addSnapshotListener(new EventListener<QuerySnapshot>() {
                @Override
                public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                    if (error != null || value == null) return;
                    executor.execute(() -> {
                        List<Order> syncedOrders = new ArrayList<>();
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            try {
                                Order order = doc.toObject(Order.class);
                                if (order != null) {
                                    if (order.getId() <= 0 && doc.getId() != null) {
                                        try {
                                            order.setId(Integer.parseInt(doc.getId()));
                                        } catch (Exception ignored) {}
                                    }
                                    syncedOrders.add(order);
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing Firestore document: " + e.getMessage());
                            }
                        }
                        if (!syncedOrders.isEmpty()) {
                            orderDao.insertOrders(syncedOrders);
                        }
                    });
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Firestore listener setup failed: " + e.getMessage());
        }
    }

    public void placeOrder(Order order, List<CartItem> cartItems, List<Double> prices, OnOrderCallback callback) {
        placeOrder(order, cartItems, prices, false, callback);
    }

    public void placeOrder(Order order, List<CartItem> cartItems, List<Double> prices, boolean isBuyNow, OnOrderCallback callback) {
        executor.execute(() -> {
            try {
                // Generate globally unique 31-bit positive integer order ID if not set
                if (order.getId() <= 0) {
                    int uniqueId = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
                    order.setId(uniqueId);
                }

                if (order.getStatus() == null || order.getStatus().trim().isEmpty()) {
                    order.setStatus("Chờ xác nhận");
                }

                String orderIdStr = String.valueOf(order.getId());

                // 1. Atomic Stock Verification
                for (CartItem item : cartItems) {
                    Product p = productDao.getProductByIdDirect(item.getProductId());
                    int availableStock = p != null ? p.getStock() : 0;
                    if (availableStock < item.getQuantity()) {
                        String pName = p != null ? p.getName() : "Sản phẩm";
                        String errorMsg = "Sản phẩm \"" + pName + "\" không đủ số lượng tồn kho (Còn: " + availableStock + " đôi)!";
                        if (callback != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onError(errorMsg));
                        }
                        return;
                    }
                }

                // 2. Build Order Details - 1 item per cart item with unique ID
                List<OrderDetail> detailList = new ArrayList<>();
                for (int i = 0; i < cartItems.size(); i++) {
                    CartItem item = cartItems.get(i);
                    double price = (prices != null && i < prices.size()) ? prices.get(i) : 0.0;

                    Product p = productDao.getProductByIdDirect(item.getProductId());
                    String pName = p != null ? p.getName() : "Sản phẩm";
                    String pImg = p != null ? p.getImage() : "";

                    int detailId = Math.abs(order.getId() * 10000 + (i + 1));
                    OrderDetail detail = new OrderDetail(order.getId(), item.getProductId(), pName, pImg, item.getSize(), item.getColor(), item.getQuantity(), price);
                    detail.setId(detailId);

                    // Reduce stock & record history
                    int oldStock = p != null ? p.getStock() : 0;
                    int newStock = Math.max(0, oldStock - item.getQuantity());

                    productDao.reduceStock(item.getProductId(), item.getQuantity());

                    if (p != null) {
                        p.setStock(newStock);
                        syncProductToFirebase(p);

                        if (notificationRepository != null) {
                            notificationRepository.checkAndSendLowStockNotification(p, oldStock, newStock);
                        }

                        String orderCode = "DH" + String.format(Locale.getDefault(), "%04d", order.getId());
                        recordStockHistory(p, oldStock, newStock, "Đặt đơn hàng #" + orderCode, orderCode, order.getReceiverName());
                    }

                    detailList.add(detail);
                }

                // Initial Tracking Item
                String trackingPushId = "tr_" + System.currentTimeMillis();
                com.example.shoestore.model.TrackingItem initialTracking = new com.example.shoestore.model.TrackingItem(
                        trackingPushId,
                        "cho_xac_nhan",
                        "Đặt hàng thành công",
                        order.getOrderDate() > 0 ? order.getOrderDate() : System.currentTimeMillis(),
                        "Đơn hàng đang chờ cửa hàng xác nhận"
                );
                Map<String, com.example.shoestore.model.TrackingItem> initialMap = new HashMap<>();
                initialMap.put(trackingPushId, initialTracking);
                order.setTrackingHistory(initialMap);

                // Save Order and Details to Room
                orderDao.insert(order);
                orderDetailDao.deleteOrderDetailsByOrderId(order.getId());
                orderDetailDao.insertOrderDetails(detailList);

                // Handler and Timeout for Firebase callbacks
                android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
                Runnable timeoutRunnable = () -> {
                    if (callback != null) callback.onError("Kết nối chậm, vui lòng thử lại (15s timeout)");
                };
                handler.postDelayed(timeoutRunnable, 15000);

                // Atomic Multi-Path Write to Firebase Realtime Database
                DatabaseReference rootRef = FirebaseDatabase.getInstance().getReference();
                Map<String, Object> childUpdates = new HashMap<>();
                childUpdates.put("orders/" + orderIdStr, order);
                childUpdates.put("order_details/" + orderIdStr, detailList);

                rootRef.updateChildren(childUpdates).addOnSuccessListener(aVoid -> {
                    handler.removeCallbacks(timeoutRunnable);

                    // Clear cart after successful order placement
                    if (!isBuyNow && order.getUserId() > 0) {
                        cartItemDao.clearCart(order.getUserId());
                        FirebaseDatabase.getInstance().getReference("carts").child(String.valueOf(order.getUserId())).removeValue();
                    }

                    if (notificationRepository != null) {
                        notificationRepository.sendOrderPlacedNotifications(order);
                    }

                    if (callback != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(callback::onSuccess);
                    }
                }).addOnFailureListener(e -> {
                    handler.removeCallbacks(timeoutRunnable);
                    Log.e(TAG, "Error writing order to Firebase: " + e.getMessage());
                    if (callback != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onError("Lỗi lưu đơn hàng: " + e.getMessage()));
                    }
                });

                // Write Order to Cloud Firestore
                try {
                    FirebaseFirestore firestore = FirebaseFirestore.getInstance();
                    com.google.firebase.firestore.WriteBatch batch = firestore.batch();
                    batch.set(firestore.collection("orders").document(orderIdStr), order);
                    Map<String, Object> detailsMap = new HashMap<>();
                    detailsMap.put("items", detailList);
                    batch.set(firestore.collection("order_details").document(orderIdStr), detailsMap);
                    batch.commit().addOnFailureListener(e -> Log.e(TAG, "Lỗi Firestore Batch: " + e.getMessage()));
                } catch (Exception e) {
                    Log.e(TAG, "Error writing order to Firestore: " + e.getMessage(), e);
                }

            } catch (Exception e) {
                Log.e(TAG, "Exception in placeOrder: ", e);
                if (callback != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onError(e.getMessage()));
                }
            }
        });
    }

    public LiveData<List<Order>> getOrdersByUser(int userId) {
        return orderDao.getOrdersByUser(userId);
    }

    public LiveData<Integer> hasUserPurchasedProduct(int userId, int productId) {
        return orderDao.hasUserPurchasedProduct(userId, productId);
    }

    public LiveData<List<OrderWithCount>> getOrdersWithCountByUser(int userId) {
        return orderDao.getOrdersWithCountByUser(userId);
    }

    public LiveData<List<OrderWithCount>> getOrdersWithCountByUserAndStatus(int userId, String status) {
        if ("Trả hàng".equals(status) || "Trả hàng / Hủy".equals(status)) {
            return orderDao.getReturnedOrdersWithCountByUser(userId);
        }
        return orderDao.getOrdersWithCountByUserAndStatus(userId, status);
    }

    public LiveData<List<Order>> getAllOrders() {
        return orderDao.getAllOrders();
    }

    public LiveData<Order> getOrderById(int id) {
        return orderDao.getOrderById(id);
    }

    public LiveData<List<OrderDetail>> getOrderDetails(int orderId) {
        return orderDetailDao.getOrderDetails(orderId);
    }

    public LiveData<List<OrderDetail>> getAllOrderDetails() {
        return orderDetailDao.getAllOrderDetails();
    }

    public void updateOrder(Order order) {
        executor.execute(() -> {
            orderDao.update(order);
            String orderIdStr = String.valueOf(order.getId());
            FirebaseDatabase.getInstance().getReference("orders").child(orderIdStr).setValue(order);
            
            try {
                FirebaseFirestore.getInstance().collection("orders").document(orderIdStr).set(order);
            } catch (Exception e) {
                Log.e(TAG, "Error updating order in Firestore: " + e.getMessage());
            }
        });
    }

    public void updateOrderStatus(Order order) {
        updateOrderStatus(order, null, null);
    }

    public void updateOrderStatus(Order order, String customMessage, String customDescription) {
        executor.execute(() -> {
            orderDao.update(order);
            String orderIdStr = String.valueOf(order.getId());
            String status = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";

            String statusKey = "cho_xac_nhan";
            String defaultMessage = "Đặt hàng thành công";
            String defaultDesc = "Đơn hàng đang chờ cửa hàng xác nhận";

            if ("Đang giao".equalsIgnoreCase(status)) {
                statusKey = "dang_giao";
                defaultMessage = "Đơn hàng đang được giao đến bạn";
                defaultDesc = "Shipper đang trên đường giao hàng";
            } else if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                statusKey = "hoan_thanh";
                defaultMessage = "Giao hàng thành công";
                defaultDesc = "Đơn hàng đã được giao thành công";
            } else if ("Đã hủy".equalsIgnoreCase(status) || "Từ chối".equalsIgnoreCase(status)) {
                statusKey = "da_huy";
                defaultMessage = "Đơn hàng đã bị hủy";
                defaultDesc = order.getCancelReason() != null ? "Lý do: " + order.getCancelReason()
                        : (order.getNote() != null ? order.getNote() : "Khách hàng / Hệ thống đã hủy đơn");
            }

            String message = (customMessage != null && !customMessage.trim().isEmpty()) ? customMessage : defaultMessage;
            String description = (customDescription != null && !customDescription.trim().isEmpty()) ? customDescription
                    : ((order.getNote() != null && !order.getNote().trim().isEmpty()) ? order.getNote() : defaultDesc);

            // Multi-path update in Firebase Realtime Database
            DatabaseReference rootRef = FirebaseDatabase.getInstance().getReference();
            DatabaseReference orderRef = rootRef.child("orders").child(orderIdStr);
            String pushId = orderRef.child("trackingHistory").push().getKey();

            Map<String, Object> childUpdates = new HashMap<>();
            childUpdates.put("orders/" + orderIdStr + "/status", status);
            if (order.getNote() != null) {
                childUpdates.put("orders/" + orderIdStr + "/note", order.getNote());
            }
            if (order.getPaymentStatus() != null) {
                childUpdates.put("orders/" + orderIdStr + "/paymentStatus", order.getPaymentStatus());
            }
            if (order.getCancelReason() != null) {
                childUpdates.put("orders/" + orderIdStr + "/cancelReason", order.getCancelReason());
            }
            if (order.getCancelTime() > 0) {
                childUpdates.put("orders/" + orderIdStr + "/cancelTime", order.getCancelTime());
            }

            com.example.shoestore.model.TrackingItem trackingItem = new com.example.shoestore.model.TrackingItem(
                    pushId, statusKey, message, System.currentTimeMillis(), description);
            childUpdates.put("orders/" + orderIdStr + "/trackingHistory/" + pushId, trackingItem);

            rootRef.updateChildren(childUpdates);

            // Cloud Firestore Updates
            try {
                Map<String, Object> updates = new HashMap<>();
                updates.put("status", status);
                if (order.getNote() != null) {
                    updates.put("note", order.getNote());
                }
                FirebaseFirestore.getInstance()
                        .collection("orders")
                        .document(orderIdStr)
                        .update(updates);
            } catch (Exception e) {
                Log.e(TAG, "Error updating status in Firestore: " + e.getMessage());
            }

            // Realtime Notification dispatch for status update
            if (notificationRepository != null) {
                notificationRepository.sendOrderStatusNotification(order);
            }
        });
    }

    public void cancelOrder(Order order, Runnable onComplete) {
        executor.execute(() -> {
            try {
                order.setStatus("Đã hủy");
                updateOrderStatus(order);

                // Restore stock on order cancellation
                List<OrderDetail> details = orderDetailDao.getOrderDetailsList(order.getId());
                if (details != null) {
                    for (OrderDetail detail : details) {
                        Product p = productDao.getProductByIdDirect(detail.getProductId());
                        int oldStock = p != null ? p.getStock() : 0;
                        int newStock = oldStock + detail.getQuantity();

                        productDao.increaseStock(detail.getProductId(), detail.getQuantity());

                        if (p != null) {
                            p.setStock(newStock);
                            syncProductToFirebase(p);

                            String orderCode = "DH" + String.format(Locale.getDefault(), "%04d", order.getId());
                            recordStockHistory(p, oldStock, newStock, "Hủy đơn hàng #" + orderCode, orderCode, "Hệ thống");
                        }
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi cancelOrder: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void requestReturnOrder(Order order, String note, Runnable onComplete) {
        executor.execute(() -> {
            try {
                String noteStr = note != null ? note : "Yêu cầu trả hàng";
                order.setStatus("Yêu cầu trả hàng");
                order.setNote(noteStr);
                updateOrderStatus(order);
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi requestReturnOrder: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void acceptReturnOrder(Order order, Runnable onComplete) {
        executor.execute(() -> {
            try {
                order.setStatus("Đã chấp nhận");
                updateOrderStatus(order);
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi acceptReturnOrder: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void rejectReturnOrder(Order order, String reason, Runnable onComplete) {
        executor.execute(() -> {
            try {
                order.setStatus("Đã từ chối");
                String noteStr = (order.getNote() != null ? order.getNote() + "\n" : "") + "Từ chối: " + (reason != null ? reason.trim() : "");
                order.setNote(noteStr);
                updateOrderStatus(order);
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi rejectReturnOrder: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void confirmReceivedReturnGoods(Order order, Runnable onComplete) {
        executor.execute(() -> {
            try {
                order.setStatus("Đã nhận hàng trả");
                updateOrderStatus(order);

                List<OrderDetail> details = orderDetailDao.getOrderDetailsList(order.getId());
                if (details != null) {
                    for (OrderDetail detail : details) {
                        Product p = productDao.getProductByIdDirect(detail.getProductId());
                        int oldStock = p != null ? p.getStock() : 0;
                        int newStock = oldStock + detail.getQuantity();

                        productDao.increaseStock(detail.getProductId(), detail.getQuantity());

                        if (p != null) {
                            p.setStock(newStock);
                            syncProductToFirebase(p);

                            String orderCode = "DH" + String.format(Locale.getDefault(), "%04d", order.getId());
                            recordStockHistory(p, oldStock, newStock, "Nhận hàng trả đơn #" + orderCode, orderCode, "Hệ thống");
                        }
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi confirmReceivedReturnGoods: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    private void syncProductToFirebase(Product product) {
        if (product == null) return;
        try {
            FirebaseDatabase.getInstance()
                    .getReference("products")
                    .child(String.valueOf(product.getId()))
                    .setValue(product);

            FirebaseFirestore.getInstance()
                    .collection("products")
                    .document(String.valueOf(product.getId()))
                    .set(product);
        } catch (Exception e) {
            Log.e(TAG, "Lỗi đồng bộ sản phẩm sang Firebase: " + e.getMessage());
        }
    }

    private void recordStockHistory(Product product, int oldStock, int newStock, String reason, String orderCode, String performedBy) {
        if (product == null) return;
        try {
            int change = newStock - oldStock;
            com.example.shoestore.model.StockHistory history = new com.example.shoestore.model.StockHistory(
                    "stock_hist_" + product.getId() + "_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000),
                    product.getId(),
                    product.getName(),
                    oldStock,
                    newStock,
                    change,
                    reason,
                    orderCode,
                    performedBy != null ? performedBy : "Hệ thống",
                    System.currentTimeMillis()
            );

            AppDatabase.getDatabase(context).stockHistoryDao().insert(history);

            FirebaseDatabase.getInstance()
                    .getReference("stock_history")
                    .child(history.getId())
                    .setValue(history);

            FirebaseFirestore.getInstance()
                    .collection("stock_history")
                    .document(history.getId())
                    .set(history);
        } catch (Exception e) {
            Log.e(TAG, "Lỗi ghi lịch sử tồn kho: " + e.getMessage());
        }
    }

    public void confirmRefund(Order order, Runnable onComplete) {
        executor.execute(() -> {
            try {
                order.setStatus("Đã hoàn tiền");
                updateOrderStatus(order);
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi confirmRefund: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void listenOrdersFromFirebase(ValueEventListener listener) {
        FirebaseDatabase.getInstance()
                .getReference("orders")
                .addValueEventListener(listener);
    }

    public LiveData<Integer> getTotalOrdersCount() {
        return orderDao.getTotalOrders();
    }

    public LiveData<Double> getTotalRevenue() {
        return orderDao.getTotalRevenue();
    }

    public LiveData<List<RevenueByDate>> getDailyRevenue() {
        return orderDao.getDailyRevenue();
    }

    public LiveData<List<RevenueByDate>> getMonthlyRevenue() {
        return orderDao.getMonthlyRevenue();
    }

    public LiveData<List<RevenueByDate>> getYearlyRevenue() {
        return orderDao.getYearlyRevenue();
    }

    public interface OnOrderCallback {
        void onSuccess();
        default void onError(String message) {}
    }
}
