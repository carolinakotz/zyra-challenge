import { useCallback, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate, useSearchParams } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import CampoTextarea from '../components/CampoTextarea'
import EstadoRequisicao from '../components/EstadoRequisicao'
import MensagemRetorno from '../components/MensagemRetorno'
import { useFetch } from '../hooks/useFetch'
import { ErroApi } from '../services/api'
import { aprovarRealizacao, listarRealizacoes, recusarRealizacao } from '../services/realizacaoService'
import type { AvisoNavegacao, DestinoLogin } from '../types/navegacao'
import type { RealizacaoAdminSaidaDTO, StatusRealizacao } from '../types/realizacao'
import { formatarDataHora } from '../utils/formatarDataHora'
import { CLASSE_STATUS_REALIZACAO, ROTULO_STATUS_REALIZACAO } from '../utils/rotulosRealizacao'

// realizações por página (o backend aceita até 100)
const TAMANHO_PAGINA = 20

// mesmos limites do RealizacaoBO (backend)
const MOTIVO_MINIMO = 5
const MOTIVO_MAXIMO = 300
const MENSAGEM_MOTIVO = `O motivo da recusa deve ter entre ${MOTIVO_MINIMO} e ${MOTIVO_MAXIMO} caracteres.`

// filtros da fila; o contador usa o texto no plural
const FILTROS: { status: StatusRealizacao; rotulo: string; contador: string }[] = [
  { status: 'PENDENTE', rotulo: 'Pendentes', contador: 'pendentes' },
  { status: 'APROVADA', rotulo: 'Aprovadas', contador: 'aprovadas' },
  { status: 'RECUSADA', rotulo: 'Recusadas', contador: 'recusadas' },
  { status: 'CANCELADA', rotulo: 'Canceladas', contador: 'canceladas' },
]

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'
const CLASSE_BOTAO_APROVAR =
  'rounded-lg bg-card-green px-[2.4rem] py-[0.9rem] font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,color] duration-300 hover:bg-card-dark-green hover:text-text-light-yellow disabled:cursor-not-allowed disabled:opacity-70'
const CLASSE_BOTAO_RECUSAR =
  'rounded-lg border-[1.5px] border-erro px-[2.4rem] py-[0.9rem] font-texto text-[1.5rem] font-semibold text-erro transition-[background-color,color] duration-300 hover:bg-erro hover:text-white disabled:cursor-not-allowed disabled:opacity-70'
const CLASSE_BOTAO_CANCELAR =
  'rounded-lg border-[1.5px] border-separator-dark px-[2.4rem] py-[0.9rem] font-texto text-[1.5rem] font-semibold text-title disabled:cursor-not-allowed disabled:opacity-70'

const removerEspacos = (valor: string) => valor.trim()

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

// status da URL (?status=APROVADA); vazio ou desconhecido vira PENDENTE
function lerStatus(texto: string | null): StatusRealizacao {
  return FILTROS.find((filtro) => filtro.status === texto)?.status ?? 'PENDENTE'
}

interface CartaoAvaliacaoProps {
  realizacao: RealizacaoAdminSaidaDTO
  ocupada: boolean
  aoAprovar: (realizacao: RealizacaoAdminSaidaDTO) => void
  aoRecusar: (realizacao: RealizacaoAdminSaidaDTO, motivo: string) => Promise<void>
}

