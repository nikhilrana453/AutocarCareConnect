// app/src/main/java/com/example/autocarcareconnect/model/BookingItem.java
package com.example.autocarcareconnect.model;

public class BookingItem {

    public String id;

    // who booked
    public String userId;
    public String userEmail;

    // service info
    public String serviceId;
    public String service;       // display label if you already use this
    public String title;         // can be same as service
    public String garage;

    // mechanic assigned
    public String mechanicId;
    public String mechanicName;

    // booking time
    public String date;          // "YYYY-MM-DD"
    public String time;          // "HH:mm" or "10:30 AM"
    public double price;

    // extra fields
    public String plate;
    public String notes;
    public String image;

    // status + created time
    public String status;        // pending, confirmed, in_progress, completed, cancelled
    public long createdAt;       // System.currentTimeMillis()

    public BookingItem() {}
}
