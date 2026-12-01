import { useCallback, useState } from 'react'
import { Navigate, useNavigate, useParams } from 'react-router'
import BotaoVoltar from '../components/BotaoVoltar'
import CabecalhoPagina from '../components/CabecalhoPagina'
import EstadoRequisicao from '../components/EstadoRequisicao'
import MensagemRetorno from '../components/MensagemRetorno'
import { useFetch } from '../hooks/useFetch'
import { ErroApi } from '../services/api'
import { alterarStatusUsuario, buscarUsuario } from '../services/usuarioService'
import type { AvisoNavegacao, DestinoLogin } from '../types/navegacao'
import type { UsuarioDetalheSaidaDTO } from '../types/usuario'
import { converterId } from '../utils/converterId'
import { formatarData } from '../utils/formatarData'
import { CLASSE_STATUS_CONTA, ROTULO_STATUS_CONTA } from '../utils/rotulosConta'

const CLASSE_BOTAO_BLOQUEAR =
  'rounded-lg border-[1.5px] border-erro px-[2.4rem] py-[0.9rem] font-texto text-[1.5rem] font-semibold text-erro transition-[background-color,color] duration-300 hover:bg-erro hover:text-white disabled:cursor-not-allowed disabled:opacity-70'
const CLASSE_BOTAO_DESBLOQUEAR =
  'rounded-lg bg-card-green px-[2.4rem] py-[0.9rem] font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,color] duration-300 hover:bg-card-dark-green hover:text-text-light-yellow disabled:cursor-not-allowed disabled:opacity-70'

interface ResumoUsuarioProps {
  usuario: UsuarioDetalheSaidaDTO
  salvando: boolean
  aoAlterarStatus: (usuario: UsuarioDetalheSaidaDTO) => void
}

// dados da conta, resumo de pontos e o botão de bloquear/desbloquear
function ResumoUsuario({ usuario, salvando, aoAlterarStatus }: ResumoUsuarioProps) {
  return (
    <article
      aria-label={`Conta de ${usuario.nome}`}
      className="mx-auto flex max-w-[76rem] flex-col gap-[1.6rem] rounded-xl bg-card-light-yellow p-[2rem] shadow-cartao tablet:p-[2.8rem]"
    >
      <div className="flex flex-wrap items-center justify-between gap-[0.8rem]">
        <h2 className="font-texto text-[1.9rem] font-bold break-words text-title">{usuario.nome}</h2>
        {/* o estado é escrito, não só indicado pela cor */}
        <span
          className={`rounded-full px-[1.2rem] py-[0.2rem] font-texto text-[1.3rem] font-semibold ${CLASSE_STATUS_CONTA[usuario.status]}`}
        >
          {ROTULO_STATUS_CONTA[usuario.status]}
        </span>
      </div>

      <dl className="grid grid-cols-[auto_1fr] gap-x-[1.2rem] gap-y-[0.6rem] font-texto text-[1.5rem] text-text-dark">
        <dt className="font-semibold">E-mail:</dt>
        <dd className="break-all">{usuario.email}</dd>
        <dt className="font-semibold">Cadastro em:</dt>
        <dd>{formatarData(usuario.dataCadastro)}</dd>
        <dt className="font-semibold">Saldo:</dt>
        <dd>{usuario.saldo} pts</dd>
        <dt className="font-semibold">Missões aprovadas:</dt>
        <dd>{usuario.totalRealizacoes}</dd>
        <dt className="font-semibold">Resgates concluídos:</dt>
        <dd>{usuario.totalResgates}</dd>
      </dl>

      <div className="flex flex-col gap-[1.2rem] border-t border-separator-light pt-[1.6rem]">
        {usuario.status === 'EXCLUIDO' && (
          <p className="font-texto text-[1.4rem] leading-[1.6] text-text-dark">
            A própria pessoa excluiu esta conta. Os dados pessoais foram anonimizados e o estado não pode ser alterado.
          </p>
        )}
        {usuario.status === 'ATIVO' && (
          <>
            <p className="font-texto text-[1.4rem] leading-[1.6] text-text-dark">
              Bloquear impede o login e encerra o acesso na próxima ação da pessoa. Use em caso de suspeita de fraude.
            </p>
            <button
              type="button"
              onClick={() => aoAlterarStatus(usuario)}
              disabled={salvando}
              className={`${CLASSE_BOTAO_BLOQUEAR} self-end`}
            >
              {salvando ? 'Salvando...' : 'Bloquear conta'}
            </button>
          </>
        )}
        {usuario.status === 'BLOQUEADO' && (
          <>
            <p className="font-texto text-[1.4rem] leading-[1.6] text-text-dark">
              Esta conta está bloqueada: a pessoa não consegue entrar nem usar a área do usuário.
            </p>
            <button
              type="button"
              onClick={() => aoAlterarStatus(usuario)}
              disabled={salvando}
              className={`${CLASSE_BOTAO_DESBLOQUEAR} self-end`}
            >
              {salvando ? 'Salvando...' : 'Desbloquear conta'}
            </button>
          </>
        )}
      </div>
    </article>
  )
}

