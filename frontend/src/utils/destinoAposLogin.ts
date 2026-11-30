import type { Perfil } from '../types/autenticacao'
import { ehDestinoLogin } from '../types/navegacao'

// para onde ir quando não se sabe de onde a pessoa veio (ou ela não pode abrir aquela página)
const DESTINO_PADRAO: Record<Perfil, string> = {
  USUARIO: '/conta',
  ADMIN: '/admin',
}

// páginas de login e cadastro: voltar para elas depois de entrar não faz sentido
const PAGINAS_DE_ENTRADA = ['/login', '/entrar', '/criar-conta']

// decide para onde ir depois do login (ou do cadastro), a partir do location.state.
// só aceita caminho interno ("/missoes/nova"): "//site.com" ou "https://..." levariam
// a pessoa para fora do Zyra logo depois de ela digitar a senha.
// se a página de origem exige outro perfil (ex.: usuário que tentou abrir uma tela de admin),
// vai para a página inicial do próprio perfil
export function destinoAposLogin(estado: unknown, perfil: Perfil): string {
  const padrao = DESTINO_PADRAO[perfil]
  if (!ehDestinoLogin(estado)) return padrao
  if (estado.perfil !== undefined && estado.perfil !== perfil) return padrao

  const caminho = estado.de
  const ehInterno = caminho.startsWith('/') && !caminho.startsWith('//') && !caminho.startsWith('/\\')
  if (!ehInterno) return padrao

  const semBusca = caminho.split('?')[0]
  if (PAGINAS_DE_ENTRADA.includes(semBusca)) return padrao

  return caminho
}
