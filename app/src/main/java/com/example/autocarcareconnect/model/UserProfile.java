package com.example.autocarcareconnect.model;

public class UserProfile {
    public String name, email, role, phone, carMake, carModel, plate;
    public String street;
    public String city;

    public UserProfile() {}
    public UserProfile(String name, String email, String role, String phone,
                       String carMake, String carModel, String plate) {
        this.name = name; this.email = email; this.role = role; this.phone = phone;
        this.carMake = carMake; this.carModel = carModel; this.plate = plate;
    }
}
