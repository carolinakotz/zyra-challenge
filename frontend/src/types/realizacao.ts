// espelham os records do backend (br.com.zyra.dto)
// os nomes dos campos são o contrato JSON: não renomear

export type StatusRealizacao = 'PENDENTE' | 'APROVADA' | 'RECUSADA' | 'CANCELADA'

// CREDITO e ESTORNO somam no saldo; DEBITO subtrai
export type TipoMovimento = 'CREDITO' | 'DEBITO' | 'ESTORNO'

// o que o frontend envia no POST /missoes/{id}/realizacoes
// SÓ o comprovante (obrigatório na missão manual): os pontos vêm da missão, calculados no backend
export interface RealizacaoEntradaDTO {
  comprovante?: string
}

// o que a API devolve sobre uma realização
// datas em UTC com "Z" no fim; dataAvaliacao e motivoRecusa vêm null enquanto estiver pendente
export interface RealizacaoSaidaDTO {
  idRealizacao: number
  idMissao: number
  nomeMissao: string
  pontos: number
  status: StatusRealizacao
  comprovante: string | null
  motivoRecusa: string | null
  dataEnvio: string
  dataAvaliacao: string | null
}

// uma linha do extrato; pontos sempre positivo (o sinal vem do tipo)
export interface MovimentoSaidaDTO {
  idMovimento: number
  tipo: TipoMovimento
  pontos: number
  descricao: string
  dataMovimento: string
}
