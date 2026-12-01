import { useCallback } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useSearchParams } from 'react-router'
import CabecalhoPagina from '../components/CabecalhoPagina'
import CampoTexto from '../components/CampoTexto'
import EstadoRequisicao from '../components/EstadoRequisicao'
import { useFetch } from '../hooks/useFetch'
import { listarUsuarios } from '../services/usuarioService'
import type { UsuarioAdminSaidaDTO } from '../types/usuario'
import { formatarData } from '../utils/formatarData'
import { CLASSE_STATUS_CONTA, ROTULO_STATUS_CONTA } from '../utils/rotulosConta'

// usuários por página (o backend aceita até 100)
const TAMANHO_PAGINA = 20

// mesmo limite do UsuarioBO (backend)
const BUSCA_MAXIMO = 100

const CLASSE_BOTAO_PAGINA =
  'rounded-controle border-[1.5px] border-nav px-[2.4rem] py-[1rem] font-texto text-[1.5rem] font-semibold text-nav transition-[background-color,color] duration-200 hover:bg-nav hover:text-white disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-transparent disabled:hover:text-nav'
const CLASSE_BOTAO_BUSCAR =
  'rounded-lg bg-card-green px-[2.4rem] py-[1.1rem] font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,color] duration-300 hover:bg-card-dark-green hover:text-text-light-yellow'

const removerEspacos = (valor: string) => valor.trim()

// página da URL (?pagina=2 é a terceira, começando em 0); valor inválido vira 0
function lerPagina(texto: string | null): number {
  if (texto === null || !/^\d+$/.test(texto)) return 0
  return Number(texto)
}

interface FormularioBuscaProps {
  buscaInicial: string
  aoBuscar: (busca: string) => void
}

// campo de busca por nome ou e-mail; buscar vazio mostra todos
// quem usa passa key={busca}: se a busca da URL mudar (ex.: botão voltar), o campo recomeça com ela
function FormularioBusca({ buscaInicial, aoBuscar }: FormularioBuscaProps) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<{ busca: string }>({ defaultValues: { busca: buscaInicial } })

  return (
    <form
      role="search"
      noValidate
      onSubmit={handleSubmit(({ busca }) => aoBuscar(busca))}
      className="mx-auto mb-[2.4rem] flex max-w-[76rem] flex-col gap-[1.2rem] tablet:flex-row tablet:items-start"
    >
      <div className="flex-1">
        <CampoTexto
          id="busca-usuario"
          label="Buscar por nome ou e-mail"
          placeholder="Ex.: maria ou maria@exemplo.com"
          register={register('busca', {
            setValueAs: removerEspacos,
            maxLength: { value: BUSCA_MAXIMO, message: 'A busca deve ter no máximo 100 caracteres.' },
          })}
          erro={errors.busca?.message}
        />
      </div>
      {/* alinha o botão com o campo (abaixo do label) a partir do tablet */}
      <button type="submit" className={`${CLASSE_BOTAO_BUSCAR} tablet:mt-[2.9rem]`}>
        Buscar
      </button>
    </form>
  )
}

// uma conta na lista: nome, e-mail, estado e data de cadastro, com link para o detalhe
function LinhaUsuario({ usuario }: { usuario: UsuarioAdminSaidaDTO }) {
  return (
    <li className="flex flex-wrap items-center justify-between gap-[1.2rem] border-b border-separator-light py-[1.4rem] last:border-b-0">
      <div className="flex min-w-0 flex-col gap-[0.2rem]">
        <span className="font-texto text-[1.6rem] font-bold break-words text-title">{usuario.nome}</span>
        <span className="font-texto text-[1.4rem] break-all text-text-dark">{usuario.email}</span>
        <span className="font-texto text-[1.3rem] text-text-dark">
          Cadastro em {formatarData(usuario.dataCadastro)}
        </span>
      </div>
      <div className="flex items-center gap-[1.2rem]">
        {/* o estado é escrito, não só indicado pela cor */}
        <span
          className={`rounded-full px-[1.2rem] py-[0.2rem] font-texto text-[1.3rem] font-semibold ${CLASSE_STATUS_CONTA[usuario.status]}`}
        >
          {ROTULO_STATUS_CONTA[usuario.status]}
        </span>
        <Link
          to={`/admin/usuarios/${usuario.idUsuario}`}
          aria-label={`Ver detalhes de ${usuario.nome}`}
          className="font-texto text-[1.4rem] font-semibold text-nav underline-offset-4 hover:text-hover hover:underline"
        >
          Ver detalhes
        </Link>
      </div>
    </li>
  )
}

