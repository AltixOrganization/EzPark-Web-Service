package com.ezpark.web_service.reviews.interfaces.rest;

import com.ezpark.web_service.reviews.domain.model.commands.DeleteReviewCommand;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsByParkingIdQuery;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsByProfileIdQuery;
import com.ezpark.web_service.reviews.domain.model.queries.GetAllReviewsQuery;
import com.ezpark.web_service.reviews.domain.services.ReviewCommandService;
import com.ezpark.web_service.reviews.domain.services.ReviewQueryService;
import com.ezpark.web_service.reviews.interfaces.rest.resources.CreateReviewResource;
import com.ezpark.web_service.reviews.interfaces.rest.resources.ReviewResource;
import com.ezpark.web_service.reviews.interfaces.rest.resources.UpdateReviewResource;
import com.ezpark.web_service.reviews.interfaces.rest.transformers.CreateReviewCommandFromResourceAssembler;
import com.ezpark.web_service.reviews.interfaces.rest.transformers.ReviewResourceFromEntityAssembler;
import com.ezpark.web_service.reviews.interfaces.rest.transformers.UpdateReviewCommandFromResourceAssembler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(value = "/reviews")
public class ReviewController {
    private final ReviewCommandService reviewCommandService;
    private final ReviewQueryService reviewQueryService;

    public ReviewController(ReviewCommandService reviewCommandService, ReviewQueryService reviewQueryService) {
        this.reviewCommandService = reviewCommandService;
        this.reviewQueryService = reviewQueryService;
    }

    @PostMapping
    public ResponseEntity<ReviewResource> createReview(@RequestBody CreateReviewResource resource) {
        var createReviewCommand = CreateReviewCommandFromResourceAssembler.toCommandFromResource(resource);
        var review = reviewCommandService.handle(createReviewCommand)
                .map(ReviewResourceFromEntityAssembler::toResourceFromEntity);

        return review.map(r -> new ResponseEntity<>(r, HttpStatus.CREATED))
                .orElse(new ResponseEntity<>(HttpStatus.BAD_REQUEST));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReviewResource> updateReview(@PathVariable("id") Long id, @RequestBody UpdateReviewResource resource) {
        var updateReviewCommand = UpdateReviewCommandFromResourceAssembler.toCommandFromResource(id, resource);
        var updatedReview = reviewCommandService.handle(updateReviewCommand)
                .map(ReviewResourceFromEntityAssembler::toResourceFromEntity);

        return updatedReview.map(r -> new ResponseEntity<>(r, HttpStatus.OK))
                .orElse(new ResponseEntity<>(HttpStatus.BAD_REQUEST));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReview(@PathVariable("id") Long id) {
        var deleteReviewCommand = new DeleteReviewCommand(id);
        reviewCommandService.handle(deleteReviewCommand);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @GetMapping
    public ResponseEntity<List<ReviewResource>> getAllReviews() {
        var getAllReviewsQuery = new GetAllReviewsQuery();
        var reviewList = reviewQueryService.handle(getAllReviewsQuery)
                .stream()
                .map(ReviewResourceFromEntityAssembler::toResourceFromEntity)
                .toList();
        return new ResponseEntity<>(reviewList, HttpStatus.OK);
    }

    @GetMapping("/parking/{parkingId}")
    public ResponseEntity<List<ReviewResource>> getReviewsByParkingId(@PathVariable("parkingId") Long parkingId) {
        var getReviewsByParkingIdQuery = new GetAllReviewsByParkingIdQuery(parkingId);
        var reviews = reviewQueryService.handle(getReviewsByParkingIdQuery)
                .stream()
                .map(ReviewResourceFromEntityAssembler::toResourceFromEntity)
                .toList();
        return new ResponseEntity<>(reviews, HttpStatus.OK);
    }

    @GetMapping("/profile/{profileId}")
    public ResponseEntity<List<ReviewResource>> getReviewsByProfileId(@PathVariable("profileId") Long profileId) {
        var getReviewsByProfileIdQuery = new GetAllReviewsByProfileIdQuery(profileId);
        var reviews = reviewQueryService.handle(getReviewsByProfileIdQuery)
                .stream()
                .map(ReviewResourceFromEntityAssembler::toResourceFromEntity)
                .toList();
        return new ResponseEntity<>(reviews, HttpStatus.OK);
    }
}
