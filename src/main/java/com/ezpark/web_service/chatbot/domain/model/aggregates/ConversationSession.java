package com.ezpark.web_service.chatbot.domain.model.aggregates;

import com.ezpark.web_service.chatbot.domain.model.valueobjects.ChatMessage;
import com.ezpark.web_service.parkings.domain.model.aggregates.Parking;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@AllArgsConstructor
public class ConversationSession {
    private String sessionId;
    private List<ChatMessage> history;
    private List<Parking> lastSearchResults;
    private Map<String, Object> lastSearchCriteria;
    private LocalDateTime lastActivity;
    private Long selectedParkingId;
    private transient boolean searchPerformedThisTurn;

    public ConversationSession(String sessionId) {
        this.sessionId = sessionId;
        this.history = new ArrayList<>();
        this.lastSearchResults = new ArrayList<>();
        this.lastSearchCriteria = new HashMap<>();
        this.lastActivity = LocalDateTime.now();
        this.searchPerformedThisTurn = false;
    }

    public void addMessage(ChatMessage message) {
        this.history.add(message);
        // Mantener últimos 20 mensajes para evitar sobrecargar el prompt
        if (this.history.size() > 20) {
            this.history.remove(0);
        }
        updateLastActivity();
    }

    public void updateLastActivity() {
        this.lastActivity = LocalDateTime.now();
    }

    public void setLastSearchResults(List<Parking> results) {
        this.lastSearchResults = results != null ? results : new ArrayList<>();
        this.searchPerformedThisTurn = true;
        updateLastActivity();
    }

    public void setLastSearchCriteria(Map<String, Object> criteria) {
        this.lastSearchCriteria = criteria != null ? criteria : new HashMap<>();
        updateLastActivity();
    }
}
