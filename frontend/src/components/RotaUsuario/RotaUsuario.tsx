import { Navigate, Outlet, useLocation } from 'react-router'
import { useSessao } from '../../hooks/useSessao'
import type { DestinoLogin } from '../../types/navegacao'

// envolve as rotas do usuário logado (/conta/...) no main.tsx; irmã do RotaAdmin.
// sem sessão: manda para o /entrar guardando a página pedida, para voltar depois do login.
// sessão de admin: manda para o painel (/admin), porque contas de admin não realizam missões.
// é só experiência do usuário: quem protege de verdade é o backend (401/403)
function RotaUsuario() {
  const { ehAdmin, ehUsuario } = useSessao()
  const location = useLocation()

  if (ehAdmin) {
    return <Navigate to="/admin" replace />
  }

  if (!ehUsuario) {
    const destino: DestinoLogin = { de: `${location.pathname}${location.search}`, perfil: 'USUARIO' }
    return <Navigate to="/entrar" replace state={destino} />
  }

  return <Outlet />
}

export default RotaUsuario
