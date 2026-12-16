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
import com.example.shoestore.model.ProductVariant;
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
                // 0. Verify if customer account is locked on Firebase
                if (order.getUserId() > 0) {
                    final Object lockObj = new Object();
                    final boolean[] isLockedRef = {false};
                    final String[] lockReasonRef = {""};

                    FirebaseDatabase.getInstance().getReference("users")
                            .child(String.valueOf(order.getUserId()))
                            .addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot snapshot) {
                                    try {
                                        if (snapshot.exists()) {
                                            Object lockedObj = snapshot.hasChild("locked") ? snapshot.child("locked").getValue() : (snapshot.hasChild("isLocked") ? snapshot.child("isLocked").getValue() : null);
                                            boolean locked = false;
                                            if (lockedObj instanceof Boolean) locked = (Boolean) lockedObj;
                                            else if (lockedObj instanceof Number) locked = ((Number) lockedObj).intValue() != 0;
                                            else if (lockedObj != null) locked = "true".equalsIgnoreCase(String.valueOf(lockedObj)) || "1".equals(String.valueOf(lockedObj));

                                            Object stObj = snapshot.hasChild("status") ? snapshot.child("status").getValue() : null;
                                            String st = stObj != null ? String.valueOf(stObj) : null;

                                            if (locked || "locked".equalsIgnoreCase(st)) {
                                                isLockedRef[0] = true;
                                                Object rObj = snapshot.hasChild("lockReason") ? snapshot.child("lockReason").getValue() : null;
                                                lockReasonRef[0] = rObj != null ? String.valueOf(rObj) : "";
                                            }
                                        }
                                    } catch (Exception e) {
                                        Log.e(TAG, "Error checking user lock status in placeOrder: " + e.getMessage());
                                    } finally {
                                        synchronized (lockObj) {
                                            lockObj.notifyAll();
                                        }
                                    }
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    synchronized (lockObj) {
                                        lockObj.notifyAll();
                                    }
                                }
                            });

                    synchronized (lockObj) {
                        try {
                            lockObj.wait(3000);
                        } catch (InterruptedException ignored) {}
                    }

                    if (isLockedRef[0]) {
                        String r = lockReasonRef[0];
                        String errStr = "Tài khoản của bạn đã bị khóa, không thể đặt hàng. Lý do: " + (r != null && !r.trim().isEmpty() ? r : "Chưa cập nhật");
                        if (callback != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onError(errStr));
                        }
                        return;
                    }
                }

                // Generate globally unique 31-bit positive integer order ID if not set
                if (order.getId() <= 0) {
                    int uniqueId = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
                    order.setId(uniqueId);
                }

                if (order.getStatus() == null || order.getStatus().trim().isEmpty()) {
                    order.setStatus("Chờ xác nhận");
                }

                String orderIdStr = String.valueOf(order.getId());

                // 1. Atomic Stock Verification & Transaction on Variant Stock
                for (CartItem item : cartItems) {
                    Product p = productDao.getProductByIdDirect(item.getProductId());
                    String vKey = Product.buildVariantKey(item.getSize(), item.getColor());
                    int availableStock = p != null ? p.getStockForVariantKey(vKey) : 0;
                    if (availableStock < item.getQuantity()) {
                        String pName = p != null ? p.getName() : "Sản phẩm";
                        String errorMsg = "Sản phẩm \"" + pName + "\" (Size " + item.getSize() + " - " + item.getColor() + ") không đủ số lượng tồn kho (Còn: " + availableStock + " đôi)!";
                        if (callback != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onError(errorMsg));
                        }
                        return;
                    }
                }

                final boolean[] transactionFailed = {false};
                final String[] failureMsg = {""};

                for (CartItem item : cartItems) {
                    if (transactionFailed[0]) break;

                    Product p = productDao.getProductByIdDirect(item.getProductId());
                    String vKey = Product.buildVariantKey(item.getSize(), item.getColor());
                    DatabaseReference variantStockRef = FirebaseDatabase.getInstance()
                            .getReference("products")
                            .child(String.valueOf(item.getProductId()))
                            .child("variants")
                            .child(vKey)
                            .child("stock");

                    final Object lock = new Object();
                    final boolean[] committedSuccess = {false};

                    variantStockRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
                        @NonNull
                        @Override
                        public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                            Integer currentStock = currentData.getValue(Integer.class);
                            if (currentStock == null) {
                                currentStock = p != null ? p.getStockForVariantKey(vKey) : 0;
                            }
                            if (currentStock < item.getQuantity()) {
                                return com.google.firebase.database.Transaction.abort();
                            }
                            currentData.setValue(currentStock - item.getQuantity());
                            return com.google.firebase.database.Transaction.success(currentData);
                        }

                        @Override
                        public void onComplete(@Nullable DatabaseError error, boolean committed, @Nullable DataSnapshot currentSnapshot) {
                            synchronized (lock) {
                                committedSuccess[0] = committed && error == null;
                                lock.notifyAll();
                            }
                        }
                    });

                    synchronized (lock) {
                        try {
                            lock.wait(4000);
                        } catch (InterruptedException ignored) {}
                    }

                    if (!committedSuccess[0]) {
                        transactionFailed[0] = true;
                        String pName = p != null ? p.getName() : "Sản phẩm";
                        failureMsg[0] = "Sản phẩm \"" + pName + "\" (Size " + item.getSize() + " - " + item.getColor() + ") không đủ hàng hoặc lỗi giao dịch kho!";
                        break;
                    }
                }

                if (transactionFailed[0]) {
                    if (callback != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.onError(failureMsg[0]));
                    }
                    return;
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

                    // Reduce local stock & record history
                    if (p != null) {
                        int oldStock = p.getStock();
                        String vKey = Product.buildVariantKey(item.getSize(), item.getColor());
                        int oldVStock = p.getStockForVariantKey(vKey);
                        int newVStock = Math.max(0, oldVStock - item.getQuantity());
                        p.setStockForVariantKey(vKey, newVStock);

                        productDao.reduceStock(item.getProductId(), item.getQuantity());
                        productDao.update(p);
                        syncProductToFirebase(p);

                        int newTotalStock = p.getStock();

                        if (notificationRepository != null) {
                            notificationRepository.checkAndSendLowStockNotification(p, oldStock, newTotalStock);
                        }

                        String orderCode = "DH" + String.format(Locale.getDefault(), "%04d", order.getId());
                        recordStockHistory(p, oldStock, newTotalStock, "Đặt đơn hàng #" + orderCode + " (Size " + item.getSize() + " - " + item.getColor() + ")", orderCode, order.getReceiverName());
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

    private boolean isReturnApprovedStatus(String status) {
        if (status == null) return false;
        String s = status.trim();
        return "Đã chấp nhận".equalsIgnoreCase(s)
                || "Chấp nhận trả hàng".equalsIgnoreCase(s)
                || "Chấp nhận".equalsIgnoreCase(s)
                || "Đã nhận hàng trả".equalsIgnoreCase(s)
                || "Đã nhận hàng".equalsIgnoreCase(s)
                || "Đã hoàn tiền".equalsIgnoreCase(s);
    }

    private String getCurrentUserRole() {
        com.example.shoestore.utils.SharedPrefManager pref = com.example.shoestore.utils.SharedPrefManager.getInstance(context);
        String role = pref != null ? pref.getUserRole() : null;
        return role != null ? role.trim().toUpperCase() : "CUSTOMER";
    }

    private String getCurrentUserIdStr() {
        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
            if (uid != null && !uid.trim().isEmpty()) return uid;
        }
        com.example.shoestore.utils.SharedPrefManager pref = com.example.shoestore.utils.SharedPrefManager.getInstance(context);
        int userId = pref != null ? pref.getUserId() : -1;
        return userId > 0 ? String.valueOf(userId) : "system";
    }

    private boolean isAdminRole(String role) {
        if (role == null) return false;
        return "ADMIN".equalsIgnoreCase(role.trim());
    }

    private boolean isStaffRole(String role) {
        if (role == null) return false;
        String r = role.trim().toUpperCase();
        return "STAFF".equals(r) || "EMPLOYEE".equals(r) || "NHANVIEN".equals(r);
    }

    private void showPermissionDeniedToast() {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                android.widget.Toast.makeText(context, "Bạn không có quyền thực hiện thao tác này", android.widget.Toast.LENGTH_SHORT).show());
    }

    public void updateOrderStatus(Order order) {
        updateOrderStatus(order, null, null);
    }

    public void updateOrderStatus(Order order, String customMessage, String customDescription) {
        executor.execute(() -> {
            Order oldOrder = orderDao.getOrderByIdDirect(order.getId());
            if (oldOrder != null && Order.isLockedStatus(oldOrder.getStatus()) && !oldOrder.getStatus().equalsIgnoreCase(order.getStatus())) {
                Log.w(TAG, "Từ chối cập nhật trạng thái do đơn #" + order.getId() + " đã ở trạng thái khóa: " + oldOrder.getStatus());
                return;
            }

            String status = order.getStatus() != null ? order.getStatus() : "Chờ xác nhận";

            String userRole = getCurrentUserRole();
            if (isAdminRole(userRole) && ("Đang giao".equalsIgnoreCase(status) || "Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status))) {
                Log.w(TAG, "Từ chối Admin cập nhật đơn hàng thường: role=" + userRole + ", status=" + status);
                showPermissionDeniedToast();
                return;
            }

            if ("Đã hoàn thành".equalsIgnoreCase(status) || "Hoàn thành".equalsIgnoreCase(status)) {
                if (!"Bill bị từ chối".equalsIgnoreCase(order.getPaymentStatus())) {
                    order.setPaymentStatus("Đã thanh toán");
                }
            }

            if (isReturnApprovedStatus(status) && !order.isStockRestored()) {
                restoreStockForReturnOrder(order);
            }

            orderDao.update(order);
            String orderIdStr = String.valueOf(order.getId());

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
            childUpdates.put("orders/" + orderIdStr + "/stockRestored", order.isStockRestored());
            if (order.getNote() != null) {
                childUpdates.put("orders/" + orderIdStr + "/note", order.getNote());
            }
            if (order.getPaymentStatus() != null) {
                childUpdates.put("orders/" + orderIdStr + "/paymentStatus", order.getPaymentStatus());
            }
            if (order.getBillImageUrl() != null) {
                childUpdates.put("orders/" + orderIdStr + "/billImageUrl", order.getBillImageUrl());
            }
            if (order.getBillUploadedAt() > 0) {
                childUpdates.put("orders/" + orderIdStr + "/billUploadedAt", order.getBillUploadedAt());
            }
            if (order.getConfirmedBy() != null) {
                childUpdates.put("orders/" + orderIdStr + "/confirmedBy", order.getConfirmedBy());
            }
            if (order.getPaymentConfirmedAt() > 0) {
                childUpdates.put("orders/" + orderIdStr + "/paymentConfirmedAt", order.getPaymentConfirmedAt());
            }
            if (order.getRejectReason() != null) {
                childUpdates.put("orders/" + orderIdStr + "/rejectReason", order.getRejectReason());
            }
            if (order.getCancelReason() != null) {
                childUpdates.put("orders/" + orderIdStr + "/cancelReason", order.getCancelReason());
            }
            if (order.getCancelTime() > 0) {
                childUpdates.put("orders/" + orderIdStr + "/cancelTime", order.getCancelTime());
            }

            long now = System.currentTimeMillis();
            String uidStr = getCurrentUserIdStr();
            com.example.shoestore.model.TrackingItem trackingItem = new com.example.shoestore.model.TrackingItem(
                    pushId, statusKey, message, now, description, uidStr, now);
            childUpdates.put("orders/" + orderIdStr + "/trackingHistory/" + pushId, trackingItem);
            childUpdates.put("orders/" + orderIdStr + "/returnHistory/" + pushId, trackingItem);

            rootRef.updateChildren(childUpdates);

            // Cloud Firestore Updates
            try {
                Map<String, Object> updates = new HashMap<>();
                updates.put("status", status);
                updates.put("stockRestored", order.isStockRestored());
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

    public interface OnPaymentActionResultListener {
        void onSuccess();
        void onError(String message);
    }

    public void confirmPaymentWithTransaction(Order order, String staffId, OnPaymentActionResultListener listener) {
        if (order == null || order.getId() <= 0) {
            if (listener != null) listener.onError("Đơn hàng không hợp lệ");
            return;
        }

        String role = getCurrentUserRole();
        if (!isStaffRole(role)) {
            Log.w(TAG, "Từ chối confirmPaymentWithTransaction do người dùng (role=" + role + ") không có quyền Nhân viên.");
            showPermissionDeniedToast();
            if (listener != null) listener.onError("Bạn không có quyền thực hiện thao tác này");
            return;
        }

        String orderIdStr = String.valueOf(order.getId());
        DatabaseReference paymentStatusRef = FirebaseDatabase.getInstance()
                .getReference("orders")
                .child(orderIdStr)
                .child("paymentStatus");

        paymentStatusRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
            @NonNull
            @Override
            public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                String currentPayStatus = currentData.getValue(String.class);
                if ("Đã thanh toán".equalsIgnoreCase(currentPayStatus) || "da_thanh_toan".equalsIgnoreCase(currentPayStatus)) {
                    return com.google.firebase.database.Transaction.abort();
                }
                currentData.setValue("Đã thanh toán");
                return com.google.firebase.database.Transaction.success(currentData);
            }

            @Override
            public void onComplete(@Nullable DatabaseError error, boolean committed, @Nullable DataSnapshot currentSnapshot) {
                if (error != null || !committed) {
                    if (listener != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                                listener.onError("Đơn hàng này đã được nhân viên khác xử lý trước đó!"));
                    }
                    return;
                }

                order.setPaymentStatus("Đã thanh toán");
                order.setConfirmedBy(staffId != null ? staffId : "STAFF");
                order.setPaymentConfirmedAt(System.currentTimeMillis());

                if ("Chờ xác nhận".equalsIgnoreCase(order.getStatus()) || "Đang xử lý".equalsIgnoreCase(order.getStatus())) {
                    order.setStatus("Đang giao");
                }

                updateOrderStatus(order, "Xác nhận thanh toán", "Đã xác nhận tiền chuyển khoản thành công");

                if (notificationRepository != null) {
                    notificationRepository.sendPaymentConfirmedNotification(order);
                }

                if (listener != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(listener::onSuccess);
                }
            }
        });
    }

    public void rejectBillWithTransaction(Order order, String reason, String staffId, OnPaymentActionResultListener listener) {
        if (order == null || order.getId() <= 0) {
            if (listener != null) listener.onError("Đơn hàng không hợp lệ");
            return;
        }

        String role = getCurrentUserRole();
        if (!isStaffRole(role)) {
            Log.w(TAG, "Từ chối rejectBillWithTransaction do người dùng (role=" + role + ") không có quyền Nhân viên.");
            showPermissionDeniedToast();
            if (listener != null) listener.onError("Bạn không có quyền thực hiện thao tác này");
            return;
        }

        String orderIdStr = String.valueOf(order.getId());
        DatabaseReference paymentStatusRef = FirebaseDatabase.getInstance()
                .getReference("orders")
                .child(orderIdStr)
                .child("paymentStatus");

        paymentStatusRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
            @NonNull
            @Override
            public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                String currentPayStatus = currentData.getValue(String.class);
                if ("Đã thanh toán".equalsIgnoreCase(currentPayStatus) || "da_thanh_toan".equalsIgnoreCase(currentPayStatus)) {
                    return com.google.firebase.database.Transaction.abort();
                }
                currentData.setValue("Bill bị từ chối");
                return com.google.firebase.database.Transaction.success(currentData);
            }

            @Override
            public void onComplete(@Nullable DatabaseError error, boolean committed, @Nullable DataSnapshot currentSnapshot) {
                if (error != null || !committed) {
                    if (listener != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                                listener.onError("Đơn hàng này đã được nhân viên khác xử lý trước đó!"));
                    }
                    return;
                }

                order.setPaymentStatus("Bill bị từ chối");
                order.setRejectReason(reason);
                order.setCancelReason("Từ chối bill: " + reason);

                updateOrderStatus(order, "Từ chối bill", "Bill thanh toán bị từ chối. Lý do: " + reason);

                if (notificationRepository != null) {
                    notificationRepository.sendBillRejectedNotification(order, reason);
                }

                if (listener != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(listener::onSuccess);
                }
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
                        if (p != null) {
                            int oldStock = p.getStock();
                            String vKey = Product.buildVariantKey(detail.getSize(), detail.getColor());
                            int oldVStock = p.getStockForVariantKey(vKey);
                            int newVStock = oldVStock + detail.getQuantity();
                            p.setStockForVariantKey(vKey, newVStock);

                            productDao.increaseStock(detail.getProductId(), detail.getQuantity());
                            productDao.update(p);
                            syncProductToFirebase(p);

                            int newTotalStock = p.getStock();
                            String orderCode = "DH" + String.format(Locale.getDefault(), "%04d", order.getId());
                            recordStockHistory(p, oldStock, newTotalStock, "Hủy đơn hàng #" + orderCode + " (Size " + detail.getSize() + " - " + detail.getColor() + ")", orderCode, "Hệ thống");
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

    public void restoreStockForReturnOrder(Order order) {
        final String LOG_TAG = "RETURN_STOCK_DEBUG";
        if (order == null) {
            Log.d(LOG_TAG, "Order null, bỏ qua hoàn kho.");
            return;
        }

        Log.d(LOG_TAG, "=> [BẮT ĐẦU HOÀN KHO] Đơn ID=" + order.getId() + ", Status=" + order.getStatus() + ", stockRestored=" + order.isStockRestored());

        if (order.isStockRestored()) {
            Log.d(LOG_TAG, "Đơn ID=" + order.getId() + " đã có cờ stockRestored=true, bỏ qua không cộng trùng.");
            return;
        }

        List<OrderDetail> details = orderDetailDao.getOrderDetailsList(order.getId());
        if (details == null || details.isEmpty()) {
            Log.w(LOG_TAG, "Đơn ID=" + order.getId() + " không có chi tiết sản phẩm.");
            return;
        }

        boolean anyStockRestored = false;

        for (OrderDetail detail : details) {
            String size = detail.getSize();
            String color = detail.getColor();

            Log.d(LOG_TAG, "Kiểm tra dòng sản phẩm ID=" + detail.getId() + ", ProductID=" + detail.getProductId() + ", Size=" + size + ", Color=" + color + ", Quantity=" + detail.getQuantity());

            if (size == null || size.trim().isEmpty() || color == null || color.trim().isEmpty()) {
                Log.w(LOG_TAG, "--> Bỏ qua dòng hàng ID=" + detail.getId() + " do thiếu Size hoặc Màu.");
                continue;
            }

            Product p = productDao.getProductByIdDirect(detail.getProductId());
            if (p == null) {
                Log.w(LOG_TAG, "--> Bỏ qua dòng hàng ID=" + detail.getId() + " do sản phẩm ID=" + detail.getProductId() + " không tồn tại.");
                continue;
            }

            String variantKey = Product.buildVariantKey(size, color);
            Map<String, ProductVariant> variants = p.getVariants();

            if (variants == null || !variants.containsKey(variantKey)) {
                Log.w(LOG_TAG, "--> Bỏ qua dòng hàng ID=" + detail.getId() + " do biến thể '" + variantKey + "' không tồn tại ở sản phẩm '" + p.getName() + "'");
                continue;
            }

            final int restoreQty = detail.getQuantity();
            if (restoreQty <= 0) {
                Log.w(LOG_TAG, "--> Bỏ qua dòng hàng ID=" + detail.getId() + " do số lượng <= 0.");
                continue;
            }

            int oldStock = p.getStock();
            int oldVStock = p.getStockForVariantKey(variantKey);
            int newVStock = oldVStock + restoreQty;

            Log.d(LOG_TAG, "--> Thực hiện cộng kho cho biến thể '" + variantKey + "' của sản phẩm '" + p.getName() + "': Tồn cũ=" + oldVStock + " + " + restoreQty + " => Tồn mới=" + newVStock);

            p.setStockForVariantKey(variantKey, newVStock);
            productDao.increaseStock(detail.getProductId(), restoreQty);
            productDao.update(p);

            DatabaseReference variantStockRef = FirebaseDatabase.getInstance()
                    .getReference("products")
                    .child(String.valueOf(p.getId()))
                    .child("variants")
                    .child(variantKey)
                    .child("stock");

            final int finalOldVStock = oldVStock;
            variantStockRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
                @NonNull
                @Override
                public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                    Integer currentStock = currentData.getValue(Integer.class);
                    if (currentStock == null) {
                        currentStock = finalOldVStock;
                    }
                    int updatedVal = currentStock + restoreQty;
                    currentData.setValue(updatedVal);
                    Log.d(LOG_TAG, "    [runTransaction doTransaction] Node=" + variantKey + "/stock: " + currentStock + " -> " + updatedVal);
                    return com.google.firebase.database.Transaction.success(currentData);
                }

                @Override
                public void onComplete(@Nullable DatabaseError error, boolean committed, @Nullable DataSnapshot currentSnapshot) {
                    if (error != null) {
                        Log.e(LOG_TAG, "    [runTransaction LỖI] Node=" + variantKey + "/stock: " + error.getMessage(), error.toException());
                    } else if (committed) {
                        Log.d(LOG_TAG, "    [runTransaction THÀNH CÔNG] Node=" + variantKey + "/stock! Snapshot: " + (currentSnapshot != null ? currentSnapshot.getValue() : "null"));
                    } else {
                        Log.w(LOG_TAG, "    [runTransaction BỊ HỦY] Node=" + variantKey + "/stock không commit được.");
                    }
                }
            });

            syncProductToFirebase(p);

            int newTotalStock = p.getStock();
            String orderCode = "DH" + String.format(Locale.getDefault(), "%04d", order.getId());
            recordStockHistory(p, oldStock, newTotalStock, "Hoàn tất trả hàng đơn #" + orderCode + " (Size " + size + " - " + color + ")", orderCode, "Hệ thống");

            anyStockRestored = true;
        }

        if (anyStockRestored) {
            order.setStockRestored(true);
            Log.d(LOG_TAG, "=> [HOÀN TẤT HOÀN KHO] Đã cộng kho thành công cho đơn ID=" + order.getId() + ". Đặt cờ stockRestored = true.");
        } else {
            Log.w(LOG_TAG, "=> Không có dòng hàng nào được cộng kho cho đơn ID=" + order.getId());
        }
    }

    public void acceptReturnOrder(Order order, Runnable onComplete) {
        String role = getCurrentUserRole();
        if (isAdminRole(role) || !isStaffRole(role)) {
            Log.w(TAG, "Từ chối acceptReturnOrder do người dùng (role=" + role + ") không phải là Nhân viên.");
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                    android.widget.Toast.makeText(context, "Chỉ nhân viên được duyệt yêu cầu trả hàng", android.widget.Toast.LENGTH_SHORT).show());
            return;
        }
        executor.execute(() -> {
            try {
                Log.d("RETURN_STOCK_DEBUG", "acceptReturnOrder: Chuyển đơn ID=" + order.getId() + " sang 'Đã chấp nhận'");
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
        String role = getCurrentUserRole();
        if (isAdminRole(role) || !isStaffRole(role)) {
            Log.w(TAG, "Từ chối rejectReturnOrder do người dùng (role=" + role + ") không phải là Nhân viên.");
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                    android.widget.Toast.makeText(context, "Chỉ nhân viên được duyệt yêu cầu trả hàng", android.widget.Toast.LENGTH_SHORT).show());
            return;
        }
        executor.execute(() -> {
            try {
                Log.d("RETURN_STOCK_DEBUG", "rejectReturnOrder: Từ chối đơn ID=" + order.getId());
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
        String role = getCurrentUserRole();
        if (!isStaffRole(role)) {
            Log.w(TAG, "Từ chối confirmReceivedReturnGoods do người dùng (role=" + role + ") không có quyền Nhân viên.");
            showPermissionDeniedToast();
            return;
        }
        executor.execute(() -> {
            try {
                Log.d("RETURN_STOCK_DEBUG", "confirmReceivedReturnGoods: Chuyển đơn ID=" + order.getId() + " sang 'Đã nhận hàng trả' và HOÀN KHO");
                order.setStatus("Đã nhận hàng trả");
                restoreStockForReturnOrder(order);
                updateOrderStatus(order);
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi confirmReceivedReturnGoods: ", e);
            } finally {
                if (onComplete != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void confirmRefund(Order order, Runnable onComplete) {
        String role = getCurrentUserRole();
        if (!isStaffRole(role)) {
            Log.w(TAG, "Từ chối confirmRefund do người dùng (role=" + role + ") không phải là Nhân viên.");
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                    android.widget.Toast.makeText(context, "Chỉ nhân viên được xác nhận hoàn tiền", android.widget.Toast.LENGTH_SHORT).show());
            return;
        }
        executor.execute(() -> {
            try {
                Log.d("RETURN_STOCK_DEBUG", "confirmRefund (TRẠNG THÁI CUỐI): Chuyển đơn ID=" + order.getId() + " sang 'Đã hoàn tiền' và HOÀN KHO");
                order.setStatus("Đã hoàn tiền");
                restoreStockForReturnOrder(order);
                updateOrderStatus(order);
            } catch (Exception e) {
                Log.e(TAG, "Lỗi khi confirmRefund: ", e);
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
