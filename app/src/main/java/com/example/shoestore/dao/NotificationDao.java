package com.example.shoestore.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.shoestore.model.NotificationItem;

import java.util.List;

@Dao
public interface NotificationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(NotificationItem notification);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertNotifications(List<NotificationItem> notifications);

    @Query("SELECT * FROM notifications")
    List<NotificationItem> getAllNotificationsSync();

    @Query("SELECT * FROM notifications WHERE ((:role = 'CUSTOMER' AND targetUserId = :userId AND targetUserId IS NOT NULL AND targetUserId != '' AND targetUserId != '0' AND targetUserId != '-1' AND targetUserId != 'ALL') OR (:role = 'STAFF' AND (targetRole = 'STAFF' OR targetRole = 'EMPLOYEE' OR targetUserId = :userId)) OR (:role = 'ADMIN' AND (targetRole = 'ADMIN' OR targetUserId = :userId))) ORDER BY timestamp DESC")
    LiveData<List<NotificationItem>> getNotificationsForUser(String userId, String role);

    @Query("SELECT * FROM notifications WHERE ((:role = 'CUSTOMER' AND targetUserId = :userId AND targetUserId IS NOT NULL AND targetUserId != '' AND targetUserId != '0' AND targetUserId != '-1' AND targetUserId != 'ALL') OR (:role = 'STAFF' AND (targetRole = 'STAFF' OR targetRole = 'EMPLOYEE' OR targetUserId = :userId)) OR (:role = 'ADMIN' AND (targetRole = 'ADMIN' OR targetUserId = :userId)))")
    List<NotificationItem> getNotificationsForUserSync(String userId, String role);

    @Query("SELECT COUNT(*) FROM notifications WHERE (((:role = 'CUSTOMER' AND targetUserId = :userId AND targetUserId IS NOT NULL AND targetUserId != '' AND targetUserId != '0' AND targetUserId != '-1' AND targetUserId != 'ALL') OR (:role = 'STAFF' AND (targetRole = 'STAFF' OR targetRole = 'EMPLOYEE' OR targetUserId = :userId)) OR (:role = 'ADMIN' AND (targetRole = 'ADMIN' OR targetUserId = :userId))) AND read = 0)")
    LiveData<Integer> getUnreadCountForUser(String userId, String role);

    @Query("UPDATE notifications SET read = 1 WHERE id = :id")
    void markAsRead(String id);

    @Query("UPDATE notifications SET read = 1 WHERE ((:role = 'CUSTOMER' AND targetUserId = :userId AND targetUserId IS NOT NULL AND targetUserId != '' AND targetUserId != '0' AND targetUserId != '-1' AND targetUserId != 'ALL') OR (:role = 'STAFF' AND (targetRole = 'STAFF' OR targetRole = 'EMPLOYEE' OR targetUserId = :userId)) OR (:role = 'ADMIN' AND (targetRole = 'ADMIN' OR targetUserId = :userId)))")
    void markAllAsRead(String userId, String role);

    @Query("DELETE FROM notifications WHERE id = :id")
    void deleteNotification(String id);

    @Query("DELETE FROM notifications WHERE ((:role = 'CUSTOMER' AND targetUserId = :userId AND targetUserId IS NOT NULL AND targetUserId != '' AND targetUserId != '0' AND targetUserId != '-1' AND targetUserId != 'ALL') OR (:role = 'STAFF' AND (targetRole = 'STAFF' OR targetRole = 'EMPLOYEE' OR targetUserId = :userId)) OR (:role = 'ADMIN' AND (targetRole = 'ADMIN' OR targetUserId = :userId)))")
    void deleteAllForUser(String userId, String role);

    @Query("DELETE FROM notifications")
    void deleteAll();
}
