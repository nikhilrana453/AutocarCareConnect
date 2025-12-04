// app/src/main/java/com/example/autocarcareconnect/local/BookingDao.java
package com.example.autocarcareconnect.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BookingDao {

    @Query("SELECT * FROM booking_cache WHERE userId = :userId ORDER BY createdAt DESC")
    List<BookingEntity> getBookingsForUser(String userId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<BookingEntity> list);

    @Query("DELETE FROM booking_cache WHERE userId = :userId")
    void clearForUser(String userId);
}
