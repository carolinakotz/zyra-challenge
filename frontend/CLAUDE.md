# Zyra — Frontend

## Stack

- React + Vite + TypeScript
- Tailwind CSS v4: usar o plugin `@tailwindcss/vite` e `@import "tailwindcss";` no CSS principal.
  O v4 não precisa de `tailwind.config.js`; customizações vão no CSS com `@theme`.

## Estrutura de `src/`

```
src/
├── components/            # componentes reutilizáveis, um por pasta
│   └── CartaoMissao/
│       ├── CartaoMissao.tsx
│       └── index.ts       # export { default } from './CartaoMissao'
├── pages/                 # telas (rotas), montadas a partir dos componentes
├── services/              # TODAS as chamadas à API
│   ├── api.ts             # configuração base (URL, headers, tratamento de erro)
│   ├── missaoService.ts
│   └── usuarioService.ts
├── data/                  # dados fixos de exibição, que não vêm da API (ex.: conquistas.ts)
├── types/                 # tipos TS que espelham os DTOs do backend
├── hooks/                 # hooks customizados (useFetch, useSaldo, useSessao)
└── utils/                 # funções puras, sem React e sem chamar a API (ex.: converterId)
```

## Regras

- **Componentes em pastas**: cada componente tem sua pasta em PascalCase, com o `.tsx` de mesmo nome
  e um `index.ts` que o reexporta. Importar pela pasta: `import CartaoMissao from '../components/CartaoMissao'`.
- **Chamadas de API só em `services/`**: componentes e páginas nunca chamam `fetch` diretamente;
  usam funções dos services (ex.: `listarMissoes()`, `recarregarCartao(...)`).
- A URL da API vem de `import.meta.env.VITE_API_URL`. Nenhuma credencial de banco existe no frontend.
- Estilos somente com classes do Tailwind; evitar CSS avulso. O único CSS escrito à mão fica em
  `src/index.css` (`@theme`, `@layer base` e `@utility`); componentes não têm arquivos `.css`.

## Deploy e variáveis de ambiente

O frontend roda no **Heroku**, no app `zyra-web` (buildpack `heroku/nodejs`, Node `22.x` fixado em `engines`,
1 dyno `web` Eco):

- O Heroku roda `npm run build` e depois `npm start` (`serve -s dist -l $PORT`). O `-s` devolve o `index.html` para
  qualquer rota, para o React Router (`createBrowserRouter`) abrir rotas como `/missoes/3` mesmo com F5 ou link direto.
- Deploy do código, config vars pelo Terraform e histórico: ver "Infra e deploy" no `CLAUDE.md` da raiz.
  O `VITE_API_URL` de produção vem da própria URL do app `zyra-api` (`infra/main.tf`).
- **Antes:** rodava na Vercel, com um `vercel.json` que reescrevia as rotas. O `serve -s` faz esse papel agora.

| Variável       | Onde                                                    | Uso                    |
|----------------|---------------------------------------------------------|------------------------|
| `VITE_API_URL` | `.env` local; Terraform em produção (URL do `zyra-api`) | Endereço base da API. |
| `VITE_GOOGLE_CLIENT_ID` | `.env` local; Terraform em produção | Client id do "Entrar com Google" (o mesmo `GOOGLE_CLIENT_ID` do backend). Opcional: vazia, os botões do Google não aparecem. |
| `VITE_RECAPTCHA_SITE_KEY` | `.env` local; Terraform em produção | Chave do site do reCAPTCHA v2 (pública). Sem ela, o contato e o cadastro com senha não conseguem enviar. A chave **secreta** fica só no backend. |

- **Não guarda segredo, e nunca deve guardar**: o Vite grava o valor no JavaScript **durante o build**, então
  qualquer pessoa consegue lê-lo no navegador.
- Mudar uma `VITE_*` no Heroku **não** muda o site sozinho: é preciso um novo deploy do front para o build rodar
  de novo.
- Em produção, usar `https` e **sem barra no final**: `https://zyra-api-67e594115e52.herokuapp.com`.
- O backend libera pelo `CORS_ORIGENS` **só** o domínio do `zyra-web` (ver `backend/CLAUDE.md`).

## Idiomas e nomes

Ver seção "Idiomas" no `CLAUDE.md` da raiz.

- Componentes, páginas, funções, variáveis e tipos em português **sem acento**:
  `CartaoMissao`, `PaginaPerfil`, `listarMissoes`, `nomeMissao`.
