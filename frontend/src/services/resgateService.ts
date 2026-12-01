import { enviar, obter, obterComTotal, type ListaComTotal } from './api'
import type {
  ResgateAdminSaidaDTO,
  ResgateEntradaDTO,
  ResgateSaidaDTO,
  ResgateSimulacaoSaidaDTO,
  StatusResgate,
} from '../types/resgate'

// cada função corresponde a um método do ResgateResource (usuário) ou do ResgateAdminResource (admin)
// as do usuário não recebem id: o backend descobre a conta pelo token
const CAMINHO = '/conta/resgates'
const CAMINHO_ADMIN = '/resgates'

// GET /conta/resgates/simulacao?pontos= -> ResgateResource.simular(pontos)
// só calcula (não grava); fora das regras (mínimo 600, múltiplos de 50): 400
export function simularResgate(pontos: number, signal?: AbortSignal): Promise<ResgateSimulacaoSaidaDTO> {
  const consulta = new URLSearchParams({ pontos: String(pontos) })
  return obter<ResgateSimulacaoSaidaDTO>(`${CAMINHO}/simulacao?${consulta}`, signal)
}

// POST /conta/resgates -> ResgateResource.resgatar(dto); 201 com o resgate e o código de recarga
// envia SÓ os pontos convertidos; saldo insuficiente: 409; fora das regras: 400
export function resgatarPontos(dados: ResgateEntradaDTO): Promise<ResgateSaidaDTO> {
  return enviar<ResgateSaidaDTO>(CAMINHO, dados, 'POST')
}

// GET /conta/resgates?pagina=&tamanho= -> ResgateResource.listar(...); mais recentes primeiro
export function listarMeusResgates(pagina: number, tamanho: number, signal?: AbortSignal): Promise<ResgateSaidaDTO[]> {
  const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
  return obter<ResgateSaidaDTO[]>(`${CAMINHO}?${consulta}`, signal)
}

// GET /resgates?status=&pagina=&tamanho= -> ResgateAdminResource.listar(...); só admin
// status null = todos; mais recentes primeiro; o total do filtro vem no header X-Total-Count
export function listarResgates(
  status: StatusResgate | null,
  pagina: number,
  tamanho: number,
  signal?: AbortSignal,
): Promise<ListaComTotal<ResgateAdminSaidaDTO>> {
  const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
  if (status !== null) consulta.set('status', status)
  return obterComTotal<ResgateAdminSaidaDTO>(`${CAMINHO_ADMIN}?${consulta}`, signal)
}

// PUT /resgates/{id}/cancelamento -> ResgateAdminResource.cancelar(id); só admin
// os pontos voltam para o usuário como estorno no extrato; já cancelado: 409
export function cancelarResgate(id: number): Promise<ResgateAdminSaidaDTO> {
  return enviar<ResgateAdminSaidaDTO>(`${CAMINHO_ADMIN}/${id}/cancelamento`, {}, 'PUT')
}
