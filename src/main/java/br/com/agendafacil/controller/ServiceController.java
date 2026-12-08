package br.com.agendafacil.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.agendafacil.dto.ServiceResponse;
import br.com.agendafacil.repository.ServiceOfferingRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/services")
@Tag(name = "Serviços")
public class ServiceController {

    private final ServiceOfferingRepository serviceRepository;

    public ServiceController(ServiceOfferingRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @GetMapping
    @Operation(summary = "RF01 - Consultar serviços disponíveis")
    public List<ServiceResponse> list() {
        return serviceRepository.findAll().stream().map(ServiceResponse::from).toList();
    }
}