- Textos que aparecem na tela (títulos, botões, mensagens de erro e sucesso) em português **com acento**:
  `"Missão concluída!"`, `"Saldo insuficiente."`.
- Componentes e páginas em PascalCase; services em camelCase com sufixo `Service` (`missaoService.ts`);
  hooks com prefixo `use` (`useSaldo`).
- Tipos com os mesmos nomes dos DTOs do backend (`MissaoSaidaDTO`, `MissaoEntradaDTO`).
- Tokens de design: os de cor herdados da identidade original ficam em inglês (`bg`, `brand`,
  `card-gray`, `text-dark`...); os de feedback e os criados no Zyra ficam em português (`erro-texto`,
  `corpo-grande`, `shadow-cartao`). Ver seção "Design".
- Comentários em português simples.
- TypeScript estrito; evitar `any`. Apenas componentes funcionais com hooks.

## Design

O Zyra reproduz o design do projeto original (`challenge-front-end-sprint-3-4/zyra-app`, repositório
privado da Carolina). Ao recriar uma tela, copiar o JSX e as classes do componente de mesmo nome no original,
trocando só os nomes de token da tabela abaixo. Textos da tela também iguais ao original.

Exceção consciente nos textos: os cards de conversão (`data/detalhesConversao.ts`) e a pergunta "Quantos pontos
preciso para uma passagem?" (`data/faq.ts`) seguem a regra real de resgate (mínimo de 600 pontos em múltiplos de
50, taxa de 15% arredondada para cima: 690 pontos por R$ 5,52), e não o "587 pts + 15%" do original, que o sistema
não aceita. Decisão da Carolina.

Todas as telas que existem no original já estão no design dele: cabeçalho (com menu hambúrguer abaixo de 992px),
rodapé, Início, Sobre, Missões (lista, cadastro, detalhe e edição), Integrantes, FAQ, Contato e a página de erro.
As telas criadas só no Zyra (login, cadastro, área do usuário e painel do admin) não têm original: seguem os mesmos
tokens, a mesma estrutura de página e os mesmos componentes descritos abaixo.

### Tokens (definidos no `@theme` de `src/index.css`)

- As cores, tamanhos, raios e breakpoints padrão do Tailwind foram removidos de propósito
  (`bg-blue-500`, `text-sm`, `md:` não existem). Cor e sombra só por token: nenhum hex ou `rgba` solto em
  componente. Tamanhos e espaçamentos podem usar valores arbitrários como no original (`text-[1.5rem]`,
  `px-[1.6rem]`, `max-w-[1300px]`).
- 1rem = 10px (html a 62.5%), igual ao original. Mas o `--spacing` é diferente: no Zyra é `0.4rem`
  (`p-4` = 16px); no original é o padrão do Tailwind, `0.25rem` (`p-4` = 10px). Por isso, ao copiar uma classe
  numérica de espaçamento do original (`px-6`, `gap-16`, `py-10`...), trocar pelo valor exato em rem
  (N × 0,25rem): `px-6` → `px-[1.5rem]`, `gap-16` → `gap-[4rem]`. Valores 0 e arbitrários (`p-[2rem]`) não mudam.
- Breakpoints mobile-first: `mobile-lg:` (481px), `tablet:` (768px), `desktop:` (992px).

Tradução dos nomes do original para o Zyra:

