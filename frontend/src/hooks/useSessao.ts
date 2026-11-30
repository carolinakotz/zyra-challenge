import { useSyncExternalStore } from 'react'
import type { LoginSaidaDTO } from '../types/autenticacao'
import { limparSessao, ouvirSessao, salvarSessao, sessaoEmMemoria, type Sessao } from '../utils/sessaoArmazenada'

export interface ResultadoSessao {
  sessao: Sessao | null
  // só serve para mostrar ou esconder telas e botões; quem protege de verdade é o backend
  ehAdmin: boolean
  ehUsuario: boolean
  entrar: (saida: LoginSaidaDTO) => void
  sair: () => void
}

// sessão (de usuário ou de admin) para os componentes; re-renderiza sozinho quando a sessão muda
// (login, "Sair", token vencido ou 401 da API)
export function useSessao(): ResultadoSessao {
  const sessao = useSyncExternalStore(ouvirSessao, sessaoEmMemoria)

  return {
    sessao,
    ehAdmin: sessao?.perfil === 'ADMIN',
    ehUsuario: sessao?.perfil === 'USUARIO',
    entrar: salvarSessao,
    sair: limparSessao,
  }
}
