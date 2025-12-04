// app/src/main/java/com/example/autocarcareconnect/local/BookingEntity.java
package com.example.autocarcareconnect.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.example.autocarcareconnect.model.BookingItem;

@Entity(tableName = "booking_cache")
public class BookingEntity {

    @PrimaryKey(autoGenerate = true)
    public int localId;

    @NonNull
    public String bookingId = "";

    public String userId;
    public String userEmail;

    public String serviceId;
    public String service;
    public String title;
    public String garage;

    public String mechanicId;
    public String mechanicName;

    public String date;
    public String time;
    public double price;

    public String plate;
    public String notes;
    public String image;

    public String status;
    public long createdAt;

    // Convert from your Firebase model to Room entity
    public static BookingEntity from(BookingItem it) {
        BookingEntity e = new BookingEntity();
        e.bookingId    = it.id != null ? it.id : "";
        e.userId       = it.userId;
        e.userEmail    = it.userEmail;
        e.serviceId    = it.serviceId;
        e.service      = it.service;
        e.title        = it.title;
        e.garage       = it.garage;
        e.mechanicId   = it.mechanicId;
        e.mechanicName = it.mechanicName;
        e.date         = it.date;
        e.time         = it.time;
        e.price        = it.price;
        e.plate        = it.plate;
        e.notes        = it.notes;
        e.image        = it.image;
        e.status       = it.status;
        e.createdAt    = it.createdAt;
        return e;
    }

    // Convert back to BookingItem so existing adapter can use it
    public BookingItem toBookingItem() {
        BookingItem it = new BookingItem();
        it.id           = bookingId;
        it.userId       = userId;
        it.userEmail    = userEmail;
        it.serviceId    = serviceId;
        it.service      = service;
        it.title        = title;
        it.garage       = garage;
        it.mechanicId   = mechanicId;
        it.mechanicName = mechanicName;
        it.date         = date;
        it.time         = time;
        it.price        = price;
        it.plate        = plate;
        it.notes        = notes;
        it.image        = image;
        it.status       = status;
        it.createdAt    = createdAt;
        return it;
    }
}
