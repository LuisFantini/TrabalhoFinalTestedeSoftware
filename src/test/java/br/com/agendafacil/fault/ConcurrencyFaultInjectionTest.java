package br.com.agendafacil.fault;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import br.com.agendafacil.model.AppointmentStatus;
import br.com.agendafacil.repository.AppointmentRepository;

/**
 * FI-05 com a correção ativa (configuração padrão: agendafacil.agendamento.lock-habilitado=true).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrencyFaultInjectionTest extends ConcurrencyFaultSupport {

    @MockitoSpyBean
    private AppointmentRepository appointmentRepository;

    @BeforeEach
    void limpar() {
        appointmentRepository.deleteAll();
    }

    @Test
    @DisplayName("FI-05 | RF02/RN04: latência + requisições simultâneas -> apenas UM agendamento é aceito")
    void fi05_latenciaComRequisicoesSimultaneas() throws Exception {
        String data = daquiA(10);
        injetarLatenciaNaVerificacaoDeConflito(appointmentRepository);

        List<Integer> status = dispararAgendamentosSimultaneos(data, "16:00");

        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(status).filteredOn(s -> s == 409).hasSize(REQUISICOES_SIMULTANEAS - 1);
        assertThat(appointmentRepository.findByDateAndStatus(java.time.LocalDate.parse(data), AppointmentStatus.ATIVO))
                .hasSize(1);
    }
}
