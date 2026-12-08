package br.com.agendafacil.controller;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.agendafacil.dto.AppointmentRequest;
import br.com.agendafacil.dto.AppointmentResponse;
import br.com.agendafacil.dto.AvailabilityResponse;
import br.com.agendafacil.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/appointments")
@Tag(name = "Agendamentos")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @Operation(summary = "RF02 - Realizar agendamento")
    public ResponseEntity<AppointmentResponse> create(@Valid @RequestBody AppointmentRequest request) {
        AppointmentResponse body = AppointmentResponse.from(appointmentService.create(request));
        return ResponseEntity.created(URI.create("/appointments/" + body.id())).body(body);
    }

    @GetMapping
    @Operation(summary = "RF03 - Consultar agendamentos (filtro opcional por data)")
    public List<AppointmentResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.list(date).stream().map(AppointmentResponse::from).toList();
    }

    @GetMapping("/availability")
    @Operation(summary = "RF05 - Consultar horários disponíveis de um serviço em uma data")
    public AvailabilityResponse availability(
            @RequestParam Long serviceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.availability(serviceId, date);
    }

    @GetMapping("/{id}")
    @Operation(summary = "RF03 - Consultar um agendamento específico")
    public AppointmentResponse get(@PathVariable Long id) {
        return AppointmentResponse.from(appointmentService.findById(id));
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "RF04 - Cancelar agendamento")
    public AppointmentResponse cancel(@PathVariable Long id) {
        return AppointmentResponse.from(appointmentService.cancel(id));
    }
}
