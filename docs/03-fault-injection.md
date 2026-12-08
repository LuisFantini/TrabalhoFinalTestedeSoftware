# Desafio 2 – Fault Injection

## Como as falhas são injetadas

Usamos `@MockitoSpyBean` (Spring Framework 6.2 + Mockito) sobre os **repositórios reais**. O spy encaminha todas as chamadas para o banco H2 de verdade, exceto o método que escolhemos fazer falhar. Assim a falha acontece em um ponto preciso do processamento, enquanto o resto da aplicação (transações, regras, controller, tratamento de erros) roda normalmente. A requisição é feita por HTTP, como um cliente real faria.

Para cada cenário verificamos quatro coisas:

1. **Resposta:** código HTTP adequado e mensagem clara, sem expor detalhes internos.
2. **Consistência dos dados:** o banco não fica em estado parcial.
3. **Regras de negócio:** continuam valendo depois da falha.
4. **Recuperação:** quando a falha some, a mesma operação funciona.

Código: [`FaultInjectionTest.java`](../src/test/java/br/com/agendafacil/fault/FaultInjectionTest.java), [`ConcurrencyFaultInjectionTest.java`](../src/test/java/br/com/agendafacil/fault/ConcurrencyFaultInjectionTest.java) e [`ConcurrencyWithoutLockDemoTest.java`](../src/test/java/br/com/agendafacil/fault/ConcurrencyWithoutLockDemoTest.java).

## Resumo

| ID | Funcionalidade | Ponto de injeção | Falha injetada | Resultado |
|---|---|---|---|---|
| FI-01 | RF02 Realizar agendamento | `AppointmentRepository.save` | `DataAccessResourceFailureException` (conexão perdida no INSERT) | ✅ 503, nada gravado, horário livre, retentativa OK |
| FI-02 | RF04 Cancelar | `AppointmentRepository.save` durante a troca de status | `DataAccessResourceFailureException` | ✅ 503, rollback, continua ATIVO, horário segue ocupado |
| FI-03 | RF05/RF02 Verificar conflitos | `AppointmentRepository.findByDateAndStatus` | `QueryTimeoutException` | ✅ 503, agendamento não confirmado (RN07), `save` nunca chamado |
| FI-04 | RF01 Consultar serviços | `ServiceOfferingRepository.findAll` | `CannotGetJdbcConnectionException` | ✅ 503 sem vazar URL do banco ou nome de exceção |
| FI-05 | RF02 com concorrência | `AppointmentRepository.findByDateAndStatus` | **Latência de 300 ms** + 5 requisições simultâneas para o mesmo horário | ❌ **Defeito encontrado** (5 reservas no mesmo horário). ✅ Corrigido |

---

## FI-01: falha ao gravar o agendamento

1. **Funcionalidade e ponto:** RF02, no momento do `save()` do novo agendamento, depois de todas as validações.
2. **Falha:** `DataAccessResourceFailureException("conexão com o banco perdida durante o INSERT")`.
3. **Comportamento esperado:** responder 503 com mensagem amigável, não gravar nada e não ocupar o horário.
4. **Teste:** `fi01_falhaAoPersistirAgendamento`.
5. **Verificações:** status 503; corpo sem "Exception", "INSERT" ou stack trace; `count() == 0`; o horário 10:00 continua na disponibilidade; depois de `reset()` do spy, a mesma requisição retorna 201.
6. **Análise:** a aplicação se comporta bem. O `TransactionTemplate` faz rollback e o `GlobalExceptionHandler` converte a `DataAccessException` em 503. **Melhorias:** retentativa automática com backoff (Spring Retry) para falhas transitórias, e uma chave de idempotência (`Idempotency-Key`) para que um cliente que repete a requisição após um timeout não crie agendamento duplicado.

## FI-02: falha ao atualizar o status no cancelamento

1. **Funcionalidade e ponto:** RF04, no `save()` que grava o status `CANCELADO`.
2. **Falha:** `DataAccessResourceFailureException("falha de escrita ao atualizar status")`.
3. **Comportamento esperado:** responder 503 e manter o agendamento ATIVO. O horário **não** pode ser liberado, senão outro cliente poderia reservá-lo enquanto o primeiro ainda tem a reserva.
4. **Teste:** `fi02_falhaAoAtualizarStatusNoCancelamento`.
5. **Verificações:** 503; no banco, status `ATIVO` e `cancelledAt == null`; o horário 11:00 continua ocupado na disponibilidade e um novo agendamento nele recebe 409; sem a falha, o cancelamento retorna 200 e libera o horário.
6. **Análise:** o `@Transactional` garantiu atomicidade. A entidade já tinha sido alterada em memória, mas o rollback impediu a gravação. **Melhorias:** um log de auditoria das tentativas de cancelamento, e informar ao cliente que pode tentar de novo, já que cancelar é uma operação idempotente.

## FI-03: timeout na verificação de conflitos

