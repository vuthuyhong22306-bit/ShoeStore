package com.example.shoestore.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.shoestore.model.StockHistory;

import java.util.List;

@Dao
public interface StockHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(StockHistory history);

    @Query("SELECT * FROM stock_history ORDER BY timestamp DESC")
    LiveData<List<StockHistory>> getAllHistory();

    @Query("SELECT * FROM stock_history WHERE productId = :productId ORDER BY timestamp DESC")
    LiveData<List<StockHistory>> getHistoryByProduct(int productId);
}
