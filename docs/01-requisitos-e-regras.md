# Funcionalidades, regras de negócio e decisões

## Requisitos funcionais implementados

Implementamos **todos** os requisitos do catálogo, porque os três desafios usam cada um deles:

| RF | Requisito | Endpoint | Usado em |
|---|---|---|---|
| RF01 | Consultar serviços (nome, descrição, preço, duração) | `GET /services` | BDD, FI-04 |
| RF02 | Realizar agendamento | `POST /appointments` | BDD, FI-01, FI-03, FI-05 |
| RF03 | Consultar agendamentos | `GET /appointments`, `GET /appointments/{id}` | BDD, FI-02 |
| RF04 | Cancelar agendamento | `PATCH /appointments/{id}/cancel` | BDD, FI-02 |
| RF05 | Verificar disponibilidade | `GET /appointments/availability?serviceId=&date=` | BDD, FI-03, Desempenho |

## Regras de negócio

| Regra | Descrição | Onde é garantida | Resposta |
|---|---|---|---|
| RN01 | Nome e contato do cliente são obrigatórios | Bean Validation em `AppointmentRequest` | 400 |
| RN02 | Só serviços cadastrados podem ser agendados | `AppointmentService.validateAndSave` | 422 |
| RN03 | Não permitir datas/horários passados | `AppointmentService.validateAndSave` | 422 |
| RN04 | Dois agendamentos ativos não podem se sobrepor, considerando a duração | `Appointment.overlaps` + `AppointmentService` | 409 |
| RN05 | Só agendamentos existentes e não cancelados podem ser cancelados | `AppointmentService.cancel` | 404 / 409 |
| RN06 | O cancelamento libera o horário | A checagem de conflito considera só agendamentos `ATIVO` | – |
| RN07 | O agendamento só é confirmado depois de todas as validações | A gravação é o último passo, dentro de uma transação | – |
| **RN08** *(da equipe)* | O agendamento deve começar e terminar entre 08:00 e 18:00 | `AppointmentService.validateAndSave` | 422 |

## Decisões da equipe

- **Um único profissional.** A RN04 vale entre serviços diferentes: um corte às 10:00 bloqueia uma barba às 10:15.
- **Intervalo considerado:** `[início, início + duração)`. Um agendamento que começa exatamente quando outro termina é permitido (por exemplo, 14:00–14:30 e 14:30–15:00).
- **Disponibilidade:** horários de 30 em 30 minutos, de 08:00 até o último início que ainda termina às 18:00. Horários que já passaram não são exibidos.
- **Cancelamento lógico:** o registro não é apagado. O status muda para `CANCELADO` e `cancelledAt` é preenchido, o que mantém o histórico.
- **Códigos HTTP:** 400 para dados malformados, 404 para recurso inexistente, 409 para conflito com o estado atual, 422 para violação de regra de negócio, **503 para falha de infraestrutura** (banco indisponível ou timeout) e 500 para erro inesperado. As respostas de erro nunca expõem stack trace nem detalhes internos.
- **Concorrência:** a verificação de conflito e a gravação acontecem sob uma trava (`ReentrantLock`) e na mesma transação. Essa decisão veio do teste de Fault Injection FI-05 (ver [03-fault-injection.md](03-fault-injection.md)).
- **Fora do escopo:** autenticação, pagamento, notificações e interface gráfica. A API é demonstrada pelo Swagger UI e pelo `requests.http`.

## Formato de erro

```json
{
  "timestamp": "2026-12-08T13:05:00",
  "status": 409,
  "erro": "Conflict",
  "mensagem": "RN04: horário indisponível. Já existe um agendamento ativo entre 14:15 e 14:45 em 2026-12-10.",
  "detalhes": []
}
```
