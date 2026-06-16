package com.ezpark.web_service.chatbot.application;

import com.ezpark.web_service.chatbot.application.memory.ConversationMemory;
import com.ezpark.web_service.chatbot.application.tools.ParkingSearchTool;
import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;
import com.ezpark.web_service.chatbot.interfaces.rest.resources.ChatResponse;
import com.ezpark.web_service.parkings.domain.model.aggregates.Parking;

// IMPORTACIONES DE LANGCHAIN4J
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.memory.ChatMemory;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ChatbotService {

    private final GoogleAiGeminiChatModel chatModel;
    private final ConversationMemory conversationMemory;
    private final ParkingSearchTool parkingSearchTool;

    interface ParkingAgent {
        @SystemMessage("""
                Eres EzPark Bot, un asistente virtual para la plataforma EzPark en Perú.
                Tu tarea principal es ayudar a los usuarios a encontrar estacionamientos disponibles.

                Para cumplir con tu tarea, tienes acceso a herramientas conectadas al sistema que buscan estacionamientos en tiempo real.
                Cuando un usuario te solicite buscar, encontrar o consultar la disponibilidad de un parqueo,
                debes utilizar tus herramientas automáticamente para obtener la información verídica.

                CONTEXTO DE TIEMPO CRÍTICO:
                La fecha de HOY es: {{currentDate}}.
                Utiliza este dato como referencia para calcular la fecha exacta en formato estricto 'YYYY-MM-DD'
                cuando el usuario hable en términos relativos (ej: "hoy", "mañana", "este viernes").

                Si las herramientas no devuelven resultados, infórmaselo al usuario con amabilidad, pero nunca inventes datos.
                Responde en español de manera clara, amigable y estructurada.
                        """)
        String chat(
                @MemoryId String sessionId,
                @dev.langchain4j.service.UserMessage String userMessage,
                @V("currentDate") String currentDate);
    }

    public ChatbotService(GoogleAiGeminiChatModel chatModel,
            ConversationMemory conversationMemory,
            ParkingSearchTool parkingSearchTool) {
        this.chatModel = chatModel;
        this.conversationMemory = conversationMemory;
        this.parkingSearchTool = parkingSearchTool;
    }

    public ChatResponse processMessage(String sessionId, String userMessage) {
        String activeSessionId = sessionId;
        if (activeSessionId == null || activeSessionId.trim().isEmpty()
                || "opcional".equalsIgnoreCase(activeSessionId.trim())) {
            activeSessionId = UUID.randomUUID().toString();
        }

        // Aquí el lambda (id -> ...) ahora encajará perfectamente porque el constructor
        // acepta Object
        ParkingAgent agent = AiServices.builder(ParkingAgent.class)
                .chatLanguageModel(chatModel)
                .tools(parkingSearchTool)
                .chatMemoryProvider(id -> new DomainChatMemoryBridge(id, conversationMemory, this))
                .build();

        String todayStr = LocalDate.now().toString();

        String reply = agent.chat(activeSessionId, userMessage, todayStr);

        return new ChatResponse(reply);
    }

    public String formatLastSearchResults(List<Parking> parkings) {
        if (parkings == null || parkings.isEmpty()) {
            return "Ninguno (no se han realizado búsquedas previas en esta sesión).";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parkings.size(); i++) {
            Parking p = parkings.get(i);
            sb.append(String.format("[%d] ID: %d, Dirección: %s, Precio/Hora: S/.%.2f; ",
                    i + 1, p.getId(), p.getLocation().getAddress(), p.getPrice()));
        }
        return sb.toString();
    }
}

// 4. CLASE PUENTE AJUSTADA A LA API DE LANGCHAIN4J
class DomainChatMemoryBridge implements ChatMemory {

    private final Object sessionId;
    private final ConversationMemory conversationMemory;
    // Usamos una memoria interna de LangChain4j para manejar la complejidad de los
    // Tools
    private final ChatMemory internalMemory;

    public DomainChatMemoryBridge(Object sessionId, ConversationMemory conversationMemory,
            ChatbotService chatbotService) {
        this.sessionId = sessionId;
        this.conversationMemory = conversationMemory;

        // Creamos una memoria temporal en memoria que retenga hasta 50 mensajes de todo
        // tipo (incluido herramientas)
        this.internalMemory = dev.langchain4j.memory.chat.MessageWindowChatMemory.withMaxMessages(50);

        // Sincronizamos e hidratamos el historial de tu dominio hacia la memoria
        // interna de LangChain4j al iniciar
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
        // Retorna la lista completa y exacta que LangChain4j y Gemini necesitan para
        // los Tools
        return this.internalMemory.messages();
    }

    @Override
    public void add(dev.langchain4j.data.message.ChatMessage message) {
        // 1. Guardamos siempre en la memoria interna técnica para no romper el flujo de
        // LangChain4j
        this.internalMemory.add(message);

        // 2. Solo guardamos en tu base de datos/dominio los mensajes que tengan texto
        // legible (Negocio)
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