package br.com.agendafacil.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import br.com.agendafacil.model.Appointment;
import br.com.agendafacil.model.AppointmentStatus;

public record AppointmentResponse(
        Long id,
        String clientName,
        String clientContact,
        Long serviceId,
        String serviceName,
        LocalDate date,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        AppointmentStatus status,
        LocalDateTime createdAt,
        LocalDateTime cancelledAt) {

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(
                a.getId(),
                a.getClientName(),
                a.getClientContact(),
                a.getService().getId(),
                a.getService().getName(),
                a.getDate(),
                a.getStartTime(),
                a.getEndTime(),
                a.getStatus(),
                a.getCreatedAt(),
                a.getCancelledAt());
    }
}