// uma realização da fila, com aprovar e recusar (só quando está pendente).
// SEGURANÇA: comprovante e motivo foram escritos por pessoas; são mostrados como texto puro ({...}).
// Nunca usar dangerouslySetInnerHTML aqui
function CartaoAvaliacao({ realizacao, ocupada, aoAprovar, aoRecusar }: CartaoAvaliacaoProps) {
  const pendente = realizacao.status === 'PENDENTE'
  // o campo do motivo só aparece depois de clicar em "Recusar"
  const [recusando, setRecusando] = useState(false)

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<{ motivo: string }>({ defaultValues: { motivo: '' } })

  function cancelarRecusa() {
    setRecusando(false)
    reset({ motivo: '' })
  }

  return (
    <article
      aria-label={`Realização da missão ${realizacao.nomeMissao}`}
      className="flex flex-col gap-[1.2rem] rounded-xl bg-card-light-yellow p-[2rem] shadow-cartao tablet:p-[2.8rem]"
    >
      <div className="flex flex-wrap items-center justify-between gap-[0.8rem]">
        <h2 className="font-texto text-[1.7rem] font-bold break-words text-title">{realizacao.nomeMissao}</h2>
        <span
          className={`rounded-full px-[1.2rem] py-[0.2rem] font-texto text-[1.3rem] font-semibold ${CLASSE_STATUS_REALIZACAO[realizacao.status]}`}
        >
          {ROTULO_STATUS_REALIZACAO[realizacao.status]}
        </span>
      </div>

      <dl className="grid grid-cols-[auto_1fr] gap-x-[1.2rem] gap-y-[0.4rem] font-texto text-[1.5rem] text-text-dark">
        <dt className="font-semibold">Enviada por:</dt>
        <dd className="break-words">{realizacao.nomeUsuario}</dd>
        <dt className="font-semibold">Pontos:</dt>
        <dd>{realizacao.pontos} pts</dd>
        <dt className="font-semibold">Enviada em:</dt>
        <dd>
          <time dateTime={realizacao.dataEnvio}>{formatarDataHora(realizacao.dataEnvio)}</time>
        </dd>
      </dl>

      {/* pre-wrap mantém as quebras de linha; break-words impede que um texto sem espaços estoure o cartão */}
      <div className="border-t border-separator-light pt-[1.2rem]">
        <p className="mb-[0.4rem] font-texto text-[1.4rem] font-semibold text-title">Comprovante:</p>
        <p className="font-texto text-[1.5rem] leading-[1.7] break-words whitespace-pre-wrap text-text-dark">
          {realizacao.comprovante ?? 'Sem comprovante.'}
        </p>
      </div>

      {realizacao.status === 'RECUSADA' && realizacao.motivoRecusa && (
        <p className="rounded-controle bg-erro-fundo p-[1.2rem] font-texto text-[1.4rem] leading-[1.6] break-words whitespace-pre-wrap text-erro-texto">
          <span className="font-semibold">Motivo da recusa: </span>
          {realizacao.motivoRecusa}
        </p>
      )}

      {pendente && !recusando && (
        <div className="flex flex-wrap justify-end gap-[1.2rem]">
          <button type="button" onClick={() => setRecusando(true)} disabled={ocupada} className={CLASSE_BOTAO_RECUSAR}>
            Recusar
          </button>
          <button type="button" onClick={() => aoAprovar(realizacao)} disabled={ocupada} className={CLASSE_BOTAO_APROVAR}>
            {ocupada ? 'Salvando...' : 'Aprovar'}
          </button>
        </div>
      )}

      {pendente && recusando && (
        <form
          noValidate
          onSubmit={handleSubmit(({ motivo }) => aoRecusar(realizacao, motivo))}
          className="flex flex-col gap-[1.2rem]"
        >
          <CampoTextarea
            id={`motivo-${realizacao.idRealizacao}`}
            label="Motivo da recusa (o usuário vai ler este texto)"
            placeholder="Ex.: O relato não mostra que o trajeto foi feito de bicicleta."
            rows={3}
            register={register('motivo', {
              setValueAs: removerEspacos,
              required: 'Informe o motivo da recusa.',
              minLength: { value: MOTIVO_MINIMO, message: MENSAGEM_MOTIVO },
              maxLength: { value: MOTIVO_MAXIMO, message: MENSAGEM_MOTIVO },
            })}
            erro={errors.motivo?.message}
          />
          <div className="flex flex-wrap justify-end gap-[1.2rem]">
            <button type="button" onClick={cancelarRecusa} disabled={isSubmitting} className={CLASSE_BOTAO_CANCELAR}>
              Cancelar
            </button>
            <button type="submit" disabled={isSubmitting || ocupada} className={CLASSE_BOTAO_RECUSAR}>
              {isSubmitting ? 'Salvando...' : 'Confirmar recusa'}
            </button>
          </div>
        </form>
      )}
    </article>
  )
}

