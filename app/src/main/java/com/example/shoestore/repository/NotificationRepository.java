package com.example.shoestore.repository;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.shoestore.dao.NotificationDao;
import com.example.shoestore.database.AppDatabase;
import com.example.shoestore.model.NotificationItem;
import com.example.shoestore.model.Order;
import com.example.shoestore.utils.NotificationHelper;
import com.example.shoestore.utils.SharedPrefManager;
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

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;

public class NotificationRepository {
    private static final String TAG = "NotificationRepository";
    private final NotificationDao notificationDao;
    private final com.example.shoestore.dao.DeletedNotificationDao deletedNotificationDao;
    private final ExecutorService executor;
    private final Context context;
    private static final Set<String> shownNotificationIds = new HashSet<>();
    private static final Set<String> deletedNotificationIds = new HashSet<>();
    private static final Set<String> readNotificationIds = new HashSet<>();

    public NotificationRepository(Application application) {
        this.context = application.getApplicationContext();
        AppDatabase db = AppDatabase.getDatabase(application);
        this.notificationDao = db.notificationDao();
        this.deletedNotificationDao = db.deletedNotificationDao();
        this.executor = AppDatabase.databaseWriteExecutor;

        executor.execute(() -> {
            try {
                List<String> persistedDeletedIds = deletedNotificationDao.getAllDeletedIdsSync();
                if (persistedDeletedIds != null) {
                    deletedNotificationIds.addAll(persistedDeletedIds);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading deleted IDs: " + e.getMessage());
            }
        });

        initFirebaseSync();
    }

    private void initFirebaseSync() {
        // 1. Firebase Realtime Database Sync for Notifications
        DatabaseReference notifRef = FirebaseDatabase.getInstance().getReference("notifications");
        notifRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                executor.execute(() -> {
                    List<NotificationItem> syncedList = new ArrayList<>();
                    int loggedId = SharedPrefManager.getInstance(context).getUserId();
                    String currentUserId = String.valueOf(loggedId);
                    String currentRole = SharedPrefManager.getInstance(context).getUserRole();
                    if (currentRole == null) currentRole = "CUSTOMER";

                    // Pre-fetch ALL existing local read states to permanently prevent read -> unread reversion
                    List<NotificationItem> allLocalList = notificationDao.getAllNotificationsSync();
                    Set<String> localReadSet = new HashSet<>(readNotificationIds);
                    if (allLocalList != null) {
                        for (NotificationItem localItem : allLocalList) {
                            if (localItem.isRead() || localItem.isReadForUser(currentUserId)) {
                                localReadSet.add(localItem.getId());
                                readNotificationIds.add(localItem.getId());
                            }
                        }
                    }

                    for (DataSnapshot child : snapshot.getChildren()) {
                        try {
                            NotificationItem item = parseNotificationFromSnap(child);
                            if (item != null) {
                                if (item.getId() == null || item.getId().isEmpty()) {
                                    item.setId(child.getKey() != null ? child.getKey() : String.valueOf(System.currentTimeMillis()));
                                }

                                // Skip dummy / empty / invalid notifications without real content
                                if (item.getTitle().isEmpty() || item.getContent().isEmpty() || "Thông báo mới".equalsIgnoreCase(item.getTitle())) {
                                    continue;
                                }

                                if (deletedNotificationIds.contains(item.getId()) || item.isDeletedForUser(currentUserId)) {
                                    continue;
                                }

                                // Update read status per user & preserve local read status permanently
                                if (item.isRead() || item.isReadForUser(currentUserId) || localReadSet.contains(item.getId()) || readNotificationIds.contains(item.getId())) {
                                    item.setRead(true);
                                    readNotificationIds.add(item.getId());
                                }

                                syncedList.add(item);

                                // Check if notification is for current user/role and unread -> trigger Android System Notification!
                                boolean isForMe = matchesUserOrRole(item, currentUserId, currentRole);
                                if (isForMe && !item.isRead() && !shownNotificationIds.contains(item.getId())) {
                                    shownNotificationIds.add(item.getId());
                                    NotificationHelper.showNotification(context, item.getTitle(), item.getContent(), item.getOrderId());
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing notification snapshot: " + e.getMessage());
                        }
                    }

                    if (!syncedList.isEmpty()) {
                        notificationDao.insertNotifications(syncedList);
                    }
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Notification Realtime Database sync cancelled: " + error.getMessage());
            }
        });

        // 2. Cloud Firestore Realtime Sync
        try {
            FirebaseFirestore.getInstance().collection("notifications").addSnapshotListener(new EventListener<QuerySnapshot>() {
                @Override
                public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                    if (error != null || value == null) return;
                    executor.execute(() -> {
                        List<NotificationItem> syncedList = new ArrayList<>();
                        int loggedId = SharedPrefManager.getInstance(context).getUserId();
                        String currentUserId = String.valueOf(loggedId);

                        for (DocumentSnapshot doc : value.getDocuments()) {
                            try {
                                NotificationItem item = doc.toObject(NotificationItem.class);
                                if (item != null) {
                                    if (item.getId() == null || item.getId().isEmpty()) {
                                        item.setId(doc.getId());
                                    }
                                    if (item.getTitle().isEmpty() || item.getContent().isEmpty() || "Thông báo mới".equalsIgnoreCase(item.getTitle())) {
                                        continue;
                                    }
                                    if (deletedNotificationIds.contains(item.getId()) || item.isDeletedForUser(currentUserId)) {
                                        continue;
                                    }
                                    if (item.isRead() || item.isReadForUser(currentUserId) || readNotificationIds.contains(item.getId())) {
                                        item.setRead(true);
                                        readNotificationIds.add(item.getId());
                                    }
                                    syncedList.add(item);
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing Firestore notification: " + e.getMessage());
                            }
                        }
                        if (!syncedList.isEmpty()) {
                            notificationDao.insertNotifications(syncedList);
                        }
                    });
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Firestore notification listener error: " + e.getMessage());
        }
    }

    private boolean matchesUserOrRole(NotificationItem item, String userId, String role) {
        if (item == null) return false;
        String tUser = item.getTargetUserId();
        String tRole = item.getTargetRole();

        // Guest check: if userId <= 0 or "-1", guest gets NO private notifications
        if (userId == null || userId.equals("-1") || userId.equals("0")) {
            return false;
        }

        if (item.isDeletedForUser(userId)) {
            return false;
        }

        // Customer rule: Customer ONLY sees notifications targeted to their exact userId
        if ("CUSTOMER".equalsIgnoreCase(role)) {
            return tUser != null 
                && !tUser.isEmpty() 
                && !tUser.equals("0") 
                && !tUser.equals("-1") 
                && !tUser.equalsIgnoreCase("ALL") 
                && tUser.equalsIgnoreCase(userId);
        }

        // Staff rule: Staff sees notifications for STAFF role or targeted to their userId
        if ("STAFF".equalsIgnoreCase(role) || "EMPLOYEE".equalsIgnoreCase(role)) {
            return "STAFF".equalsIgnoreCase(tRole) || "EMPLOYEE".equalsIgnoreCase(tRole) || (tUser != null && tUser.equalsIgnoreCase(userId));
        }

        // Admin rule: Admin sees ADMIN or ALL notifications
        if ("ADMIN".equalsIgnoreCase(role)) {
            return "ADMIN".equalsIgnoreCase(tRole) || "ALL".equalsIgnoreCase(tRole) || "ALL".equalsIgnoreCase(tUser) || (tUser != null && tUser.equalsIgnoreCase(userId));
        }

        return false;
    }

    private NotificationItem parseNotificationFromSnap(DataSnapshot child) {
        if (child == null) return null;
        try {
            NotificationItem item = child.getValue(NotificationItem.class);
            if (item != null) {
                if (item.getId() == null || item.getId().isEmpty()) {
                    item.setId(child.getKey() != null ? child.getKey() : String.valueOf(System.currentTimeMillis()));
                }
                return item;
            }
        } catch (Exception ignored) {}

        // Fallback manual parsing if direct model deserialization fails (e.g. array/map structure)
        try {
            String key = child.getKey() != null ? child.getKey() : String.valueOf(System.currentTimeMillis());
            String title = getSnapString(child, "title");
            String content = getSnapString(child, "content", "message");
            String targetRole = getSnapString(child, "targetRole", "role");
            String targetUserId = getSnapString(child, "targetUserId", "userId");
            boolean read = getSnapBoolean(child, "read", "isRead");

            NotificationItem manualItem = new NotificationItem(
                    key,
                    title != null ? title : "",
                    content != null ? content : "",
                    0,
                    targetRole != null ? targetRole : "CUSTOMER",
                    targetUserId != null ? targetUserId : "",
                    System.currentTimeMillis(),
                    read,
                    "GENERAL"
            );

            if (child.hasChild("readBy")) {
                Map<String, Boolean> readByMap = new HashMap<>();
                for (DataSnapshot rChild : child.child("readBy").getChildren()) {
                    Object rVal = rChild.getValue();
                    if (rVal instanceof Boolean) {
                        readByMap.put(rChild.getKey(), (Boolean) rVal);
                    }
                }
                manualItem.setReadBy(readByMap);
            }

            if (child.hasChild("deletedBy")) {
                Map<String, Boolean> deletedByMap = new HashMap<>();
                for (DataSnapshot dChild : child.child("deletedBy").getChildren()) {
                    Object dVal = dChild.getValue();
                    if (dVal instanceof Boolean) {
                        deletedByMap.put(dChild.getKey(), (Boolean) dVal);
                    }
                }
                manualItem.setDeletedBy(deletedByMap);
            }

            return manualItem;
        } catch (Exception e) {
            Log.e(TAG, "Error in manual notification parsing: " + e.getMessage());
            return null;
        }
    }

    private static String getSnapString(DataSnapshot snap, String... keys) {
        for (String key : keys) {
            if (snap.hasChild(key)) {
                Object val = snap.child(key).getValue();
                if (val != null) return String.valueOf(val);
            }
        }
        return null;
    }

    private static boolean getSnapBoolean(DataSnapshot snap, String... keys) {
        for (String key : keys) {
            if (snap.hasChild(key)) {
                Object val = snap.child(key).getValue();
                if (val instanceof Boolean) return (Boolean) val;
                if (val instanceof Number) return ((Number) val).intValue() != 0;
                if (val != null) return "true".equalsIgnoreCase(String.valueOf(val));
            }
        }
        return false;
    }

    public LiveData<List<NotificationItem>> getNotificationsForUser(String userId, String role) {
        return notificationDao.getNotificationsForUser(userId, role != null ? role.toUpperCase() : "CUSTOMER");
    }

    public LiveData<Integer> getUnreadCountForUser(String userId, String role) {
        return notificationDao.getUnreadCountForUser(userId, role != null ? role.toUpperCase() : "CUSTOMER");
    }

    public void sendNotification(NotificationItem item) {
        if (item == null) return;
        if (item.getTitle() == null || item.getTitle().trim().isEmpty() || "Thông báo mới".equalsIgnoreCase(item.getTitle())) return;
        if (item.getContent() == null || item.getContent().trim().isEmpty()) return;

        executor.execute(() -> {
            if (item.getId() == null || item.getId().isEmpty()) {
                item.setId(String.valueOf(System.currentTimeMillis()) + "_" + (int)(Math.random() * 1000));
            }

            notificationDao.insert(item);

            // Write to Firebase Realtime Database
            FirebaseDatabase.getInstance()
                    .getReference("notifications")
                    .child(item.getId())
                    .setValue(item);

            // Write to Cloud Firestore
            try {
                FirebaseFirestore.getInstance()
                        .collection("notifications")
                        .document(item.getId())
                        .set(item);
            } catch (Exception e) {
                Log.e(TAG, "Error writing notification to Firestore: " + e.getMessage());
            }
        });
    }

    public void checkAndSendLowStockNotification(com.example.shoestore.model.Product product, int oldStock, int newStock) {
        if (product == null) return;

        boolean wasAboveThreshold = oldStock >= ProductRepository.LOW_STOCK_THRESHOLD;
        boolean isNowLowStock = newStock < ProductRepository.LOW_STOCK_THRESHOLD && newStock > 0;
        boolean isNowOutOfStock = newStock <= 0;

        String title;
        String content;
        String type;

        if (isNowOutOfStock) {
            title = "Hết hàng!";
            content = "Cảnh báo: Sản phẩm \"" + product.getName() + "\" đã HẾT HÀNG (0 đôi). Vui lòng nhập thêm hàng gấp!";
            type = "OUT_OF_STOCK";
        } else if (wasAboveThreshold && isNowLowStock) {
            title = "Sắp hết hàng!";
            content = "Cảnh báo: Sản phẩm \"" + product.getName() + "\" chỉ còn " + newStock + " đôi, vui lòng nhập thêm hàng.";
            type = "LOW_STOCK";
        } else {
            return;
        }

        long now = System.currentTimeMillis();

        // 1. Notification for Staff
        NotificationItem staffNotif = new NotificationItem(
                "notif_lowstock_staff_" + product.getId() + "_" + now,
                title,
                content,
                0,
                "STAFF",
                "",
                now,
                false,
                type
        );
        sendNotification(staffNotif);

        // 2. Notification for Admin
        NotificationItem adminNotif = new NotificationItem(
                "notif_lowstock_admin_" + product.getId() + "_" + now,
                title,
                content,
                0,
                "ADMIN",
                "",
                now,
                false,
                type
        );
        sendNotification(adminNotif);

        // Send FCM topic push notification to staff_orders topic
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("staff_orders");
        } catch (Exception ignored) {}
    }

    public void sendOrderPlacedNotifications(Order order) {
        if (order == null) return;

        int ownerUserId = order.getUserId();
        if (ownerUserId <= 0) {
            try {
                Order dbOrder = AppDatabase.getDatabase(context).orderDao().getOrderByIdDirect(order.getId());
                if (dbOrder != null && dbOrder.getUserId() > 0) {
                    ownerUserId = dbOrder.getUserId();
                }
            } catch (Exception ignored) {}
        }

        DecimalFormat df = new DecimalFormat("#,###");
        String priceStr = df.format(order.getTotalAmount()).replace(',', '.') + "đ";
        String customerName = order.getReceiverName() != null ? order.getReceiverName() : "Khách hàng";

        // Deterministic ID for order placement notification
        String statusKey = "placed";

        // 1. Notification for Staff
        NotificationItem staffNotif = new NotificationItem(
                "notif_staff_" + order.getId() + "_" + statusKey,
                "Có đơn hàng mới!",
                "Khách hàng " + customerName + " vừa đặt một đơn hàng mới #DH" + String.format("%04d", order.getId()) + " (" + priceStr + ").",
                order.getId(),
                "STAFF",
                "",
                System.currentTimeMillis(),
                false,
                "NEW_ORDER"
        );
        sendNotification(staffNotif);

        // 2. Notification for Admin
        NotificationItem adminNotif = new NotificationItem(
                "notif_admin_" + order.getId() + "_" + statusKey,
                "Có đơn hàng mới!",
                "Khách hàng " + customerName + " vừa đặt một đơn hàng mới #DH" + String.format("%04d", order.getId()) + " (" + priceStr + ").",
                order.getId(),
                "ADMIN",
                "",
                System.currentTimeMillis(),
                false,
                "NEW_ORDER"
        );
        sendNotification(adminNotif);

        // 3. Notification for Customer (ONLY if valid ownerUserId)
        if (ownerUserId > 0) {
            NotificationItem customerNotif = new NotificationItem(
                    "notif_cust_" + order.getId() + "_" + statusKey,
                    "Đặt hàng thành công!",
                    "Đơn hàng #DH" + String.format("%04d", order.getId()) + " của bạn đã được khởi tạo thành công với trạng thái: " + order.getStatus() + ".",
                    order.getId(),
                    "CUSTOMER",
                    String.valueOf(ownerUserId),
                    System.currentTimeMillis(),
                    false,
                    "ORDER_STATUS"
            );
            sendNotification(customerNotif);
        }
    }

    public void sendOrderStatusNotification(Order order) {
        if (order == null) return;

        int ownerUserId = order.getUserId();
        if (ownerUserId <= 0) {
            try {
                Order dbOrder = AppDatabase.getDatabase(context).orderDao().getOrderByIdDirect(order.getId());
                if (dbOrder != null && dbOrder.getUserId() > 0) {
                    ownerUserId = dbOrder.getUserId();
                }
            } catch (Exception ignored) {}
        }

        String status = order.getStatus() != null ? order.getStatus() : "Cập nhật";
        String orderCode = "#DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId());
        String statusKey = status.trim().replaceAll("[^a-zA-Z0-9]", "_");

        String content;
        if ("Đã xác nhận".equalsIgnoreCase(status) || "Chờ xác nhận".equalsIgnoreCase(status)) {
            content = "Đơn hàng " + orderCode + " của bạn đã được xác nhận.";
        } else if ("Đang chuẩn bị hàng".equalsIgnoreCase(status) || "Đang chuẩn bị".equalsIgnoreCase(status)) {
            content = "Đơn hàng " + orderCode + " đang được chuẩn bị.";
        } else if ("Đang giao".equalsIgnoreCase(status) || "Đang giao hàng".equalsIgnoreCase(status)) {
            content = "Đơn hàng " + orderCode + " đang được giao đến bạn.";
        } else if ("Đã hoàn thành".equalsIgnoreCase(status) || "Giao hàng thành công".equalsIgnoreCase(status)) {
            content = "Đơn hàng " + orderCode + " đã được giao thành công. Cảm ơn bạn đã mua sắm tại ShoeStore!";
        } else if ("Đã hủy".equalsIgnoreCase(status) || "Đã từ chối".equalsIgnoreCase(status)) {
            content = "Đơn hàng " + orderCode + " của bạn đã bị hủy.";
        } else if ("Yêu cầu trả hàng".equalsIgnoreCase(status)) {
            content = "Yêu cầu trả hàng cho đơn " + orderCode + " đã được ghi nhận.";
        } else {
            content = "Đơn hàng " + orderCode + " đã chuyển sang trạng thái: " + status + ".";
        }

        // Deterministic IDs per status change to prevent duplication!
        long now = System.currentTimeMillis();

        // 1. Notification for Customer (ONLY if valid ownerUserId)
        if (ownerUserId > 0) {
            NotificationItem customerNotif = new NotificationItem(
                    "notif_cust_status_" + order.getId() + "_" + statusKey,
                    "Cập nhật trạng thái đơn hàng",
                    content,
                    order.getId(),
                    "CUSTOMER",
                    String.valueOf(ownerUserId),
                    now,
                    false,
                    "ORDER_STATUS"
            );
            sendNotification(customerNotif);
        }

        // 2. Notification for Admin
        NotificationItem adminNotif = new NotificationItem(
                "notif_admin_status_" + order.getId() + "_" + statusKey,
                "Đơn hàng " + orderCode + " được cập nhật",
                "Trạng thái đơn hàng " + orderCode + " vừa được chuyển sang: " + status + ".",
                order.getId(),
                "ADMIN",
                "",
                now,
                false,
                "ORDER_STATUS"
        );
        sendNotification(adminNotif);

        // 3. Notification for Staff
        NotificationItem staffNotif = new NotificationItem(
                "notif_staff_status_" + order.getId() + "_" + statusKey,
                "Cập nhật đơn hàng " + orderCode,
                "Trạng thái đơn hàng " + orderCode + " vừa chuyển sang: " + status + ".",
                order.getId(),
                "STAFF",
                "",
                now,
                false,
                "ORDER_STATUS"
        );
        sendNotification(staffNotif);
    }

    public void sendPaymentConfirmedNotification(Order order) {
        if (order == null) return;
        int ownerUserId = order.getUserId();
        if (ownerUserId <= 0) {
            try {
                Order dbOrder = AppDatabase.getDatabase(context).orderDao().getOrderByIdDirect(order.getId());
                if (dbOrder != null && dbOrder.getUserId() > 0) {
                    ownerUserId = dbOrder.getUserId();
                }
            } catch (Exception ignored) {}
        }
        String orderCode = "#DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId());
        long now = System.currentTimeMillis();

        if (ownerUserId > 0) {
            NotificationItem customerNotif = new NotificationItem(
                    "notif_cust_pay_confirm_" + order.getId() + "_" + now,
                    "Xác nhận thanh toán thành công",
                    "Cửa hàng đã xác nhận nhận đủ tiền chuyển khoản cho đơn hàng " + orderCode + ". Đơn hàng sẽ được giao đến bạn sớm!",
                    order.getId(),
                    "CUSTOMER",
                    String.valueOf(ownerUserId),
                    now,
                    false,
                    "PAYMENT_CONFIRMED"
            );
            sendNotification(customerNotif);
        }
    }

    public void sendBillRejectedNotification(Order order, String reason) {
        if (order == null) return;
        int ownerUserId = order.getUserId();
        if (ownerUserId <= 0) {
            try {
                Order dbOrder = AppDatabase.getDatabase(context).orderDao().getOrderByIdDirect(order.getId());
                if (dbOrder != null && dbOrder.getUserId() > 0) {
                    ownerUserId = dbOrder.getUserId();
                }
            } catch (Exception ignored) {}
        }
        String orderCode = "#DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId());
        long now = System.currentTimeMillis();
        String reasonStr = (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "Bill không hợp lệ";

        if (ownerUserId > 0) {
            NotificationItem customerNotif = new NotificationItem(
                    "notif_cust_bill_reject_" + order.getId() + "_" + now,
                    "Bill thanh toán bị từ chối",
                    "Ảnh bill cho đơn hàng " + orderCode + " bị từ chối với lý do: " + reasonStr + ". Vui lòng vào Chi tiết đơn hàng để tải lại bill!",
                    order.getId(),
                    "CUSTOMER",
                    String.valueOf(ownerUserId),
                    now,
                    false,
                    "BILL_REJECTED"
            );
            sendNotification(customerNotif);
        }
    }

    public void markAsRead(String id, String userId) {
        if (id == null) return;
        readNotificationIds.add(id);
        executor.execute(() -> {
            notificationDao.markAsRead(id);
            DatabaseReference itemRef = FirebaseDatabase.getInstance()
                    .getReference("notifications")
                    .child(id);
            itemRef.child("read").setValue(true);
            if (userId != null && !userId.isEmpty()) {
                itemRef.child("readBy").child(userId).setValue(true);
            }

            try {
                FirebaseFirestore.getInstance()
                        .collection("notifications")
                        .document(id)
                        .update("read", true, "readBy." + userId, true);
            } catch (Exception ignored) {}
        });
    }

    public void markAllAsRead(String userId, String role) {
        if (userId == null) return;
        String userRole = role != null ? role.toUpperCase() : "CUSTOMER";
        executor.execute(() -> {
            List<NotificationItem> localList = notificationDao.getNotificationsForUserSync(userId, userRole);
            if (localList != null) {
                for (NotificationItem item : localList) {
                    readNotificationIds.add(item.getId());
                }
            }
            notificationDao.markAllAsRead(userId, userRole);

            // 1. Update Realtime DB
            DatabaseReference notifRef = FirebaseDatabase.getInstance().getReference("notifications");
            notifRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        Map<String, Object> updates = new HashMap<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            try {
                                NotificationItem item = parseNotificationFromSnap(child);
                                if (item != null && matchesUserOrRole(item, userId, userRole) && !item.isReadForUser(userId)) {
                                    readNotificationIds.add(item.getId());
                                    updates.put(child.getKey() + "/read", true);
                                    updates.put(child.getKey() + "/readBy/" + userId, true);
                                }
                            } catch (Exception ignored) {}
                        }
                        if (!updates.isEmpty()) {
                            notifRef.updateChildren(updates);
                        }
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {}
            });

            // 2. Update Cloud Firestore in Batches (max 400 docs per WriteBatch)
            try {
                FirebaseFirestore fs = FirebaseFirestore.getInstance();
                fs.collection("notifications").get().addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        com.google.firebase.firestore.WriteBatch batch = fs.batch();
                        int count = 0;
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            try {
                                NotificationItem item = doc.toObject(NotificationItem.class);
                                if (item != null && matchesUserOrRole(item, userId, userRole) && !item.isReadForUser(userId)) {
                                    readNotificationIds.add(doc.getId());
                                    batch.update(doc.getReference(), "read", true, "readBy." + userId, true);
                                    count++;
                                    if (count >= 400) {
                                        batch.commit();
                                        batch = fs.batch();
                                        count = 0;
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                        if (count > 0) {
                            batch.commit();
                        }
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error updating Firestore markAllAsRead: " + e.getMessage());
            }
        });
    }

    public void deleteNotification(String id, String userId) {
        if (id == null) return;
        deletedNotificationIds.add(id);
        executor.execute(() -> {
            try {
                deletedNotificationDao.insert(new com.example.shoestore.model.DeletedNotification(id, userId != null ? userId : "", System.currentTimeMillis()));
            } catch (Exception ignored) {}

            notificationDao.deleteNotification(id);

            DatabaseReference itemRef = FirebaseDatabase.getInstance()
                    .getReference("notifications")
                    .child(id);
            if (userId != null && !userId.isEmpty()) {
                itemRef.child("deletedBy").child(userId).setValue(true);
            }

            itemRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    NotificationItem item = parseNotificationFromSnap(snapshot);
                    if (item != null && "CUSTOMER".equalsIgnoreCase(item.getTargetRole())) {
                        itemRef.removeValue();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {}
            });

            try {
                com.google.firebase.firestore.DocumentReference docRef = FirebaseFirestore.getInstance()
                        .collection("notifications")
                        .document(id);
                docRef.get().addOnSuccessListener(doc -> {
                    if (doc != null && doc.exists()) {
                        NotificationItem item = doc.toObject(NotificationItem.class);
                        if (item != null && "CUSTOMER".equalsIgnoreCase(item.getTargetRole())) {
                            docRef.delete();
                        } else {
                            docRef.update("deletedBy." + userId, true);
                        }
                    }
                });
            } catch (Exception ignored) {}
        });
    }

    public interface OnDeleteCompleteListener {
        void onSuccess();
        void onError(String error);
    }

    public void deleteAllForUser(String userId, String role, OnDeleteCompleteListener listener) {
        if (userId == null) {
            if (listener != null) listener.onError("User ID is null");
            return;
        }

        String userRole = role != null ? role.toUpperCase() : "CUSTOMER";
        DatabaseReference notifRef = FirebaseDatabase.getInstance().getReference("notifications");
        notifRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                executor.execute(() -> {
                    try {
                        Map<String, Object> updates = new HashMap<>();
                        if (snapshot.exists()) {
                            for (DataSnapshot child : snapshot.getChildren()) {
                                try {
                                    NotificationItem item = parseNotificationFromSnap(child);
                                    if (item != null && matchesUserOrRole(item, userId, userRole)) {
                                        String notifId = item.getId() != null ? item.getId() : child.getKey();
                                        if (notifId != null) {
                                            deletedNotificationIds.add(notifId);
                                            try {
                                                deletedNotificationDao.insert(new com.example.shoestore.model.DeletedNotification(notifId, userId, System.currentTimeMillis()));
                                            } catch (Exception ignored) {}

                                            if ("CUSTOMER".equalsIgnoreCase(userRole)) {
                                                updates.put(notifId, null);
                                            } else {
                                                updates.put(notifId + "/deletedBy/" + userId, true);
                                            }
                                        }
                                    }
                                } catch (Exception ignored) {}
                            }
                        }

                        if (!updates.isEmpty()) {
                            notifRef.updateChildren(updates);
                        }

                        // Firestore Delete in Batches (max 400 docs per batch)
                        try {
                            FirebaseFirestore fs = FirebaseFirestore.getInstance();
                            fs.collection("notifications").get().addOnSuccessListener(queryDocumentSnapshots -> {
                                if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                                    com.google.firebase.firestore.WriteBatch batch = fs.batch();
                                    int count = 0;
                                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                                        try {
                                            NotificationItem item = doc.toObject(NotificationItem.class);
                                            if (item != null && matchesUserOrRole(item, userId, userRole)) {
                                                deletedNotificationIds.add(doc.getId());
                                                if ("CUSTOMER".equalsIgnoreCase(userRole)) {
                                                    batch.delete(doc.getReference());
                                                } else {
                                                    batch.update(doc.getReference(), "deletedBy." + userId, true);
                                                }
                                                count++;
                                                if (count >= 400) {
                                                    batch.commit();
                                                    batch = fs.batch();
                                                    count = 0;
                                                }
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                    if (count > 0) {
                                        batch.commit();
                                    }
                                }
                            });
                        } catch (Exception e) {
                            Log.e(TAG, "Error in Firestore deleteAllForUser: " + e.getMessage());
                        }

                        notificationDao.deleteAllForUser(userId, userRole);

                        if (listener != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(listener::onSuccess);
                        }
                    } catch (Exception e) {
                        if (listener != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> listener.onError(e.getMessage()));
                        }
                    }
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (listener != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> listener.onError(error.getMessage()));
                }
            }
        });
    }
}
