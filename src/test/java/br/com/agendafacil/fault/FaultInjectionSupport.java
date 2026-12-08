package br.com.agendafacil.fault;

import java.time.LocalDate;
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

/**
 * Utilitários comuns aos testes de Fault Injection (chamadas HTTP reais contra a aplicação).
 */
abstract class FaultInjectionSupport {

    @Autowired
    protected TestRestTemplate rest;

    @Autowired
    protected ObjectMapper mapper;

    protected static final long CORTE_DE_CABELO = 1L; // 30 minutos (cadastrado pelo DataLoader)

    protected static String daquiA(int dias) {
        return LocalDate.now().plusDays(dias).toString();
    }

    protected ResponseEntity<String> agendar(String cliente, long serviceId, String data, String hora) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientName", cliente);
        body.put("clientContact", "(11) 99999-0000");
        body.put("serviceId", serviceId);
        body.put("date", data);
        body.put("time", hora);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity("/appointments", new HttpEntity<>(body, headers), String.class);
    }

    protected ResponseEntity<String> cancelar(long id) {
        return rest.exchange("/appointments/" + id + "/cancel", HttpMethod.PATCH, HttpEntity.EMPTY, String.class);
    }

    protected JsonNode json(ResponseEntity<String> r) {
        try {
            return mapper.readTree(r.getBody());
        } catch (Exception e) {
            throw new AssertionError("Resposta não é JSON: " + r.getBody(), e);
        }
    }

    protected java.util.List<String> horariosLivres(long serviceId, String data) {
        ResponseEntity<String> r = rest.getForEntity("/appointments/availability?serviceId={s}&date={d}",
                String.class, serviceId, data);
        java.util.List<String> livres = new java.util.ArrayList<>();
        json(r).get("availableTimes").forEach(t -> livres.add(t.asText()));
        return livres;
    }
}
