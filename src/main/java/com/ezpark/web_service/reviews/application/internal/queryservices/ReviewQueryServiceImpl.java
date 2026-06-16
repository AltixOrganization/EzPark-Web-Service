package com.ezpark.web_service.reviews.application.internal.queryservices;

import com.ezpark.web_service.reviews.domain.model.aggregate.Review;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsByParkingIdQuery;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsByProfileIdQuery;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsQuery;
import com.ezpark.web_service.reviews.domain.model.valueobject.ParkingId;
import com.ezpark.web_service.reviews.domain.model.valueobject.ProfileId;
import com.ezpark.web_service.reviews.domain.services.ReviewQueryService;
import com.ezpark.web_service.reviews.infrastructure.persistence.jpa.repositories.ReviewRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@AllArgsConstructor
@Service
public class ReviewQueryServiceImpl implements ReviewQueryService {
    private final ReviewRepository reviewRepository;

    @Override
    public List<Review> handle(GetAllReviewsQuery query) {
        return reviewRepository.findAll();
    }

    @Override
    public List<Review> handle(GetAllReviewsByProfileIdQuery query) {
        var profileId = new ProfileId(query.profileId());
        return reviewRepository.findByProfileId(profileId);
    }

    @Override
    public List<Review> handle(GetAllReviewsByParkingIdQuery query) {
        var parkingId = new ParkingId(query.parkingId());
        return reviewRepository.findByParkingId(parkingId);
    }
}
