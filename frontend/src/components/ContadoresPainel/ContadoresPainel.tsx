import { Link } from 'react-router'
import { useFetch } from '../../hooks/useFetch'
import { buscarPainel } from '../../services/painelService'
import type { PainelSaidaDTO } from '../../types/painel'

interface Contador {
  campo: keyof PainelSaidaDTO
  rotulo: string
  // área do admin onde o número pode ser conferido
  caminho: string
  icone: string
}

const CONTADORES: Contador[] = [
  {
    campo: 'realizacoesPendentes',
    rotulo: 'Realizações pendentes',
    caminho: '/admin/realizacoes',
    icone: 'fa-hourglass-half',
  },
  { campo: 'usuariosAtivos', rotulo: 'Usuários ativos', caminho: '/admin/usuarios', icone: 'fa-users' },
  { campo: 'resgatesMes', rotulo: 'Resgates no mês', caminho: '/admin/resgates', icone: 'fa-bus' },
  { campo: 'contatosSemana', rotulo: 'Contatos na semana', caminho: '/admin/contatos', icone: 'fa-envelope' },
]

// os quatro números do painel do admin (GET /painel), cada um levando à área correspondente
// "mês" e "semana" seguem o horário de São Paulo (calculados no backend)
function ContadoresPainel() {
  // buscarPainel é definida fora do componente, então já é estável para o useFetch
  const { dados, carregando, erro, recarregar } = useFetch(buscarPainel)

  if (erro) {
    return (
      <p
        role="alert"
        className="mx-auto mb-[3.2rem] flex max-w-[100rem] flex-wrap items-center justify-center gap-[1.2rem] font-texto text-[1.5rem] text-text-dark"
      >
        Não foi possível carregar os contadores.
        <button
          type="button"
          onClick={recarregar}
          className="font-semibold text-nav underline underline-offset-4 hover:text-hover"
        >
          Tentar novamente
        </button>
      </p>
    )
  }

  return (
    <ul aria-label="Resumo do programa" className="mx-auto mb-[4rem] grid max-w-[100rem] grid-cols-2 gap-[1.6rem] tablet:grid-cols-4">
      {CONTADORES.map((contador) => (
        <li key={contador.campo}>
          <Link
            to={contador.caminho}
            className="flex h-full flex-col items-center gap-[0.6rem] rounded-xl bg-card-light-yellow p-[1.6rem] text-center shadow-cartao transition-[transform,box-shadow] duration-300 hover:scale-[1.04] hover:shadow-cartao-hover focus-visible:ring-3 focus-visible:ring-brand focus-visible:ring-offset-2 focus-visible:ring-offset-bg tablet:p-[2rem]"
          >
            <i className={`fa-solid ${contador.icone} text-[2rem] text-icon`} aria-hidden="true" />
            {/* enquanto carrega, um traço no lugar do número (sem pular o layout) */}
            <span className="font-titulo text-[3.2rem] leading-none font-bold text-title" aria-live="polite">
              {carregando || dados === null ? '–' : dados[contador.campo]}
            </span>
            <span className="font-texto text-[1.4rem] leading-[1.4] text-text-dark">{contador.rotulo}</span>
          </Link>
        </li>
      ))}
    </ul>
  )
}

export default ContadoresPainel
