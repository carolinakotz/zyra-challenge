import { enviar } from './api'
import type { LoginEntradaDTO, LoginGoogleEntradaDTO, LoginSaidaDTO } from '../types/autenticacao'

// cada função corresponde a um método do AutenticacaoResource (backend)
const CAMINHO = '/autenticacao'

// POST /autenticacao/login -> AutenticacaoResource.fazerLogin(dto)
// e-mail ou senha errados: a API responde 401 com "E-mail ou senha inválidos."
export function fazerLogin(dados: LoginEntradaDTO): Promise<LoginSaidaDTO> {
  return enviar<LoginSaidaDTO>(`${CAMINHO}/login`, dados, 'POST')
}

// POST /autenticacao/google -> AutenticacaoResource.entrarComGoogle(dto)
// entra, liga a conta Google a uma conta que já existe ou cria a conta (com aceiteTermos = true)
export function entrarComGoogle(dados: LoginGoogleEntradaDTO): Promise<LoginSaidaDTO> {
  return enviar<LoginSaidaDTO>(`${CAMINHO}/google`, dados, 'POST')
}
