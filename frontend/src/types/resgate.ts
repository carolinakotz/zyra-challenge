// espelham os records do backend (br.com.zyra.dto)
// os nomes dos campos são o contrato JSON: não renomear
// dinheiro SEMPRE em centavos inteiros (valorCentavos: 552 = R$ 5,52); o front só formata para exibir

// CONCLUIDO: pontos debitados e código gerado; CANCELADO: o admin cancelou e os pontos voltaram (estorno)
export type StatusResgate = 'CONCLUIDO' | 'CANCELADO'

// o que o frontend envia no POST /conta/resgates
// SÓ os pontos a converter: valor, taxa e total são calculados no backend
export interface ResgateEntradaDTO {
  pontosConvertidos: number
}

// o que a API devolve no GET /conta/resgates/simulacao?pontos= (nada é gravado)
// pontosTotal = pontosConvertidos + pontosTaxa; saldoSuficiente compara o saldo de agora com o total
export interface ResgateSimulacaoSaidaDTO {
  pontosConvertidos: number
  pontosTaxa: number
  pontosTotal: number
  valorCentavos: number
  saldo: number
  saldoSuficiente: boolean
}

// um resgate (resposta do POST e itens do histórico); dataResgate em UTC com "Z" no fim
export interface ResgateSaidaDTO {
  idResgate: number
  pontosConvertidos: number
  pontosTaxa: number
  pontosTotal: number
  valorCentavos: number
  codigoRecarga: string
  status: StatusResgate
  dataResgate: string
}

// um resgate na lista do admin (GET /resgates e resposta do PUT /resgates/{id}/cancelamento)
// traz o NOME de quem resgatou, nunca o e-mail; dataCancelamento só existe em resgate CANCELADO
export interface ResgateAdminSaidaDTO extends ResgateSaidaDTO {
  idUsuario: number
  nomeUsuario: string
  dataCancelamento: string | null
}
