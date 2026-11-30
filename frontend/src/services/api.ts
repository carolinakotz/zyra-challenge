import type { RespostaErroApi } from '../types/api'
import { lerSessao, limparSessao } from '../utils/sessaoArmazenada'

// endereço base da API, vem do .env (VITE_API_URL)
export const API_URL = import.meta.env.VITE_API_URL

// erro de requisição que também guarda o status HTTP (0 = nem chegou ao servidor)
export class ErroApi extends Error {
  status: number

  constructor(mensagem: string, status: number) {
    super(mensagem)
    this.name = 'ErroApi'
    this.status = status
  }
}

// confere se o JSON recebido tem o formato {"message": "..."}
function ehRespostaErroApi(corpo: unknown): corpo is RespostaErroApi {
  return (
    typeof corpo === 'object' &&
    corpo !== null &&
    'message' in corpo &&
    typeof corpo.message === 'string'
  )
}

// tenta ler a mensagem de erro que o backend mandou; se não der, usa a de fallback
async function lerMensagemErro(resposta: Response): Promise<string> {
  try {
    const corpo: unknown = await resposta.json()
    if (ehRespostaErroApi(corpo) && corpo.message.trim() !== '') {
      return corpo.message
    }
  } catch {
    // corpo vazio ou que não é JSON: cai no fallback abaixo
  }

  if (resposta.status === 404) return 'Recurso não encontrado.'
  if (resposta.status >= 500) return 'Erro no servidor. Tente novamente mais tarde.'
  return `Não foi possível concluir a requisição (erro ${resposta.status}).`
}

// faz a chamada à API e devolve o corpo já convertido para o tipo T
async function requisitar<T>(caminho: string, opcoes: RequestInit = {}): Promise<T> {
  const { corpo } = await requisitarComResposta<T>(caminho, opcoes)
  return corpo
}

// igual ao requisitar, mas devolve também a Response, para quem precisa ler um header (ex.: X-Total-Count)
async function requisitarComResposta<T>(
  caminho: string,
  opcoes: RequestInit = {},
): Promise<{ corpo: T; resposta: Response }> {
  let resposta: Response

  const headers = new Headers(opcoes.headers)
  // Content-Type só quando há corpo (POST/PUT); num GET ele forçaria um preflight de CORS
  if (opcoes.body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  // com sessão (usuário ou admin), toda requisição leva o token; o backend decide o que cada perfil pode fazer
  const token = lerSessao()?.token
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }

  try {
    resposta = await fetch(`${API_URL}${caminho}`, { ...opcoes, headers })
  } catch (erro) {
    // cancelamento pedido por quem chamou (AbortController): repassa o erro original,
    // para não virar a mensagem de "sem conexão"
    if (opcoes.signal?.aborted) throw erro

    // o fetch só rejeita quando não há resposta nenhuma (servidor fora do ar, sem rede, CORS)
    throw new ErroApi('Não foi possível conectar ao servidor. Verifique sua conexão.', 0)
  }

  // o fetch NÃO lança erro em 404 ou 500: quem diz se deu certo é resposta.ok (status 200–299)
  if (!resposta.ok) {
    // 401 com token enviado: o token venceu, foi recusado ou a conta foi excluída. Limpa a sessão,
    // e as telas percebem sozinhas (o RotaAdmin e o RotaUsuario mandam para o /entrar)
    if (resposta.status === 401 && token) {
      limparSessao()
    }
    throw new ErroApi(await lerMensagemErro(resposta), resposta.status)
  }

  // 204 No Content não tem corpo; chamar .json() aqui quebraria
  if (resposta.status === 204) {
    return { corpo: undefined as T, resposta }
  }

  return { corpo: (await resposta.json()) as T, resposta }
}

// GET (signal opcional, para poder cancelar a busca)
export function obter<T>(caminho: string, signal?: AbortSignal): Promise<T> {
  return requisitar<T>(caminho, { signal })
}

// lista com o total de itens do filtro, que a API manda no header X-Total-Count
// (a lista em si é um array simples, como nas outras rotas)
export interface ListaComTotal<T> {
  itens: T[]
  total: number
}

// GET de uma lista que informa o total; header ausente ou inválido vira o tamanho da própria lista
export async function obterComTotal<T>(caminho: string, signal?: AbortSignal): Promise<ListaComTotal<T>> {
  const { corpo, resposta } = await requisitarComResposta<T[]>(caminho, { signal })
  const total = Number(resposta.headers.get('X-Total-Count'))
  return { itens: corpo, total: Number.isInteger(total) && total >= 0 ? total : corpo.length }
}

// POST (cadastro) ou PUT (edição), com corpo em JSON
export function enviar<T>(
  caminho: string,
  corpo: unknown,
  metodo: 'POST' | 'PUT' = 'POST',
): Promise<T> {
  return requisitar<T>(caminho, {
    method: metodo,
    body: JSON.stringify(corpo),
  })
}

// DELETE (normalmente responde 204, por isso devolve void)
export function remover(caminho: string): Promise<void> {
  return requisitar<void>(caminho, { method: 'DELETE' })
}
