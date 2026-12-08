package br.com.agendafacil.bdd;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.agendafacil.repository.AppointmentRepository;
import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.E;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;

/**
 * Passos dos cenários BDD. Cada cenário recebe uma nova instância desta classe (escopo do Cucumber).
 */
public class AgendamentoSteps {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private ObjectMapper mapper;

    private final Map<String, Long> serviceIds = new HashMap<>();
    private ResponseEntity<String> response;
    private Long appointmentId;

    @Before
    public void limparAgendamentos() {
        appointmentRepository.deleteAll();
    }

    // ---------------------------------------------------------------- Dado

    @Dado("que existe o serviço {string} cadastrado")
    public void queExisteOServicoCadastrado(String nome) throws Exception {
        JsonNode servicos = json(rest.getForEntity("/services", String.class));
        for (JsonNode s : servicos) {
            if (s.get("name").asText().equals(nome)) {
                serviceIds.put(nome, s.get("id").asLong());
                return;
            }
        }
        throw new AssertionError("Serviço não cadastrado: " + nome);
    }

    @Dado("que existe um agendamento ativo do serviço {string} para daqui a {int} dias às {string}")
    public void queExisteUmAgendamentoAtivo(String servico, int dias, String hora) throws Exception {
        ResponseEntity<String> r = post("Cliente Existente", "11988887777", idDoServico(servico), dataDaquiA(dias), hora);
        assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(201);
        appointmentId = json(r).get("id").asLong();
    }

    @Dado("que existe um agendamento cancelado do serviço {string} para daqui a {int} dias às {string}")
    public void queExisteUmAgendamentoCancelado(String servico, int dias, String hora) throws Exception {
        queExisteUmAgendamentoAtivo(servico, dias, hora);
        ResponseEntity<String> r = patch("/appointments/" + appointmentId + "/cancel");
        assertThat(r.getStatusCode().value()).isEqualTo(200);
    }

    @Dado("que o horário de daqui a {int} dias às {string} está disponível para o serviço {string}")
    public void queOHorarioEstaDisponivel(int dias, String hora, String servico) throws Exception {
        oHorarioDeveEstarDisponivel(dias, hora, servico);
    }

    // ---------------------------------------------------------------- Quando

    @Quando("o cliente {string} solicita um agendamento do serviço {string} para daqui a {int} dias às {string}")
    public void oClienteSolicitaAgendamento(String cliente, String servico, int dias, String hora) {
        response = post(cliente, "(11) 99999-0000", idDoServico(servico), dataDaquiA(dias), hora);
    }

    @Quando("o cliente {string} solicita um agendamento do serviço {string} para ontem às {string}")
    public void oClienteSolicitaAgendamentoOntem(String cliente, String servico, String hora) {
        response = post(cliente, "(11) 99999-0000", idDoServico(servico), LocalDate.now().minusDays(1).toString(), hora);
    }

    @Quando("um cliente sem contato solicita um agendamento do serviço {string} para daqui a {int} dias às {string}")
    public void umClienteSemContatoSolicita(String servico, int dias, String hora) {
        response = post("Maria Silva", "", idDoServico(servico), dataDaquiA(dias), hora);
    }

    @Quando("o cliente {string} solicita um agendamento do serviço de código {long} para daqui a {int} dias às {string}")
    public void oClienteSolicitaServicoPorCodigo(String cliente, Long serviceId, int dias, String hora) {
        response = post(cliente, "(11) 99999-0000", serviceId, dataDaquiA(dias), hora);
    }

    @Quando("o cliente solicita o cancelamento desse agendamento")
    public void oClienteSolicitaOCancelamento() {
        response = patch("/appointments/" + appointmentId + "/cancel");
    }

    @Quando("o cliente solicita o cancelamento do agendamento de código {long}")
    public void oClienteSolicitaOCancelamentoDoCodigo(Long id) {
        response = patch("/appointments/" + id + "/cancel");
    }

    @Quando("o cliente consulta os serviços disponíveis")
    public void oClienteConsultaOsServicos() {
        response = rest.getForEntity("/services", String.class);
    }

    @Quando("o cliente consulta esse agendamento")
    public void oClienteConsultaEsseAgendamento() {
        response = rest.getForEntity("/appointments/" + appointmentId, String.class);
    }

    // ---------------------------------------------------------------- Então

