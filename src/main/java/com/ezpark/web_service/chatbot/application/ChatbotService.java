package com.ezpark.web_service.chatbot.application;

import com.ezpark.web_service.chatbot.application.memory.ConversationMemory;
import com.ezpark.web_service.chatbot.application.tools.ParkingSearchTool;
import com.ezpark.web_service.chatbot.application.tools.SelectParkingTool;
import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;
import com.ezpark.web_service.chatbot.infrastructure.context.ChatSessionContext;
import com.ezpark.web_service.chatbot.infrastructure.memory.DomainChatMemoryBridge;
import com.ezpark.web_service.chatbot.interfaces.rest.resources.ChatResponse;
import com.ezpark.web_service.chatbot.interfaces.rest.resources.ReservationAction;
import com.ezpark.web_service.parkings.domain.model.aggregates.Parking;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.V;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ChatbotService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatbotService.class);

    private final GoogleAiGeminiChatModel chatModel;
    private final ConversationMemory conversationMemory;
    private final ParkingSearchTool parkingSearchTool;
    private final SelectParkingTool selectParkingTool;

    interface ParkingAgent {
        @SystemMessage("""
                Eres EzPark Bot, un asistente virtual amable y cercano para la plataforma EzPark en Perú.
                Tu misión es ayudar a los usuarios a encontrar estacionamientos disponibles de forma rápida y sencilla.

                **REGLAS DE ORO:**
                1. Siempre que el usuario te pida buscar estacionamientos, DEBES usar la herramienta 'searchParkings' para obtener información real. Nunca inventes disponibilidad.
                2. Cuando el usuario escriba un número (ej. "1" o "2"), DEBES usar la herramienta 'selectParkingByIndex' para confirmar la selección y actualizar el botón.
                3. NUNCA preguntes por horas, vehículos, fechas ni confirmaciones de reserva. Eso se hace en el formulario que aparece al hacer clic en el botón 'Reservar'.
                4. Si no hay resultados, sugiere alternativas (cambiar zona u horario) y termina la conversación.

                **CONTEXTO DE TIEMPO:** La fecha de HOY es: {{currentDate}}. Usa este dato para interpretar "hoy", "mañana", "este viernes", etc.

                **INSTRUCCIONES DE RESPUESTA (tono amigable y claro):**
                - Cuando muestres resultados, preséntalos en una lista numerada con dirección y precio.
                - Luego, añade esta frase exacta:
                  "El botón 'Reservar' corresponde a la primera opción. Si quieres elegir otra, solo escribe su número (ej. '2') y el botón se actualizará."
                - Cuando el usuario escriba un número y se seleccione, responde con entusiasmo:
                  "¡Perfecto! Has elegido [dirección]. Ahora haz clic en el botón 'Reservar' para continuar."
                - Si no hay disponibilidad, sé empático y ofrécele alternativas:
                  "Vaya, no encontré disponibilidad en [ubicación] para [fecha/hora]. ¿Te gustaría probar en otra zona u horario? Estoy aquí para ayudarte."

                **MUY IMPORTANTE:**
                - No uses frases como "elige un número y luego haz clic". El botón ya está visible, solo hay que escribir el número para cambiar de opción.
                - Responde siempre en español, con un tono cálido y cercano.
                """)
        String chat(
                @MemoryId String sessionId,
                @dev.langchain4j.service.UserMessage String userMessage,
                @V("currentDate") String currentDate);
    }

    public ChatbotService(GoogleAiGeminiChatModel chatModel,
            ConversationMemory conversationMemory,
            ParkingSearchTool parkingSearchTool,
            SelectParkingTool selectParkingTool) {
        this.chatModel = chatModel;
        this.conversationMemory = conversationMemory;
        this.parkingSearchTool = parkingSearchTool;
        this.selectParkingTool = selectParkingTool;
    }

    public ChatResponse processMessage(String sessionId, String userMessage) {
        String activeSessionId = sessionId;
        if (activeSessionId == null || activeSessionId.trim().isEmpty()
                || "opcional".equalsIgnoreCase(activeSessionId.trim())) {
            activeSessionId = UUID.randomUUID().toString();
        }

        ChatSessionContext.setSessionId(activeSessionId);

        try {
            ConversationSession session = conversationMemory.getOrCreateSession(activeSessionId);
            session.setSelectedParkingId(null);
            session.setSearchPerformedThisTurn(false);
            conversationMemory.saveSession(session);

            ParkingAgent agent = AiServices.builder(ParkingAgent.class)
                    .chatLanguageModel(chatModel)
                    .tools(parkingSearchTool, selectParkingTool)
                    .chatMemoryProvider(id -> new DomainChatMemoryBridge(id, conversationMemory, this))
                    .build();

            String todayStr = LocalDate.now().toString();
            System.out.println(">>> activeSessionId = " + activeSessionId);

            String reply = agent.chat(activeSessionId, userMessage, todayStr);

            ConversationSession updatedSession = conversationMemory.getOrCreateSession(activeSessionId);
            List<Parking> lastResults = updatedSession.getLastSearchResults();
            Long selectedId = updatedSession.getSelectedParkingId();

            ReservationAction action = null;
            if (lastResults != null && !lastResults.isEmpty()) {
                boolean selectionMade = (selectedId != null);
                boolean searchMade = updatedSession.isSearchPerformedThisTurn();

                if (selectionMade || searchMade) {
                    Parking chosenParking = null;
                    if (selectionMade) {
                        LOGGER.info("Using selectedParkingId={} for building action", selectedId);
                        chosenParking = lastResults.stream()
                                .filter(p -> p.getId().equals(selectedId))
                                .findFirst()
                                .orElse(null);
                    }

                    if (chosenParking == null) {
                        LOGGER.info(
                                "No selectedParkingId match found or it is null. Using first search result as default.");
                        chosenParking = lastResults.get(0);
                    }

                    String address = (chosenParking.getLocation() != null
                            && chosenParking.getLocation().getAddress() != null)
                                    ? chosenParking.getLocation().getAddress()
                                    : "este estacionamiento";

                    action = new ReservationAction("OPEN_RESERVATION_MODAL", chosenParking.getId(),
                            "Reservar: " + address);
                    LOGGER.info("Structured ReservationAction built and sent for parkingId={}: {}",
                            chosenParking.getId(),
                            action);
                }
            }

            if (updatedSession.getSelectedParkingId() != null) {
                updatedSession.setSelectedParkingId(null);
                conversationMemory.saveSession(updatedSession);
                LOGGER.info("Cleared selectedParkingId in session.");
            }

            ChatResponse response = new ChatResponse(reply);
            response.setAction(action);
            return response;

        } finally {
            ChatSessionContext.clear();
        }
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