| Original                       | Zyra                                                    |
|--------------------------------|---------------------------------------------------------|
| `font-title` / `font-text`     | `font-titulo` / `font-texto`                            |
| `text-subtitle`                | `text-subtitulo` + `leading-[1.6]` (o do Zyra tem 1.3)  |
| `text-body`                    | `text-corpo-grande`                                     |
| `text-hero`                    | `text-hero`                                             |
| `rounded-[0.8rem]`             | `rounded-controle`                                      |
| `rounded-lg` / `rounded-xl`    | `rounded-lg` / `rounded-xl` (tokens com os valores padrão do Tailwind) |
| `h1`–`h6` sem classe de fonte  | adicionar `font-texto`: no Zyra os títulos usam Merriweather por padrão |
| `shadow-[... rgba(60,88,74,...)]` | `shadow-cartao`, `shadow-cartao-hover`, `shadow-calculadora`, `shadow-print` |
| `shadow-[0_2px_8px_rgba(0,0,0,0.15)]` | `shadow-numero`                              |
| `shadow-[... rgba(60,88,74,0.12/0.22)]` | `shadow-membro` / `shadow-membro-hover`    |
| `flex-shrink-0`                | `shrink-0` (nome do Tailwind v4, mesmo efeito)          |
| `border-white/10`              | `border-vidro-borda`                                    |
| `shadow-[... rgba(154,74,97,...)]` | `shadow-botao(-hover)` (0,25/0,35) ou `shadow-botao-forte(-hover)` (0,3/0,4) |
| `text-[#e8a0b4]` / `text-[#f5b7b1]` | `text-destaque-rosa` / `text-erro-claro`           |
| `bg-[rgba(255,255,255,0.0x)]`  | `bg-vidro-campo`, `bg-vidro-cartao`, `bg-vidro-resumo`, `border-vidro-borda` |
| `bg-[rgba(154,74,97,...)]`     | `bg-rosa-translucido`, `border-rosa-translucido-borda`  |
| alertas `#d4edda`, `#f8d7da`...| `sucesso-fundo/borda/texto`, `erro-fundo/borda/texto`   |
| `#c0392b` (borda e texto de erro de campo) | `border-erro` / `text-erro`                 |
| `shadow-[0_0_0_3px_rgba(60,88,74,0.12)]` / `...rgba(192,57,43,0.12)` | `shadow-foco-campo` / `shadow-erro-campo` |
| `shadow-[... rgba(60,88,74,0.18/0.28)]` (botão verde) | `shadow-botao-verde` / `shadow-botao-verde-hover` |

Se o original usar uma cor ou sombra que ainda não tem token, criar o token no `@theme` com o valor exato.

Ao copiar, comparar com o que **aparece** no original, não só com as classes: duas utilidades da mesma
propriedade no mesmo elemento (ex.: duas `shadow-*`) fazem uma delas ser ignorada. Copiar só a que vence.

### Estrutura de uma página

- O `<main>` do `App` não limita largura: cada `<section>` usa
  `mx-auto w-full max-w-[1300px] px-[1.6rem] pb-[5rem] tablet:px-[3.2rem] tablet:pb-[6rem] desktop:px-[6.4rem] desktop:pb-[8rem]`.
- Seções separadas por `Separador`; cada seção começa com `TituloSecao` (título em Lato, traço embaixo).
- Hero da página: `h1` em Merriweather 900, `text-[2.8rem]` → `tablet:text-[3.6rem]` → `desktop:text-hero`.
- Página com uma seção só (Integrantes, FAQ, Contato, cadastro e edição de missão): sem hero nem `Separador`; começa com
  `CabecalhoPagina` (`h1` centralizado em Merriweather 700, traço e descrição opcional).

### Componentes e cores

- Cards de missão e conquista: `card-shape` + `bg-card-green` + `shadow-cartao`, `hover:scale-[1.06]
  hover:shadow-cartao-hover`. Pontos em `text-hover` ("+50 pts").
- Card da calculadora: `card-shape-alt` + `bg-card-dark-green`; texto `text-text-light-yellow` e `text-card-green`.
- Botão primário (`BotaoPrimario`): `rounded-lg bg-button-pink text-white shadow-botao`, `hover:scale-[1.06]`.
  Botões menores (calcular, tentar novamente): `rounded-controle`, `shadow-botao-forte`, `hover:scale-105`.
- Avisos depois de uma ação: `MensagemRetorno` (centralizado, cores `sucesso-*` / `erro-*`). Quando aparece ou muda
  de texto, rola a página: aviso no começo da página → volta ao topo; aviso mais abaixo → rola até ele
  (`scroll-mt` para não ficar sob o cabeçalho fixo). Sem animação com `prefers-reduced-motion`.
  Para mostrar um aviso na lista de missões depois de navegar, mandar um `AvisoNavegacao`
  (`{ mensagem, tipo }`, em `types/navegacao.ts`) no `state` do `navigate`/`<Navigate>`.
- Missão não encontrada (404) ou id inválido no endereço: voltar para `/missoes` com
  `avisoMissaoNaoEncontrada(id)` (`utils/`), como no original. Não mostrar o erro na própria página.
