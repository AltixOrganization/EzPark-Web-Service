package com.ezpark.web_service.reviews.domain.model.aggregate;

import com.ezpark.web_service.reviews.domain.model.commands.CreateReviewCommand;
import com.ezpark.web_service.reviews.domain.model.commands.UpdateReviewCommand;
import com.ezpark.web_service.reviews.domain.model.valueobject.ParkingId;
import com.ezpark.web_service.reviews.domain.model.valueobject.ProfileId;
import com.ezpark.web_service.shared.domain.model.aggregates.AuditableAbstractAggregateRoot;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@Data
@Entity
@NoArgsConstructor
@Table(name = "reviews")
public class Review extends AuditableAbstractAggregateRoot<Review> {
    private Integer rating;
    private String comment;

    @Embedded
    private ParkingId parkingId;
    @Embedded
    private ProfileId profileId;

    public Review(CreateReviewCommand command) {
        this.rating = command.rating();
        this.comment = command.comment();
        this.parkingId = new ParkingId(command.parkingId());
        this.profileId = new ProfileId(command.profileId());
    }

    public Review update(UpdateReviewCommand command) {
        this.rating = command.rating();
        this.comment = command.comment();
        return this;
    }
}
