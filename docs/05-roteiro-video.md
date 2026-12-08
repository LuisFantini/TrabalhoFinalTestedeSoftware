# Roteiro do vídeo de apresentação (~12 min)

O vídeo precisa mostrar a aplicação e os testes rodando de verdade, não só slides.

## Antes de gravar

- [ ] Rodar `mvn test` uma vez antes de gravar, para as dependências já estarem baixadas e nada demorar no vídeo.
- [ ] Apagar a pasta `data/`, para a API começar sem agendamentos.
- [ ] Deixar abertos no VS Code: `agendamento.feature`, `AgendamentoSteps.java`, `FaultInjectionTest.java`, `AppointmentService.java`, `AvailabilitySimulation.java` e `docs/04-desempenho.md`.
- [ ] Deixar abertos no navegador: o Swagger (depois de subir a API) e os dois relatórios do Gatling em `evidencias/desempenho/`.
- [ ] Aumentar a fonte do VS Code e do terminal (Ctrl + `+`), para ficar legível no vídeo.
- [ ] Se forem várias pessoas, dividir as partes 1 a 5, uma pessoa por parte.

---

## Parte 1 – Apresentação do sistema (~2 min)

**Na tela:** README.md no VS Code.

> "Olá, este é o nosso trabalho final de Teste de Software. Desenvolvemos o **AgendaFácil**, uma API REST para agendamento de serviços, como corte de cabelo, barba, manicure e massagem. O foco do trabalho não é o sistema em si, mas como aplicamos três técnicas de teste: **BDD**, **Fault Injection** e **Teste de Desempenho**."

**Na tela:** `docs/01-requisitos-e-regras.md`, tabela de requisitos e regras.

> "Implementamos os cinco requisitos do catálogo: consultar serviços, agendar, consultar agendamentos, cancelar e verificar disponibilidade. Seguimos as regras de negócio RN01 a RN07 e criamos uma regra nossa, a RN08: o atendimento é das 8h às 18h. Também decidimos que existe um único profissional, então dois agendamentos não podem se sobrepor, mesmo que sejam de serviços diferentes, e consideramos a duração de cada serviço."

> "Usamos Java 21 com Spring Boot e banco H2, que persiste em arquivo. Para os testes, usamos Cucumber no BDD, Mockito no Fault Injection e Gatling no teste de desempenho. Tudo roda pelo Maven."

**Na tela:** terminal → `mvn spring-boot:run` → abrir `http://localhost:8080/swagger-ui.html`.

> "Vamos ver a API funcionando pelo Swagger."

Demonstrar, falando o resultado de cada passo:
1. `GET /services` → "Aqui estão os quatro serviços, com nome, descrição, preço e duração."
2. `POST /appointments` (data futura, 10:00) → "Agendamento criado, status 201, ativo, terminando às 10:30 por causa da duração do corte."
3. `POST` às 10:15 → "Tentando outro horário que se sobrepõe: o sistema recusa com 409 e explica que o horário está indisponível. Essa é a RN04."
4. `GET /appointments/availability` → "Na consulta de disponibilidade, 10:00 não aparece mais."
5. `PATCH /appointments/1/cancel` → "Cancelando, o status vira CANCELADO e o horário é liberado." Repetir → "Cancelar de novo dá 409, pela RN05."

---

## Parte 2 – BDD (~2,5 min)

**Na tela:** `src/test/resources/features/agendamento.feature`.

> "No BDD, escrevemos o comportamento esperado em linguagem natural, em português, com a estrutura Dado, Quando, Então. São três arquivos de funcionalidade e 15 cenários no total, cobrindo casos de sucesso, de falha e regras de negócio."

Mostrar três cenários:
- **Sucesso:** "Agendamento realizado com sucesso". "Dado que o horário está livre, quando o cliente agenda, então o sistema confirma, e o horário deixa de aparecer como disponível."
- **Falha + regra:** "Impedir agendamento em horário ocupado". "Testa a RN04: um agendamento às 14:15 conflita com outro de 14:00 a 14:30."
- **Esquema do Cenário (RN08):** "Aqui usamos um esquema com exemplos: o mesmo cenário roda para 7:30, 17:45 e 22:00, todos fora do horário de funcionamento."

**Na tela:** `AgendamentoSteps.java`, um método `@Quando`.

> "Cada frase do cenário está ligada a um método Java. Os testes sobem a aplicação de verdade e fazem requisições HTTP reais, como um cliente faria. As datas são relativas, como 'daqui a 2 dias', para o teste continuar válido no futuro."

**Na tela:** terminal → `mvn test -Dtest=CucumberTest` → depois `start target\cucumber-report.html`.

> "Executando... 15 cenários, 0 falhas. Este é o relatório HTML gerado pelo Cucumber, com cada passo em verde."

---

## Parte 3 – Fault Injection (~3,5 min)

**Na tela:** `docs/03-fault-injection.md`, tabela de resumo.

> "No Fault Injection, provocamos falhas de propósito para ver como a aplicação reage. Usamos o Mockito: colocamos um *spy* sobre o repositório real. O banco continua funcionando, mas conseguimos fazer um método específico falhar em um momento específico."

