import BlocoExclusaoConta from '../components/BlocoExclusaoConta'
import BlocoPerfil from '../components/BlocoPerfil'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import FormularioDadosConta from '../components/FormularioDadosConta'
import FormularioSenha from '../components/FormularioSenha'
import { useFetch } from '../hooks/useFetch'
import { buscarConta } from '../services/contaService'

// "Meu perfil" (/conta/perfil): dados da conta, troca de senha e exclusão da conta
// contas criadas pelo Google não têm senha: no lugar da troca de senha aparece um aviso
function PaginaPerfil() {
  // buscarConta é definida fora do componente, então é estável para o useFetch
  const { dados: conta, carregando, erro, recarregar } = useFetch(buscarConta)

  return (
    <section
      aria-label="Meu perfil"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina titulo="Meu perfil:" descricao="Cuide dos dados da sua conta." />

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={conta === null}
        aoTentarNovamente={recarregar}
        mensagemVazio="Não foi possível carregar os dados da conta."
      >
        {conta && (
          <div className="mx-auto flex max-w-[76rem] flex-col gap-[3.2rem]">
            <FormularioDadosConta conta={conta} />
            {conta.possuiSenha ? (
              <FormularioSenha />
            ) : (
              <BlocoPerfil titulo="Senha">
                <p className="font-texto text-[1.5rem] leading-[1.7] text-text-dark">
                  Sua conta entra pelo Google e não tem senha no Zyra. Para entrar, use o botão "Fazer login com o
                  Google" na página de login.
                </p>
              </BlocoPerfil>
            )}
            <BlocoExclusaoConta possuiSenha={conta.possuiSenha} />
          </div>
        )}
      </EstadoRequisicao>
    </section>
  )
}

export default PaginaPerfil
