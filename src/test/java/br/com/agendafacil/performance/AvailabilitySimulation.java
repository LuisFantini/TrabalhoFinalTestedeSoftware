package br.com.agendafacil.performance;

import static io.gatling.javaapi.core.CoreDsl.constantConcurrentUsers;
import static io.gatling.javaapi.core.CoreDsl.global;
import static io.gatling.javaapi.core.CoreDsl.jsonPath;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;

/**
 * Desafio 3 - Teste de desempenho do endpoint GET /appointments/availability (RF05).
 *
 * <p>Modelo fechado: o Gatling mantém exatamente N usuários virtuais simultâneos durante todo o teste.
 * Cada usuário faz uma consulta e, ao terminar, é substituído por outro (sem tempo de espera).
 *
 * <pre>
 * Experimento A: mvn gatling:test -Dusers=10
 * Experimento B: mvn gatling:test -Dusers=30
 * </pre>
 *
 * Propriedades: users (padrão 10), duration em segundos (padrão 60), baseUrl (padrão http://localhost:8080).
 */
public class AvailabilitySimulation extends Simulation {

    private static final int USERS = Integer.getInteger("users", 10);
    private static final int DURATION_SECONDS = Integer.getInteger("duration", 60);
    private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");

    /** Data fixa em relação ao dia da execução, igual nos dois experimentos. */
    private static final String DATE = LocalDate.now().plusDays(30).toString();
    private static final long SERVICE_ID = 1L; // Corte de cabelo (30 min)

    /** Agendamentos pré-existentes na data testada, para que a consulta precise filtrar horários ocupados. */
    private static final String[] PRE_BOOKED_TIMES = {"08:00", "09:30", "11:00", "13:00", "14:30", "16:00", "17:00"};

    private final HttpProtocolBuilder httpProtocol = http
            .baseUrl(BASE_URL)
            .acceptHeader("application/json")
            .shareConnections();

    private final ScenarioBuilder consultarDisponibilidade = scenario("Consultar disponibilidade de horários")
            .exec(http("GET /appointments/availability")
                    .get("/appointments/availability")
                    .queryParam("serviceId", SERVICE_ID)
                    .queryParam("date", DATE)
                    .check(status().is(200))
                    .check(jsonPath("$.availableTimes").exists()));

    {
        setUp(consultarDisponibilidade.injectClosed(
                constantConcurrentUsers(USERS).during(Duration.ofSeconds(DURATION_SECONDS))))
                .protocols(httpProtocol)
                .assertions(global().failedRequests().percent().lte(100.0)); // registra a taxa de erros sem meta
    }

    /** Prepara os dados antes do teste (idempotente: horários já ocupados retornam 409 e são ignorados). */
    @Override
    public void before() {
        System.out.printf("%n=== Experimento: %d usuários simultâneos por %d s | %s | data %s ===%n",
                USERS, DURATION_SECONDS, BASE_URL, DATE);
        HttpClient client = HttpClient.newHttpClient();
        for (String time : PRE_BOOKED_TIMES) {
            String json = """
                    {"clientName":"Carga %s","clientContact":"11900000000","serviceId":%d,"date":"%s","time":"%s"}
                    """.formatted(time, SERVICE_ID, DATE, time);
            try {
                HttpResponse<String> r = client.send(HttpRequest.newBuilder(URI.create(BASE_URL + "/appointments"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
                System.out.println("  pré-agendamento " + time + " -> HTTP " + r.statusCode());
            } catch (Exception e) {
                throw new IllegalStateException("A API não respondeu em " + BASE_URL + ". Ela está rodando?", e);
            }
        }
    }
}
