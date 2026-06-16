package com.ezpark.web_service.chatbot.application.memory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InMemoryConversationMemory implements ConversationMemory {

    private final ConcurrentHashMap<String, ConversationSession> sessions = new ConcurrentHashMap<>();

    @Override
    public ConversationSession getOrCreateSession(String sessionId) {
        return sessions.computeIfAbsent(sessionId, id -> new ConversationSession(id));
    }

    @Override
    public void saveSession(ConversationSession session) {
        if (session != null && session.getSessionId() != null) {
            session.updateLastActivity();
            sessions.put(session.getSessionId(), session);
        }
    }

    @Override
    public void cleanExpiredSessions(long expirationMillis) {
        LocalDateTime threshold = LocalDateTime.now().minus(expirationMillis, ChronoUnit.MILLIS);
        sessions.entrySet().removeIf(entry -> entry.getValue().getLastActivity().isBefore(threshold));
    }

    // Cada 30 minutos se ejecuta para limpiar sesiones inactivas por más de 30
    // minutos
    @Scheduled(fixedRate = 1800000)
    public void cleanExpiredSessionsJob() {
        cleanExpiredSessions(1800000);
    }
}
