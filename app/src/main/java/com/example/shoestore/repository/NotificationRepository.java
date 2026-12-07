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
import java.util.HashSet;
import java.util.List;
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

                    for (DataSnapshot child : snapshot.getChildren()) {
                        try {
                            NotificationItem item = child.getValue(NotificationItem.class);
                            if (item != null) {
                                if (item.getId() == null || item.getId().isEmpty()) {
                                    item.setId(child.getKey() != null ? child.getKey() : String.valueOf(System.currentTimeMillis()));
                                }

                                if (deletedNotificationIds.contains(item.getId()) || (item.getDeletedBy() != null && item.getDeletedBy().containsKey(currentUserId))) {
                                    continue;
                                }

                                if (item.getReadBy() != null && item.getReadBy().containsKey(currentUserId)) {
                                    item.setRead(true);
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
                        String currentUserId = String.valueOf(SharedPrefManager.getInstance(context).getUserId());
                        List<NotificationItem> syncedList = new ArrayList<>();
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            try {
                                NotificationItem item = doc.toObject(NotificationItem.class);
                                if (item != null) {
                                    if (item.getId() == null || item.getId().isEmpty()) {
                                        item.setId(doc.getId());
                                    }
                                    if (deletedNotificationIds.contains(item.getId()) || (item.getDeletedBy() != null && item.getDeletedBy().containsKey(currentUserId))) {
                                        continue;
                                    }
                                    if (item.getReadBy() != null && item.getReadBy().containsKey(currentUserId)) {
                                        item.setRead(true);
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

    public LiveData<List<NotificationItem>> getNotificationsForUser(String userId, String role) {
        return notificationDao.getNotificationsForUser(userId, role != null ? role.toUpperCase() : "CUSTOMER");
    }

    public LiveData<Integer> getUnreadCountForUser(String userId, String role) {
        return notificationDao.getUnreadCountForUser(userId, role != null ? role.toUpperCase() : "CUSTOMER");
    }

    public void sendNotification(NotificationItem item) {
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
        long now = System.currentTimeMillis();

        boolean isBank = "Chuyển khoản".equalsIgnoreCase(order.getPaymentMethod());
        String staffMsg = isBank
                ? "Khách hàng " + customerName + " đã mua hàng và đã chuyển khoản cho đơn hàng #DH" + String.format("%04d", order.getId()) + " (" + priceStr + ")."
                : "Khách hàng " + customerName + " vừa đặt một đơn hàng mới #DH" + String.format("%04d", order.getId()) + " (" + priceStr + ").";

        // 1. Notification for Staff
        NotificationItem staffNotif = new NotificationItem(
                "notif_staff_" + order.getId() + "_" + now,
                "Có đơn hàng mới!",
                staffMsg,
                order.getId(),
                "STAFF",
                "",
                now,
                false,
                "NEW_ORDER"
        );
        sendNotification(staffNotif);

        // 2. Notification for Admin
        NotificationItem adminNotif = new NotificationItem(
                "notif_admin_" + order.getId() + "_" + now,
                "Có đơn hàng mới!",
                staffMsg,
                order.getId(),
                "ADMIN",
                "",
                now,
                false,
                "NEW_ORDER"
        );
        sendNotification(adminNotif);

        // 3. Notification for Customer (ONLY if valid ownerUserId)
        if (ownerUserId > 0) {
            NotificationItem customerNotif = new NotificationItem(
                    "notif_cust_" + order.getId() + "_" + now,
                    "Đặt hàng thành công!",
                    "Đơn hàng #DH" + String.format("%04d", order.getId()) + " của bạn đã được khởi tạo thành công với trạng thái: " + order.getStatus() + ".",
                    order.getId(),
                    "CUSTOMER",
                    String.valueOf(ownerUserId),
                    now,
                    false,
                    "ORDER_STATUS"
            );
            sendNotification(customerNotif);
        }
        // 3. Notification for Customer
        String custMsg = isBank
                ? "Đơn hàng #DH" + String.format("%04d", order.getId()) + " của bạn đã được khởi tạo và ghi nhận thanh toán chuyển khoản. Trạng thái: Chờ xác nhận."
                : "Đơn hàng #DH" + String.format("%04d", order.getId()) + " của bạn đã được khởi tạo thành công với trạng thái: " + order.getStatus() + ".";

        NotificationItem customerNotif = new NotificationItem(
                "notif_cust_" + order.getId() + "_" + now,
                "Đặt hàng thành công!",
                custMsg,
                order.getId(),
                "CUSTOMER",
                String.valueOf(order.getUserId()),
                now,
                false,
                "ORDER_STATUS"
        );
        sendNotification(customerNotif);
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

        long now = System.currentTimeMillis();
        String status = order.getStatus() != null ? order.getStatus() : "Cập nhật";
        String orderCode = "#DH" + String.format(java.util.Locale.getDefault(), "%04d", order.getId());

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

        // 1. Notification for Customer (ONLY if valid ownerUserId)
        if (ownerUserId > 0) {
            NotificationItem customerNotif = new NotificationItem(
                    "notif_cust_status_" + order.getId() + "_" + now,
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
                "notif_admin_status_" + order.getId() + "_" + now,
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
    }

    public void markAsRead(String id, String userId) {
        executor.execute(() -> {
            notificationDao.markAsRead(id);
            FirebaseDatabase.getInstance()
                    .getReference("notifications")
                    .child(id)
                    .child("readBy")
                    .child(userId)
                    .setValue(true);
            try {
                FirebaseFirestore.getInstance().collection("notifications").document(id).update("readBy." + userId, true);
            } catch (Exception ignored) {}
        });
    }

    public void markAllAsRead(String userId, String role) {
        if (userId == null) return;
        String userRole = role != null ? role.toUpperCase() : "CUSTOMER";
        executor.execute(() -> {
            notificationDao.markAllAsRead(userId, userRole);

            // Update Firebase Realtime Database in batch for user's unread notifications
            DatabaseReference notifRef = FirebaseDatabase.getInstance().getReference("notifications");
            notifRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        java.util.Map<String, Object> updates = new java.util.HashMap<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            try {
                                NotificationItem item = child.getValue(NotificationItem.class);
                                if (item != null && matchesUserOrRole(item, userId, userRole) && !item.isRead()) {
                                    updates.put(child.getKey() + "/read", true);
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
    public void markAllAsRead(String userId, String role, Runnable onComplete) {
        executor.execute(() -> {
            List<NotificationItem> localItems = notificationDao.getNotificationsForUserSync(userId, role != null ? role.toUpperCase() : "CUSTOMER");
            if (localItems != null && !localItems.isEmpty()) {
                java.util.Map<String, Object> updates = new java.util.HashMap<>();
                for (NotificationItem item : localItems) {
                    if (!item.isRead()) {
                        updates.put(item.getId() + "/readBy/" + userId, true);
                        try {
                            FirebaseFirestore.getInstance().collection("notifications").document(item.getId()).update("readBy." + userId, true);
                        } catch (Exception ignored) {}
                    }
                }
                if (!updates.isEmpty()) {
                    FirebaseDatabase.getInstance().getReference("notifications").updateChildren(updates);
                }
            }
            notificationDao.markAllAsRead(userId, role != null ? role.toUpperCase() : "CUSTOMER");
            if (onComplete != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        });
    }

    public void deleteNotification(String id, String userId) {
        if (id == null) return;
        deletedNotificationIds.add(id);
        executor.execute(() -> {
            try {
                deletedNotificationDao.insert(new com.example.shoestore.model.DeletedNotification(id, userId, System.currentTimeMillis()));
            } catch (Exception ignored) {}

            notificationDao.deleteNotification(id);

            FirebaseDatabase.getInstance()
                    .getReference("notifications")
                    .child(id)
                    .child("deletedBy")
                    .child(userId)
                    .setValue(true);

            try {
                FirebaseFirestore.getInstance()
                        .collection("notifications")
                        .document(id)
                        .update("deletedBy." + userId, true);
            } catch (Exception ignored) {}
        });
    }

    public void deleteAllForUser(String userId, String role) {
        if (userId == null) return;
        String userRole = role != null ? role.toUpperCase() : "CUSTOMER";
        executor.execute(() -> {
            notificationDao.deleteAllForUser(userId, userRole);

            // Batch delete user's notifications from Firebase Realtime Database
            DatabaseReference notifRef = FirebaseDatabase.getInstance().getReference("notifications");
            notifRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        java.util.Map<String, Object> updates = new java.util.HashMap<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            try {
                                NotificationItem item = child.getValue(NotificationItem.class);
                                if (item != null && matchesUserOrRole(item, userId, userRole)) {
                                    deletedNotificationIds.add(item.getId());
                                    try {
                                        deletedNotificationDao.insert(new com.example.shoestore.model.DeletedNotification(item.getId(), userId, System.currentTimeMillis()));
                                    } catch (Exception ignored) {}

                                    updates.put(child.getKey(), null);

                                    try {
                                        FirebaseFirestore.getInstance()
                                                .collection("notifications")
                                                .document(item.getId())
                                                .delete();
                                    } catch (Exception ignored) {}
                                }
                            } catch (Exception ignored) {}
                        }
                        if (!updates.isEmpty()) {
                            notifRef.updateChildren(updates);
    public interface OnDeleteCompleteListener {
        void onSuccess();
        void onError(String error);
    }

    public void deleteAllForUser(String userId, String role, OnDeleteCompleteListener listener) {
        if (userId == null) {
            if (listener != null) listener.onError("User ID is null");
            return;
        }

        DatabaseReference notifRef = FirebaseDatabase.getInstance().getReference("notifications");
        notifRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                executor.execute(() -> {
                    try {
                        List<String> idsToDelete = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            NotificationItem item = child.getValue(NotificationItem.class);
                            if (item != null && matchesUserOrRole(item, userId, role)) {
                                idsToDelete.add(item.getId());
                            }
                        }

                        List<NotificationItem> localItems = notificationDao.getNotificationsForUserSync(userId, role != null ? role.toUpperCase() : "CUSTOMER");
                        if (localItems != null) {
                            for (NotificationItem item : localItems) {
                                if (!idsToDelete.contains(item.getId())) {
                                    idsToDelete.add(item.getId());
                                }
                            }
                        }

                        java.util.Map<String, Object> updates = new java.util.HashMap<>();
                        for (String id : idsToDelete) {
                            deletedNotificationIds.add(id);
                            try {
                                deletedNotificationDao.insert(new com.example.shoestore.model.DeletedNotification(id, userId, System.currentTimeMillis()));
                            } catch (Exception ignored) {}

                            // If it's a broadcast message, just update deletedBy. Otherwise, remove it entirely.
                            updates.put(id + "/deletedBy/" + userId, true);
                            
                            try {
                                FirebaseFirestore.getInstance()
                                        .collection("notifications")
                                        .document(id)
                                        .update("deletedBy." + userId, true);
                            } catch (Exception ignored) {}
                        }

                        if (!updates.isEmpty()) {
                            notifRef.updateChildren(updates);
                        }

                        notificationDao.deleteAllForUser(userId, role != null ? role.toUpperCase() : "CUSTOMER");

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
