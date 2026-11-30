import { Link } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import ResumoPontos from '../components/ResumoPontos'
import UltimoResgate from '../components/UltimoResgate'
import { useFetch } from '../hooks/useFetch'
import { buscarConta } from '../services/contaService'

interface Atalho {
  caminho: string
  titulo: string
  descricao: string
  icone: string
}

const ATALHOS: Atalho[] = [
  {
    caminho: '/conta/missoes',
    titulo: 'Minhas missões',
    descricao: 'Acompanhar as missões concluídas e o resultado da análise.',
    icone: 'fa-list-check',
  },
  {
    caminho: '/conta/extrato',
    titulo: 'Extrato',
    descricao: 'Ver cada ponto que entrou ou saiu da sua conta.',
    icone: 'fa-receipt',
  },
  {
    caminho: '/conta/resgates',
    titulo: 'Resgates',
    descricao: 'Converter pontos em saldo de transporte e ver os resgates feitos.',
    icone: 'fa-bus',
  },
  {
    caminho: '/conta/perfil',
    titulo: 'Meu perfil',
    descricao: 'Alterar o nome, trocar a senha ou excluir a conta.',
    icone: 'fa-user',
  },
  {
    caminho: '/missoes',
    titulo: 'Missões',
    descricao: 'Escolher uma missão sustentável e ganhar pontos.',
    icone: 'fa-leaf',
  },
]

// área do usuário logado (/conta): boas-vindas com o nome, saldo, pontos em análise, último resgate e atalhos
function PaginaConta() {
  // buscarConta é definida fora do componente, então é estável para o useFetch
  const { dados: conta, carregando, erro, recarregar } = useFetch(buscarConta)

  return (
    <section
      aria-label="Minha conta"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={false}
        aoTentarNovamente={recarregar}
        mensagemVazio=""
      >
        <CabecalhoPagina
          titulo={`Olá, ${conta?.nome ?? ''}!`}
          descricao="Esta é a sua área no Zyra: acompanhe seus pontos e suas missões."
        />

        {conta && <ResumoPontos saldo={conta.saldo} pontosEmAnalise={conta.pontosEmAnalise} />}

        <UltimoResgate />

        <ul className="mx-auto grid max-w-[76rem] gap-[2.4rem] tablet:grid-cols-2">
          {ATALHOS.map((atalho) => (
            <li key={atalho.caminho}>
              <Link
                to={atalho.caminho}
                className="flex h-full flex-col gap-[1.2rem] rounded-xl bg-card-green p-[2.4rem] shadow-cartao transition-[transform,box-shadow] duration-300 hover:scale-[1.04] hover:shadow-cartao-hover focus-visible:ring-3 focus-visible:ring-brand focus-visible:ring-offset-2 focus-visible:ring-offset-bg"
              >
                <i className={`fa-solid ${atalho.icone} text-[2.4rem] text-icon`} aria-hidden="true" />
                <h2 className="font-texto text-[1.9rem] font-bold text-title">{atalho.titulo}</h2>
                <p className="font-texto text-[1.5rem] leading-[1.6] text-text-dark">{atalho.descricao}</p>
              </Link>
            </li>
          ))}
        </ul>
      </EstadoRequisicao>
    </section>
  )
}

export default PaginaConta
