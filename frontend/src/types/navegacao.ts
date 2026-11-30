import type { Perfil } from './autenticacao'

// link interno com o texto que aparece na tela (ex.: links sugeridos na página de erro)
export interface LinkNavegacao {
  caminho: string
  rotulo: string
}

// aviso que uma página manda para a lista de missões pelo state do react-router
// (ex.: missão cadastrada, editada, excluída ou não encontrada)
export interface AvisoNavegacao {
  mensagem: string
  tipo: 'sucesso' | 'erro'
}

// o que o RotaAdmin e o RotaUsuario mandam para o /entrar: a página que a pessoa tentou abrir,
// para voltar para ela depois do login. perfil: quem pode abrir essa página; se quem entrar tiver
// outro perfil, vai para a página inicial do próprio perfil (evita mandar um usuário para uma tela de admin)
export interface DestinoLogin {
  de: string
  perfil?: Perfil
}

export function ehDestinoLogin(estado: unknown): estado is DestinoLogin {
  return (
    typeof estado === 'object' &&
    estado !== null &&
    'de' in estado &&
    typeof estado.de === 'string' &&
    (!('perfil' in estado) ||
      estado.perfil === undefined ||
      estado.perfil === 'ADMIN' ||
      estado.perfil === 'USUARIO')
  )
}

// location.state é unknown: confere o formato antes de usar
export function ehAvisoNavegacao(estado: unknown): estado is AvisoNavegacao {
  return (
    typeof estado === 'object' &&
    estado !== null &&
    'mensagem' in estado &&
    typeof estado.mensagem === 'string' &&
    'tipo' in estado &&
    (estado.tipo === 'sucesso' || estado.tipo === 'erro')
  )
}
