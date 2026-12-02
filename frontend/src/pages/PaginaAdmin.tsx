import { Link } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import ContadoresPainel from '../components/ContadoresPainel'

interface AreaAdmin {
  caminho: string
  titulo: string
  descricao: string
  icone: string
}

const AREAS: AreaAdmin[] = [
  {
    caminho: '/admin/missoes',
    titulo: 'Missões',
    descricao: 'Ver todas as missões, editar, ativar e desativar.',
    icone: 'fa-list-check',
  },
  {
    caminho: '/admin/missoes/nova',
    titulo: 'Nova missão',
    descricao: 'Cadastrar uma missão com a sua conquista.',
    icone: 'fa-circle-plus',
  },
  {
    caminho: '/admin/realizacoes',
    titulo: 'Realizações',
    descricao: 'Aprovar ou recusar as missões manuais enviadas pelos usuários.',
    icone: 'fa-clipboard-check',
  },
  {
    caminho: '/admin/usuarios',
    titulo: 'Usuários',
    descricao: 'Buscar contas, ver o resumo de cada uma e bloquear ou desbloquear.',
    icone: 'fa-users',
  },
  {
    caminho: '/admin/resgates',
    titulo: 'Resgates',
    descricao: 'Acompanhar os resgates de pontos e cancelar, devolvendo os pontos.',
    icone: 'fa-bus',
  },
  {
    caminho: '/admin/contatos',
    titulo: 'Mensagens de contato',
    descricao: 'Ler e excluir as mensagens enviadas pelo site.',
    icone: 'fa-envelope',
  },
]

// painel do admin: contadores do programa e atalhos para as áreas de administração
function PaginaAdmin() {
  return (
    <section
      aria-label="Painel admin"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina titulo="Painel admin:" descricao="Acompanhe o programa e escolha uma área para administrar." />

      <ContadoresPainel />

      <ul className="mx-auto grid max-w-[100rem] gap-[2.4rem] tablet:grid-cols-2">
        {AREAS.map((area) => (
          <li key={area.caminho}>
            <Link
              to={area.caminho}
              className="flex h-full flex-col gap-[1.2rem] rounded-xl bg-card-green p-[2.4rem] shadow-cartao transition-[transform,box-shadow] duration-300 hover:scale-[1.04] hover:shadow-cartao-hover focus-visible:ring-3 focus-visible:ring-brand focus-visible:ring-offset-2 focus-visible:ring-offset-bg"
            >
              <i className={`fa-solid ${area.icone} text-[2.4rem] text-icon`} aria-hidden="true" />
              <h2 className="font-texto text-[1.9rem] font-bold text-title">{area.titulo}</h2>
              <p className="font-texto text-[1.5rem] leading-[1.6] text-text-dark">{area.descricao}</p>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

export default PaginaAdmin
