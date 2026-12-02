// configuração pública dos serviços do Google usados no front

// client id do "Entrar com Google", vindo do .env (VITE_GOOGLE_CLIENT_ID)
// não é segredo: o Google espera que ele fique visível no site. Vazio = botões do Google escondidos
export const GOOGLE_CLIENT_ID = (import.meta.env.VITE_GOOGLE_CLIENT_ID ?? '').trim()

export const googleConfigurado = GOOGLE_CLIENT_ID !== ''

// chave do site do reCAPTCHA (VITE_RECAPTCHA_SITE_KEY); pública por definição: o Google espera que ela
// fique visível no site. A chave secreta fica só no backend (RECAPTCHA_SECRET)
export const RECAPTCHA_SITE_KEY = (import.meta.env.VITE_RECAPTCHA_SITE_KEY ?? '').trim()
