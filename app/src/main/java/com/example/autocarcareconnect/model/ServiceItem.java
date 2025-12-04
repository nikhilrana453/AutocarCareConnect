package com.example.autocarcareconnect.model;

public class ServiceItem {
    public String id;           // set from Firebase key
    public String title;
    public String garage;
    public double price;
    public int durationMin;
    public String image;        // url or drawable name (e.g., ic_oil)
    public boolean active = true;

    // optional UX fields
    public String category;     // "Maintenance", "Brakes", "Tyres", "AC", "Diagnostics", ...
    public double rating;       // 0..5
    public boolean featured;
    public String ownerId;

    public ServiceItem() {}     // required by Firebase
}
