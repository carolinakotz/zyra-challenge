// espelham os records do backend (br.com.zyra.dto)
// os nomes dos campos são o contrato JSON: não renomear
// nenhuma rota de /conta recebe id: a conta é sempre a do token

// o que a API devolve no GET /conta e no PUT /conta
// dataCadastro vem só com a data, no formato "2026-11-30"
// saldo: soma do extrato, calculada no backend; pontosEmAnalise: realizações pendentes (não contam no saldo)
export interface ContaSaidaDTO {
  nome: string
  email: string
  dataCadastro: string
  saldo: number
  pontosEmAnalise: number
  // false nas contas criadas pelo Google: sem troca de senha, e a exclusão é confirmada pelo Google
  possuiSenha: boolean
}

// o que o frontend envia no PUT /conta (só o nome pode mudar)
export interface ContaEntradaDTO {
  nome: string
}

// o que o frontend envia no PUT /conta/senha
export interface SenhaEntradaDTO {
  senhaAtual: string
  novaSenha: string
}

// o que o frontend envia no POST /conta/exclusao
// conta com senha: senha; conta criada pelo Google: credencialGoogle (token novo do botão do Google)
export interface ExclusaoContaEntradaDTO {
  senha?: string
  credencialGoogle?: string
}
