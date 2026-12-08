# language: pt
Funcionalidade: Consultar serviços, agendamentos e disponibilidade (RF01, RF03, RF05)

  @sucesso @RF01
  Cenário: Consultar serviços disponíveis
    Quando o cliente consulta os serviços disponíveis
    Então devem ser listados 4 serviços com nome, descrição, preço e duração

  @sucesso @RF03
  Cenário: Consultar um agendamento específico
    Dado que existe o serviço "Barba" cadastrado
    E que existe um agendamento ativo do serviço "Barba" para daqui a 4 dias às "15:00"
    Quando o cliente consulta esse agendamento
    Então o status do agendamento deve ser "ATIVO"

  @regra-de-negocio @RF05 @RN04
  Cenário: Disponibilidade considera a duração do serviço
    Dado que existe o serviço "Massagem relaxante" cadastrado
    E que existe o serviço "Barba" cadastrado
    E que existe um agendamento ativo do serviço "Barba" para daqui a 5 dias às "10:00"
    Então o horário de daqui a 5 dias às "09:00" não deve estar disponível para o serviço "Massagem relaxante"
    E o horário de daqui a 5 dias às "08:30" deve estar disponível para o serviço "Barba"
    E o horário de daqui a 5 dias às "10:30" deve estar disponível para o serviço "Massagem relaxante"