interface ConteudoProps {
  idUsuario: number
}

// detalhe de um id válido (separado para os hooks rodarem só com um número)
function ConteudoDetalheUsuario({ idUsuario }: ConteudoProps) {
  const navigate = useNavigate()

  // useCallback: nova busca só quando o id muda (sem isso o useFetch entraria em loop)
  const busca = useCallback((sinal: AbortSignal) => buscarUsuario(idUsuario, sinal), [idUsuario])
  const { dados: usuario, carregando, erro, recarregar } = useFetch(busca)

  const [salvando, setSalvando] = useState(false)
  const [retorno, setRetorno] = useState<AvisoNavegacao | null>(null)

  async function alterarStatus(atual: UsuarioDetalheSaidaDTO) {
    const bloquear = atual.status === 'ATIVO'
    const pergunta = bloquear
      ? `Bloquear a conta de ${atual.nome}? A pessoa não vai conseguir entrar nem usar a área do usuário.`
      : `Desbloquear a conta de ${atual.nome}? A pessoa volta a ter acesso normalmente.`
    if (!window.confirm(pergunta)) return

    setRetorno(null)
    setSalvando(true)
    try {
      await alterarStatusUsuario(atual.idUsuario, { status: bloquear ? 'BLOQUEADO' : 'ATIVO' })
    } catch (e) {
      setSalvando(false)
      // sessão vencida: login e volta para esta página
      if (e instanceof ErroApi && e.status === 401) {
        const destino: DestinoLogin = { de: `/admin/usuarios/${idUsuario}`, perfil: 'ADMIN' }
        navigate('/entrar', { state: destino })
        return
      }
      setRetorno({
        tipo: 'erro',
        mensagem: e instanceof ErroApi ? e.message : 'Não foi possível alterar o estado da conta.',
      })
      // a conta pode ter mudado (ex.: a pessoa a excluiu): recarrega para mostrar o estado real
      recarregar()
      return
    }
    setSalvando(false)
    setRetorno({
      tipo: 'sucesso',
      mensagem: bloquear ? `Conta de ${atual.nome} bloqueada.` : `Conta de ${atual.nome} desbloqueada.`,
    })
    recarregar()
  }

  return (
    <>
      {retorno && <MensagemRetorno tipo={retorno.tipo} texto={retorno.mensagem} />}

      <EstadoRequisicao
        carregando={carregando && usuario === null}
        erro={erro}
        vazio={false}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando usuário..."
        mensagemVazio=""
      >
        {usuario && <ResumoUsuario usuario={usuario} salvando={salvando} aoAlterarStatus={alterarStatus} />}
      </EstadoRequisicao>
    </>
  )
}

// detalhe de um usuário para o admin (rota /admin/usuarios/:id, dentro do RotaAdmin)
function PaginaDetalheUsuarioAdmin() {
  const { id } = useParams()
  const idUsuario = converterId(id)

  // id inválido no endereço ("abc", "-1"): volta para a lista
  if (idUsuario === null) {
    return <Navigate to="/admin/usuarios" replace />
  }

  return (
    <section
      aria-label="Detalhe do usuário"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <div className="mx-auto mb-[1.6rem] max-w-[76rem]">
        <BotaoVoltar />
      </div>
      <CabecalhoPagina titulo="Usuário:" descricao="Resumo da conta e bloqueio em caso de fraude." />
      {/* key: trocar de usuário pela URL recomeça o estado (avisos e "salvando") */}
      <ConteudoDetalheUsuario key={idUsuario} idUsuario={idUsuario} />
    </section>
  )
}

export default PaginaDetalheUsuarioAdmin
