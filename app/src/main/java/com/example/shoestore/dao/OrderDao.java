package com.example.shoestore.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.shoestore.model.Order;
import com.example.shoestore.model.OrderWithCount;
import com.example.shoestore.model.RevenueByDate;

import java.util.List;

@Dao
public interface OrderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(Order order);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertOrders(List<Order> orders);

    @Update
    void update(Order order);

    @Query("SELECT * FROM orders ORDER BY orderDate DESC")
    LiveData<List<Order>> getAllOrders();

    @Query("SELECT * FROM orders WHERE userId = :userId ORDER BY orderDate DESC")
    LiveData<List<Order>> getOrdersByUser(int userId);

    @Query("SELECT COUNT(*) FROM orders o INNER JOIN order_details od ON o.id = od.orderId WHERE o.userId = :userId AND od.productId = :productId AND o.status != 'Đã hủy' AND o.status != 'Đã từ chối'")
    LiveData<Integer> hasUserPurchasedProduct(int userId, int productId);

    @Query("SELECT o.*, COALESCE((SELECT SUM(od.quantity) FROM order_details od WHERE od.orderId = o.id), 1) AS itemCount FROM orders o WHERE o.userId = :userId AND (o.isReviewed = 0 OR o.isReviewed IS NULL) ORDER BY o.orderDate DESC")
    LiveData<List<OrderWithCount>> getOrdersWithCountByUser(int userId);

    @Query("SELECT o.*, COALESCE((SELECT SUM(od.quantity) FROM order_details od WHERE od.orderId = o.id), 1) AS itemCount FROM orders o WHERE o.userId = :userId AND o.status = :status AND (o.isReviewed = 0 OR o.isReviewed IS NULL) ORDER BY o.orderDate DESC")
    LiveData<List<OrderWithCount>> getOrdersWithCountByUserAndStatus(int userId, String status);

    @Query("SELECT o.*, COALESCE((SELECT SUM(od.quantity) FROM order_details od WHERE od.orderId = o.id), 1) AS itemCount FROM orders o WHERE o.userId = :userId AND o.note IS NOT NULL AND o.note != '' ORDER BY o.orderDate DESC")
    LiveData<List<OrderWithCount>> getReturnedOrdersWithCountByUser(int userId);

    @Query("SELECT * FROM orders WHERE id = :id")
    LiveData<Order> getOrderById(int id);

    @Query("SELECT * FROM orders WHERE id = :id LIMIT 1")
    Order getOrderByIdDirect(int id);

    @Query("SELECT COALESCE(SUM(totalAmount), 0.0) FROM orders WHERE status = 'Đã hoàn thành'")
    LiveData<Double> getTotalRevenue();

    @Query("SELECT COALESCE(COUNT(*), 0) FROM orders WHERE status = 'Đã hoàn thành'")
    LiveData<Integer> getTotalOrders();

    @Query("SELECT strftime('%d/%m/%Y', orderDate / 1000, 'unixepoch', 'localtime') AS date, COALESCE(SUM(totalAmount), 0.0) AS revenue, COUNT(*) AS orderCount FROM orders WHERE status = 'Đã hoàn thành' GROUP BY strftime('%Y-%m-%d', orderDate / 1000, 'unixepoch', 'localtime') ORDER BY MIN(orderDate) DESC")
    LiveData<List<RevenueByDate>> getDailyRevenue();

    @Query("SELECT strftime('%m/%Y', orderDate / 1000, 'unixepoch', 'localtime') AS date, COALESCE(SUM(totalAmount), 0.0) AS revenue, COUNT(*) AS orderCount FROM orders WHERE status = 'Đã hoàn thành' GROUP BY strftime('%Y-%m', orderDate / 1000, 'unixepoch', 'localtime') ORDER BY MIN(orderDate) DESC")
    LiveData<List<RevenueByDate>> getMonthlyRevenue();

    @Query("SELECT strftime('%Y', orderDate / 1000, 'unixepoch', 'localtime') AS date, COALESCE(SUM(totalAmount), 0.0) AS revenue, COUNT(*) AS orderCount FROM orders WHERE status = 'Đã hoàn thành' GROUP BY strftime('%Y', orderDate / 1000, 'unixepoch', 'localtime') ORDER BY MIN(orderDate) DESC")
    LiveData<List<RevenueByDate>> getYearlyRevenue();
}
