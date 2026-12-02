import type { StatusConta } from '../types/usuario'

// textos da tela para os estados da conta que vêm da API

export const ROTULO_STATUS_CONTA: Record<StatusConta, string> = {
  ATIVO: 'Ativa',
  BLOQUEADO: 'Bloqueada',
  EXCLUIDO: 'Excluída',
}

// cores do selo de estado (tokens de feedback do projeto)
export const CLASSE_STATUS_CONTA: Record<StatusConta, string> = {
  ATIVO: 'bg-sucesso-fundo text-sucesso-texto',
  BLOQUEADO: 'bg-erro-fundo text-erro-texto',
  EXCLUIDO: 'bg-card-gray text-text-dark',
}
