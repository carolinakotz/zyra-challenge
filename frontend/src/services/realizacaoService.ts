import { enviar, obterComTotal, type ListaComTotal } from './api'
import type {
  RealizacaoAdminSaidaDTO,
  RealizacaoEntradaDTO,
  RealizacaoSaidaDTO,
  RecusaEntradaDTO,
  StatusRealizacao,
} from '../types/realizacao'

// cada função corresponde a um método do RealizacaoResource (backend)
// as listas do próprio usuário ficam no contaService (/conta/realizacoes e /conta/extrato)

// POST /missoes/{id}/realizacoes -> RealizacaoResource.realizar(idMissao, dto)
// só usuário; responde 201 com a realização APROVADA (automática) ou PENDENTE (manual)
// já realizada ou limite diário: 409; comprovante faltando: 400; missão inativa: 404
export function realizarMissao(idMissao: number, dados: RealizacaoEntradaDTO): Promise<RealizacaoSaidaDTO> {
  return enviar<RealizacaoSaidaDTO>(`/missoes/${idMissao}/realizacoes`, dados, 'POST')
}

// GET /realizacoes?status=&pagina=&tamanho= -> RealizacaoResource.listar(...); só admin
// fila das mais antigas para as mais novas; o total do filtro vem no header X-Total-Count
export function listarRealizacoes(
  status: StatusRealizacao,
  pagina: number,
  tamanho: number,
  signal?: AbortSignal,
): Promise<ListaComTotal<RealizacaoAdminSaidaDTO>> {
  const consulta = new URLSearchParams({ status, pagina: String(pagina), tamanho: String(tamanho) })
  return obterComTotal<RealizacaoAdminSaidaDTO>(`/realizacoes?${consulta}`, signal)
}

// PUT /realizacoes/{id}/aprovacao -> RealizacaoResource.aprovar(id); só admin
// os pontos entram no extrato do usuário; já avaliada: 409
export function aprovarRealizacao(id: number): Promise<RealizacaoAdminSaidaDTO> {
  return enviar<RealizacaoAdminSaidaDTO>(`/realizacoes/${id}/aprovacao`, {}, 'PUT')
}

// PUT /realizacoes/{id}/recusa -> RealizacaoResource.recusar(id, dto); só admin
// nenhum ponto é creditado; o usuário vê o motivo em "Minhas missões"; já avaliada: 409
export function recusarRealizacao(id: number, dados: RecusaEntradaDTO): Promise<RealizacaoAdminSaidaDTO> {
  return enviar<RealizacaoAdminSaidaDTO>(`/realizacoes/${id}/recusa`, dados, 'PUT')
}
