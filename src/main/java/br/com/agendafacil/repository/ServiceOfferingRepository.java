package br.com.agendafacil.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.agendafacil.model.ServiceOffering;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, Long> {
}
