package com.ezpark.web_service.chatbot.infrastructure.memory;

import com.ezpark.web_service.chatbot.application.ChatbotService;
import com.ezpark.web_service.chatbot.application.memory.ConversationMemory;
import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;

import java.time.Instant;
import java.util.List;

public class DomainChatMemoryBridge implements ChatMemory {

    private final Object sessionId;
    private final ConversationMemory conversationMemory;
    private final ChatMemory internalMemory;

    public DomainChatMemoryBridge(Object sessionId, ConversationMemory conversationMemory,
            ChatbotService chatbotService) {
        this.sessionId = sessionId;
        this.conversationMemory = conversationMemory;

        this.internalMemory = dev.langchain4j.memory.chat.MessageWindowChatMemory.withMaxMessages(50);

        ConversationSession session = conversationMemory.getOrCreateSession(String.valueOf(sessionId));
        for (com.ezpark.web_service.chatbot.domain.model.valueobjects.ChatMessage msg : session.getHistory()) {
            if ("user".equalsIgnoreCase(msg.getRole())) {
                this.internalMemory.add(UserMessage.from(msg.getContent()));
            } else if ("assistant".equalsIgnoreCase(msg.getRole())) {
                this.internalMemory.add(AiMessage.from(msg.getContent()));
            }
        }
    }

    @Override
    public Object id() {
        return this.sessionId;
    }

    @Override
    public List<dev.langchain4j.data.message.ChatMessage> messages() {
        return this.internalMemory.messages();
    }

    @Override
    public void add(dev.langchain4j.data.message.ChatMessage message) {
        this.internalMemory.add(message);

        ConversationSession session = conversationMemory.getOrCreateSession(String.valueOf(sessionId));

        if (message instanceof UserMessage userMessage) {
            session.addMessage(new com.ezpark.web_service.chatbot.domain.model.valueobjects.ChatMessage(
                    "user", userMessage.singleText(), Instant.now()));
            conversationMemory.saveSession(session);
        } else if (message instanceof AiMessage aiMessage && aiMessage.text() != null) {
            session.addMessage(new com.ezpark.web_service.chatbot.domain.model.valueobjects.ChatMessage(
                    "assistant", aiMessage.text(), Instant.now()));
            conversationMemory.saveSession(session);
        }
    }

    @Override
    public void clear() {
        this.internalMemory.clear();
    }
}
