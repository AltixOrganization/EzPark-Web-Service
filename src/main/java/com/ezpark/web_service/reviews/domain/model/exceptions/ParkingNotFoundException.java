package com.ezpark.web_service.reviews.domain.model.exceptions;

public class ParkingNotFoundException extends RuntimeException {
    public ParkingNotFoundException() {
        super("Parking not found");
    }
}
