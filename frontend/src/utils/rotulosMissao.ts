import type { FrequenciaMissao, ValidacaoMissao } from '../types/missao'

// textos da tela para os valores que vêm da API

export const ROTULO_FREQUENCIA: Record<FrequenciaMissao, string> = {
  UNICA: 'Uma vez',
  DIARIA: 'Diária',
  SEMANAL: 'Semanal',
}

export const ROTULO_VALIDACAO: Record<ValidacaoMissao, string> = {
  AUTOMATICA: 'Pontos na hora',
  MANUAL: 'Análise da equipe',
}

// explicações mostradas no formulário de missão (admin)
export const DESCRICAO_FREQUENCIA: Record<FrequenciaMissao, string> = {
  UNICA: 'Cada pessoa pode realizar a missão uma única vez.',
  DIARIA: 'Pode ser realizada uma vez por dia.',
  SEMANAL: 'Pode ser realizada uma vez por semana (de segunda a domingo).',
}

export const DESCRICAO_VALIDACAO: Record<ValidacaoMissao, string> = {
  AUTOMATICA: 'Os pontos entram assim que a pessoa conclui. Indicada para missões simples, como um check-in.',
  MANUAL: 'A pessoa descreve como realizou e a equipe aprova antes de os pontos entrarem.',
}
