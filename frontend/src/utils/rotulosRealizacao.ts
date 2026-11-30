import type { StatusRealizacao, TipoMovimento } from '../types/realizacao'

// textos da tela para os valores que vêm da API

export const ROTULO_STATUS_REALIZACAO: Record<StatusRealizacao, string> = {
  PENDENTE: 'Em análise',
  APROVADA: 'Aprovada',
  RECUSADA: 'Recusada',
  CANCELADA: 'Cancelada',
}

// cores do selo de status (tokens de feedback do projeto)
export const CLASSE_STATUS_REALIZACAO: Record<StatusRealizacao, string> = {
  PENDENTE: 'bg-card-light-yellow text-text-dark',
  APROVADA: 'bg-sucesso-fundo text-sucesso-texto',
  RECUSADA: 'bg-erro-fundo text-erro-texto',
  CANCELADA: 'bg-card-gray text-text-dark',
}

export const ROTULO_TIPO_MOVIMENTO: Record<TipoMovimento, string> = {
  CREDITO: 'Crédito',
  DEBITO: 'Débito',
  ESTORNO: 'Estorno',
}
