import { enviar } from './api'
import type { LoginSaidaDTO } from '../types/autenticacao'
import type { UsuarioEntradaDTO } from '../types/usuario'

// cada função corresponde a um método do UsuarioResource (backend)
const CAMINHO = '/usuarios'

// POST /usuarios -> UsuarioResource.cadastrar(dto)
// devolve o mesmo token do login: a pessoa já entra logada
// e-mail já cadastrado: 409 "Este e-mail já está cadastrado."; mais de 3 cadastros por hora: 429
export function cadastrarUsuario(dados: UsuarioEntradaDTO): Promise<LoginSaidaDTO> {
  return enviar<LoginSaidaDTO>(CAMINHO, dados, 'POST')
}
