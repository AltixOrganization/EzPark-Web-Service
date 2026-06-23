package com.ezpark.web_service.chatbot.application.tools;

import com.ezpark.web_service.chatbot.application.memory.ConversationMemory;
import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;
import com.ezpark.web_service.chatbot.infrastructure.context.ChatSessionContext;
import com.ezpark.web_service.parkings.domain.model.aggregates.Parking;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SelectParkingTool {

    private static final Logger LOGGER = LoggerFactory.getLogger(SelectParkingTool.class);
    private final ConversationMemory conversationMemory;

    public SelectParkingTool(ConversationMemory conversationMemory) {
        this.conversationMemory = conversationMemory;
    }

    @Tool("Selecciona un estacionamiento de los resultados de la última búsqueda usando su número de índice (ej: 1, 2, 3)")
    public String selectParkingByIndex(@P("Número o índice del parking en la lista (ej: 1)") Integer index) {
        String sessionId = ChatSessionContext.getSessionId();
        LOGGER.info(">>> TOOL EJECUTADO REALMENTE EN JAVA: selectParkingByIndex");
        LOGGER.info("    Parámetro: index={}, sessionId={}", index, sessionId);

        if (sessionId == null) {
            LOGGER.error("    Error: No se pudo obtener la sesión actual desde ChatSessionContext.");
            return "Error: No se pudo determinar la sesión de chat actual.";
        }

        ConversationSession session = conversationMemory.getOrCreateSession(sessionId);
        List<Parking> lastResults = session.getLastSearchResults();

        if (lastResults == null || lastResults.isEmpty()) {
            LOGGER.warn("    Intento de selección en una búsqueda vacía.");
            return "No hay estacionamientos disponibles en la última búsqueda para seleccionar. Primero debes realizar una búsqueda.";
        }

        int totalResults = lastResults.size();
        if (index == null || index < 1 || index > totalResults) {
            LOGGER.warn("    Índice fuera de rango: recibido={}, total={}", index, totalResults);
            return "Número inválido. Elige un número entre 1 y " + totalResults + ".";
        }

        Parking selectedParking = lastResults.get(index - 1);
        session.setSelectedParkingId(selectedParking.getId());
        conversationMemory.saveSession(session);

        String address = (selectedParking.getLocation() != null && selectedParking.getLocation().getAddress() != null)
                ? selectedParking.getLocation().getAddress()
                : "la dirección indicada";

        LOGGER.info("    Seleccionado exitosamente: parkingId={}, dirección={}", selectedParking.getId(), address);

        return "Has seleccionado el estacionamiento en " + address + ". Prepárate para reservar.";
    }
}
