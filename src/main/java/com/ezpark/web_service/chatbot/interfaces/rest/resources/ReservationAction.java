package com.ezpark.web_service.chatbot.interfaces.rest.resources;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReservationAction {
    private String type = "OPEN_RESERVATION_MODAL";
    private Long parkingId;
    private String label;
}
