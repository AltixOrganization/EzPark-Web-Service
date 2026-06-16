package com.ezpark.web_service.reviews.interfaces.rest.transformers;

import com.ezpark.web_service.reviews.domain.model.commands.UpdateReviewCommand;
import com.ezpark.web_service.reviews.interfaces.rest.resources.UpdateReviewResource;

public class UpdateReviewCommandFromResourceAssembler {
    public static UpdateReviewCommand toCommandFromResource(Long reviewId, UpdateReviewResource resource) {
        return new UpdateReviewCommand(
                reviewId,
                resource.rating(),
                resource.comment()
        );
    }
}