- Carregando, erro e vazio: `EstadoRequisicao` (ícone centralizado + texto + "Tentar novamente").
- Campo de senha: `CampoTexto` com `type="password"` já traz o botão de olho ("Mostrar senha" / "Ocultar
  senha"). A senha começa escondida e volta a ficar escondida quando o formulário é enviado.
- Formulários: `CampoTexto` / `CampoTextarea` com `react-hook-form`, linha `separator-light` e botão verde
  de largura total (`bg-card-green`, `shadow-botao-verde`). Limites de tamanho iguais aos DTOs do backend.

### Acessibilidade (manter ao copiar)

- `brand` nunca sobre `nav`, `footer` ou `card-dark-green` (contraste ~1,6:1).
- Exceção consciente: o texto de erro dos campos de formulário (`CampoTexto`, `CampoTextarea`) usa `text-erro`
  sobre `bg` (4,3:1, abaixo do 4,5:1 recomendado) por fidelidade ao original. Decisão da Carolina.
- Ícone decorativo com `aria-hidden="true"`; botão só com ícone com `aria-label` em pt-BR com acento.
- Card clicável que é um `Link` inteiro: adicionar `focus-visible:ring-3 focus-visible:ring-brand
  focus-visible:ring-offset-2 focus-visible:ring-offset-bg`.

### Ícones

- Font Awesome 6 Free, carregado por CDN no `index.html`. Cor `text-icon` em fundo claro.

## Rotas, sessão e telas

- `/entrar` é o login de usuários e admins (`/login` redireciona para ele). `/criar-conta` é o cadastro,
  com aceite dos termos (link para `/privacidade`). O cadastro já devolve o token: a pessoa entra logada.
- `useSessao` expõe `sessao`, `ehAdmin` e `ehUsuario`. Só servem para mostrar ou esconder telas e botões;
  quem protege de verdade é o backend.
- Rotas do admin (`/admin`, `/admin/...`, cadastro e edição de missão) ficam dentro do `RotaAdmin`; rotas do
  usuário (`/conta/...`) ficam dentro do `RotaUsuario`. Sem sessão, os dois mandam para o `/entrar` com um
  `DestinoLogin` (`{ de, perfil }`) no `state`. Com a sessão do outro perfil, mandam para a área dele
  (usuário → `/conta`, admin → `/admin`).
- Depois do login ou do cadastro, `destinoAposLogin(state, perfil)` volta para a página de origem se o perfil
  puder abri-la; senão, usuário vai para `/conta` e admin para `/admin`.
- Área do usuário: `/conta` (boas-vindas com o nome e atalhos) e `/conta/perfil` (dados, troca de senha e
  "Excluir minha conta" com confirmação por senha). Nenhuma chamada de `contaService` envia id.
- Login com Google: `BotaoGoogle` carrega o script oficial (`accounts.google.com/gsi/client?hl=pt-BR`, uma vez só) e
  desenha o botão oficial do Google; `EntrarComGoogle` junta o separador "ou", o botão e a chamada
  `entrarComGoogle` (`POST /autenticacao/google`, que devolve o mesmo `LoginSaidaDTO`). Fica no `/entrar` e no
  `/criar-conta`; no cadastro, o botão só funciona com o aceite dos termos marcado (`inert` até lá). Tipos da
  biblioteca do Google em `types/googleIdentity.ts`; client id em `utils/configGoogle.ts`.
- CAPTCHA: `CampoCaptcha` desenha a caixa "Não sou um robô" do Google reCAPTCHA v2 (script
  `www.google.com/recaptcha/api.js?render=explicit&hl=pt-BR`, uma vez só; versão compacta em tela estreita).
  Fica no `FormularioContato` e no `FormularioCriarConta`, ligado ao `react-hook-form` por um `Controller`
  (`tokenCaptcha` obrigatório). O código só vale uma vez: depois de cada envio, o formulário muda a prop `reinicio`
  e a caixa recomeça. Tipos da biblioteca em `types/recaptcha.ts`; chave do site em `utils/configGoogle.ts`.
- Conta criada pelo Google (`possuiSenha: false` no `GET /conta`): o perfil troca o formulário de senha por um aviso,
  e "Excluir minha conta" confirma pelo botão do Google (`{ credencialGoogle }`) no lugar da senha.
- Depois de excluir a conta: navegar para `/` com um `AvisoNavegacao` e só então limpar a sessão
  (`sair()`), para o `RotaUsuario` não mandar para o `/entrar`. A `PaginaInicio` mostra o aviso.
- Datas só com dia (`"2026-11-30"`) são formatadas com `formatarData` (`utils/`), sem `new Date()`,
  que mudaria o dia por causa do fuso.
- Missões no admin: `/admin/missoes` (todas, inclusive desativadas, com editar, ativar/desativar e excluir), `/admin/missoes/nova` e
  `/admin/missoes/:id/editar`. `/missoes/nova` redireciona para a rota nova. O catálogo público (`/missoes`) mostra
  só as ativas; o detalhe de uma desativada só abre para o admin, com o aviso "Missão desativada".
- Textos de frequência e validação vêm de `utils/rotulosMissao.ts` ("Uma vez", "Diária", "Semanal", "Pontos na
  hora", "Análise da equipe"). Escolha de uma opção com explicação: `CampoOpcoes` (botões de rádio).
- Sessão vencida no meio de uma ação de admin: `navigate('/entrar', { state: { de, perfil: 'ADMIN' } })`.
  Navegar para `/login` perderia o `state` no redirecionamento.
- Realizações: no detalhe da missão, visitante vê "Participar" (vai para `/entrar` e volta para a missão),
  usuário vê `ConcluirMissao` (comprovante só na missão manual) e admin não vê botão de concluir. Nenhuma chamada
  envia pontos: o backend usa os pontos da missão.
- `/conta/missoes` (realizações com status e motivo da recusa, filtro `?status=`) e `/conta/extrato` (saldo,
  pontos em análise e movimentos). `ResumoPontos` mostra saldo e pontos em análise no painel e no extrato.
- Comprovantes e motivos de recusa são escritos por pessoas: sempre como texto puro (`{texto}`), nunca
  `dangerouslySetInnerHTML`.
- `/admin/realizacoes`: fila do admin (filtro `?status=`, padrão pendentes) com aprovar (confirmação) e recusar
  (motivo de 5 a 300 caracteres) e o contador do filtro.
- Listas que informam o total: a API manda o número no header `X-Total-Count`; ler com `obterComTotal` (`api.ts`),
  que devolve `{ itens, total }`.
- Saldo no cabeçalho: `useSaldo(ehUsuario)` (`hooks/useSaldo.ts`). Depois de uma ação que muda pontos, chamar
  `atualizarSaldo()` para o número atualizar sem recarregar a página.
- Cabeçalho conforme o perfil: visitante vê "Entrar" e "Criar conta"; usuário, "Minha conta" e "Sair";
  admin, "Painel admin" e "Sair". O usuário também vê o saldo ("120 pts"), com link para o extrato.
- `/conta/resgates`: `ResumoPontos`, `FormularioResgate` e o histórico paginado. O formulário tem o campo de pontos
  (de 50 em 50, mínimo 600), simulação **calculada pela API** (`simularResgate`, chamada só com valor válido e
  depois de 400 ms sem digitar), confirmação antes de resgatar e, no fim, o código de recarga com o aviso de que a
  integração com a RecargaPay é simulada. O painel `/conta` mostra o `UltimoResgate`.
- **Dinheiro em centavos inteiros**: a API manda `valorCentavos` e o front só formata com `formatarCentavos`
  (`utils/`). Nenhuma conta de dinheiro, taxa ou total no front; o `resgatarPontos` envia **só**
  `{ pontosConvertidos }`. Rótulos e regras de exibição do resgate ficam em `utils/rotulosResgate.ts`.
- `/admin` mostra os contadores do `GET /painel` (`ContadoresPainel`, cada número com link para a área) e os atalhos.
- `/admin/usuarios`: busca por nome ou e-mail e lista paginada (`?busca=&pagina=` na URL), com o total do
  `X-Total-Count`. `/admin/usuarios/:id`: resumo (saldo, missões aprovadas, resgates concluídos) e "Bloquear conta" /
  "Desbloquear conta" com confirmação. Conta excluída não mostra botão. Rótulos do estado em `utils/rotulosConta.ts`.
- `/admin/resgates`: filtro `?status=` (todos, concluídos, cancelados), contador e "Cancelar resgate" com confirmação
  (os pontos voltam como estorno). Mostra o nome de quem resgatou, com link para o detalhe do usuário; nunca o e-mail.
- `/admin/contatos`: mensagens do formulário de contato, paginadas (`?pagina=`), com "Excluir" e confirmação. A API
  não manda o total: se a página veio cheia, mostra o botão da próxima. Todo campo como texto puro: e-mail e URLs
  escritos na mensagem **não** viram links (quem escreveu pode ser um atacante).
