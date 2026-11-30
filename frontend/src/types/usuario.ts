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
}
