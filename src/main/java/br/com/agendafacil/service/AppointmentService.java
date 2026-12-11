package br.com.agendafacil.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.agendafacil.dto.AppointmentRequest;
import br.com.agendafacil.dto.AvailabilityResponse;
import br.com.agendafacil.exception.BusinessRuleException;
import br.com.agendafacil.exception.ConflictException;
import br.com.agendafacil.exception.NotFoundException;
import br.com.agendafacil.model.Appointment;
import br.com.agendafacil.model.AppointmentStatus;
import br.com.agendafacil.model.ServiceOffering;
import br.com.agendafacil.repository.AppointmentRepository;
import br.com.agendafacil.repository.ServiceOfferingRepository;

/**
 * Regras de negócio dos agendamentos.
 *
 * <p>Decisões da equipe:
 * <ul>
 *   <li>O estabelecimento tem um único profissional: dois agendamentos ativos não podem se sobrepor,
 *       mesmo que sejam de serviços diferentes (RN04).</li>
 *   <li>Horário de funcionamento: 08:00 às 18:00. O agendamento precisa começar e terminar dentro dele (RN08).</li>
 *   <li>A disponibilidade é oferecida em intervalos de 30 minutos.</li>
 * </ul>
 */
@Service
public class AppointmentService {

    public static final LocalTime OPENING = LocalTime.of(8, 0);
    public static final LocalTime CLOSING = LocalTime.of(18, 0);
    public static final int SLOT_MINUTES = 30;

    private final AppointmentRepository appointmentRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final boolean lockEnabled;

    /**
     * Serializa a criação de agendamentos: a verificação de conflito e a gravação precisam acontecer
     * juntas, senão duas requisições simultâneas podem reservar o mesmo horário (ver Fault Injection FI-05).
     */
    private final ReentrantLock creationLock = new ReentrantLock(true);

    public AppointmentService(AppointmentRepository appointmentRepository,
                              ServiceOfferingRepository serviceRepository,
                              Clock clock,
                              PlatformTransactionManager transactionManager,
                              @Value("${agendafacil.agendamento.lock-habilitado:true}") boolean lockEnabled) {
        this.appointmentRepository = appointmentRepository;
        this.serviceRepository = serviceRepository;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.lockEnabled = lockEnabled;
    }

    /**
     * RF02 - Realiza um agendamento. O agendamento só é gravado (confirmado) depois que todas as
     * validações terminam com sucesso (RN07). Lock e transação envolvem verificação + gravação.
     */
    public Appointment create(AppointmentRequest request) {
        if (!lockEnabled) {
            return transactionTemplate.execute(status -> validateAndSave(request));
        }
        creationLock.lock();
        try {
            return transactionTemplate.execute(status -> validateAndSave(request));
        } finally {
            creationLock.unlock();
        }
    }

    private Appointment validateAndSave(AppointmentRequest request) {
        // RN02: somente serviços cadastrados podem ser agendados
        ServiceOffering service = serviceRepository.findById(request.serviceId())
                .orElseThrow(() -> new BusinessRuleException(
                        "RN02: o serviço informado (id " + request.serviceId() + ") não está cadastrado."));

        // RN03: não permitir datas/horários passados
        LocalDateTime appointmentStart = LocalDateTime.of(request.date(), request.time());
        if (!appointmentStart.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("RN03: não é permitido agendar para uma data ou horário que já passou.");
        }

        // RN08: dentro do horário de funcionamento
        LocalTime appointmentEnd = request.time().plusMinutes(service.getDurationMinutes());
        if (request.time().isBefore(OPENING) || appointmentEnd.isAfter(CLOSING)
                || appointmentEnd.isBefore(request.time())) {
            throw new BusinessRuleException("RN08: o agendamento deve começar e terminar entre "
                    + OPENING + " e " + CLOSING + " (duração do serviço: " + service.getDurationMinutes() + " min).");
        }

        // RN04: sem sobreposição com agendamentos ativos, considerando a duração
        boolean hasConflict = appointmentRepository.findByDateAndStatus(request.date(), AppointmentStatus.ATIVO).stream()
                .anyMatch(existing -> existing.overlaps(request.time(), appointmentEnd));
        if (hasConflict) {
            throw new ConflictException("RN04: horário indisponível. Já existe um agendamento ativo entre "
                    + request.time() + " e " + appointmentEnd + " em " + request.date() + ".");
        }

        // RN07: só confirma (grava) depois de todas as validações
        Appointment appointment = new Appointment(request.clientName().trim(), request.clientContact().trim(),
                service, request.date(), request.time(), LocalDateTime.now(clock));
        return appointmentRepository.save(appointment);
    }

    /** RF03 - Lista agendamentos (opcionalmente filtrando por data). */
    @Transactional(readOnly = true)
    public List<Appointment> list(LocalDate date) {
        if (date != null) {
            return appointmentRepository.findByDateOrderByStartTime(date);
        }
        return appointmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Appointment findById(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Agendamento " + id + " não encontrado."));
    }

    /**
     * RF04 - Cancela um agendamento. RN05: só agendamentos existentes e ativos.
     * RN06: como a verificação de conflito considera apenas agendamentos ATIVOS, o horário é liberado.
     */
    @Transactional
    public Appointment cancel(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("RN05: agendamento " + id + " não encontrado."));
        if (!appointment.isActive()) {
            throw new ConflictException("RN05: o agendamento " + id + " já está cancelado.");
        }
        appointment.cancel(LocalDateTime.now(clock));
        return appointmentRepository.save(appointment);
    }

    /** RF05 - Horários livres para um serviço em uma data. */
    @Transactional(readOnly = true)
    public AvailabilityResponse availability(Long serviceId, LocalDate date) {
        ServiceOffering service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new NotFoundException("Serviço " + serviceId + " não encontrado."));
        LocalDateTime now = LocalDateTime.now(clock);
        if (date.isBefore(now.toLocalDate())) {
            throw new BusinessRuleException("RN03: não é possível consultar disponibilidade para datas passadas.");
        }

        List<Appointment> activeAppointments =
                appointmentRepository.findByDateAndStatus(date, AppointmentStatus.ATIVO);
        List<LocalTime> availableStartTimes = new ArrayList<>();
        int durationMinutes = service.getDurationMinutes();
        for (LocalTime slotStart = OPENING;
             !slotStart.plusMinutes(durationMinutes).isAfter(CLOSING);
             slotStart = slotStart.plusMinutes(SLOT_MINUTES)) {
            LocalTime candidateStart = slotStart;
            LocalTime candidateEnd = candidateStart.plusMinutes(durationMinutes);
            boolean startsInFuture = LocalDateTime.of(date, candidateStart).isAfter(now);
            boolean overlapsExistingAppointment =
                    activeAppointments.stream().anyMatch(a -> a.overlaps(candidateStart, candidateEnd));
            if (startsInFuture && !overlapsExistingAppointment) {
                availableStartTimes.add(candidateStart);
            }
            if (slotStart.plusMinutes(SLOT_MINUTES).isBefore(slotStart)) {
                break; // proteção contra virada de meia-noite
            }
        }
        return new AvailabilityResponse(
                service.getId(), service.getName(), durationMinutes, date, availableStartTimes);
    }
}
