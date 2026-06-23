package com.ezpark.web_service.chatbot.application.tools;

import com.ezpark.web_service.chatbot.application.memory.ConversationMemory;
import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;
import com.ezpark.web_service.chatbot.infrastructure.context.ChatSessionContext;
import com.ezpark.web_service.parkings.domain.model.aggregates.Parking;
import com.ezpark.web_service.parkings.domain.model.queries.GetAllParkingQuery;
import com.ezpark.web_service.parkings.domain.services.ParkingQueryService;
import com.ezpark.web_service.reservations.domain.model.valueobject.ParkingId;
import com.ezpark.web_service.reservations.domain.model.valueobject.Status;
import com.ezpark.web_service.reservations.infrastructure.persistence.jpa.repositories.ReservationRepository;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.service.MemoryId;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class ParkingSearchTool {

    private final ParkingQueryService parkingQueryService;
    private final ReservationRepository reservationRepository;
    private final ConversationMemory conversationMemory;

    public ParkingSearchTool(ParkingQueryService parkingQueryService,
            ReservationRepository reservationRepository,
            ConversationMemory conversationMemory) {
        this.parkingQueryService = parkingQueryService;
        this.reservationRepository = reservationRepository;
        this.conversationMemory = conversationMemory;
    }

    @Tool("Busca estacionamientos disponibles según ubicación, fecha, hora de inicio y duración en horas")
    public String searchParkings(
            @P("Ubicación o término de búsqueda (ej: Miraflores, San Isidro, Lima)") String location,
            @P("Fecha en formato YYYY-MM-DD (ej: 2026-06-17)") String dateStr,
            @P("Hora de inicio en formato HH:MM (ej: 10:00 o 15:30)") String startTime,
            @P("Duración en horas (ej: 2)") Integer durationHours,
            @MemoryId String langChainSessionId) {
        String contextSessionId = ChatSessionContext.getSessionId();
        String sessionId = (contextSessionId != null) ? contextSessionId : langChainSessionId;

        System.out.println(">>> TOOL EJECUTADO REALMENTE EN JAVA: searchParkings");
        System.out.println("    Parámetros: location=" + location + ", dateStr=" + dateStr + ", startTime=" + startTime
                + ", durationHours=" + durationHours);
        System.out.println(">>> Context sessionId utilizado final: " + sessionId);

        LocalDate parsedDate;
        try {
            parsedDate = LocalDate.parse(dateStr.trim());
        } catch (Exception e) {
            return "Error: Formato de fecha inválido. Por favor, usa el formato YYYY-MM-DD (ej: 2026-06-17).";
        }

        LocalTime parsedStart;
        try {
            parsedStart = LocalTime.parse(startTime.trim());
        } catch (Exception e) {
            return "Error: Formato de hora de inicio inválido. Por favor, usa el formato HH:MM (ej: 10:00).";
        }

        if (durationHours == null || durationHours <= 0 || durationHours > 1) {
            durationHours = 1;
            System.out.println("Duración no válida o mayor a 1 hora. Usando 1 hora por defecto.");
        }

        LocalTime parsedEnd = parsedStart.plusHours(durationHours);

        List<Parking> allParkings = parkingQueryService.handle(new GetAllParkingQuery());
        String term = location == null ? "" : location.trim().toLowerCase();

        List<Status> blockedStatuses = List.of(Status.Approved, Status.InProgress, Status.Completed);

        List<Parking> matchedParkings = allParkings.stream()
                .filter(p -> p.getLocation() != null)
                .filter(p -> term.isEmpty() ||
                        (p.getLocation().getCity() != null && p.getLocation().getCity().toLowerCase().contains(term)) ||
                        (p.getLocation().getDistrict() != null
                                && p.getLocation().getDistrict().toLowerCase().contains(term))
                        ||
                        (p.getLocation().getStreet() != null
                                && p.getLocation().getStreet().toLowerCase().contains(term))
                        ||
                        (p.getLocation().getAddress() != null
                                && p.getLocation().getAddress().toLowerCase().contains(term)))
                .filter(p -> p.getSchedules() != null && p.getSchedules().stream()
                        .anyMatch(s -> s.getDay().equals(parsedDate) &&
                                (s.getStartTime().isBefore(parsedStart) || s.getStartTime().equals(parsedStart)) &&
                                (s.getEndTime().isAfter(parsedEnd) || s.getEndTime().equals(parsedEnd)) &&
                                Boolean.TRUE.equals(s.getIsAvailable())))
                .filter(p -> !reservationRepository.existsByOverlapWithStatus(
                        new ParkingId(p.getId()),
                        parsedDate,
                        parsedStart,
                        parsedEnd,
                        blockedStatuses))
                .collect(Collectors.toList());

        if (sessionId != null) {
            ConversationSession session = conversationMemory.getOrCreateSession(sessionId);
            Map<String, Object> criteria = new HashMap<>();
            criteria.put("location", location);
            criteria.put("dateStr", dateStr);
            criteria.put("startTime", startTime);
            criteria.put("durationHours", durationHours);
            session.setLastSearchCriteria(criteria);
            session.setLastSearchResults(matchedParkings);
            conversationMemory.saveSession(session);
        }

        System.out.println("    Parkings encontrados después de filtrar: " + matchedParkings.size());

        if (matchedParkings.isEmpty()) {
            return "No encontré estacionamientos disponibles en '" + location +
                    "' para el " + dateStr + " desde las " + startTime + " por " + durationHours + " horas.";
        }

        StringBuilder responseBuilder = new StringBuilder("Estacionamientos disponibles:\n");
        for (int i = 0; i < matchedParkings.size(); i++) {
            Parking p = matchedParkings.get(i);
            responseBuilder.append(String.format(
                    "%d. ID: %d | Dirección: %s, %s, %s | Precio por hora: S/.%.2f | Espacios: %d | Descripción: %s\n",
                    i + 1,
                    p.getId(),
                    p.getLocation().getAddress(),
                    p.getLocation().getDistrict(),
                    p.getLocation().getCity(),
                    p.getPrice(),
                    p.getSpace(),
                    p.getDescription() != null ? p.getDescription() : "Sin descripción"));
        }
        return responseBuilder.toString();
    }
}
