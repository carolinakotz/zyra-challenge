import { obter } from './api'
import type { PainelSaidaDTO } from '../types/painel'

// cada função corresponde a um método do PainelResource (backend)

// GET /painel -> PainelResource.buscar(); só admin
// definida fora de componente, então já é estável para o useFetch
export function buscarPainel(signal?: AbortSignal): Promise<PainelSaidaDTO> {
  return obter<PainelSaidaDTO>('/painel', signal)
}
