// tipos mínimos da biblioteca do Google Identity Services (script https://accounts.google.com/gsi/client),
// só com o que o Zyra usa. O Google não publica tipos oficiais em pacote, por isso ficam aqui

// o que o Google entrega ao callback quando a pessoa escolhe a conta
// credential: o "ID token" (um JWT assinado pelo Google) que vai para o backend conferir
export interface RespostaCredencialGoogle {
  credential: string
}

export interface OpcoesInicializacaoGoogle {
  client_id: string
  callback: (resposta: RespostaCredencialGoogle) => void
  context?: 'signin' | 'signup' | 'use'
  ux_mode?: 'popup' | 'redirect'
  auto_select?: boolean
}

// texto do botão oficial: "Fazer login com o Google", "Inscrever-se com o Google", "Continuar com o Google"
export type TextoBotaoGoogle = 'signin_with' | 'signup_with' | 'continue_with'

export interface OpcoesBotaoGoogle {
  type?: 'standard' | 'icon'
  theme?: 'outline' | 'filled_blue' | 'filled_black'
  size?: 'large' | 'medium' | 'small'
  text?: TextoBotaoGoogle
  shape?: 'rectangular' | 'pill' | 'circle' | 'square'
  logo_alignment?: 'left' | 'center'
  // largura mínima em pixels (o Google aceita até 400)
  width?: number
  locale?: string
}

export interface BibliotecaGoogle {
  accounts: {
    id: {
      initialize: (opcoes: OpcoesInicializacaoGoogle) => void
      renderButton: (elemento: HTMLElement, opcoes: OpcoesBotaoGoogle) => void
    }
  }
}

declare global {
  interface Window {
    // existe só depois que o script do Google termina de carregar
    google?: BibliotecaGoogle
  }
}
