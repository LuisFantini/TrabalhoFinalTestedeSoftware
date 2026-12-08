package br.com.agendafacil.fault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.fasterxml.jackson.databind.JsonNode;

import br.com.agendafacil.model.Appointment;
import br.com.agendafacil.model.AppointmentStatus;
import br.com.agendafacil.repository.AppointmentRepository;
import br.com.agendafacil.repository.ServiceOfferingRepository;

/**
 * Desafio 2 - Fault Injection.
 *
 * <p>Os repositórios reais são envolvidos por um <b>spy</b> do Mockito ({@link MockitoSpyBean}). Assim o banco
 * H2 continua funcionando normalmente, mas conseguimos fazer um método específico falhar em um ponto
 * específico do processamento. Depois de cada falha verificamos: (1) a resposta HTTP, (2) se o banco ficou
 * consistente e (3) se as regras de negócio continuam valendo.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FaultInjectionTest extends FaultInjectionSupport {

    @MockitoSpyBean
    private AppointmentRepository appointmentRepository;

    @MockitoSpyBean
    private ServiceOfferingRepository serviceRepository;

    @BeforeEach
    void limpar() {
        appointmentRepository.deleteAll();
    }

    @Test
    @DisplayName("FI-01 | RF02: falha do banco ao GRAVAR o agendamento -> 503, nada gravado, horário continua livre")
    void fi01_falhaAoPersistirAgendamento() {
        String data = daquiA(7);
        // Injeção: a primeira chamada a save() simula a perda de conexão com o banco
        doThrow(new DataAccessResourceFailureException("FI-01: conexão com o banco perdida durante o INSERT"))
                .when(appointmentRepository).save(any(Appointment.class));

        ResponseEntity<String> r = agendar("Cliente FI-01", CORTE_DE_CABELO, data, "10:00");

        // 1) Resposta adequada: 503, mensagem clara, sem detalhes internos
        assertThat(r.getStatusCode().value()).isEqualTo(503);
        assertThat(json(r).get("mensagem").asText()).contains("temporariamente indisponível");
        assertThat(r.getBody()).doesNotContain("Exception", "FI-01", "INSERT", "at br.com");

        // 2) Consistência: nenhum agendamento "fantasma" foi gravado
        assertThat(appointmentRepository.count()).isZero();

        // 3) Regra de negócio preservada: o horário continua disponível
        assertThat(horariosLivres(CORTE_DE_CABELO, data)).contains("10:00");

        // 4) Recuperação: com o banco de volta, a mesma requisição é aceita
        org.mockito.Mockito.reset(appointmentRepository);
        ResponseEntity<String> retry = agendar("Cliente FI-01", CORTE_DE_CABELO, data, "10:00");
        assertThat(retry.getStatusCode().value()).isEqualTo(201);
        assertThat(appointmentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("FI-02 | RF04: falha ao ATUALIZAR o status no cancelamento -> 503, agendamento continua ATIVO")
    void fi02_falhaAoAtualizarStatusNoCancelamento() {
        String data = daquiA(8);
        ResponseEntity<String> criado = agendar("Cliente FI-02", CORTE_DE_CABELO, data, "11:00");
        assertThat(criado.getStatusCode().value()).isEqualTo(201);
        long id = json(criado).get("id").asLong();

        // Injeção: a gravação da mudança de status falha
        doThrow(new DataAccessResourceFailureException("FI-02: falha de escrita ao atualizar status"))
                .when(appointmentRepository).save(any(Appointment.class));

        ResponseEntity<String> r = cancelar(id);

        // 1) Resposta adequada
        assertThat(r.getStatusCode().value()).isEqualTo(503);
        assertThat(r.getBody()).doesNotContain("Exception", "FI-02");

        // 2) Consistência: a transação foi desfeita, o agendamento continua ATIVO e sem data de cancelamento
        Appointment noBanco = appointmentRepository.findById(id).orElseThrow();
        assertThat(noBanco.getStatus()).isEqualTo(AppointmentStatus.ATIVO);
        assertThat(noBanco.getCancelledAt()).isNull();

        // 3) Regra de negócio preservada: o horário NÃO foi liberado (RN06 só vale para cancelamento efetivado)
        assertThat(horariosLivres(CORTE_DE_CABELO, data)).doesNotContain("11:00");
        assertThat(agendar("Outro cliente", CORTE_DE_CABELO, data, "11:00").getStatusCode().value()).isEqualTo(409);

        // 4) Recuperação: sem a falha, o cancelamento funciona e libera o horário
        org.mockito.Mockito.reset(appointmentRepository);
        ResponseEntity<String> retry = cancelar(id);
        assertThat(retry.getStatusCode().value()).isEqualTo(200);
        assertThat(json(retry).get("status").asText()).isEqualTo("CANCELADO");
        assertThat(horariosLivres(CORTE_DE_CABELO, data)).contains("11:00");
    }

    @Test
    @DisplayName("FI-03 | RF05/RN07: timeout na VERIFICAÇÃO DE CONFLITOS -> agendamento não é confirmado")
    void fi03_timeoutNaVerificacaoDeConflito() {
        String data = daquiA(9);
        // Injeção: a consulta de agendamentos ativos (usada na checagem de conflito) estoura o tempo
        doThrow(new QueryTimeoutException("FI-03: timeout na consulta de horários"))
                .when(appointmentRepository).findByDateAndStatus(any(), any());

        ResponseEntity<String> r = agendar("Cliente FI-03", CORTE_DE_CABELO, data, "15:00");

        // 1) Falha segura: sem conseguir validar o conflito, o sistema NÃO confirma o agendamento (RN07)
        assertThat(r.getStatusCode().value()).isEqualTo(503);
        assertThat(r.getStatusCode().value()).isNotEqualTo(201);

        // 2) Consistência: save() nunca foi chamado e nada foi gravado
        verify(appointmentRepository, never()).save(any(Appointment.class));
        assertThat(appointmentRepository.count()).isZero();

        // 3) A consulta de disponibilidade também depende desse ponto e responde 503 em vez de mentir
        ResponseEntity<String> disp = rest.getForEntity("/appointments/availability?serviceId={s}&date={d}",
                String.class, CORTE_DE_CABELO, data);
        assertThat(disp.getStatusCode().value()).isEqualTo(503);
    }

    @Test
    @DisplayName("FI-04 | RF01: banco indisponível ao CONSULTAR serviços -> 503 sem vazar detalhes internos")
    void fi04_bancoIndisponivelNaConsultaDeServicos() {
        doThrow(new CannotGetJdbcConnectionException("FI-04: pool de conexões esgotado (jdbc:h2:...)"))
                .when(serviceRepository).findAll();

        ResponseEntity<String> r = rest.getForEntity("/services", String.class);

        assertThat(r.getStatusCode().value()).isEqualTo(503);
        JsonNode body = json(r);
        assertThat(body.get("status").asInt()).isEqualTo(503);
        assertThat(body.get("mensagem").asText()).contains("tente novamente");
        // Não expõe URL do banco, nome da exceção nem stack trace
        assertThat(r.getBody()).doesNotContain("jdbc", "h2", "Exception", "FI-04");

        // Recuperação automática quando o banco volta
        org.mockito.Mockito.reset(serviceRepository);
        assertThat(rest.getForEntity("/services", String.class).getStatusCode().value()).isEqualTo(200);
    }
}
