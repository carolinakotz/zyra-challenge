// espelha o PainelSaidaDTO do backend (GET /painel, só admin)
// os nomes dos campos são o contrato JSON: não renomear
// "mês" e "semana" seguem o horário de São Paulo; a semana vai de segunda a domingo
export interface PainelSaidaDTO {
  realizacoesPendentes: number
  usuariosAtivos: number
  resgatesMes: number
  contatosSemana: number
}
