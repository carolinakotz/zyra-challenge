import { Link, Navigate, useLocation } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EntrarComGoogle from '../components/EntrarComGoogle'
import FormularioLogin from '../components/FormularioLogin'
import { useSessao } from '../hooks/useSessao'
import { destinoAposLogin } from '../utils/destinoAposLogin'

// login de usuários e admins (o mesmo formulário para os dois perfis)
// página com uma seção só, no padrão das páginas de formulário
function PaginaEntrar() {
  const location = useLocation()
  const { sessao } = useSessao()

  // já logado (ou acabou de entrar): usuário volta para a página de onde veio ou vai para /conta;
  // admin volta para a página de onde veio ou vai para /admin.
  // replace: o /entrar sai do histórico, então o Voltar do navegador não cai de novo nele
  if (sessao) {
    return <Navigate to={destinoAposLogin(location.state, sessao.perfil)} replace />
  }

  return (
    <section
      aria-label="Entrar"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina titulo="Entrar:" descricao="Acesse sua conta para realizar missões e acompanhar seus pontos." />
      <FormularioLogin />
      {/* "Entrar com Google": só aparece com VITE_GOOGLE_CLIENT_ID */}
      <EntrarComGoogle modo="entrar" />

      {/* o state segue junto: depois de criar a conta, a pessoa volta para a página que queria */}
      <p className="mt-[2.4rem] text-center font-texto text-[1.5rem] text-text-dark">
        Ainda não tem conta?{' '}
        <Link to="/criar-conta" state={location.state} className="font-semibold text-hover underline">
          Criar conta
        </Link>
      </p>
    </section>
  )
}

export default PaginaEntrar
