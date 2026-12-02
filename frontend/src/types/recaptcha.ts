// tipos mínimos da biblioteca do Google reCAPTCHA v2 (script https://www.google.com/recaptcha/api.js),
// só com o que o Zyra usa (caixa "Não sou um robô" desenhada com render=explicit)

export interface OpcoesWidgetRecaptcha {
  sitekey: string
  // a pessoa marcou a caixa: recebe o código que vai para o backend
  callback: (token: string) => void
  // o código venceu (2 minutos) sem ser enviado
  'expired-callback': () => void
  // falha de rede ou chave inválida
  'error-callback': () => void
  theme?: 'light' | 'dark'
  size?: 'normal' | 'compact'
}

export interface BibliotecaRecaptcha {
  ready: (callback: () => void) => void
  // devolve o id do widget, usado no reset
  render: (container: HTMLElement, opcoes: OpcoesWidgetRecaptcha) => number
  reset: (idWidget?: number) => void
}

declare global {
  interface Window {
    // existe só depois que o script do reCAPTCHA termina de carregar
    grecaptcha?: BibliotecaRecaptcha
  }
}
