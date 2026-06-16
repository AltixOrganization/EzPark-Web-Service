package com.ezpark.web_service.chatbot.application.memory;

import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;

public interface ConversationMemory {
    ConversationSession getOrCreateSession(String sessionId);

    void saveSession(ConversationSession session);

    void cleanExpiredSessions(long expirationMillis);
}
