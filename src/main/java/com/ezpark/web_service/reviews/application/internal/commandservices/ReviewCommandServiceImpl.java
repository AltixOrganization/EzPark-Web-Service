package com.ezpark.web_service.reviews.application.internal.commandservices;

import com.ezpark.web_service.reviews.application.internal.outboundservices.acl.ParkingContextFacade;
import com.ezpark.web_service.reviews.application.internal.outboundservices.acl.ProfileContextFacade;
import com.ezpark.web_service.reviews.domain.model.aggregate.Review;
import com.ezpark.web_service.reviews.domain.model.commands.CreateReviewCommand;
import com.ezpark.web_service.reviews.domain.model.commands.DeleteReviewCommand;
import com.ezpark.web_service.reviews.domain.model.commands.UpdateReviewCommand;
import com.ezpark.web_service.reviews.domain.model.exceptions.ParkingNotFoundException;
import com.ezpark.web_service.reviews.domain.model.exceptions.ProfileNotFoundException;
import com.ezpark.web_service.reviews.domain.model.exceptions.ReviewNotFoundException;
import com.ezpark.web_service.reviews.domain.services.ReviewCommandService;
import com.ezpark.web_service.reviews.infrastructure.persistence.jpa.repositories.ReviewRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ReviewCommandServiceImpl implements ReviewCommandService {
    private final ReviewRepository reviewRepository;
    private final ProfileContextFacade profileFacade;
    private final ParkingContextFacade parkingContextFacade;

    public ReviewCommandServiceImpl(ReviewRepository reviewRepository,
                                     @Qualifier("ReviewsProfileContextFacade") ProfileContextFacade profileFacade,
                                     @Qualifier("ReviewsParkingContextFacade") ParkingContextFacade parkingContextFacade) {
        this.reviewRepository = reviewRepository;
        this.profileFacade = profileFacade;
        this.parkingContextFacade = parkingContextFacade;
    }

    @Override
    public Optional<Review> handle(CreateReviewCommand command) {
        try {
            if (!profileFacade.checkProfileExistById(command.profileId())) {
                throw new ProfileNotFoundException();
            }
            if (!parkingContextFacade.checkParkingExistById(command.parkingId())) {
                throw new ParkingNotFoundException();
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to validate pre-conditions with external services.", e);
        }

        var review = new Review(command);
        return Optional.of(reviewRepository.save(review));
    }

    @Override
    public Optional<Review> handle(UpdateReviewCommand command) {
        var reviewOptional = reviewRepository.findById(command.reviewId());
        if (reviewOptional.isEmpty()) {
            throw new ReviewNotFoundException();
        }
        var review = reviewOptional.get();
        review.update(command);
        return Optional.of(reviewRepository.save(review));
    }

    @Override
    public void handle(DeleteReviewCommand command) {
        var reviewOptional = reviewRepository.findById(command.reviewId());
        if (reviewOptional.isEmpty()) {
            throw new ReviewNotFoundException();
        }
        reviewRepository.delete(reviewOptional.get());
    }
}
