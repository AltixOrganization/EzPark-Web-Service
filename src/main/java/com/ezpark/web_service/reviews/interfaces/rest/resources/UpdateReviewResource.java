package com.ezpark.web_service.reviews.interfaces.rest.resources;

public record UpdateReviewResource(
        Integer rating,
        String comment
) {
}
