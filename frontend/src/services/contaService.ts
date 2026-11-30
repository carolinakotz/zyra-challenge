import { enviar, obter } from './api'
import type { ContaEntradaDTO, ContaSaidaDTO, ExclusaoContaEntradaDTO, SenhaEntradaDTO } from '../types/conta'
import type { MovimentoSaidaDTO, RealizacaoSaidaDTO, StatusRealizacao } from '../types/realizacao'

// cada função corresponde a um método do ContaResource (backend)
// nenhuma recebe id: o backend descobre a conta pelo token
const CAMINHO = '/conta'

// GET /conta -> ContaResource.buscar()
export function buscarConta(signal?: AbortSignal): Promise<ContaSaidaDTO> {
  return obter<ContaSaidaDTO>(CAMINHO, signal)
}

// GET /conta/realizacoes?status=&pagina=&tamanho= -> ContaResource.listarRealizacoes(...)
// status null: todas; das mais recentes para as mais antigas
export function listarMinhasRealizacoes(
  status: StatusRealizacao | null,
  pagina: number,
  tamanho: number,
  signal?: AbortSignal,
): Promise<RealizacaoSaidaDTO[]> {
  const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
  if (status !== null) consulta.set('status', status)
  return obter<RealizacaoSaidaDTO[]>(`${CAMINHO}/realizacoes?${consulta}`, signal)
}

// GET /conta/extrato?pagina=&tamanho= -> ContaResource.buscarExtrato(...); mais recentes primeiro
export function buscarExtrato(pagina: number, tamanho: number, signal?: AbortSignal): Promise<MovimentoSaidaDTO[]> {
  const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
  return obter<MovimentoSaidaDTO[]>(`${CAMINHO}/extrato?${consulta}`, signal)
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
