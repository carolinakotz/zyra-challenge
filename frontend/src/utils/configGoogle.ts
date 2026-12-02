// client id do "Entrar com Google", vindo do .env (VITE_GOOGLE_CLIENT_ID)
// não é segredo: o Google espera que ele fique visível no site. Vazio = botões do Google escondidos
export const GOOGLE_CLIENT_ID = (import.meta.env.VITE_GOOGLE_CLIENT_ID ?? '').trim()

export const googleConfigurado = GOOGLE_CLIENT_ID !== ''