// gestão de usuários (rota /admin/usuarios, dentro do RotaAdmin): busca e lista paginada
// busca e página ficam na URL (?busca=maria&pagina=1), para o "voltar" do detalhe cair no mesmo lugar
function PaginaUsuariosAdmin() {
  const [parametros, setParametros] = useSearchParams()
  const pagina = lerPagina(parametros.get('pagina'))
  const busca = (parametros.get('busca') ?? '').trim()

  // useCallback: nova busca só quando a busca ou a página mudam (sem isso o useFetch entraria em loop)
  const funcaoBusca = useCallback(
    (sinal: AbortSignal) => listarUsuarios(busca, pagina, TAMANHO_PAGINA, sinal),
    [busca, pagina],
  )
  const { dados, carregando, erro, recarregar } = useFetch(funcaoBusca)
  const usuarios = dados?.itens ?? null

  const vazio = !carregando && erro === null && usuarios !== null && usuarios.length === 0
  // o total vem do header X-Total-Count
  const temProxima = !carregando && dados !== null && (pagina + 1) * TAMANHO_PAGINA < dados.total

  function buscar(texto: string) {
    setParametros(texto === '' ? {} : { busca: texto })
  }

  function irParaPagina(nova: number) {
    const proximos: Record<string, string> = {}
    if (busca !== '') proximos.busca = busca
    if (nova > 0) proximos.pagina = String(nova)
    setParametros(proximos)
  }

  return (
    <section
      aria-label="Usuários"
      className="mx-auto max-w-[1300px] p-[3.2rem_1.6rem_5.2rem] mobile-lg:p-[4.8rem_2.4rem_6.4rem] tablet:p-[5.6rem_4rem_7.2rem] desktop:p-[6.4rem_6.4rem_8rem]"
    >
      <CabecalhoPagina
        titulo="Usuários:"
        descricao="Contas de usuário, dos cadastros mais novos para os mais antigos. Abra uma conta para ver o resumo e bloquear ou desbloquear."
      />

      <FormularioBusca key={busca} buscaInicial={busca} aoBuscar={buscar} />

      {dados && (
        <p className="mb-[2.4rem] text-center font-texto text-[1.6rem] font-semibold text-title" aria-live="polite">
          {dados.total} {dados.total === 1 ? 'usuário' : 'usuários'}
          {busca !== '' && ` para "${busca}"`}
        </p>
      )}

      <EstadoRequisicao
        carregando={carregando}
        erro={erro}
        vazio={vazio}
        aoTentarNovamente={recarregar}
        textoCarregando="Carregando usuários..."
        mensagemVazio={busca !== '' ? 'Nenhum usuário encontrado para esta busca.' : 'Nenhum usuário cadastrado.'}
      >
        <ul className="mx-auto max-w-[76rem] rounded-xl bg-card-light-green px-[2rem] shadow-cartao tablet:px-[2.8rem]">
          {usuarios?.map((usuario) => (
            <LinhaUsuario key={usuario.idUsuario} usuario={usuario} />
          ))}
        </ul>
      </EstadoRequisicao>

      {(pagina > 0 || temProxima) && (
        <nav aria-label="Páginas de usuários" className="mt-[3.2rem] flex items-center justify-center gap-[1.6rem]">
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

export default PaginaUsuariosAdmin