1. **Funcionalidade e ponto:** RF05/RF02, na consulta de agendamentos ativos do dia, que é a base da RN04.
2. **Falha:** `QueryTimeoutException("timeout na consulta de horários")`.
3. **Comportamento esperado:** **falha segura**. Se não for possível verificar o conflito, o agendamento não pode ser confirmado (RN07), porque confirmar "às cegas" poderia gerar reserva dupla.
4. **Teste:** `fi03_timeoutNaVerificacaoDeConflito`.
5. **Verificações:** 503; `verify(repo, never()).save(any())`; nada gravado; a consulta de disponibilidade também responde 503 em vez de devolver uma lista incorreta.
6. **Análise:** a ordem do código (validar tudo e só então gravar) garante a RN07. **Melhorias:** definir um timeout explícito de consulta (`jakarta.persistence.query.timeout`) para que uma consulta lenta não prenda a thread indefinidamente, e um circuit breaker (Resilience4j) para responder rápido enquanto o banco estiver com problema.

## FI-04: banco indisponível na consulta de serviços

1. **Funcionalidade e ponto:** RF01, no `findAll()` do catálogo.
2. **Falha:** `CannotGetJdbcConnectionException("pool de conexões esgotado (jdbc:h2:...)")`.
3. **Comportamento esperado:** responder 503 sem expor informações sensíveis (URL do banco, tecnologia, nome de classes).
4. **Teste:** `fi04_bancoIndisponivelNaConsultaDeServicos`.
5. **Verificações:** 503; corpo sem "jdbc", "h2" ou "Exception"; recuperação automática para 200.
6. **Análise:** sem o handler, o Spring devolveria 500 com detalhes técnicos. O detalhe vai apenas para o log do servidor. **Melhorias:** cache do catálogo de serviços (muda pouco), para continuar respondendo mesmo com o banco fora; e um health check (Spring Actuator) para monitoramento.

## FI-05: latência + concorrência (defeito encontrado)

1. **Funcionalidade e ponto:** RF02, entre a verificação de conflito (`findByDateAndStatus`) e a gravação (`save`).
2. **Falha:** **latência** de 300 ms injetada na consulta de conflitos, com 5 requisições disparadas ao mesmo tempo para o mesmo horário (16:00).
3. **Comportamento esperado:** apenas 1 requisição aceita (201) e as outras 4 recusadas (409), sem violar a RN04.
4. **Teste:** `ConcurrencyWithoutLockDemoTest` (versão original) e `ConcurrencyFaultInjectionTest` (versão corrigida).

### Resultado na versão original (sem trava)

```
[FI-05 sem lock] status HTTP recebidos = [201, 201, 201, 201, 201] | agendamentos ATIVOS no mesmo horário = 5
```

As 5 requisições passaram na verificação antes de qualquer uma gravar. O **mesmo horário foi reservado 5 vezes**, violando a RN04. Os cenários BDD não detectavam isso porque fazem uma requisição por vez. Evidência: [`evidencias/fault-injection/fi05-sem-lock-demonstracao.log`](../evidencias/fault-injection/fi05-sem-lock-demonstracao.log).

### Correção

Em `AppointmentService.create`, a verificação de conflito e a gravação passaram a rodar sob um `ReentrantLock` justo, com a transação aberta e confirmada **dentro** da trava (via `TransactionTemplate`). Assim a segunda requisição só verifica conflitos depois que a primeira já gravou. A propriedade `agendafacil.agendamento.lock-habilitado` permite desligar a correção para reproduzir o defeito.

### Resultado depois da correção

`ConcurrencyFaultInjectionTest`: exatamente **1 × 201 e 4 × 409**, com 1 agendamento ativo no horário. ✅

6. **Análise e melhorias:** a trava em memória resolve o problema com **uma instância** da aplicação. Com várias instâncias atrás de um balanceador, ela não basta. Nesse caso seria preciso garantir a regra no banco: uma restrição de exclusão no PostgreSQL (`EXCLUDE USING gist (tsrange(início, fim) WITH &&) WHERE status = 'ATIVO'`), um lock pessimista (`SELECT ... FOR UPDATE`) sobre a agenda do dia, ou isolamento `SERIALIZABLE`. A trava também serializa todas as criações, o que limita a vazão de escrita. Uma trava por data reduziria esse custo.

## Como executar

```powershell
mvn test -Dtest="FaultInjectionTest,ConcurrencyFaultInjectionTest"
```

```powershell
mvn test -Dtest=ConcurrencyWithoutLockDemoTest -Ddemonstrar.falha.sem.lock=true
```

## Evidências

- [`evidencias/fault-injection/surefire-FaultInjectionTest.txt`](../evidencias/fault-injection/surefire-FaultInjectionTest.txt): FI-01 a FI-04, `Tests run: 4, Failures: 0`.
- [`evidencias/fault-injection/surefire-ConcurrencyFaultInjectionTest.txt`](../evidencias/fault-injection/surefire-ConcurrencyFaultInjectionTest.txt): FI-05 corrigido.
- [`evidencias/fault-injection/fi05-sem-lock-demonstracao.log`](../evidencias/fault-injection/fi05-sem-lock-demonstracao.log): FI-05 sem correção (reserva quíntupla).
- [`evidencias/execucao-mvn-test.log`](../evidencias/execucao-mvn-test.log): log completo, com os `ERROR` registrados pelo `GlobalExceptionHandler` para cada falha injetada.
