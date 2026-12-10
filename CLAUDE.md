# Zyra

Plataforma de sustentabilidade: usuários cumprem **missões sustentáveis**, ganham **pontos** e
**resgatam** os pontos como crédito para o cartão de transporte (integração com a RecargaPay **simulada**:
o resgate gera um código de recarga fictício).

## Estrutura do monorepo

| Pasta       | Stack                                                        | Detalhes              |
|-------------|--------------------------------------------------------------|-----------------------|
| `backend/`  | Java 21, Spring Boot, PostgreSQL via JDBC puro (sem JPA)     | `backend/CLAUDE.md`   |
| `frontend/` | React + Vite + TypeScript + Tailwind CSS v4                  | `frontend/CLAUDE.md`  |
| `infra/`    | Terraform (provider `heroku/heroku`)                         | seção "Infra e deploy" |

Cada pasta tem seu próprio `CLAUDE.md` com as convenções específicas. Leia-o antes de mexer ali.

## Glossário do domínio

Nomes usados no código (português, sem acento):

| Conceito              | Nome no código      |
|-----------------------|---------------------|
| Usuário               | `Usuario`           |
| Missão                | `Missao`            |
| Conquista             | `Conquista`         |
| Pontos                | `pontos`            |
| Saldo (de pontos)     | `saldo`             |
| Realização de missão  | `Realizacao`        |
| Extrato de pontos     | `MovimentoPontos`   |
| Resgate de pontos     | `Resgate`           |
| Mensagem de contato   | `Contato`           |

"Saldo" é sempre saldo **de pontos** (soma do extrato), não dinheiro. O valor em reais de um resgate é
calculado pelo backend, em centavos inteiros (`valorCentavos`).

## Infra e deploy

Tudo roda no **Heroku**, região `us`, stack `heroku-24`:

| App Heroku | O que é | Como sobe |
|------------|---------|-----------|
| `zyra-api` | backend + add-on Heroku Postgres `essential-0` | `Procfile` + `system.properties` (Java 21) |
| `zyra-web` | frontend | `npm run build` + `npm start` (`serve -s dist`) |

- **Código:** `git subtree push --prefix backend heroku-api main` e `git subtree push --prefix frontend heroku-web main`.
- **Infra** (apps, banco, dynos e config vars): descrita em `infra/` com Terraform. Mudanças nela passam por PR:
  `terraform plan` na branch, `terraform apply` só depois do merge, a partir da `main`. Recursos importantes têm
  `prevent_destroy`; nunca removê-lo sem a desenvolvedora pedir.
- **Antes:** o backend rodava no Render (Docker), o frontend na Vercel e o banco era o Oracle da FIAP. Nada disso
  é usado mais; os scripts Oracle em `backend/db/01..09` ficaram só como histórico.

## Regra de credenciais

Segredos existem **apenas** em variáveis de ambiente (config vars do Heroku ou da máquina) e em arquivos locais
ignorados pelo Git:

| Onde | Segredos |
|------|----------|
| Backend (local) | `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| Backend (Heroku) | `JDBC_DATABASE_URL`, `JDBC_DATABASE_USERNAME`, `JDBC_DATABASE_PASSWORD` e `DATABASE_URL` (criadas pelo Heroku Postgres e pelo buildpack de Java) |
| Backend (ambos) | `JWT_SECRET`, `RECAPTCHA_SECRET`, `ADMIN_SENHA_INICIAL` (só na primeira subida) |
| Terraform | `HEROKU_API_KEY` (token com validade), `infra/terraform.tfvars` e `infra/terraform.tfstate` (guarda **todos** os valores em texto puro) |

Regras:

1. **Nunca** pedir, escrever, imprimir, logar ou commitar os valores dessas variáveis e arquivos.
   Não ler `terraform.tfvars` nem `terraform.tfstate`.
2. O código lê as variáveis **somente pelo nome** (ex.: `${JWT_SECRET}` no Spring, `System.getenv("DYNO")` em Java).
3. **Nunca** criar valor padrão/fallback com credencial (proibido, por exemplo, `${DB_PASSWORD:minhasenha}`).
   Se a variável não existir, a aplicação deve falhar ao iniciar.
   Exceção permitida: cair para **outro nome de variável**, sem valor escrito. É o caso do banco:
   `${DB_URL:${JDBC_DATABASE_URL}}` (local usa `DB_*`, o Heroku usa `JDBC_DATABASE_*`; sem nenhuma, falha ao iniciar).
4. Não rodar comandos que exibam os valores (`echo $DB_PASSWORD`, `env`, `printenv`, `set`, `heroku config`
   sem nome de variável, `heroku config:get` de segredo, `terraform output` de valor sensível).
   Para conferir se uma variável existe, use só o tamanho ou os primeiros caracteres (`echo ${HEROKU_API_KEY:0:4}`).
5. Não colocar credenciais em arquivos de configuração, testes, exemplos, README ou mensagens de commit.
6. No Terraform, todo segredo é uma `variable` com `sensitive = true`; o valor vem só do `terraform.tfvars`.

## Idiomas

| O quê                                                                                       | Idioma                              | Exemplo                                   |
|---------------------------------------------------------------------------------------------|-------------------------------------|-------------------------------------------|
| Identificadores: classes, métodos, variáveis, tabelas, colunas, endpoints, campos JSON, componentes, pastas | Português do Brasil **SEM acento** | `MissaoBO`, `/missoes`, `nomeMissao`      |
| Tudo que o usuário final lê: textos da interface, mensagens de erro e sucesso, mensagens das exceções do backend | Português do Brasil **COM acento** | `"Missão não encontrada."`                |
| Comentários no código                                                                       | Português simples                   | `// soma os pontos da conquista ao saldo` |

Observações:

- Sem acento e sem `ç` em identificador: `Missao`, `Conquista`, `acao`, `descricao`.
- Termos técnicos que fazem parte das convenções da stack ficam como estão: sufixos `DAO`, `BO`,
  `Resource`, `DTO`, a pasta `services/` do frontend, prefixo `use` de hooks, anotações do Spring.
- Exceção: os tokens de design do frontend herdados da identidade visual original ficam em inglês
  (`bg`, `brand`, `nav`, `card-gray`, `text-dark`...). Ver seção "Design" em `frontend/CLAUDE.md`.

## Convenções gerais

- Mensagens de commit, títulos e descrições de PR em **inglês**.
- Ao criar ou alterar arquivos, explique o que foi feito e por quê.
