package com.ezpark.web_service.chatbot.application.tools;

import com.ezpark.web_service.chatbot.application.memory.ConversationMemory;
import com.ezpark.web_service.chatbot.domain.model.aggregates.ConversationSession;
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
import org.springframework.transaction.annotation.Transactional;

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

    // Cambiado a la anotación Tool de LangChain4j
    @Tool("Busca estacionamientos disponibles según ubicación, fecha, hora de inicio y duración en horas")
    public String buscarEstacionamientos(
            @P("Ubicación o término de búsqueda (ej: Miraflores, San Isidro, Lima)") String ubicacion,
            @P("Fecha en formato YYYY-MM-DD (ej: 2026-06-17)") String fecha,
            @P("Hora de inicio en formato HH:MM (ej: 10:00 o 15:30)") String horaInicio,
            @P("Duración en horas (ej: 2)") Integer duracionHoras,
            @MemoryId String sessionId // LangChain4j inyecta automáticamente el ID de la sesión actual aquí
    ) {
        System.out.println(">>> TOOL EJECUTADO REALMENTE EN JAVA: buscarEstacionamientos");
        System.out.println("    Parámetros: ubicacion=" + ubicacion + ", fecha=" + fecha +
                ", hora=" + horaInicio + ", duracion=" + duracionHoras);
        LocalDate date;
        try {
            date = LocalDate.parse(fecha.trim());
        } catch (Exception e) {
            return "Error: Formato de fecha inválido. Por favor, usa el formato YYYY-MM-DD (ej: 2026-06-17).";
        }

        LocalTime start;
        try {
            start = LocalTime.parse(horaInicio.trim());
        } catch (Exception e) {
            return "Error: Formato de hora de inicio inválido. Por favor, usa el formato HH:MM (ej: 10:00).";
        }

        if (duracionHoras == null || duracionHoras <= 0) {
            return "Error: La duración debe ser un número entero de horas mayor a 0.";
        }

        LocalTime end = start.plusHours(duracionHoras);

        List<Parking> allParkings = parkingQueryService.handle(new GetAllParkingQuery());
        String term = ubicacion == null ? "" : ubicacion.trim().toLowerCase();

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
                        .anyMatch(s -> s.getDay().equals(date) &&
                                (s.getStartTime().isBefore(start) || s.getStartTime().equals(start)) &&
                                (s.getEndTime().isAfter(end) || s.getEndTime().equals(end)) &&
                                Boolean.TRUE.equals(s.getIsAvailable())))
                .filter(p -> !reservationRepository.existsByOverlapWithStatus(
                        new ParkingId(p.getId()),
                        date,
                        start,
                        end,
                        blockedStatuses))
                .collect(Collectors.toList());

        // Guardar directamente usando el sessionId inyectado por LangChain4j
        if (sessionId != null) {
            ConversationSession session = conversationMemory.getOrCreateSession(sessionId);
            Map<String, Object> criteria = new HashMap<>();
            criteria.put("ubicacion", ubicacion);
            criteria.put("fecha", fecha);
            criteria.put("horaInicio", horaInicio);
            criteria.put("duracionHoras", duracionHoras);
            session.setLastSearchCriteria(criteria);
            session.setLastSearchResults(matchedParkings);
            conversationMemory.saveSession(session);
        }

        System.out.println("    Parkings encontrados después de filtrar: " + matchedParkings.size());

        if (matchedParkings.isEmpty()) {
            return "No encontré estacionamientos disponibles en '" + ubicacion +
                    "' para el " + fecha + " desde las " + horaInicio + " por " + duracionHoras + " horas.";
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
