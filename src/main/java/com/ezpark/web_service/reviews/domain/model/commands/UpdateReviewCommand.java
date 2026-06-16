package com.ezpark.web_service.reviews.domain.model.commands;

public record UpdateReviewCommand(Long reviewId, Integer rating, String comment) {
}
