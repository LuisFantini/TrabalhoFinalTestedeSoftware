package br.com.agendafacil.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

public record AvailabilityResponse(
        Long serviceId,
        String serviceName,
        int durationMinutes,
        LocalDate date,
        @JsonFormat(pattern = "HH:mm") List<LocalTime> availableTimes) {
}
