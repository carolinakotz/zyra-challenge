/// <reference types="vite/client" />

// tipa as variáveis de ambiente lidas via import.meta.env
interface ImportMetaEnv {
  readonly VITE_API_URL: string
  // opcional: sem ela, os botões do Google não aparecem
  readonly VITE_GOOGLE_CLIENT_ID?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
