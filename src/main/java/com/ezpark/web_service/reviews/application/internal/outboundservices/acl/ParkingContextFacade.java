package com.ezpark.web_service.reviews.application.internal.outboundservices.acl;

public interface ParkingContextFacade {
    boolean checkParkingExistById(Long parkingId) throws Exception;
}
