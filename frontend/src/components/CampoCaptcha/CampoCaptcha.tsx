import { useEffect, useRef, useState } from 'react'
import { RECAPTCHA_SITE_KEY } from '../../utils/configGoogle'

// script oficial do reCAPTCHA; render=explicit: a caixa é desenhada por este componente (grecaptcha.render)
// hl=pt-BR: "Não sou um robô" e os desafios em português
const URL_SCRIPT_RECAPTCHA = 'https://www.google.com/recaptcha/api.js?render=explicit&hl=pt-BR'

// largura da caixa normal do Google; em telas mais estreitas, usa a versão compacta
const LARGURA_CAIXA_NORMAL = 304

// o script é carregado uma vez só, mesmo trocando de página
let carregamento: Promise<void> | null = null

function carregarScriptRecaptcha(): Promise<void> {
  if (window.grecaptcha?.render) return Promise.resolve()
  if (carregamento) return carregamento

  carregamento = new Promise<void>((resolver, rejeitar) => {
    const script = document.createElement('script')
    script.src = URL_SCRIPT_RECAPTCHA
    script.async = true
    script.defer = true
    // o script carrega outros arquivos depois; o ready avisa quando o render já pode ser usado
    script.onload = () => {
      if (window.grecaptcha) window.grecaptcha.ready(() => resolver())
      else rejeitar(new Error('reCAPTCHA indisponível'))
    }
    script.onerror = () => {
      // permite tentar de novo na próxima vez que o campo aparecer
      carregamento = null
      script.remove()
      rejeitar(new Error('script do reCAPTCHA não carregou'))
    }
    document.head.appendChild(script)
  })
  return carregamento
}

interface CampoCaptchaProps {
  id: string
  // recebe o código quando a pessoa marca a caixa, e '' quando ele vence ou a caixa é reiniciada
  aoMudar: (token: string) => void
  // mensagem de validação do formulário (ex.: "Confirme que você não é um robô.")
  erro?: string
  // mudar este número reinicia a caixa: o código só pode ser usado uma vez, então o formulário
  // muda o número depois de cada envio (com sucesso ou com erro)
  reinicio: number
}

// caixa "Não sou um robô" (Google reCAPTCHA v2) para os formulários públicos (contato e cadastro)
// quem confere o código de verdade é o backend, com a chave secreta
function CampoCaptcha({ id, aoMudar, erro, reinicio }: CampoCaptchaProps) {
  const containerRef = useRef<HTMLDivElement>(null)
  const idWidgetRef = useRef<number | null>(null)
  const [falhou, setFalhou] = useState(false)
  const configurado = RECAPTCHA_SITE_KEY !== ''

  // guarda a função mais recente sem desenhar a caixa de novo a cada render
  const aoMudarRef = useRef(aoMudar)
  useEffect(() => {
    aoMudarRef.current = aoMudar
  }, [aoMudar])

  // desenha a caixa uma vez, quando o script termina de carregar
  useEffect(() => {
    if (!configurado) return
    let ativo = true

    carregarScriptRecaptcha()
      .then(() => {
        const grecaptcha = window.grecaptcha
        const container = containerRef.current
        if (!ativo || !grecaptcha || !container || idWidgetRef.current !== null) return

        idWidgetRef.current = grecaptcha.render(container, {
          sitekey: RECAPTCHA_SITE_KEY,
          callback: (token) => aoMudarRef.current(token),
          'expired-callback': () => aoMudarRef.current(''),
          'error-callback': () => aoMudarRef.current(''),
          size: container.clientWidth < LARGURA_CAIXA_NORMAL ? 'compact' : 'normal',
        })
      })
      .catch(() => {
        if (ativo) setFalhou(true)
      })

    return () => {
      ativo = false
    }
  }, [configurado])

  // reinicia a caixa quando o formulário pede (o primeiro valor não reinicia nada)
  const primeiroReinicio = useRef(reinicio)
  useEffect(() => {
    if (reinicio === primeiroReinicio.current) return
    if (idWidgetRef.current !== null) window.grecaptcha?.reset(idWidgetRef.current)
    aoMudarRef.current('')
  }, [reinicio])

  const idErro = `erro-${id}`
  let aviso: string | null = null
  if (!configurado) aviso = 'A verificação contra robôs não está configurada. Tente novamente mais tarde.'
  else if (falhou) aviso = 'Não foi possível carregar a verificação contra robôs. Verifique sua conexão ou bloqueadores de anúncios.'

  return (
    <div className="flex flex-col gap-[0.8rem]">
      {aviso ? (
        <p className="font-texto text-[1.4rem] text-text-dark">{aviso}</p>
      ) : (
        // altura mínima da caixa do Google, para o formulário não pular quando ela aparece
        <div id={id} ref={containerRef} aria-describedby={erro ? idErro : undefined} className="min-h-[7.8rem]" />
      )}
      <small id={idErro} role="alert" className="min-h-[1.6rem] font-texto text-[1.2rem] text-erro">
        {erro}
      </small>
    </div>
  )
}

export default CampoCaptcha
