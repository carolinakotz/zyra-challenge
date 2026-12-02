import { useEffect, useRef, useState } from 'react'
import type { TextoBotaoGoogle } from '../../types/googleIdentity'
import { GOOGLE_CLIENT_ID, googleConfigurado } from '../../utils/configGoogle'

// script oficial do Google Identity Services (o Google não permite hospedar uma cópia)
// hl=pt-BR: textos do botão e da janela do Google em português
const URL_SCRIPT_GOOGLE = 'https://accounts.google.com/gsi/client?hl=pt-BR'

// largura máxima que o Google aceita para o botão
const LARGURA_MAXIMA = 400

// o script é carregado uma vez só, mesmo com vários botões ou trocas de página
let carregamento: Promise<void> | null = null

function carregarScriptGoogle(): Promise<void> {
  if (window.google?.accounts?.id) return Promise.resolve()
  if (carregamento) return carregamento

  carregamento = new Promise<void>((resolver, rejeitar) => {
    const script = document.createElement('script')
    script.src = URL_SCRIPT_GOOGLE
    script.async = true
    script.defer = true
    script.onload = () => resolver()
    script.onerror = () => {
      // permite tentar de novo na próxima vez que um botão aparecer
      carregamento = null
      script.remove()
      rejeitar(new Error('script do Google não carregou'))
    }
    document.head.appendChild(script)
  })
  return carregamento
}

interface BotaoGoogleProps {
  // texto do botão oficial: entrar, cadastrar ou continuar
  texto: TextoBotaoGoogle
  // recebe o token do Google (o "ID token"), que vai para o backend conferir
  aoReceberCredencial: (credencial: string) => void
}

// botão oficial "Entrar com Google" (desenhado pelo próprio Google dentro de um iframe)
// sem VITE_GOOGLE_CLIENT_ID, não mostra nada
function BotaoGoogle({ texto, aoReceberCredencial }: BotaoGoogleProps) {
  const containerRef = useRef<HTMLDivElement>(null)
  const [falhou, setFalhou] = useState(false)

  // guarda a função mais recente sem desenhar o botão de novo a cada render
  const callbackRef = useRef(aoReceberCredencial)
  useEffect(() => {
    callbackRef.current = aoReceberCredencial
  }, [aoReceberCredencial])

  useEffect(() => {
    if (!googleConfigurado) return
    let ativo = true

    carregarScriptGoogle()
      .then(() => {
        const google = window.google
        const container = containerRef.current
        if (!ativo || !google || !container) return

        google.accounts.id.initialize({
          client_id: GOOGLE_CLIENT_ID,
          callback: (resposta) => callbackRef.current(resposta.credential),
          context: texto === 'signup_with' ? 'signup' : 'signin',
          ux_mode: 'popup',
          auto_select: false,
        })
        // o botão do Google tem largura fixa em pixels: usa a largura disponível, até o máximo
        const largura = Math.min(LARGURA_MAXIMA, Math.floor(container.clientWidth))
        google.accounts.id.renderButton(container, {
          type: 'standard',
          theme: 'outline',
          size: 'large',
          text: texto,
          shape: 'rectangular',
          logo_alignment: 'left',
          width: largura > 0 ? largura : undefined,
          locale: 'pt-BR',
        })
      })
      .catch(() => {
        if (ativo) setFalhou(true)
      })

    return () => {
      ativo = false
    }
  }, [texto])

  if (!googleConfigurado) return null

  if (falhou) {
    return (
      <p className="text-center font-texto text-[1.4rem] text-text-dark">
        Não foi possível carregar o botão do Google. Verifique sua conexão ou bloqueadores de anúncios.
      </p>
    )
  }

  // altura mínima do botão "large" do Google, para a página não pular quando ele aparece
  return <div ref={containerRef} className="mx-auto flex min-h-[4.4rem] w-full max-w-[40rem] justify-center" />
}

export default BotaoGoogle
