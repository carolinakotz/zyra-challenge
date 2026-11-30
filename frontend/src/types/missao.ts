// espelham os records do backend (br.com.zyra.dto)
// os nomes dos campos são o contrato JSON: não renomear

// como a realização é confirmada: pontos na hora ou análise da equipe
export type ValidacaoMissao = 'AUTOMATICA' | 'MANUAL'

// quantas vezes a pessoa pode realizar a missão
export type FrequenciaMissao = 'UNICA' | 'DIARIA' | 'SEMANAL'

// o que a API devolve sobre uma conquista
export interface ConquistaSaidaDTO {
  idConquista: number
  pontosRecompensa: number
  idMissao: number
}

// o que a API devolve sobre uma missão
// conquista pode faltar ou vir null se a missão ainda não tiver conquista cadastrada
// ativa: false só aparece para o admin (visitantes e usuários só recebem missões ativas)
export interface MissaoSaidaDTO {
  id: number
  nomeMissao: string
  requisito: string
  conquista?: ConquistaSaidaDTO | null
  ativa: boolean
  validacao: ValidacaoMissao
  frequencia: FrequenciaMissao
}

// o que o frontend envia no POST/PUT de /missoes (sem id, sem conquista e sem ativação)
export interface MissaoEntradaDTO {
  nomeMissao: string
  requisito: string
  validacao: ValidacaoMissao
  frequencia: FrequenciaMissao
}
