import { useState } from 'react'
import { useSessao } from '../../hooks/useSessao'
import { ErroApi } from '../../services/api'
import { entrarComGoogle } from '../../services/autenticacaoService'
import { googleConfigurado } from '../../utils/configGoogle'
import BotaoGoogle from '../BotaoGoogle'
import MensagemRetorno from '../MensagemRetorno'

interface EntrarComGoogleProps {
  // entrar: no /entrar (conta que ainda não existe recebe o aviso para ir ao "Criar conta")
  // cadastrar: no /criar-conta (cria a conta se ainda não existir; exige o aceite dos termos)
  modo: 'entrar' | 'cadastrar'
  // só no cadastro: o checkbox de aceite do formulário
  aceiteTermos?: boolean
}

// bloco "ou" + botão do Google, usado no login e no cadastro
// depois de entrar, a sessão é salva e a página (PaginaEntrar ou PaginaCriarConta) redireciona sozinha
function EntrarComGoogle({ modo, aceiteTermos = false }: EntrarComGoogleProps) {
  const { entrar } = useSessao()
  const [erroApi, setErroApi] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  // sem VITE_GOOGLE_CLIENT_ID: nem o "ou" aparece
  if (!googleConfigurado) return null

  // no cadastro, o botão só funciona depois do aceite dos termos
  const bloqueado = modo === 'cadastrar' && !aceiteTermos

  async function aoReceberCredencial(credencial: string) {
    setErroApi(null)
    setEnviando(true)
    try {
      entrar(await entrarComGoogle({ credencial, aceiteTermos: modo === 'cadastrar' ? aceiteTermos : null }))
    } catch (e) {
      setErroApi(e instanceof ErroApi ? e.message : 'Não foi possível entrar com o Google. Tente novamente.')
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="mx-auto mt-[2.4rem] flex max-w-[76rem] flex-col gap-[1.6rem]">
      {/* separador "ou" entre o formulário e o botão do Google */}
      <div className="flex items-center gap-[1.2rem]" aria-hidden="true">
        <span className="h-[1.5px] flex-1 bg-separator-light" />
        <span className="font-texto text-[1.4rem] text-text-dark">ou</span>
        <span className="h-[1.5px] flex-1 bg-separator-light" />
      </div>

      {erroApi && <MensagemRetorno tipo="erro" texto={erroApi} />}

      {/* inert: com o aceite desmarcado, o botão não recebe clique nem foco de teclado */}
      <div inert={bloqueado || enviando} className={bloqueado || enviando ? 'opacity-50' : undefined}>
        <BotaoGoogle texto={modo === 'cadastrar' ? 'signup_with' : 'signin_with'} aoReceberCredencial={aoReceberCredencial} />
      </div>

      {bloqueado && (
        <p className="text-center font-texto text-[1.4rem] text-text-dark">
          Para criar a conta com o Google, marque acima o aceite dos termos de uso e da política de privacidade.
        </p>
      )}
      {enviando && (
        <p role="status" className="text-center font-texto text-[1.4rem] text-text-dark">
          Entrando com o Google...
        </p>
      )}
    </div>
  )
}

export default EntrarComGoogle