> "Em cada cenário verificamos quatro coisas: se a resposta HTTP é adequada, se os dados ficaram consistentes, se as regras de negócio continuam valendo e se o sistema se recupera quando a falha some."

**Na tela:** `FaultInjectionTest.java`, método `fi02_falhaAoAtualizarStatusNoCancelamento`.

> "Por exemplo, no FI-02 o banco falha bem na hora de gravar o cancelamento. O esperado é que o sistema responda 503 e que o agendamento **continue ativo**. Se o horário fosse liberado sem o cancelamento ter sido gravado, outro cliente poderia pegar um horário que ainda está reservado. O teste confirma que a transação foi desfeita, que o horário continua ocupado e que, quando a falha some, o cancelamento funciona."

> "Os outros cenários: no FI-01 o banco cai ao gravar um agendamento e nada fica salvo pela metade. No FI-03 a verificação de conflitos dá timeout, e o sistema **não confirma** o agendamento sem conseguir validar, que é a RN07. No FI-04 o banco está fora do ar na consulta de serviços, e a resposta não expõe detalhes internos como a URL do banco."

**Na tela:** terminal → `mvn test -Dtest="FaultInjectionTest,ConcurrencyFaultInjectionTest"`.

> "Todos passando. No log aparecem os erros que nós mesmos injetamos, tratados pela aplicação."

**Destaque – FI-05.**

> "O cenário mais interessante foi o FI-05, porque encontrou um **defeito real**. Injetamos uma latência de 300 milissegundos na verificação de conflitos e mandamos 5 pedidos ao mesmo tempo para o mesmo horário."

**Na tela:** terminal → `mvn test -Dtest=ConcurrencyWithoutLockDemoTest -Ddemonstrar.falha.sem.lock=true` → destacar a linha `status HTTP recebidos = [201, 201, 201, 201, 201]`.

> "Na versão original, os 5 pedidos foram aceitos e o mesmo horário foi reservado 5 vezes, violando a RN04. Os testes BDD não pegaram isso porque fazem uma requisição por vez. Os 5 pedidos verificavam o conflito ao mesmo tempo, antes de qualquer um gravar."

**Na tela:** `AppointmentService.java`, método `create` com o `ReentrantLock`.

> "A correção foi fazer a verificação e a gravação acontecerem juntas, protegidas por uma trava. Com isso, só 1 pedido é aceito e os outros 4 recebem 409. A limitação é que essa trava vale para uma instância da aplicação. Com vários servidores, a proteção teria que ir para o banco, por exemplo com uma restrição no PostgreSQL ou um lock pessimista."

---

## Parte 4 – Teste de desempenho (~2,5 min)

**Na tela:** `AvailabilitySimulation.java`.

> "Para o desempenho escolhemos o endpoint de disponibilidade, que é consultado antes de qualquer agendamento. Usamos o Gatling com usuários simultâneos constantes por 60 segundos: cada usuário faz a consulta e é imediatamente substituído por outro. Antes do teste, criamos 7 agendamentos na data consultada, e as condições são idênticas nos dois experimentos."

**Na tela:** com a API rodando, outro terminal → `mvn gatling:test -Dusers=10`. Se preferir não esperar 1 minuto no vídeo, mostrar o começo e cortar para o resultado.

> "Este é o experimento A, com 10 usuários simultâneos..."

**Na tela:** relatórios HTML de A e B (`evidencias/desempenho/.../index.html`) e depois a tabela em `docs/04-desempenho.md`.

> "Comparando os dois: com 10 usuários tivemos cerca de 17.900 requisições por segundo e p95 de 1 ms. Com 30 usuários, cerca de 19.300 requisições por segundo e p95 de 4 ms. Zero erros nos dois."

> "Triplicamos os usuários e a vazão subiu só 8%, enquanto o p95 quadruplicou. Isso mostra que a aplicação já estava saturada: as requisições extras não são atendidas mais rápido, elas esperam na fila. Mesmo assim não houve nenhum erro."

> "Limitações: o Gatling e a API rodaram na mesma máquina, disputando a CPU, e o H2 roda dentro da aplicação, sem rede. Com um banco real em outro servidor, os tempos seriam maiores. Como melhorias, propomos cache da disponibilidade, ajuste dos pools de conexão e paginação na listagem de agendamentos."

---

## Parte 5 – Conclusão (~1 min)

**Na tela:** README.md ou a pasta `evidencias/`.

> "Para concluir: o BDD garantiu que o sistema faz o que deveria, com cenários que qualquer pessoa consegue ler. O Fault Injection mostrou como o sistema reage ao inesperado e encontrou uma falha de concorrência que os testes funcionais não pegavam. O teste de desempenho mostrou o ponto em que a aplicação satura."

> "O principal aprendizado foi que testar só o caminho feliz não basta: o defeito mais grave só apareceu quando simulamos uma situação adversa."

> "Todo o código, os cenários, os scripts, as evidências e as instruções de execução estão no repositório. Obrigado!"
