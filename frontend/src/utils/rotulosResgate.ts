import type { StatusResgate } from '../types/resgate'

// textos da tela para os valores que vêm da API

export const ROTULO_STATUS_RESGATE: Record<StatusResgate, string> = {
  CONCLUIDO: 'Concluído',
  CANCELADO: 'Cancelado',
}

// cores do selo de status (tokens de feedback do projeto)
export const CLASSE_STATUS_RESGATE: Record<StatusResgate, string> = {
  CONCLUIDO: 'bg-sucesso-fundo text-sucesso-texto',
  CANCELADO: 'bg-card-gray text-text-dark',
}

// regras de exibição do formulário (o backend confere de novo: estes valores só ajudam a pessoa)
export const PONTOS_MINIMO_RESGATE = 600
export const PONTOS_BLOCO_RESGATE = 50
export const PONTOS_MAXIMO_RESGATE = 1_000_000
