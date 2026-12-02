import { enviar, obter, obterComTotal, type ListaComTotal } from './api'
import type { LoginSaidaDTO } from '../types/autenticacao'
import type {
  StatusContaEntradaDTO,
  UsuarioAdminSaidaDTO,
  UsuarioDetalheSaidaDTO,
  UsuarioEntradaDTO,
} from '../types/usuario'

// cada função corresponde a um método do UsuarioResource (backend)
const CAMINHO = '/usuarios'

// POST /usuarios -> UsuarioResource.cadastrar(dto)
// devolve o mesmo token do login: a pessoa já entra logada
// e-mail já cadastrado: 409 "Este e-mail já está cadastrado."; mais de 3 cadastros por hora: 429
export function cadastrarUsuario(dados: UsuarioEntradaDTO): Promise<LoginSaidaDTO> {
  return enviar<LoginSaidaDTO>(CAMINHO, dados, 'POST')
}

// GET /usuarios?busca=&pagina=&tamanho= -> UsuarioResource.listar(...); só admin
// cadastros mais novos primeiro; o total da busca vem no header X-Total-Count
export function listarUsuarios(
  busca: string,
  pagina: number,
  tamanho: number,
  signal?: AbortSignal,
): Promise<ListaComTotal<UsuarioAdminSaidaDTO>> {
  const consulta = new URLSearchParams({ pagina: String(pagina), tamanho: String(tamanho) })
  if (busca !== '') consulta.set('busca', busca)
  return obterComTotal<UsuarioAdminSaidaDTO>(`${CAMINHO}?${consulta}`, signal)
}

// GET /usuarios/{id} -> UsuarioResource.detalhar(id); só admin; inexistente: 404
export function buscarUsuario(id: number, signal?: AbortSignal): Promise<UsuarioDetalheSaidaDTO> {
  return obter<UsuarioDetalheSaidaDTO>(`${CAMINHO}/${id}`, signal)
}

// PUT /usuarios/{id}/status -> UsuarioResource.alterarStatus(id, dto); só admin
// bloquear ou desbloquear; admin ou a própria conta: 400; conta excluída: 409
export function alterarStatusUsuario(id: number, dados: StatusContaEntradaDTO): Promise<UsuarioDetalheSaidaDTO> {
  return enviar<UsuarioDetalheSaidaDTO>(`${CAMINHO}/${id}/status`, dados, 'PUT')
}
