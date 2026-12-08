# language: pt
Funcionalidade: Realizar agendamento (RF02)
  Como cliente do estabelecimento
  Quero agendar um serviço em uma data e horário
  Para garantir meu atendimento

  Contexto:
    Dado que existe o serviço "Corte de cabelo" cadastrado

  @sucesso
  Cenário: Agendamento realizado com sucesso
    Dado que o horário de daqui a 2 dias às "10:00" está disponível para o serviço "Corte de cabelo"
    Quando o cliente "Maria Silva" solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "10:00"
    Então o sistema deve confirmar o agendamento
    E o agendamento deve terminar às "10:30"
    E o horário de daqui a 2 dias às "10:00" não deve estar disponível para o serviço "Corte de cabelo"

  @falha @regra-de-negocio @RN04
  Cenário: Impedir agendamento em horário ocupado
    Dado que existe um agendamento ativo do serviço "Corte de cabelo" para daqui a 2 dias às "14:00"
    Quando o cliente "João Souza" solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "14:15"
    Então o sistema deve rejeitar a solicitação com status 409
    E deve informar a mensagem "horário indisponível"

  @sucesso @regra-de-negocio @RN04
  Cenário: Permitir agendamento logo após o término de outro
    Dado que existe um agendamento ativo do serviço "Corte de cabelo" para daqui a 2 dias às "14:00"
    Quando o cliente "João Souza" solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "14:30"
    Então o sistema deve confirmar o agendamento

  @falha @regra-de-negocio @RN03
  Cenário: Impedir agendamento para data passada
    Quando o cliente "Maria Silva" solicita um agendamento do serviço "Corte de cabelo" para ontem às "10:00"
    Então o sistema deve rejeitar a solicitação com status 422
    E deve informar a mensagem "RN03"
    E nenhum agendamento deve ter sido gravado

  @falha @regra-de-negocio @RN01
  Cenário: Rejeitar agendamento sem o contato do cliente
    Quando um cliente sem contato solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "10:00"
    Então o sistema deve rejeitar a solicitação com status 400
    E deve informar a mensagem "RN01: o contato do cliente é obrigatório"
    E nenhum agendamento deve ter sido gravado

  @falha @regra-de-negocio @RN02
  Cenário: Rejeitar agendamento de serviço não cadastrado
    Quando o cliente "Maria Silva" solicita um agendamento do serviço de código 999 para daqui a 2 dias às "10:00"
    Então o sistema deve rejeitar a solicitação com status 422
    E deve informar a mensagem "RN02"
    E nenhum agendamento deve ter sido gravado

  @falha @regra-de-negocio @RN08
  Esquema do Cenário: Rejeitar agendamento fora do horário de funcionamento
    Quando o cliente "Maria Silva" solicita um agendamento do serviço "Corte de cabelo" para daqui a 2 dias às "<horario>"
    Então o sistema deve rejeitar a solicitação com status 422
    E deve informar a mensagem "RN08"

    Exemplos:
      | horario |
      | 07:30   |
      | 17:45   |
      | 22:00   |
