import { useCallback } from 'react'
import { useSearchParams } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import FormularioResgate from '../components/FormularioResgate'
import ResumoPontos from '../components/ResumoPontos'
import { useFetch } from '../hooks/useFetch'
import { buscarConta } from '../services/contaService'
import { listarMeusResgates } from '../services/resgateService'
import type { ResgateSaidaDTO } from '../types/resgate'
import { formatarCentavos } from '../utils/formatarCentavos'
import { formatarDataHora } from '../utils/formatarDataHora'
import { CLASSE_STATUS_RESGATE, ROTULO_STATUS_RESGATE } from '../utils/rotulosResgate'

// resgates por página no histórico (o backend aceita até 100)
const TAMANHO_PAGINA = 10

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

// uma linha do histórico: valor em reais, pontos debitados, data, código e status
function LinhaResgate({ resgate }: { resgate: ResgateSaidaDTO }) {
  return (
    <li className="flex flex-wrap items-center justify-between gap-[1.2rem] border-b border-separator-light py-[1.4rem] last:border-b-0">
      <div className="flex flex-col gap-[0.2rem]">
        <span className="font-texto text-[1.6rem] font-bold text-title">{formatarCentavos(resgate.valorCentavos)}</span>
        <span className="font-texto text-[1.3rem] text-text-dark">
          {resgate.pontosTotal} pts ({resgate.pontosConvertidos} + {resgate.pontosTaxa} de taxa) ·{' '}
          <time dateTime={resgate.dataResgate}>{formatarDataHora(resgate.dataResgate)}</time>
        </span>
        <span className="font-texto text-[1.3rem] text-text-dark">
          Código: <span className="font-semibold tracking-[0.05em] text-title">{resgate.codigoRecarga}</span>
        </span>
      </div>
      {/* o status é escrito, não só indicado pela cor */}
      <span
        className={`rounded-full px-[1.2rem] py-[0.2rem] font-texto text-[1.3rem] font-semibold ${CLASSE_STATUS_RESGATE[resgate.status]}`}
      >
        {ROTULO_STATUS_RESGATE[resgate.status]}
      </span>
    </li>
  )
}

// "Resgates" (/conta/resgates): saldo, novo resgate (simulação, confirmação e código) e histórico
function PaginaResgates() {
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))

  // saldo e pontos em análise vêm do GET /conta (calculados no backend)
  const { dados: conta, recarregar: recarregarConta } = useFetch(buscarConta)

  // useCallback: nova busca só quando a página muda (sem isso o useFetch entraria em loop)
  const busca = useCallback((sinal: AbortSignal) => listarMeusResgates(pagina, TAMANHO_PAGINA, sinal), [pagina])
  const { dados: resgates, carregando, erro, recarregar } = useFetch(busca)

  const vazio = !carregando && erro === null && resgates !== null && resgates.length === 0
  // a API não informa o total: se a página veio cheia, pode haver uma próxima
  const temProxima = !carregando && resgates !== null && resgates.length === TAMANHO_PAGINA

  function irParaPagina(nova: number) {
    setParametros(nova === 0 ? {} : { pagina: String(nova) })
  }

  // depois de um resgate: saldo novo e o resgate aparecendo no histórico
  function aoResgatar() {
    recarregarConta()
    recarregar()
  }

  return (
    <section
      aria-label="Resgates"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Resgates:"
        descricao="Converta seus pontos em saldo de transporte público. A integração com a RecargaPay é simulada."
      />

      {conta && <ResumoPontos saldo={conta.saldo} pontosEmAnalise={conta.pontosEmAnalise} />}

      <FormularioResgate aoResgatar={aoResgatar} />

      <h2 className="mx-auto mt-[4.8rem] mb-[1.6rem] max-w-[76rem] font-texto text-[2rem] font-bold text-title">
        Histórico
      </h2>

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando resgates..."
        mensagemVazio={pagina === 0 ? 'Nenhum resgate ainda.' : 'Nenhum resgate nesta página.'}
      >
        <ul className="mx-auto max-w-[76rem] rounded-xl bg-card-light-green px-[2rem] shadow-cartao tablet:px-[2.8rem]">
          {resgates?.map((resgate) => (
            <LinhaResgate key={resgate.idResgate} resgate={resgate} />
          ))}
        </ul>
      </EstadoRequisicao>

      {(pagina > 0 || temProxima) && (
        <nav aria-label="Páginas do histórico" className="mt-[3.2rem] flex items-center justify-center gap-[1.6rem]">
          <button
            type="button"
            onClick={() => irParaPagina(pagina - 1)}
            disabled={pagina === 0 || carregando}
            className={CLASSE_BOTAO_PAGINA}
          >
            Anterior
          </button>
          <span className="font-texto text-[1.5rem] text-text-dark">Página {pagina + 1}</span>
          <button
            type="button"
            onClick={() => irParaPagina(pagina + 1)}
            disabled={!temProxima}
            className={CLASSE_BOTAO_PAGINA}
          >
            Próxima
          </button>
        </nav>
      )}
    </section>
  )
}

export default PaginaResgates
