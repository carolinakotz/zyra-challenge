import { useCallback } from 'react'
import { useSearchParams } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import ResumoPontos from '../components/ResumoPontos'
import { useFetch } from '../hooks/useFetch'
import { buscarConta, buscarExtrato } from '../services/contaService'
import type { MovimentoSaidaDTO } from '../types/realizacao'
import { formatarDataHora } from '../utils/formatarDataHora'
import { ROTULO_TIPO_MOVIMENTO } from '../utils/rotulosRealizacao'

// movimentos por página (o backend aceita até 100)
const TAMANHO_PAGINA = 20

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

// uma linha do extrato: débito com sinal de menos, crédito e estorno com sinal de mais
function LinhaMovimento({ movimento }: { movimento: MovimentoSaidaDTO }) {
  const saida = movimento.tipo === 'DEBITO'
  return (
    <li className="flex items-center justify-between gap-[1.6rem] border-b border-separator-light py-[1.4rem] last:border-b-0">
      <div className="flex flex-col gap-[0.2rem]">
        <span className="font-texto text-[1.5rem] font-semibold break-words text-title">{movimento.descricao}</span>
        <span className="font-texto text-[1.3rem] text-text-dark">
          {ROTULO_TIPO_MOVIMENTO[movimento.tipo]} ·{' '}
          <time dateTime={movimento.dataMovimento}>{formatarDataHora(movimento.dataMovimento)}</time>
        </span>
      </div>
      <span className={`shrink-0 font-texto text-[1.6rem] font-bold ${saida ? 'text-erro' : 'text-sucesso-texto'}`}>
        {saida ? '−' : '+'}
        {movimento.pontos} pts
      </span>
    </li>
  )
}

// "Extrato" (/conta/extrato): saldo, pontos em análise e cada entrada ou saída de pontos
function PaginaExtrato() {
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))

  // saldo e pontos em análise vêm do GET /conta (calculados no backend)
  const { dados: conta } = useFetch(buscarConta)

  // useCallback: nova busca só quando a página muda (sem isso o useFetch entraria em loop)
  const busca = useCallback((sinal: AbortSignal) => buscarExtrato(pagina, TAMANHO_PAGINA, sinal), [pagina])
  const { dados: movimentos, carregando, erro, recarregar } = useFetch(busca)

  const vazio = !carregando && erro === null && movimentos !== null && movimentos.length === 0
  // a API não informa o total: se a página veio cheia, pode haver uma próxima
  const temProxima = !carregando && movimentos !== null && movimentos.length === TAMANHO_PAGINA

  function irParaPagina(nova: number) {
    setParametros(nova === 0 ? {} : { pagina: String(nova) })
  }

  return (
    <section
      aria-label="Extrato de pontos"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina titulo="Extrato:" descricao="Cada ponto que entrou ou saiu da sua conta." />

      {conta && <ResumoPontos saldo={conta.saldo} pontosEmAnalise={conta.pontosEmAnalise} />}

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando extrato..."
        mensagemVazio={pagina === 0 ? 'Nenhum movimento ainda. Conclua uma missão para ganhar pontos!' : 'Nenhum movimento nesta página.'}
      >
        <ul className="mx-auto max-w-[76rem] rounded-xl bg-card-light-green px-[2rem] shadow-cartao tablet:px-[2.8rem]">
          {movimentos?.map((movimento) => (
            <LinhaMovimento key={movimento.idMovimento} movimento={movimento} />
          ))}
        </ul>
      </EstadoRequisicao>

      {(pagina > 0 || temProxima) && (
        <nav aria-label="Páginas do extrato" className="mt-[3.2rem] flex items-center justify-center gap-[1.6rem]">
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

export default PaginaExtrato
