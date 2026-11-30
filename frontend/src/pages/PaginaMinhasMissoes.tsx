import { useCallback } from 'react'
import { useSearchParams } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import { useFetch } from '../hooks/useFetch'
import { listarMinhasRealizacoes } from '../services/contaService'
import type { RealizacaoSaidaDTO, StatusRealizacao } from '../types/realizacao'
import { formatarDataHora } from '../utils/formatarDataHora'
import { CLASSE_STATUS_REALIZACAO, ROTULO_STATUS_REALIZACAO } from '../utils/rotulosRealizacao'

// realizações por página (o backend aceita até 100)
const TAMANHO_PAGINA = 20

const FILTROS: { status: StatusRealizacao | null; rotulo: string }[] = [
  { status: null, rotulo: 'Todas' },
  { status: 'PENDENTE', rotulo: 'Em análise' },
  { status: 'APROVADA', rotulo: 'Aprovadas' },
  { status: 'RECUSADA', rotulo: 'Recusadas' },
  { status: 'CANCELADA', rotulo: 'Canceladas' },
]

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

// status da URL (?status=APROVADA); valor desconhecido vira "todas"
function lerStatus(texto: string | null): StatusRealizacao | null {
  return FILTROS.find((filtro) => filtro.status === texto)?.status ?? null
}

// uma realização da lista.
// SEGURANÇA: comprovante e motivo da recusa são mostrados como texto puro ({...}); o React escapa o conteúdo.
// Nunca usar dangerouslySetInnerHTML aqui
function CartaoRealizacao({ realizacao }: { realizacao: RealizacaoSaidaDTO }) {
  return (
    <article
      aria-label={`Missão ${realizacao.nomeMissao}`}
      className="flex flex-col gap-[1.2rem] rounded-xl bg-card-light-green p-[2rem] shadow-cartao tablet:p-[2.4rem]"
    >
      <div className="flex flex-wrap items-center justify-between gap-[0.8rem]">
        <h2 className="font-texto text-[1.7rem] font-bold break-words text-title">{realizacao.nomeMissao}</h2>
        {/* o status é escrito, não só indicado pela cor */}
        <span
          className={`rounded-full px-[1.2rem] py-[0.2rem] font-texto text-[1.3rem] font-semibold ${CLASSE_STATUS_REALIZACAO[realizacao.status]}`}
        >
          {ROTULO_STATUS_REALIZACAO[realizacao.status]}
        </span>
      </div>

      <p className="font-texto text-[1.4rem] text-text-dark">
        <span className="font-bold text-hover">{realizacao.pontos} pts</span> · Enviada em{' '}
        <time dateTime={realizacao.dataEnvio}>{formatarDataHora(realizacao.dataEnvio)}</time>
      </p>

      {realizacao.comprovante && (
        <p className="font-texto text-[1.4rem] leading-[1.6] break-words whitespace-pre-wrap text-text-dark">
          <span className="font-semibold">Seu relato: </span>
          {realizacao.comprovante}
        </p>
      )}

      {realizacao.status === 'RECUSADA' && realizacao.motivoRecusa && (
        <p className="rounded-controle bg-erro-fundo p-[1.2rem] font-texto text-[1.4rem] leading-[1.6] break-words whitespace-pre-wrap text-erro-texto">
          <span className="font-semibold">Motivo da recusa: </span>
          {realizacao.motivoRecusa}
        </p>
      )}
    </article>
  )
}

// "Minhas missões" (/conta/missoes): as realizações do usuário, com status e motivo da recusa
function PaginaMinhasMissoes() {
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))
  const status = lerStatus(parametros.get('status'))

  // useCallback: nova busca só quando a página ou o filtro mudam (sem isso o useFetch entraria em loop)
  const busca = useCallback(
    (sinal: AbortSignal) => listarMinhasRealizacoes(status, pagina, TAMANHO_PAGINA, sinal),
    [status, pagina],
  )
  const { dados: realizacoes, carregando, erro, recarregar } = useFetch(busca)

  const vazio = !carregando && erro === null && realizacoes !== null && realizacoes.length === 0
  // a API não informa o total: se a página veio cheia, pode haver uma próxima
  const temProxima = !carregando && realizacoes !== null && realizacoes.length === TAMANHO_PAGINA

  // trocar o filtro volta para a primeira página
  function filtrar(novo: StatusRealizacao | null) {
    setParametros(novo === null ? {} : { status: novo })
  }

  function irParaPagina(nova: number) {
    const proximos: Record<string, string> = {}
    if (status !== null) proximos.status = status
    if (nova > 0) proximos.pagina = String(nova)
    setParametros(proximos)
  }

  return (
    <section
      aria-label="Minhas missões"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina titulo="Minhas missões:" descricao="Acompanhe as missões que você concluiu e o resultado de cada uma." />

      <div role="group" aria-label="Filtrar por status" className="mb-[2.4rem] flex flex-wrap justify-center gap-[1rem]">
        {FILTROS.map((filtro) => {
          const ativo = filtro.status === status
          return (
            <button
              key={filtro.rotulo}
              type="button"
              onClick={() => filtrar(filtro.status)}
              aria-pressed={ativo}
              className={`rounded-full border-[1.5px] border-nav px-[1.6rem] py-[0.6rem] font-texto text-[1.4rem] font-semibold transition-colors duration-200 ${
                ativo ? 'bg-nav text-white' : 'text-nav hover:bg-card-light-green'
              }`}
            >
              {filtro.rotulo}
            </button>
          )
        })}
      </div>

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando suas missões..."
        mensagemVazio={status === null ? 'Você ainda não concluiu nenhuma missão.' : 'Nenhuma missão com este status.'}
      >
        <div className="mx-auto flex max-w-[80rem] flex-col gap-[1.6rem]">
          {realizacoes?.map((realizacao) => (
            <CartaoRealizacao key={realizacao.idRealizacao} realizacao={realizacao} />
          ))}
        </div>
      </EstadoRequisicao>

      {(pagina > 0 || temProxima) && (
        <nav aria-label="Páginas de missões" className="mt-[3.2rem] flex items-center justify-center gap-[1.6rem]">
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

export default PaginaMinhasMissoes
