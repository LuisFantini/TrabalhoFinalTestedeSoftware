package br.com.agendafacil.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.agendafacil.model.Appointment;
import br.com.agendafacil.model.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /** Usado na verificação de conflitos (RN04) e na consulta de disponibilidade (RF05). */
    List<Appointment> findByDateAndStatus(LocalDate date, AppointmentStatus status);

    List<Appointment> findByDateOrderByStartTime(LocalDate date);
}
