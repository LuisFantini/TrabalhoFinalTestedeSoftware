# AgendaFácil – Trabalho Final de Teste de Software

API REST para agendamento de serviços, usada para aplicar três técnicas de teste:

1. **BDD** com Cucumber: 15 cenários automatizados em português.
2. **Fault Injection** com Mockito: 5 cenários. Um deles encontrou um defeito real de concorrência, que foi corrigido.
3. **Teste de desempenho** com Gatling: experimentos com 10 e 30 usuários simultâneos durante 1 minuto.

| Documento | Conteúdo |
|---|---|
| [docs/01-requisitos-e-regras.md](docs/01-requisitos-e-regras.md) | Funcionalidades escolhidas, regras de negócio, endpoints e decisões da equipe |
| [docs/02-bdd.md](docs/02-bdd.md) | Desafio 1: cenários BDD, código e evidências |
| [docs/03-fault-injection.md](docs/03-fault-injection.md) | Desafio 2: pontos de injeção, resultados e melhorias |
| [docs/04-desempenho.md](docs/04-desempenho.md) | Desafio 3: experimentos A e B, métricas, comparação e melhorias |
| [docs/05-roteiro-video.md](docs/05-roteiro-video.md) | Roteiro sugerido para o vídeo demonstrativo |

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Backend | Java 21 + Spring Boot 3.5 (Spring Web, Spring Data JPA, Bean Validation) |
| Persistência | H2 em arquivo (`./data/agendafacil`). Os testes usam H2 em memória |
| Testes automatizados | JUnit 5 + AssertJ |
| BDD | Cucumber 7 (Gherkin em português) + cucumber-spring |
| Fault Injection | Mockito (`@MockitoSpyBean` sobre os repositórios reais) |
| Desempenho | Gatling 3.16 (Java DSL), executado pelo Maven |
| Documentação da API | Swagger UI (springdoc-openapi) |

## Pré-requisitos

- **JDK 21** (`java -version`)
- **Maven 3.9+** (`mvn -v`)

Não é preciso instalar banco de dados nem ferramenta de carga: H2, Cucumber e Gatling são baixados pelo Maven.

## Como executar a aplicação

```powershell
mvn spring-boot:run
```

- API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Console do banco H2: <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:file:./data/agendafacil`, usuário `sa`, sem senha)

Exemplo de agendamento:

```powershell
curl.exe -X POST http://localhost:8080/appointments -H "Content-Type: application/json" -d '{\"clientName\":\"Maria\",\"clientContact\":\"11999990000\",\"serviceId\":1,\"date\":\"2030-01-15\",\"time\":\"10:00\"}'
```

O arquivo [requests.http](requests.http) traz todas as chamadas prontas (extensão REST Client do VS Code).

## Como executar os testes

Todos os testes (BDD + Fault Injection):

```powershell
mvn test
```

Só os cenários BDD (gera `target/cucumber-report.html`):

```powershell
mvn test -Dtest=CucumberTest
```

Só Fault Injection:

```powershell
mvn test -Dtest="FaultInjectionTest,ConcurrencyFaultInjectionTest"
```

Demonstração do defeito de concorrência **sem** a correção (FI-05):

```powershell
mvn test -Dtest=ConcurrencyWithoutLockDemoTest -Ddemonstrar.falha.sem.lock=true
```

## Observações importantes

- A aplicação usa H2 em arquivo; os dados persistem entre reinicializações. Os testes automatizados usam um banco em memória.
- A proteção contra agendamentos simultâneos usa uma trava em memória e, portanto, vale para uma única instância da aplicação.
- Nos testes de desempenho, a API e o Gatling foram executados na mesma máquina; os resultados servem para comparação entre os experimentos, não como garantia de desempenho em produção.
- Consulte [docs/03-fault-injection.md](docs/03-fault-injection.md) e [docs/04-desempenho.md](docs/04-desempenho.md) para mais detalhes sobre essas limitações.

### Testes de desempenho

Com a aplicação rodando em outro terminal (`mvn spring-boot:run`):

```powershell
mvn gatling:test -Dusers=10
```

```powershell
mvn gatling:test -Dusers=30
```

O relatório HTML fica em `target/gatling/<simulação>/index.html`.

## Estrutura do repositório

```
├── src/main/java/br/com/agendafacil
│   ├── controller/      # endpoints REST
│   ├── service/         # regras de negócio (RN01–RN08)
│   ├── repository/      # Spring Data JPA
│   ├── model/           # entidades
│   ├── dto/             # objetos de entrada/saída
│   ├── exception/       # tratamento padronizado de erros (400/404/409/422/503/500)
│   └── config/          # carga inicial de serviços e relógio
├── src/test/resources/features/   # cenários BDD (.feature)
├── src/test/java/br/com/agendafacil
│   ├── bdd/             # step definitions do Cucumber
│   ├── fault/           # testes de Fault Injection
│   └── performance/     # simulação do Gatling
├── evidencias/          # logs e relatórios das execuções
├── docs/                # documentação de cada desafio
└── requests.http        # chamadas de exemplo
```