    @Então("o sistema deve confirmar o agendamento")
    public void oSistemaDeveConfirmar() throws Exception {
        assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(201);
        JsonNode body = json(response);
        assertThat(body.get("id").isNumber()).isTrue();
        assertThat(body.get("status").asText()).isEqualTo("ATIVO");
        appointmentId = body.get("id").asLong();
    }

    @E("o agendamento deve terminar às {string}")
    public void oAgendamentoDeveTerminarAs(String hora) throws Exception {
        assertThat(json(response).get("endTime").asText()).isEqualTo(hora);
    }

    @Então("o sistema deve rejeitar a solicitação com status {int}")
    public void oSistemaDeveRejeitar(int status) {
        assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(status);
    }

    @E("deve informar a mensagem {string}")
    public void deveInformarAMensagem(String trecho) throws Exception {
        assertThat(json(response).get("mensagem").asText()).containsIgnoringCase(trecho);
    }

    @E("nenhum agendamento deve ter sido gravado")
    public void nenhumAgendamentoGravado() throws Exception {
        JsonNode lista = json(rest.getForEntity("/appointments", String.class));
        assertThat(lista.size()).isZero();
    }

    @Então("o status do agendamento deve ser {string}")
    public void oStatusDoAgendamentoDeveSer(String status) throws Exception {
        ResponseEntity<String> r = rest.getForEntity("/appointments/" + appointmentId, String.class);
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(json(r).get("status").asText()).isEqualTo(status);
    }

    @Então("o horário de daqui a {int} dias às {string} deve estar disponível para o serviço {string}")
    public void oHorarioDeveEstarDisponivel(int dias, String hora, String servico) throws Exception {
        assertThat(horariosLivres(servico, dias)).contains(hora);
    }

    @Então("o horário de daqui a {int} dias às {string} não deve estar disponível para o serviço {string}")
    public void oHorarioNaoDeveEstarDisponivel(int dias, String hora, String servico) throws Exception {
        assertThat(horariosLivres(servico, dias)).doesNotContain(hora);
    }

    @E("um novo agendamento do serviço {string} para daqui a {int} dias às {string} deve ser aceito")
    public void umNovoAgendamentoDeveSerAceito(String servico, int dias, String hora) {
        ResponseEntity<String> r = post("Novo Cliente", "11977776666", idDoServico(servico), dataDaquiA(dias), hora);
        assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(201);
    }

    @Então("devem ser listados {int} serviços com nome, descrição, preço e duração")
    public void devemSerListadosServicos(int quantidade) throws Exception {
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        JsonNode servicos = json(response);
        assertThat(servicos.size()).isEqualTo(quantidade);
        for (JsonNode s : servicos) {
            assertThat(s.get("name").asText()).isNotBlank();
            assertThat(s.get("description").asText()).isNotBlank();
            assertThat(s.get("price").decimalValue()).isPositive();
            assertThat(s.get("durationMinutes").asInt()).isPositive();
        }
    }

    // ---------------------------------------------------------------- utilitários

    private Long idDoServico(String nome) {
        Long id = serviceIds.get(nome);
        if (id == null) {
            throw new IllegalStateException("Use o passo 'que existe o serviço \"" + nome + "\" cadastrado' antes.");
        }
        return id;
    }

    private static String dataDaquiA(int dias) {
        return LocalDate.now().plusDays(dias).toString();
    }

    private java.util.List<String> horariosLivres(String servico, int dias) throws Exception {
        ResponseEntity<String> r = rest.getForEntity("/appointments/availability?serviceId={s}&date={d}",
                String.class, idDoServico(servico), dataDaquiA(dias));
        assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
        java.util.List<String> livres = new java.util.ArrayList<>();
        json(r).get("availableTimes").forEach(t -> livres.add(t.asText()));
        return livres;
    }

    private ResponseEntity<String> post(String cliente, String contato, Long serviceId, String data, String hora) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientName", cliente);
        body.put("clientContact", contato);
        body.put("serviceId", serviceId);
        body.put("date", data);
        body.put("time", hora);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity("/appointments", new HttpEntity<>(body, headers), String.class);
    }

    private ResponseEntity<String> patch(String url) {
        return rest.exchange(url, HttpMethod.PATCH, HttpEntity.EMPTY, String.class);
    }

    private JsonNode json(ResponseEntity<String> r) throws Exception {
        return mapper.readTree(r.getBody());
    }
}
