import { enviar, obter } from './api'
import type { ResgateEntradaDTO, ResgateSaidaDTO, ResgateSimulacaoSaidaDTO } from '../types/resgate'

// cada função corresponde a um método do ResgateResource (backend)
// nenhuma recebe id: o backend descobre a conta pelo token
const CAMINHO = '/conta/resgates'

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
