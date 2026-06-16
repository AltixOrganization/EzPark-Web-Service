package com.ezpark.web_service.chatbot.interfaces.rest;

import com.ezpark.web_service.chatbot.application.ChatbotService;
import com.ezpark.web_service.chatbot.interfaces.rest.resources.ChatRequest;
import com.ezpark.web_service.chatbot.interfaces.rest.resources.ChatResponse;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/chatbot")
@PreAuthorize("permitAll()")
public class ChatbotController {

    private final ChatbotService chatbotService;

    public ChatbotController(ChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping
    public ChatResponse chat(@RequestBody ChatRequest request) {
        if (request.getMessage() == null || request.getMessage().isBlank()) {
            return new ChatResponse("Por favor, envía un mensaje válido.");
        }

        return chatbotService.processMessage(request.getSessionId(), request.getMessage());
    }
}