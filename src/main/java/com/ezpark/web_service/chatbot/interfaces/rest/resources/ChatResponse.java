package com.ezpark.web_service.chatbot.interfaces.rest.resources;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {
    private String reply;
    private ReservationAction action;

    public ChatResponse(String reply) {
        this.reply = reply;
        this.action = null;
    }
}
