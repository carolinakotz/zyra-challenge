import { Link, Navigate, useLocation } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import FormularioCriarConta from '../components/FormularioCriarConta'
import { useSessao } from '../hooks/useSessao'
import { destinoAposLogin } from '../utils/destinoAposLogin'

// cadastro de usuários; a conta nasce com perfil USUARIO (decidido pelo backend)
function PaginaCriarConta() {
  const location = useLocation()
  const { sessao } = useSessao()

  // o cadastro já devolve o token: assim que a conta é criada, a sessão existe e a pessoa
  // é levada para a página de onde veio ou para /conta
  if (sessao) {
    return <Navigate to={destinoAposLogin(location.state, sessao.perfil)} replace />
  }

  return (
    <section
      aria-label="Criar conta"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Criar conta:"
        descricao="Cadastre-se para realizar missões sustentáveis e acumular pontos."
      />
      <FormularioCriarConta />

      <p className="mt-[2.4rem] text-center font-texto text-[1.5rem] text-text-dark">
        Já tem conta?{' '}
        <Link to="/entrar" state={location.state} className="font-semibold text-hover underline">
          Entrar
        </Link>
      </p>
    </section>
  )
}

export default PaginaCriarConta
