import { enviar, obter } from './api'
import type { ContaEntradaDTO, ContaSaidaDTO, ExclusaoContaEntradaDTO, SenhaEntradaDTO } from '../types/conta'

// cada função corresponde a um método do ContaResource (backend)
// nenhuma recebe id: o backend descobre a conta pelo token
const CAMINHO = '/conta'

// GET /conta -> ContaResource.buscar()
export function buscarConta(signal?: AbortSignal): Promise<ContaSaidaDTO> {
  return obter<ContaSaidaDTO>(CAMINHO, signal)
}

// PUT /conta -> ContaResource.atualizar(dto)
export function atualizarNomeConta(dados: ContaEntradaDTO): Promise<ContaSaidaDTO> {
  return enviar<ContaSaidaDTO>(CAMINHO, dados, 'PUT')
}

// PUT /conta/senha -> ContaResource.alterarSenha(dto); senha atual errada: 400
export function alterarSenhaConta(dados: SenhaEntradaDTO): Promise<void> {
  return enviar<void>(`${CAMINHO}/senha`, dados, 'PUT')
}

// POST /conta/exclusao -> ContaResource.excluir(dto); senha errada: 400
export function excluirConta(dados: ExclusaoContaEntradaDTO): Promise<void> {
  return enviar<void>(`${CAMINHO}/exclusao`, dados, 'POST')
}
