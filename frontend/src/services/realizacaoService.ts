import { enviar } from './api'
import type { RealizacaoEntradaDTO, RealizacaoSaidaDTO } from '../types/realizacao'

// cada função corresponde a um método do RealizacaoResource (backend)
// as listas do próprio usuário ficam no contaService (/conta/realizacoes e /conta/extrato)

// POST /missoes/{id}/realizacoes -> RealizacaoResource.realizar(idMissao, dto)
// só usuário; responde 201 com a realização APROVADA (automática) ou PENDENTE (manual)
// já realizada ou limite diário: 409; comprovante faltando: 400; missão inativa: 404
export function realizarMissao(idMissao: number, dados: RealizacaoEntradaDTO): Promise<RealizacaoSaidaDTO> {
  return enviar<RealizacaoSaidaDTO>(`/missoes/${idMissao}/realizacoes`, dados, 'POST')
}
