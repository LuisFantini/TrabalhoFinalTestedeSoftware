# Desafio 3 – Teste de desempenho

## Configuração

| Item | Valor |
|---|---|
| Ferramenta | Gatling 3.16 (Java DSL), pelo `gatling-maven-plugin` |
| Script | [`AvailabilitySimulation.java`](../src/test/java/br/com/agendafacil/performance/AvailabilitySimulation.java) |
| Endpoint | `GET /appointments/availability?serviceId=1&date=<hoje + 30 dias>` (RF05) |
| Modelo de carga | Fechado: `constantConcurrentUsers(N).during(60s)`. N usuários simultâneos o tempo todo, sem pausa entre requisições |
| Validação | Status 200 e presença de `$.availableTimes` no JSON. Qualquer outra resposta conta como erro (KO) |
| Dados | 4 serviços e 7 agendamentos pré-existentes na data consultada (criados no `before()`; na 2ª execução retornam 409 e são ignorados, então as condições são as mesmas) |
| Aplicação | `java -jar target/agendafacil-1.0.0.jar`, H2 em arquivo, log em WARN |
| Máquina | AMD Ryzen 5 5600 (6 núcleos / 12 threads), 16 GB RAM, Windows 11. Gatling e API **na mesma máquina** |

Por que esse endpoint: é a consulta mais usada antes de qualquer agendamento, envolve acesso ao banco (serviço + agendamentos ativos do dia) e processamento (cálculo dos horários livres considerando a duração).

## Resultados

| Métrica | Experimento A (10 usuários) | Experimento B (30 usuários) | Variação |
|---|---|---|---|
| Requisições totais | 1.072.665 | 1.157.788 | +7,9% |
| **Tempo médio de resposta** | **0 ms** (< 1 ms) | **1 ms** | ↑ |
| Mediana (p50) | 0 ms | 1 ms | ↑ |
| **Percentil 95 (p95)** | **1 ms** | **4 ms** | **×4** |
| Percentil 99 (p99) | 2 ms | 7 ms | ×3,5 |
| Tempo máximo | 37 ms | 77 ms | ×2,1 |
| **Requisições por segundo (RPS)** | **17.877,75** | **19.296,47** | **+7,9%** |
| **Taxa de erros** | **0%** (0 KO) | **0%** (0 KO) | = |

> O Gatling arredonda os tempos para milissegundos inteiros. Por isso o tempo médio aparece como 0 ms no experimento A.

Usando a Lei de Little (usuários = vazão × tempo de resposta), o tempo médio real foi de aproximadamente **10 / 17.878 ≈ 0,56 ms** em A e **30 / 19.296 ≈ 1,55 ms** em B.

## Análise

1. **Comparação:** triplicar os usuários (10 → 30) aumentou a vazão em apenas **7,9%**, enquanto o tempo médio quase triplicou (~0,56 → ~1,55 ms) e o p95 quadruplicou (1 → 4 ms).
2. **Saturação:** com 10 usuários a aplicação já estava perto do limite de vazão desta máquina (~18–19 mil req/s). As requisições extras do experimento B não foram processadas mais rápido, ficaram **esperando na fila** (threads do Tomcat, pool de conexões do banco, CPU). É o comportamento típico depois do ponto de saturação: a vazão estabiliza e a latência cresce.
3. **Cauda da distribuição:** o p99 (2 → 7 ms) e o máximo (37 → 77 ms) cresceram mais que a média. Com mais concorrência, algumas requisições sofrem pausas de coleta de lixo (GC) e disputa por conexões.
4. **Erros:** nenhum erro nos dois experimentos. A aplicação não rejeitou requisições nem retornou 5xx com 30 usuários.
5. **Limitações identificadas:**
   - O gerador de carga (Gatling) e a API dividiram os mesmos 12 threads de CPU. Parte do limite medido vem do próprio Gatling.
   - Os tempos são muito baixos porque o H2 roda **dentro do processo**, sem rede entre aplicação e banco. Com PostgreSQL em outro servidor, cada consulta ganharia a latência de rede, e o pool de conexões (Hikari, 10 conexões por padrão) seria o gargalo bem antes da CPU.
   - A base é pequena (um dia com 7 agendamentos). O custo cresce com o número de agendamentos por dia.
   - Os testes cobriram leitura. A criação de agendamentos é serializada pela trava do FI-05 e teria vazão bem menor sob carga.
   - As metas absolutas não podem ser extrapoladas para produção. O valor do experimento está na **comparação** entre as duas cargas.

## Propostas de melhoria

1. **Cache da disponibilidade** (Caffeine/Redis) por `(serviço, data)`, invalidado ao criar ou cancelar um agendamento. A maioria das consultas não chegaria ao banco.
2. **Cache do serviço** (catálogo raramente muda), eliminando uma das duas consultas por requisição.
3. **Ajustar o pool** do Tomcat (`server.tomcat.threads.max`) e do Hikari de acordo com o banco real, medindo de novo.
4. **Índice** `(appointment_date, status)` já criado. Monitorar o plano de execução com mais volume de dados.
5. **Escalar horizontalmente** atrás de um balanceador, o que exige mover a proteção de concorrência para o banco (ver FI-05).
6. **Paginação** em `GET /appointments`, que hoje devolve todos os registros e ficaria lento conforme a base cresce.
7. **Repetir os testes** com o gerador de carga em outra máquina e com PostgreSQL, para isolar o desempenho da aplicação.

## Como executar

Terminal 1 (API):

```powershell
mvn spring-boot:run
```

Terminal 2 (experimentos):

```powershell
mvn gatling:test -Dusers=10
```

```powershell
mvn gatling:test -Dusers=30
```

Parâmetros opcionais: `-Dduration=60` (segundos) e `-DbaseUrl=http://localhost:8080`.

## Evidências

- [`evidencias/desempenho/experimento-A-10-usuarios/index.html`](../evidencias/desempenho/experimento-A-10-usuarios/index.html): relatório HTML do Gatling (gráficos de RPS, tempo de resposta e percentis).
- [`evidencias/desempenho/experimento-B-30-usuarios/index.html`](../evidencias/desempenho/experimento-B-30-usuarios/index.html)
- [`evidencias/desempenho/experimento-A-console.log`](../evidencias/desempenho/experimento-A-console.log) e [`experimento-B-console.log`](../evidencias/desempenho/experimento-B-console.log): saída do console com as estatísticas globais.
