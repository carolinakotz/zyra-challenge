import { useCallback, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router'
import BotaoPrimario from '../components/BotaoPrimario'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import MensagemRetorno from '../components/MensagemRetorno'
import { useFetch } from '../hooks/useFetch'
import { ErroApi } from '../services/api'
import { alterarAtivacaoMissao, excluirMissao, listarTodasMissoes } from '../services/missaoService'
import type { MissaoSaidaDTO } from '../types/missao'
import { ehAvisoNavegacao, type AvisoNavegacao, type DestinoLogin } from '../types/navegacao'
import { ROTULO_FREQUENCIA, ROTULO_VALIDACAO } from '../utils/rotulosMissao'

// missões por página (o backend aceita até 100)
const TAMANHO_PAGINA = 20

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'

const CLASSE_BOTAO_ACAO =
  'rounded-lg border-[1.5px] border-nav px-[2rem] py-[0.8rem] text-center font-texto text-[1.4rem] font-semibold text-nav transition-[background-color,color] duration-300 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-70'

// mesmo visual do "Excluir" do detalhe da missão: borda vermelha, só para a ação que não tem volta
const CLASSE_BOTAO_EXCLUIR =
  'rounded-lg border-[1.5px] border-erro px-[2rem] py-[0.8rem] text-center font-texto text-[1.4rem] font-semibold text-erro transition-[background-color,color] duration-300 hover:bg-erro hover:text-white disabled:cursor-not-allowed disabled:opacity-70'

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

// qual ação está em andamento numa missão (trava os botões dela contra clique duplo)
type AcaoMissao = 'ativacao' | 'exclusao'

interface LinhaMissaoProps {
  missao: MissaoSaidaDTO
  acaoEmAndamento: AcaoMissao | null
  aoAlterarAtivacao: (missao: MissaoSaidaDTO) => void
  aoExcluir: (missao: MissaoSaidaDTO) => void
}

// uma missão da lista: dados, estado e as ações de editar, ativar/desativar e excluir
function LinhaMissao({ missao, acaoEmAndamento, aoAlterarAtivacao, aoExcluir }: LinhaMissaoProps) {
  const ocupada = acaoEmAndamento !== null

  return (
    <article
      aria-label={`Missão ${missao.nomeMissao}`}
      className={`flex flex-col gap-[1.2rem] rounded-xl p-[2rem] shadow-cartao tablet:flex-row tablet:items-center tablet:justify-between tablet:p-[2.4rem] ${
        missao.ativa ? 'bg-card-light-green' : 'bg-card-gray'
      }`}
    >
      <div className="flex flex-col gap-[0.6rem]">
        <div className="flex flex-wrap items-center gap-[0.8rem]">
          <h2 className="font-texto text-[1.7rem] font-bold break-words text-title">{missao.nomeMissao}</h2>
          {/* o estado é escrito, não só indicado pela cor */}
          <span
            className={`rounded-full px-[1rem] py-[0.2rem] font-texto text-[1.2rem] font-semibold ${
              missao.ativa ? 'bg-sucesso-fundo text-sucesso-texto' : 'bg-erro-fundo text-erro-texto'
            }`}
          >
            {missao.ativa ? 'Ativa' : 'Desativada'}
          </span>
        </div>
        <p className="font-texto text-[1.4rem] text-text-dark">
          {ROTULO_FREQUENCIA[missao.frequencia]} · {ROTULO_VALIDACAO[missao.validacao]}
          {missao.conquista ? ` · +${missao.conquista.pontosRecompensa} pts` : ''}
        </p>
      </div>

      <div className="flex shrink-0 flex-wrap gap-[1.2rem]">
        <Link to={`/admin/missoes/${missao.id}/editar`} className={CLASSE_BOTAO_ACAO}>
          Editar
        </Link>
        <button
          type="button"
          onClick={() => aoAlterarAtivacao(missao)}
          disabled={ocupada}
          className={CLASSE_BOTAO_ACAO}
        >
          {acaoEmAndamento === 'ativacao' ? 'Salvando...' : missao.ativa ? 'Desativar' : 'Ativar'}
        </button>
        <button type="button" onClick={() => aoExcluir(missao)} disabled={ocupada} className={CLASSE_BOTAO_EXCLUIR}>
          {acaoEmAndamento === 'exclusao' ? 'Excluindo...' : 'Excluir'}
        </button>
      </div>
    </article>
  )
}

// lista do admin com todas as missões, inclusive as desativadas (rota /admin/missoes, dentro do RotaAdmin)
// ações por missão: editar, ativar/desativar e excluir
function PaginaMissoesAdmin() {
  const navigate = useNavigate()
  const location = useLocation()
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))

  // useCallback: nova busca só quando a página muda (sem isso o useFetch entraria em loop)
  const busca = useCallback((sinal: AbortSignal) => listarTodasMissoes(pagina, TAMANHO_PAGINA, sinal), [pagina])
  const { dados: missoes, carregando, erro, recarregar } = useFetch(busca)

  // missão com uma ação em andamento (ativar/desativar ou excluir)
  const [emAndamento, setEmAndamento] = useState<{ id: number; acao: AcaoMissao } | null>(null)
  // aviso vindo do formulário (missão cadastrada ou editada) ou da última ativação
  const avisoNavegacao = ehAvisoNavegacao(location.state) ? location.state : null
  const [retorno, setRetorno] = useState<AvisoNavegacao | null>(avisoNavegacao)

  const vazio = !carregando && erro === null && missoes !== null && missoes.length === 0
  // a API não informa o total: se a página veio cheia, pode haver uma próxima
  const temProxima = !carregando && missoes !== null && missoes.length === TAMANHO_PAGINA

  function irParaPagina(nova: number) {
    setRetorno(null)
    setParametros(nova === 0 ? {} : { pagina: String(nova) })
  }

  // trata o erro de uma ação; devolve sem mensagem quando foi 401 (já mandou para o login)
  function tratarErro(e: unknown, mensagemPadrao: string) {
    setEmAndamento(null)
    // 401: a sessão venceu (o api.ts já limpou); depois do login volta para esta página
    if (e instanceof ErroApi && e.status === 401) {
      const destino: DestinoLogin = {
        de: `/admin/missoes${pagina === 0 ? '' : `?pagina=${pagina}`}`,
        perfil: 'ADMIN',
      }
      navigate('/entrar', { state: destino })
      return
    }
    setRetorno({ tipo: 'erro', mensagem: e instanceof ErroApi ? e.message : mensagemPadrao })
  }

  async function alterarAtivacao(missao: MissaoSaidaDTO) {
    setRetorno(null)
    setEmAndamento({ id: missao.id, acao: 'ativacao' })

    try {
      await alterarAtivacaoMissao(missao.id, !missao.ativa)
    } catch (e) {
      tratarErro(e, 'Não foi possível alterar a missão.')
      return
    }

    setEmAndamento(null)
    setRetorno({
      tipo: 'sucesso',
      mensagem: missao.ativa
        ? `Missão "${missao.nomeMissao}" desativada. Ela não aparece mais no catálogo.`
        : `Missão "${missao.nomeMissao}" ativada. Ela voltou para o catálogo.`,
    })
    recarregar()
  }

  async function excluir(missao: MissaoSaidaDTO) {
    // cancelou a confirmação: não faz nada
    if (!window.confirm(`Deseja realmente excluir a missão "${missao.nomeMissao}"? Esta ação não pode ser desfeita.`)) {
      return
    }

    setRetorno(null)
    setEmAndamento({ id: missao.id, acao: 'exclusao' })

    try {
      // DELETE responde 204 sem corpo
      await excluirMissao(missao.id)
    } catch (e) {
      tratarErro(e, 'Não foi possível excluir a missão.')
      return
    }

    setEmAndamento(null)
    setRetorno({ tipo: 'sucesso', mensagem: `Missão "${missao.nomeMissao}" excluída com sucesso!` })
    recarregar()
  }

  return (
    <section
      aria-label="Gerenciar missões"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Gerenciar missões:"
        descricao="Todas as missões, inclusive as desativadas. Para tirar uma missão do catálogo sem perder o histórico, prefira desativar."
      />

      {retorno && <MensagemRetorno tipo={retorno.tipo} texto={retorno.mensagem} />}

      <div className="mb-[2.4rem] text-center tablet:mb-[3.2rem]">
        <BotaoPrimario to="/admin/missoes/nova">Nova missão</BotaoPrimario>
      </div>

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando missões..."
        mensagemVazio={pagina === 0 ? 'Nenhuma missão cadastrada.' : 'Nenhuma missão nesta página.'}
      >
        <div className="mx-auto flex max-w-[90rem] flex-col gap-[1.6rem]">
          {missoes?.map((missao) => (
            <LinhaMissao
              key={missao.id}
              missao={missao}
              acaoEmAndamento={emAndamento?.id === missao.id ? emAndamento.acao : null}
              aoAlterarAtivacao={alterarAtivacao}
              aoExcluir={excluir}
            />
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

export default PaginaMissoesAdmin
