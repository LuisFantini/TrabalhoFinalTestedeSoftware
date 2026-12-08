package br.com.agendafacil.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados enviados para realizar um agendamento (RF02).
 * As anotações de validação implementam a RN01 (nome e contato obrigatórios).
 */
public record AppointmentRequest(
        @Schema(example = "Maria Silva")
        @NotBlank(message = "RN01: o nome do cliente é obrigatório")
        @Size(max = 100, message = "o nome do cliente deve ter no máximo 100 caracteres")
        String clientName,

        @Schema(example = "(11) 99999-0000")
        @NotBlank(message = "RN01: o contato do cliente é obrigatório")
        @Size(max = 100, message = "o contato do cliente deve ter no máximo 100 caracteres")
        String clientContact,

        @Schema(example = "1")
        @NotNull(message = "o serviço é obrigatório")
        Long serviceId,

        @Schema(example = "2030-01-15")
        @NotNull(message = "a data é obrigatória")
        LocalDate date,

        @Schema(type = "string", example = "10:00")
        @JsonFormat(pattern = "HH:mm")
        @NotNull(message = "o horário é obrigatório")
        LocalTime time) {
}
