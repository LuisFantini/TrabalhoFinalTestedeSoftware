package br.com.agendafacil.dto;

import java.math.BigDecimal;

import br.com.agendafacil.model.ServiceOffering;

public record ServiceResponse(Long id, String name, String description, BigDecimal price, int durationMinutes) {

    public static ServiceResponse from(ServiceOffering s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDescription(), s.getPrice(), s.getDurationMinutes());
    }
}
