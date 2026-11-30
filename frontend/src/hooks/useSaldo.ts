import { useEffect, useSyncExternalStore } from 'react'
import { buscarConta } from '../services/contaService'

// saldo de pontos do usuário logado, para o cabeçalho
// fica fora do React (como a sessão) para qualquer tela poder pedir uma atualização,
// por exemplo depois de concluir uma missão, sem recarregar a página
let saldoAtual: number | null = null
const ouvintes = new Set<() => void>()

function trocarSaldo(novo: number | null) {
  if (novo === saldoAtual) return
  saldoAtual = novo
  ouvintes.forEach((avisar) => avisar())
}

function ouvirSaldo(avisar: () => void): () => void {
  ouvintes.add(avisar)
  return () => {
    ouvintes.delete(avisar)
  }
}

function saldoEmMemoria(): number | null {
  return saldoAtual
}

// busca o saldo de novo na API (GET /conta); quem conclui uma missão chama esta função
// erro na busca não quebra a tela: o cabeçalho só deixa de mostrar o número
export async function atualizarSaldo(): Promise<void> {
  try {
    const conta = await buscarConta()
    trocarSaldo(conta.saldo)
  } catch {
    trocarSaldo(null)
  }
}

// ativo = há sessão de usuário; sem sessão, o saldo é esquecido (outra pessoa pode entrar na mesma aba)
export function useSaldo(ativo: boolean): number | null {
  const saldo = useSyncExternalStore(ouvirSaldo, saldoEmMemoria)

  useEffect(() => {
    if (ativo) {
      void atualizarSaldo()
    } else {
      trocarSaldo(null)
    }
  }, [ativo])

  return ativo ? saldo : null
}
