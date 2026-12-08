package br.com.agendafacil.fault;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import br.com.agendafacil.model.AppointmentStatus;
import br.com.agendafacil.repository.AppointmentRepository;

/**
 * Demonstração do defeito encontrado pelo FI-05 na versão SEM a correção (lock desligado).
 *
 * <p>Este teste comprova a reserva dupla, por isso só roda quando pedido explicitamente:
 * <pre>mvn test -Dtest=ConcurrencyWithoutLockDemoTest -Ddemonstrar.falha.sem.lock=true</pre>
 */
@EnabledIfSystemProperty(named = "demonstrar.falha.sem.lock", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "agendafacil.agendamento.lock-habilitado=false")
class ConcurrencyWithoutLockDemoTest extends ConcurrencyFaultSupport {

    @MockitoSpyBean
    private AppointmentRepository appointmentRepository;

    @BeforeEach
    void limpar() {
        appointmentRepository.deleteAll();
    }

    @Test
    @DisplayName("FI-05 (sem correção) | latência + requisições simultâneas -> MESMO horário reservado várias vezes")
    void fi05_semLock_demonstraReservaDupla() throws Exception {
        String data = daquiA(11);
        injetarLatenciaNaVerificacaoDeConflito(appointmentRepository);

        List<Integer> status = dispararAgendamentosSimultaneos(data, "16:00");
        int ativos = appointmentRepository
                .findByDateAndStatus(java.time.LocalDate.parse(data), AppointmentStatus.ATIVO).size();

        System.out.println("[FI-05 sem lock] status HTTP recebidos = " + status
                + " | agendamentos ATIVOS no mesmo horário = " + ativos);

        // Evidência do defeito: mais de um agendamento ativo para o mesmo horário (RN04 violada)
        assertThat(ativos).isGreaterThan(1);
    }
}