// fila de realizações para o admin avaliar (rota /admin/realizacoes, dentro do RotaAdmin)
function PaginaRealizacoesAdmin() {
  const navigate = useNavigate()
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))
  const status = lerStatus(parametros.get('status'))
  const filtroAtual = FILTROS.find((filtro) => filtro.status === status) ?? FILTROS[0]

  // useCallback: nova busca só quando o filtro ou a página mudam (sem isso o useFetch entraria em loop)
  const busca = useCallback(
    (sinal: AbortSignal) => listarRealizacoes(status, pagina, TAMANHO_PAGINA, sinal),
    [status, pagina],
  )
  const { dados, carregando, erro, recarregar } = useFetch(busca)
  const realizacoes = dados?.itens ?? null

  const [idEmAndamento, setIdEmAndamento] = useState<number | null>(null)
  const [retorno, setRetorno] = useState<AvisoNavegacao | null>(null)

  const vazio = !carregando && erro === null && realizacoes !== null && realizacoes.length === 0
  // a API não informa se há próxima página: se a página veio cheia, pode haver
  const temProxima = !carregando && realizacoes !== null && realizacoes.length === TAMANHO_PAGINA

  function filtrar(novo: StatusRealizacao) {
    setRetorno(null)
    setParametros(novo === 'PENDENTE' ? {} : { status: novo })
  }

  function irParaPagina(nova: number) {
    setRetorno(null)
    const proximos: Record<string, string> = {}
    if (status !== 'PENDENTE') proximos.status = status
    if (nova > 0) proximos.pagina = String(nova)
    setParametros(proximos)
  }

  // erro de uma ação: 401 manda para o login (e volta para esta página); o resto vira aviso na tela
  function tratarErro(e: unknown, mensagemPadrao: string) {
    setIdEmAndamento(null)
    if (e instanceof ErroApi && e.status === 401) {
      const destino: DestinoLogin = { de: `/admin/realizacoes${parametros.size > 0 ? `?${parametros}` : ''}`, perfil: 'ADMIN' }
      navigate('/entrar', { state: destino })
      return
    }
    setRetorno({ tipo: 'erro', mensagem: e instanceof ErroApi ? e.message : mensagemPadrao })
    // a realização pode ter sido avaliada por outra pessoa (409): a lista recarrega para mostrar o estado real
    recarregar()
  }

  async function aprovar(realizacao: RealizacaoAdminSaidaDTO) {
    if (
      !window.confirm(
        `Aprovar a realização de ${realizacao.nomeUsuario} na missão "${realizacao.nomeMissao}"? ` +
          `${realizacao.pontos} pontos serão creditados.`,
      )
    ) {
      return
    }
    setRetorno(null)
    setIdEmAndamento(realizacao.idRealizacao)
    try {
      await aprovarRealizacao(realizacao.idRealizacao)
    } catch (e) {
      tratarErro(e, 'Não foi possível aprovar a realização.')
      return
    }
    setIdEmAndamento(null)
    setRetorno({
      tipo: 'sucesso',
      mensagem: `Realização aprovada: ${realizacao.pontos} pontos creditados para ${realizacao.nomeUsuario}.`,
    })
    recarregar()
  }

  async function recusar(realizacao: RealizacaoAdminSaidaDTO, motivo: string) {
    setRetorno(null)
    setIdEmAndamento(realizacao.idRealizacao)
    try {
      await recusarRealizacao(realizacao.idRealizacao, { motivo })
    } catch (e) {
      tratarErro(e, 'Não foi possível recusar a realização.')
      return
    }
    setIdEmAndamento(null)
    setRetorno({ tipo: 'sucesso', mensagem: `Realização de ${realizacao.nomeUsuario} recusada.` })
    recarregar()
  }

  return (
    <section
      aria-label="Realizações para avaliar"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Realizações:"
        descricao="Missões manuais enviadas pelos usuários, das mais antigas para as mais novas. Aprove para creditar os pontos ou recuse com um motivo."
      />

      {retorno && <MensagemRetorno tipo={retorno.tipo} texto={retorno.mensagem} />}

      <div role="group" aria-label="Filtrar por status" className="mb-[1.6rem] flex flex-wrap justify-center gap-[1rem]">
        {FILTROS.map((filtro) => {
          const ativo = filtro.status === status
          return (
            <button
              key={filtro.status}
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

      {/* contador: total do filtro, vindo do header X-Total-Count */}
      {dados && (
        <p className="mb-[2.4rem] text-center font-texto text-[1.6rem] font-semibold text-title" aria-live="polite">
          {dados.total} {dados.total === 1 ? filtroAtual.contador.replace(/s$/, '') : filtroAtual.contador}
        </p>
      )}

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando realizações..."
        mensagemVazio={status === 'PENDENTE' ? 'Nenhuma realização esperando avaliação.' : 'Nenhuma realização com este status.'}
      >
        <div className="mx-auto flex max-w-[80rem] flex-col gap-[2rem]">
          {realizacoes?.map((realizacao) => (
            <CartaoAvaliacao
              key={realizacao.idRealizacao}
              realizacao={realizacao}
              ocupada={idEmAndamento === realizacao.idRealizacao}
              aoAprovar={aprovar}
              aoRecusar={recusar}
            />
          ))}
        </div>
      </EstadoRequisicao>

      {(pagina > 0 || temProxima) && (
        <nav aria-label="Páginas de realizações" className="mt-[3.2rem] flex items-center justify-center gap-[1.6rem]">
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

export default PaginaRealizacoesAdmin
