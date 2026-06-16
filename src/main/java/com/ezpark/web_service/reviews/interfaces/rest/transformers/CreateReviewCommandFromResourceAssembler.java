package com.ezpark.web_service.reviews.interfaces.rest.transformers;

import com.ezpark.web_service.reviews.domain.model.commands.CreateReviewCommand;
import com.ezpark.web_service.reviews.interfaces.rest.resources.CreateReviewResource;

public class CreateReviewCommandFromResourceAssembler {
    public static CreateReviewCommand toCommandFromResource(CreateReviewResource resource) {
        return new CreateReviewCommand(
                resource.rating(),
                resource.comment(),
                resource.parkingId(),
                resource.profileId()
        );
    }
}
