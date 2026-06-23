package com.ezpark.web_service.chatbot.infrastructure.context;

public class ChatSessionContext {
    private static final ThreadLocal<String> CURRENT_SESSION_ID = new ThreadLocal<>();

    public static void setSessionId(String sessionId) {
        CURRENT_SESSION_ID.set(sessionId);
    }

    public static String getSessionId() {
        return CURRENT_SESSION_ID.get();
    }

    public static void clear() {
        CURRENT_SESSION_ID.remove();
    }
}
