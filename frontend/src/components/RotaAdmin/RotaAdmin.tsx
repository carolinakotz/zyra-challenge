import { Navigate, Outlet, useLocation } from 'react-router'
import { useSessao } from '../../hooks/useSessao'
import type { DestinoLogin } from '../../types/navegacao'

// envolve as rotas de admin no main.tsx.
// sem sessão: manda para o /entrar guardando a página pedida, para voltar depois do login.
// sessão de usuário: manda para a área dele (/conta).
// é só experiência do usuário: quem protege de verdade é o backend (401/403)
function RotaAdmin() {
  const { ehAdmin, ehUsuario } = useSessao()
  const location = useLocation()

  if (ehUsuario) {
    return <Navigate to="/conta" replace />
  }

  if (!ehAdmin) {
    const destino: DestinoLogin = { de: `${location.pathname}${location.search}`, perfil: 'ADMIN' }
    return <Navigate to="/entrar" replace state={destino} />
  }

  return <Outlet />
}

export default RotaAdmin
