package com.ezpark.web_service.reviews.domain.services;

import com.ezpark.web_service.reviews.domain.model.aggregate.Review;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsByParkingIdQuery;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsByProfileIdQuery;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsQuery;

import java.util.List;

public interface ReviewQueryService {
    List<Review> handle(GetAllReviewsQuery query);
    List<Review> handle(GetAllReviewsByProfileIdQuery query);
    List<Review> handle(GetAllReviewsByParkingIdQuery query);
}
