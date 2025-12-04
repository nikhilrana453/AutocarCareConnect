// app/src/main/java/com/example/autocarcareconnect/local/BookingLocalRepository.java
package com.example.autocarcareconnect.local;

import android.content.Context;

import com.example.autocarcareconnect.model.BookingItem;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BookingLocalRepository {

    private final BookingDao dao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public BookingLocalRepository(Context context) {
        dao = AppDatabase.getInstance(context).bookingDao();
    }

    // Save latest online bookings into Room (runs on background thread)
    public void saveBookingsForUser(String userId, List<BookingItem> items) {
        executor.execute(() -> {
            List<BookingEntity> list = new ArrayList<>();

            if (items != null) {
                for (BookingItem it : items) {
                    if (it == null) continue;
                    BookingEntity e = BookingEntity.from(it);
                    e.userId = userId;

                    // ensure bookingId is never empty
                    if (e.bookingId == null || e.bookingId.isEmpty()) {
                        e.bookingId = String.valueOf(it.hashCode());
                    }

                    list.add(e);
                }
            }

            dao.clearForUser(userId);
            if (!list.isEmpty()) {
                dao.insertAll(list);
            }
        });
    }

    // Load from Room (background thread, then callback on the same thread)
    public void loadBookingsForUser(String userId, Callback callback) {
        executor.execute(() -> {
            List<BookingEntity> entities = dao.getBookingsForUser(userId);
            List<BookingItem> items = new ArrayList<>();

            if (entities != null) {
                for (BookingEntity e : entities) {
                    items.add(e.toBookingItem());
                }
            }

            if (callback != null) {
                callback.onResult(items);
            }
        });
    }

    public interface Callback {
        void onResult(List<BookingItem> items);
    }
}
