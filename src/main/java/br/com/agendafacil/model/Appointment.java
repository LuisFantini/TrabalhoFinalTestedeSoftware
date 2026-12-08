package br.com.agendafacil.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Agendamento de um serviço para um cliente (RF02).
 */
@Entity
@Table(name = "appointments", indexes = @Index(name = "idx_appointment_date_status", columnList = "appointment_date,status"))
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_name", nullable = false)
    private String clientName;

    @Column(name = "client_contact", nullable = false)
    private String clientContact;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private ServiceOffering service;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    protected Appointment() {
    }

    public Appointment(String clientName, String clientContact, ServiceOffering service,
                       LocalDate date, LocalTime startTime, LocalDateTime createdAt) {
        this.clientName = clientName;
        this.clientContact = clientContact;
        this.service = service;
        this.date = date;
        this.startTime = startTime;
        this.endTime = startTime.plusMinutes(service.getDurationMinutes());
        this.status = AppointmentStatus.ATIVO;
        this.createdAt = createdAt;
    }

    /** Verifica se o intervalo [start, end) deste agendamento se sobrepõe ao intervalo informado (RN04). */
    public boolean overlaps(LocalTime otherStart, LocalTime otherEnd) {
        return startTime.isBefore(otherEnd) && otherStart.isBefore(endTime);
    }

    public boolean isActive() {
        return status == AppointmentStatus.ATIVO;
    }

    public void cancel(LocalDateTime when) {
        this.status = AppointmentStatus.CANCELADO;
        this.cancelledAt = when;
    }

    public Long getId() {
        return id;
    }

    public String getClientName() {
        return clientName;
    }

    public String getClientContact() {
        return clientContact;
    }

    public ServiceOffering getService() {
        return service;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }
}
