# Desafio 1 – BDD

## Ferramentas

- **Cucumber 7** com Gherkin em português (`# language: pt`: Funcionalidade, Cenário, Dado, Quando, Então, E).
- **cucumber-spring:** cada execução sobe a aplicação real em uma porta aleatória (`@SpringBootTest(RANDOM_PORT)`) e os passos fazem requisições HTTP de verdade com `TestRestTemplate`.
- Banco H2 em memória, limpo antes de cada cenário (hook `@Before`).
- As datas são relativas ("daqui a 2 dias", "ontem"), para que os testes não deixem de funcionar com o passar do tempo.

## Arquivos

| Arquivo | Conteúdo |
|---|---|
| [`agendamento.feature`](../src/test/resources/features/agendamento.feature) | RF02 e regras RN01, RN02, RN03, RN04 e RN08 |
| [`cancelamento.feature`](../src/test/resources/features/cancelamento.feature) | RF04 e regras RN05 e RN06 |
| [`consultas.feature`](../src/test/resources/features/consultas.feature) | RF01, RF03 e RF05 |
| [`AgendamentoSteps.java`](../src/test/java/br/com/agendafacil/bdd/AgendamentoSteps.java) | Implementação dos passos |
| [`CucumberTest.java`](../src/test/java/br/com/agendafacil/bdd/CucumberTest.java) | Runner (JUnit Platform Suite) |

## Cenários implementados (15 execuções)

| # | Cenário | Tipo | Regra |
|---|---|---|---|
| 1 | Agendamento realizado com sucesso | Sucesso | RF02 |
| 2 | Impedir agendamento em horário ocupado | Falha + regra de negócio | RN04 |
| 3 | Permitir agendamento logo após o término de outro | Sucesso + regra de negócio | RN04 (limite) |
| 4 | Impedir agendamento para data passada | Falha + regra de negócio | RN03 |
| 5 | Rejeitar agendamento sem o contato do cliente | Falha + regra de negócio | RN01 |
| 6 | Rejeitar agendamento de serviço não cadastrado | Falha + regra de negócio | RN02 |
| 7–9 | Rejeitar agendamento fora do horário de funcionamento (Esquema do Cenário: 07:30, 17:45, 22:00) | Falha + regra de negócio | RN08 |
| 10 | Cancelar agendamento libera o horário | Sucesso + regra de negócio | RN06 |
| 11 | Não permitir cancelar um agendamento já cancelado | Falha + regra de negócio | RN05 |
| 12 | Não permitir cancelar um agendamento inexistente | Falha | RN05 |
| 13 | Consultar serviços disponíveis | Sucesso | RF01 |
| 14 | Consultar um agendamento específico | Sucesso | RF03 |
| 15 | Disponibilidade considera a duração do serviço | Regra de negócio | RF05/RN04 |

### Exemplos

```gherkin
Cenário: Agendamento realizado com sucesso
  Dado que existe o serviço "Corte de cabelo" cadastrado
  E que o horário de daqui a 2 dias às "10:00" está disponível para o serviço "Corte de cabelo"
  Quando o cliente "Maria Silva" solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "10:00"
  Então o sistema deve confirmar o agendamento
  E o agendamento deve terminar às "10:30"
  E o horário de daqui a 2 dias às "10:00" não deve estar disponível para o serviço "Corte de cabelo"
```

```gherkin
Cenário: Impedir agendamento em horário ocupado
  Dado que existe um agendamento ativo do serviço "Corte de cabelo" para daqui a 2 dias às "14:00"
  Quando o cliente "João Souza" solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "14:15"
  Então o sistema deve rejeitar a solicitação com status 409
  E deve informar a mensagem "horário indisponível"
```

```gherkin
Cenário: Cancelar agendamento libera o horário
  Dado que existe um agendamento ativo do serviço "Manicure" para daqui a 3 dias às "09:00"
  Quando o cliente solicita o cancelamento desse agendamento
  Então o status do agendamento deve ser "CANCELADO"
  E o horário de daqui a 3 dias às "09:00" deve estar disponível para o serviço "Manicure"
  E um novo agendamento do serviço "Manicure" para daqui a 3 dias às "09:00" deve ser aceito
```

## Como executar

```powershell
mvn test -Dtest=CucumberTest
```

## Evidências

- [`evidencias/bdd/cucumber-report.html`](../evidencias/bdd/cucumber-report.html): relatório do Cucumber (abra no navegador).
- [`evidencias/bdd/surefire-CucumberTest.txt`](../evidencias/bdd/surefire-CucumberTest.txt): resumo da execução.
- [`evidencias/execucao-mvn-test.log`](../evidencias/execucao-mvn-test.log): log completo do `mvn test`.

Resultado: `Tests run: 15, Failures: 0, Errors: 0, Skipped: 0`.
