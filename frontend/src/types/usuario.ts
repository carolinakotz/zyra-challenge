// espelham os records do backend (br.com.zyra.dto)
// os nomes dos campos são o contrato JSON: não renomear

// o que o frontend envia no POST /usuarios (criar conta)
// sem campo de perfil: toda conta criada pelo site é USUARIO (quem decide é o backend)
// a resposta é o mesmo LoginSaidaDTO do login (types/autenticacao.ts)
export interface UsuarioEntradaDTO {
  nome: string
  email: string
  senha: string
  aceiteTermos: boolean
  // código da caixa "Não sou um robô" (reCAPTCHA); o backend confere com o Google
  tokenCaptcha: string
}

// estados da conta (enum StatusConta do backend)
// ATIVO: normal; BLOQUEADO: suspensa pelo admin; EXCLUIDO: a própria pessoa excluiu (dados anonimizados)
export type StatusConta = 'ATIVO' | 'BLOQUEADO' | 'EXCLUIDO'

// um usuário na lista do admin (GET /usuarios): só o necessário para encontrar a conta
// dataCadastro só com a data ("2026-11-30")
export interface UsuarioAdminSaidaDTO {
  idUsuario: number
  nome: string
  email: string
  status: StatusConta
  dataCadastro: string
}

// detalhe de um usuário para o admin (GET /usuarios/{id} e resposta do PUT /usuarios/{id}/status)
// totalRealizacoes: aprovadas; totalResgates: concluídos (sem os cancelados)
export interface UsuarioDetalheSaidaDTO extends UsuarioAdminSaidaDTO {
  saldo: number
  totalRealizacoes: number
  totalResgates: number
}

// o que o admin envia no PUT /usuarios/{id}/status
// EXCLUIDO não é aceito: só a própria pessoa exclui a conta
export interface StatusContaEntradaDTO {
  status: Exclude<StatusConta, 'EXCLUIDO'>
}
