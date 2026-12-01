import { useCallback, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import MensagemRetorno from '../components/MensagemRetorno'
import { useFetch } from '../hooks/useFetch'
import { ErroApi } from '../services/api'
import { cancelarResgate, listarResgates } from '../services/resgateService'
import type { AvisoNavegacao, DestinoLogin } from '../types/navegacao'
import type { ResgateAdminSaidaDTO, StatusResgate } from '../types/resgate'
import { formatarCentavos } from '../utils/formatarCentavos'
import { formatarDataHora } from '../utils/formatarDataHora'
import { CLASSE_STATUS_RESGATE, ROTULO_STATUS_RESGATE } from '../utils/rotulosResgate'

// resgates por página (o backend aceita até 100)
const TAMANHO_PAGINA = 20

// filtros da lista; null = todos. O contador usa o singular e o plural
const FILTROS: { status: StatusResgate | null; rotulo: string; singular: string; plural: string }[] = [
  { status: null, rotulo: 'Todos', singular: 'resgate', plural: 'resgates' },
  { status: 'CONCLUIDO', rotulo: 'Concluídos', singular: 'resgate concluído', plural: 'resgates concluídos' },
  { status: 'CANCELADO', rotulo: 'Cancelados', singular: 'resgate cancelado', plural: 'resgates cancelados' },
]

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'
const CLASSE_BOTAO_CANCELAR_RESGATE =
  'rounded-lg border-[1.5px] border-erro px-[2.4rem] py-[0.9rem] font-texto text-[1.5rem] font-semibold text-erro transition-[background-color,color] duration-300 hover:bg-erro hover:text-white disabled:cursor-not-allowed disabled:opacity-70'

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

// status da URL (?status=CANCELADO); vazio ou desconhecido vira "todos" (null)
function lerStatus(texto: string | null): StatusResgate | null {
  return FILTROS.find((filtro) => filtro.status !== null && filtro.status === texto)?.status ?? null
}

interface CartaoResgateProps {
  resgate: ResgateAdminSaidaDTO
  ocupado: boolean
  aoCancelar: (resgate: ResgateAdminSaidaDTO) => void
}

// um resgate: quem resgatou, valor, pontos, datas, código e o botão de cancelar (só se concluído)
function CartaoResgate({ resgate, ocupado, aoCancelar }: CartaoResgateProps) {
  return (
    <article
      aria-label={`Resgate de ${resgate.nomeUsuario}`}
      className="flex flex-col gap-[1.2rem] rounded-xl bg-card-light-yellow p-[2rem] shadow-cartao tablet:p-[2.8rem]"
    >
      <div className="flex flex-wrap items-center justify-between gap-[0.8rem]">
        <h2 className="font-texto text-[1.9rem] font-bold text-title">{formatarCentavos(resgate.valorCentavos)}</h2>
        {/* o status é escrito, não só indicado pela cor */}
        <span
          className={`rounded-full px-[1.2rem] py-[0.2rem] font-texto text-[1.3rem] font-semibold ${CLASSE_STATUS_RESGATE[resgate.status]}`}
        >
          {ROTULO_STATUS_RESGATE[resgate.status]}
        </span>
      </div>

      <dl className="grid grid-cols-[auto_1fr] gap-x-[1.2rem] gap-y-[0.4rem] font-texto text-[1.5rem] text-text-dark">
        <dt className="font-semibold">Usuário:</dt>
        <dd className="break-words">
          <Link
            to={`/admin/usuarios/${resgate.idUsuario}`}
            className="font-semibold text-nav underline-offset-4 hover:text-hover hover:underline"
          >
            {resgate.nomeUsuario}
          </Link>
        </dd>
        <dt className="font-semibold">Pontos:</dt>
        <dd>
          {resgate.pontosTotal} pts ({resgate.pontosConvertidos} + {resgate.pontosTaxa} de taxa)
        </dd>
        <dt className="font-semibold">Código:</dt>
        <dd className="font-semibold tracking-[0.05em] text-title">{resgate.codigoRecarga}</dd>
        <dt className="font-semibold">Resgatado em:</dt>
        <dd>
          <time dateTime={resgate.dataResgate}>{formatarDataHora(resgate.dataResgate)}</time>
        </dd>
        {resgate.dataCancelamento && (
          <>
            <dt className="font-semibold">Cancelado em:</dt>
            <dd>
              <time dateTime={resgate.dataCancelamento}>{formatarDataHora(resgate.dataCancelamento)}</time>
            </dd>
          </>
        )}
      </dl>

      {resgate.status === 'CONCLUIDO' && (
        <div className="flex justify-end">
          <button
            type="button"
            onClick={() => aoCancelar(resgate)}
            disabled={ocupado}
            className={CLASSE_BOTAO_CANCELAR_RESGATE}
          >
            {ocupado ? 'Cancelando...' : 'Cancelar resgate'}
          </button>
        </div>
      )}
    </article>
  )
}

// resgates de todos os usuários para o admin (rota /admin/resgates, dentro do RotaAdmin)
// cancelar devolve os pontos ao usuário como estorno no extrato
function PaginaResgatesAdmin() {
  const navigate = useNavigate()
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))
  const status = lerStatus(parametros.get('status'))
  const filtroAtual = FILTROS.find((filtro) => filtro.status === status) ?? FILTROS[0]

  // useCallback: nova busca só quando o filtro ou a página mudam (sem isso o useFetch entraria em loop)
  const busca = useCallback(
    (sinal: AbortSignal) => listarResgates(status, pagina, TAMANHO_PAGINA, sinal),
    [status, pagina],
  )
  const { dados, carregando, erro, recarregar } = useFetch(busca)
  const resgates = dados?.itens ?? null

  const [idEmAndamento, setIdEmAndamento] = useState<number | null>(null)
  const [retorno, setRetorno] = useState<AvisoNavegacao | null>(null)

  const vazio = !carregando && erro === null && resgates !== null && resgates.length === 0
  // o total vem do header X-Total-Count
  const temProxima = !carregando && dados !== null && (pagina + 1) * TAMANHO_PAGINA < dados.total

  function filtrar(novo: StatusResgate | null) {
    setRetorno(null)
    setParametros(novo === null ? {} : { status: novo })
  }

  function irParaPagina(nova: number) {
    setRetorno(null)
    const proximos: Record<string, string> = {}
    if (status !== null) proximos.status = status
    if (nova > 0) proximos.pagina = String(nova)
    setParametros(proximos)
  }

  async function cancelar(resgate: ResgateAdminSaidaDTO) {
    if (
      !window.confirm(
        `Cancelar o resgate de ${formatarCentavos(resgate.valorCentavos)} de ${resgate.nomeUsuario}? ` +
          `Os ${resgate.pontosTotal} pontos voltam para o saldo como estorno.`,
      )
    ) {
      return
    }
    setRetorno(null)
    setIdEmAndamento(resgate.idResgate)
    try {
      await cancelarResgate(resgate.idResgate)
    } catch (e) {
      setIdEmAndamento(null)
      // sessão vencida: login e volta para esta página, com o mesmo filtro
      if (e instanceof ErroApi && e.status === 401) {
        const destino: DestinoLogin = {
          de: `/admin/resgates${parametros.size > 0 ? `?${parametros}` : ''}`,
          perfil: 'ADMIN',
        }
        navigate('/entrar', { state: destino })
        return
      }
      setRetorno({ tipo: 'erro', mensagem: e instanceof ErroApi ? e.message : 'Não foi possível cancelar o resgate.' })
      // outra pessoa pode ter cancelado antes (409): a lista recarrega para mostrar o estado real
      recarregar()
      return
    }
    setIdEmAndamento(null)
    setRetorno({
      tipo: 'sucesso',
      mensagem: `Resgate cancelado: ${resgate.pontosTotal} pontos devolvidos para ${resgate.nomeUsuario}.`,
    })
    recarregar()
  }

  return (
    <section
      aria-label="Resgates dos usuários"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Resgates:"
        descricao="Resgates de pontos dos usuários, dos mais recentes para os mais antigos. Cancelar devolve os pontos como estorno."
      />

      {retorno && <MensagemRetorno tipo={retorno.tipo} texto={retorno.mensagem} />}

      <div role="group" aria-label="Filtrar por status" className="mb-[1.6rem] flex flex-wrap justify-center gap-[1rem]">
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

      {/* contador: total do filtro, vindo do header X-Total-Count */}
      {dados && (
        <p className="mb-[2.4rem] text-center font-texto text-[1.6rem] font-semibold text-title" aria-live="polite">
          {dados.total} {dados.total === 1 ? filtroAtual.singular : filtroAtual.plural}
        </p>
      )}

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando resgates..."
        mensagemVazio={status === null ? 'Nenhum resgate feito ainda.' : 'Nenhum resgate com este status.'}
      >
        <div className="mx-auto flex max-w-[80rem] flex-col gap-[2rem]">
          {resgates?.map((resgate) => (
            <CartaoResgate
              key={resgate.idResgate}
              resgate={resgate}
              ocupado={idEmAndamento === resgate.idResgate}
              aoCancelar={cancelar}
            />
          ))}
        </div>
      </EstadoRequisicao>

      {(pagina > 0 || temProxima) && (
        <nav aria-label="Páginas de resgates" className="mt-[3.2rem] flex items-center justify-center gap-[1.6rem]">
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

export default PaginaResgatesAdmin
