# language: pt
Funcionalidade: Cancelar agendamento (RF04)
  Como cliente
  Quero cancelar um agendamento
  Para liberar o horário quando não puder comparecer

  Contexto:
    Dado que existe o serviço "Manicure" cadastrado

  @sucesso @regra-de-negocio @RN06
  Cenário: Cancelar agendamento libera o horário
    Dado que existe um agendamento ativo do serviço "Manicure" para daqui a 3 dias às "09:00"
    Quando o cliente solicita o cancelamento desse agendamento
    Então o status do agendamento deve ser "CANCELADO"
    E o horário de daqui a 3 dias às "09:00" deve estar disponível para o serviço "Manicure"
    E um novo agendamento do serviço "Manicure" para daqui a 3 dias às "09:00" deve ser aceito

  @falha @regra-de-negocio @RN05
  Cenário: Não permitir cancelar um agendamento já cancelado
    Dado que existe um agendamento cancelado do serviço "Manicure" para daqui a 3 dias às "11:00"
    Quando o cliente solicita o cancelamento desse agendamento
    Então o sistema deve rejeitar a solicitação com status 409
    E deve informar a mensagem "já está cancelado"

  @falha @RN05
  Cenário: Não permitir cancelar um agendamento inexistente
    Quando o cliente solicita o cancelamento do agendamento de código 987654
    Então o sistema deve rejeitar a solicitação com status 404
    E deve informar a mensagem "não encontrado"
