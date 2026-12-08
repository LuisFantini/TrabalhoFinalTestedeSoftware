package br.com.agendafacil.config;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import br.com.agendafacil.model.ServiceOffering;
import br.com.agendafacil.repository.ServiceOfferingRepository;

/**
 * Cadastra o catálogo inicial de serviços (RF01) quando o banco está vazio.
 */
@Component
public class DataLoader implements CommandLineRunner {

    private final ServiceOfferingRepository serviceRepository;

    public DataLoader(ServiceOfferingRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @Override
    public void run(String... args) {
        if (serviceRepository.count() > 0) {
            return;
        }
        serviceRepository.saveAll(List.of(
                new ServiceOffering("Corte de cabelo", "Corte masculino ou feminino com lavagem", new BigDecimal("45.00"), 30),
                new ServiceOffering("Barba", "Barba feita com toalha quente", new BigDecimal("30.00"), 30),
                new ServiceOffering("Manicure", "Cuidados com as unhas das mãos", new BigDecimal("40.00"), 60),
                new ServiceOffering("Massagem relaxante", "Massagem corporal relaxante", new BigDecimal("120.00"), 90)));
    }
}
