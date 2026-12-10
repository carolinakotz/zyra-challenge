# Zyra — Backend

## Stack

- Java 21
- Spring Boot (API REST)
- PostgreSQL (Heroku Postgres) acessado com **JDBC puro**: `Connection`, `PreparedStatement`, `ResultSet` (`java.sql`).
  A conexão vem do `DataSource` configurado pelo Spring (injetado no DAO).
- Antes o banco era o Oracle da FIAP. O SQL foi migrado (`nextval(...)`, `COALESCE`, `CURRENT_TIMESTAMP`, SQLSTATE);
  não voltar a usar sintaxe do Oracle (`DUAL`, `.NEXTVAL`, `NVL`, `SYSTIMESTAMP`, `ORA-`).
- **Proibido**: JPA, Hibernate, Spring Data, `@Entity`, repositórios gerados.

## Pacote base

`br.com.zyra`

## Arquitetura em camadas

Fluxo de uma requisição:

```
HTTP → filter → resource → bo → dao → PostgreSQL
                   ↑        ↑      ↑
                  dto     model  model
```

Cada camada só conversa com a camada imediatamente abaixo. O `resource` nunca chama o `dao` direto.

| Pacote      | Responsabilidade                                                                                          | Exemplo                                       |
|-------------|-----------------------------------------------------------------------------------------------------------|-----------------------------------------------|
| `model`     | Classes de domínio que representam as tabelas. Sem lógica de negócio.                                     | `Usuario`, `Missao`, `Resgate`                |
| `dto`       | Dados que entram e saem da API, sempre como `record`. A API nunca expõe `model` diretamente.              | `MissaoEntradaDTO`, `MissaoSaidaDTO`          |
| `dao`       | Único lugar com SQL. Converte `ResultSet` em `model`.                                                     | `MissaoDAO`, `UsuarioDAO`                     |
| `bo`        | Regras de negócio: validações, frequência e limite de pontos, resgates. Converte DTO ↔ model.            | `MissaoBO`, `ResgateBO`                       |
| `resource`  | Controllers REST (`@RestController`). Finos: recebem DTO, chamam o BO, devolvem DTO e o status HTTP.      | `MissaoResource`, `UsuarioResource`           |
| `exception` | Exceções próprias e o `@RestControllerAdvice` que as traduz em respostas HTTP.                            | `RegraNegocioException`, `RecursoNaoEncontradoException`, `ConflitoException` (vira HTTP 409), `ContaBloqueadaException` (vira HTTP 403), `TokenGoogleInvalidoException` (vira HTTP 401), `AcessoDadosException` (falha no banco, vira HTTP 500), `ServicoIndisponivelException` (serviço externo fora do ar, vira HTTP 503), `TratadorGlobalExceptions` |
| `filter`    | Filtros que rodam antes dos resources em toda requisição: CORS e limite de requisições por IP.            | `CorsFilter`, `LimiteRequisicoesFilter`       |
| `integracao`| Clientes de serviços externos chamados pelos BOs (tempo limite curto; falha fechada → 503).               | `RecaptchaCliente`                            |
| `seguranca` | Regras de acesso, JWT, estado da conta, o utilitário do usuário logado e a conferência do token do Google. | `SegurancaConfig`, `UsuarioAtivoFilter`, `UsuarioAtual`, `VerificadorTokenGoogle`, `CriarAdminInicialRunner` |

### Regras do DAO

- Receber o `DataSource` do Spring por injeção e guardá-lo envolvido em `TransactionAwareDataSourceProxy`
  (`this.dataSource = new TransactionAwareDataSourceProxy(dataSource)`). Pegar a conexão com
  `dataSource.getConnection()`. O proxy faz o DAO participar das transações do Spring (ver "Transações").
- **Nunca** declarar um novo `@Bean` do tipo `DataSource`: isso desliga a configuração automática do
  Spring Boot. O proxy é criado dentro do DAO, sem substituir o bean.
- Sempre `PreparedStatement` com parâmetros `?`. **Nunca** concatenar valores em SQL (evita SQL injection).
- Sempre `try-with-resources` para `Connection`, `PreparedStatement` e `ResultSet`.
- Capturar `SQLException` e relançar como exceção da camada `exception`.

### Transações

- Fora de uma transação, cada chamada de DAO usa a própria conexão, com autocommit.
- **Todo método de BO que grava em mais de uma tabela** recebe `@Transactional`
  (`org.springframework.transaction.annotation`): ou tudo é gravado, ou nada. Qualquer
  `RuntimeException` (todas as exceções do pacote `exception` são) desfaz a transação inteira.
- Dentro de um método `@Transactional`, todos os DAOs recebem a mesma conexão, e o `close()` do
  `try-with-resources` só a devolve no fim da transação.
- O Spring só abre a transação quando o método é chamado **de fora da classe** (pelo resource ou por
  outro BO). Chamada de um método para outro da mesma classe ignora o `@Transactional` do segundo:
  anote o método que é chamado de fora.
- **Toda operação que mexe em pontos ou realizações de um usuário** começa travando a linha dele com
  `UsuarioDAO.travarPorId(id)` (`SELECT ... FOR UPDATE`). Duas requisições simultâneas do mesmo
  usuário passam a acontecer uma depois da outra. A trava dura até o fim da transação, e o método só
  pode ser chamado dentro de um `@Transactional` (senão o Spring lança erro).
- As conferências (frequência, limite diário, saldo) vêm **depois** da trava.

### Usuário logado

- O id e o perfil de quem está logado vêm do token, pelo `seguranca/UsuarioAtual`
  (`idUsuario()` e `perfil()`). **Nenhuma rota de usuário recebe o id do próprio usuário** na URL
  ou no corpo.
- Sem token válido, o `UsuarioAtual` lança uma exceção que vira 401.

## Contas, login e estado da conta

`ZYRA2_USUARIO`: `ID_USUARIO`, `NOME` (obrigatório, sem valor padrão), `EMAIL` (`UNIQUE`, minúsculas),
`SENHA_HASH` (nula nas contas criadas pelo Google), `GOOGLE_SUB` (`UNIQUE`, id da conta Google), `PERFIL` (`USUARIO`/`ADMIN`), `STATUS` (`ATIVO`/`BLOQUEADO`/`EXCLUIDO`, padrão `ATIVO`),
`DATA_CRIACAO`, `DATA_ACEITE_TERMOS` (nula para o admin), `DATA_ATUALIZACAO`. A restrição
`ZYRA2_CK_USUARIO_LOGIN` exige senha ou conta Google em toda conta que não está `EXCLUIDO`.

### Ordem dos filtros em cada requisição

```
CorsFilter → LimiteRequisicoesFilter (→ 429) → Spring Security:
    leitura do JWT (assinatura e validade → 401)
    → UsuarioAtivoFilter (estado da conta → 401/403)
    → regras de perfil do SegurancaConfig (→ 401/403)
→ resource
```

- O `UsuarioAtivoFilter` **não** é `@Component`: é criado no `SegurancaConfig` e encaixado com
  `addFilterAfter(..., BearerTokenAuthenticationFilter.class)`. Como `@Component`, o Spring Boot o
  registraria também fora da segurança, rodando antes de o token ser lido.
- Ele vale para **toda requisição com token**, inclusive em rotas públicas. Sem token, não faz nada.

### Estado da conta (`STATUS` da `ZYRA2_USUARIO`, enum `StatusConta`)

| Estado      | Login                                   | Requisição com token                       |
|-------------|-----------------------------------------|--------------------------------------------|
| `ATIVO`     | normal                                  | normal                                     |
| `BLOQUEADO` | 403 `ContaBloqueadaException`           | 403, mesma mensagem (`UsuarioAtivoFilter`) |
| `EXCLUIDO`  | 401, mesma mensagem de login errado     | 401 `"Faça login para continuar."`         |

- No login, o estado só é conferido **depois** da senha: quem não sabe a senha não descobre que a
  conta existe nem que está bloqueada.

### Login com senha (`POST /autenticacao/login`)

- Público. Corpo `LoginEntradaDTO` (`email` até 100, `senha` até 72). Responde **200 com `LoginSaidaDTO`**:
  `token` (vai em `Authorization: Bearer <token>`), `perfil` (`USUARIO`/`ADMIN`) e `expiraEm` (UTC).
- E-mail inexistente, senha errada, conta sem senha (criada pelo Google) ou conta `EXCLUIDO` → a **mesma**
  resposta: 401 `"E-mail ou senha inválidos."`. O BCrypt roda sempre (com um hash falso quando não há conta),
  para o tempo de resposta não revelar se o e-mail existe.
- Conta `BLOQUEADO` → 403, mas só **depois** de a senha conferir (ver "Estado da conta").

### Cadastro (`POST /usuarios`)

- Público.
- `UsuarioEntradaDTO`: `nome` (2 a 80), `email` (até 100), `senha` (8 a 72), `aceiteTermos` (precisa
  ser `true`), `tokenCaptcha` (obrigatório; ver "CAPTCHA"). **Não tem campo de perfil**: se a requisição mandar `perfil`, ele é ignorado.
- O `UsuarioBO` sempre grava perfil `USUARIO` e estado `ATIVO`, com o e-mail em minúsculas, a senha
  em BCrypt e a data do aceite dos termos.
- E-mail já cadastrado → 409 `"Este e-mail já está cadastrado."`. Além da conferência do BO, o
  `UsuarioDAO.inserir` traduz o SQLSTATE `23505` (`UNIQUE` do e-mail) na mesma `ConflitoException`, para o
  caso de dois cadastros iguais chegarem ao mesmo tempo.
- Responde **201 com o mesmo `LoginSaidaDTO` do login**: a pessoa já entra logada. Exceção à regra do
  header `Location`: não há URL do usuário para apontar (o próprio usuário lê a conta em `/conta`).

### CAPTCHA (`integracao/RecaptchaCliente`)

- Google **reCAPTCHA v2** (caixa "Não sou um robô") no `POST /contatos` e no `POST /usuarios`. O cadastro pelo
  Google não usa CAPTCHA (o próprio Google já confere a conta).
- O DTO tem `tokenCaptcha` (`@NotBlank`, até 4096); o BO chama `RecaptchaCliente.confirmar(token)` **depois** da
  validação dos campos e **antes** de gravar. No cadastro, vem antes da conferência do e-mail, para robôs não
  descobrirem quais e-mails têm conta.
- `confirmar` faz `POST https://www.google.com/recaptcha/api/siteverify` (`secret` + `response`, sem `remoteip`)
  com tempo limite de 3 s (conexão) e 5 s (leitura). `success` diferente de `true` → 400
  `"Confirme que você não é um robô."`; Google fora do ar → 503 (falha fechada: nunca aprova sem confirmar).
- O código vale 2 minutos e só pode ser conferido uma vez: o frontend reinicia a caixa depois de cada envio.

### Login com Google (`POST /autenticacao/google`)

- Público.
- Corpo `LoginGoogleEntradaDTO`: `credencial` (o ID token que o botão oficial do Google entrega ao
  frontend) e `aceiteTermos` (só exigido quando a conta vai ser criada). Responde **200 com o mesmo
  `LoginSaidaDTO`** do login com senha.
- `seguranca/VerificadorTokenGoogle` confere o token como pede a documentação do Google Identity
  Services: assinatura RS256 com as chaves de `https://www.googleapis.com/oauth2/v3/certs`, `iss`
  (`accounts.google.com` ou `https://accounts.google.com`), `aud` igual ao `GOOGLE_CLIENT_ID` e `exp`.
  **Não é um `@Bean` do tipo `JwtDecoder`**: o único `JwtDecoder` do app é o do token do Zyra (HS256),
  usado pelo Spring Security.
- Ordem no `AutenticacaoBO.entrarComGoogle`:
  1. Token inválido, vencido ou de outro client → 401 `"Não foi possível confirmar sua conta Google. Tente novamente."`.
  2. `email_verified` diferente de `true` → 400 (impede tomar a conta de alguém com um e-mail não verificado).
  3. Conta com o mesmo `GOOGLE_SUB` → entra.
  4. Senão, conta com o mesmo e-mail → liga o `GOOGLE_SUB` a ela (`UPDATE ... WHERE GOOGLE_SUB IS NULL`), sem duplicar.
     Se ela já estiver ligada a outra conta Google → 409.
  5. Senão, sem `aceiteTermos = true` → 400; com o aceite, cria conta `USUARIO`, `ATIVO`, **sem senha**.
- Em todos os casos: conta `BLOQUEADO` → 403; conta `ADMIN` → 400 `"Contas de administrador entram com e-mail e senha."`.
- Google fora do ar (não deu para buscar as chaves) → 503.

### Área do usuário (`/conta`)

Só perfil `USUARIO` (`/conta` e `/conta/**` no `SegurancaConfig`); admin recebe 403. **Nenhuma rota recebe
id**: o `ContaBO` sempre usa o id do `UsuarioAtual`.

| Endpoint               | Corpo                         | Resposta | Observação |
|------------------------|-------------------------------|----------|------------|
| `GET /conta`           | —                             | 200 `ContaSaidaDTO` (`nome`, `email`, `dataCadastro` só com a data, `possuiSenha`) | `possuiSenha` é `false` nas contas criadas pelo Google |
| `PUT /conta`           | `ContaEntradaDTO` (`nome`)    | 200 `ContaSaidaDTO` | Só o nome muda; o e-mail é o login |
| `PUT /conta/senha`     | `SenhaEntradaDTO` (`senhaAtual`, `novaSenha`) | 204 | Senha atual errada → 400 `"A senha atual está incorreta."`. Conta sem senha → 400 |
| `POST /conta/exclusao` | `ExclusaoContaEntradaDTO` (`senha` ou `credencialGoogle`) | 204 | Conta com senha: senha errada → 400. Conta sem senha: token do Google da **mesma** conta (`sub`), gerado há no máximo 5 minutos; senão 400 (nunca 401, que encerraria a sessão no frontend) |

Exclusão da conta = **anonimização** (a linha continua existindo, sem identificar a pessoa):

| Coluna       | Novo valor |
|--------------|------------|
| `NOME`       | `Conta excluída` |
| `EMAIL`      | `excluido-<id>@zyra.invalid` (mantém o `UNIQUE` e libera o e-mail para um novo cadastro) |
| `SENHA_HASH` | `CONTA-EXCLUIDA` (não é um hash BCrypt: nenhuma senha confere) |
| `GOOGLE_SUB` | `NULL` (a conta Google fica livre; entrar com ela de novo cria uma conta nova) |
| `STATUS`     | `EXCLUIDO` (o token antigo passa a receber 401 no `UsuarioAtivoFilter`) |

O domínio `@zyra.invalid` é reservado: o cadastro recusa e-mails com ele (`ContaBO.DOMINIO_RESERVADO`).

## Contatos

Mensagens do formulário "Fale conosco" (`ZYRA2_CONTATO`). Têm dados pessoais (nome, e-mail, telefone).

| Endpoint                | Quem  | Observação |
|-------------------------|-------|------------|
| `POST /contatos`        | todos | Corpo `ContatoEntradaDTO` (`nome`, `sobrenome`, `email`, `telefone` opcional, `mensagem`, `site`, `tokenCaptcha`). 201 com `Location` e o `ContatoSaidaDTO`. Exige CAPTCHA. `site` é um campo isca escondido no formulário: preenchido, o `ContatoBO` recusa o envio; nunca é gravado |
| `GET /contatos`         | admin | `?pagina=&tamanho=`; mais recentes primeiro |
| `GET /contatos/{id}`    | admin | 404 se não existir |
| `DELETE /contatos/{id}` | admin | 204; 404 se não existir |

## Missões

`ZYRA2_MISSAO` tem `ATIVA` (`CHAR(1)`, `'S'`/`'N'`), `VALIDACAO` (`AUTOMATICA`/`MANUAL`, enum `ValidacaoMissao`)
e `FREQUENCIA` (`UNICA`/`DIARIA`/`SEMANAL`, enum `FrequenciaMissao`).

| Endpoint                      | Quem   | Observação |
|-------------------------------|--------|------------|
| `GET /missoes`                | todos  | **Só missões ativas**, para todos os perfis (inclusive admin) |
| `GET /missoes/todas`          | admin  | Todas, inclusive desativadas; paginado como o `GET /missoes` |
| `GET /missoes/{id}`           | todos  | Desativada → 404 para visitante e usuário; admin vê (`UsuarioAtual.ehAdmin()`, que responde `false` sem login) |
| `POST /missoes`               | admin  | `validacao` e `frequencia` opcionais: vazios viram `MANUAL` e `UNICA`. Missão nova nasce ativa |
| `PUT /missoes/{id}`           | admin  | `validacao` e `frequencia` vazios **mantêm** o valor atual |
| `PUT /missoes/{id}/ativacao`  | admin  | Corpo `{"ativa": true}` ou `false`; 200 com a missão |

- No `SegurancaConfig`, a regra de `GET /missoes/todas` (admin) **precisa vir antes** da regra pública de
  `GET /missoes/{id}`: para o padrão `{id}`, a palavra `todas` é só mais um id.
- Missões não são apagadas para sumir do catálogo: são **desativadas**.
- Valor inválido em `validacao` ou `frequencia` no JSON → 400 (corpo inválido).
- `DELETE /missoes/{id}` com realizações → 409 `"Esta missão tem realizações e não pode ser excluída. Desative-a."`
  (a FK de `ZYRA2_REALIZACAO` também impede).

## Realizações e extrato de pontos

Tabelas: `ZYRA2_REALIZACAO` (cada vez que alguém conclui uma missão; status `PENDENTE`/`APROVADA`/`RECUSADA`/
`CANCELADA`) e `ZYRA2_MOVIMENTO_PONTOS` (o extrato; tipo `CREDITO`/`DEBITO`/`ESTORNO`, pontos sempre > 0).
Datas gravadas pelo backend em **UTC** (`LocalDateTime` em UTC; sai no JSON como `Instant`, com `Z`).

| Endpoint                          | Quem    | Observação |
|-----------------------------------|---------|------------|
| `POST /missoes/{id}/realizacoes`  | usuário | Corpo `RealizacaoEntradaDTO` (**só `comprovante`**). 201 com `RealizacaoSaidaDTO`, sem `Location` |
| `GET /conta/realizacoes`          | usuário | `?status=&pagina=&tamanho=`; do usuário do token, mais recentes primeiro |
| `GET /conta/extrato`              | usuário | `?pagina=&tamanho=`; mais recentes primeiro |
| `GET /conta`                      | usuário | Traz também `saldo` e `pontosEmAnalise` |

**Regras invioláveis:**

- **Pontos nunca vêm do front.** Nenhum DTO de entrada tem pontos, saldo ou status. A realização guarda uma
  **cópia** dos pontos da missão no momento do envio (mudar a pontuação depois não afeta as já enviadas).
- **O extrato é um livro-razão.** O `MovimentoPontosDAO` só insere e lê; movimentos nunca são alterados nem
  apagados. Correções viram novos movimentos (estorno). **Saldo** = soma de `CREDITO` e `ESTORNO` menos `DEBITO`;
  não existe coluna de saldo.
- `UNIQUE (ID_REALIZACAO)` no extrato: uma realização credita no máximo uma vez.
- "No máximo um débito e um estorno por resgate": índice único **parcial** `ZYRA2_UX_MOVIMENTO_RESGATE_TIPO`
  em `(ID_RESGATE, TIPO) WHERE ID_RESGATE IS NOT NULL`, que ignora as linhas sem resgate. (No Oracle era um
  índice com `CASE`.)
- Admin não realiza missões (403).

**Ordem das conferências no `RealizacaoBO.realizar`** (`@Transactional`):

1. Trava a linha do usuário (`UsuarioDAO.travarPorId`).
2. Missão existe e está ativa → senão 404 `"Missão não encontrada."`.
3. Comprovante (só missão `MANUAL`): de 10 a 300 caracteres → senão 400. Na `AUTOMATICA`, é ignorado.
4. Frequência no fuso de São Paulo (`UNICA`: nunca; `DIARIA`: hoje; `SEMANAL`: segunda a domingo) → senão 409.
   Contam só realizações `PENDENTE` e `APROVADA`.
5. Pontos copiados da conquista da missão e **limite diário** de `LIMITE_DIARIO_PONTOS` (1.000), somando pendentes e
   aprovadas enviadas hoje + esta → senão 409.
6. Grava: `AUTOMATICA` → `APROVADA` + `CREDITO` no extrato; `MANUAL` → `PENDENTE`, sem crédito.

"Hoje" e "nesta semana": o BO calcula em Java o início e o fim do período em `America/Sao_Paulo`, converte para UTC
e passa os dois instantes como parâmetros (intervalo `[início, fim)`).

**Avaliação pelo admin** (só `ADMIN`; `/realizacoes` e `/realizacoes/**` no `SegurancaConfig`):

| Endpoint                          | Observação |
|-----------------------------------|------------|
| `GET /realizacoes`                | `?status=` (padrão `PENDENTE`), `pagina`, `tamanho`; **mais antigas primeiro**. `RealizacaoAdminSaidaDTO` traz o **nome** do usuário, nunca o e-mail. O total do filtro vai no header `X-Total-Count` (o corpo continua um array simples) |
| `PUT /realizacoes/{id}/aprovacao` | 200; `APROVADA` + crédito no extrato |
| `PUT /realizacoes/{id}/recusa`    | Corpo `{"motivo": "..."}` (5 a 300); 200; `RECUSADA`, sem crédito |

Aprovar e recusar (`@Transactional`): busca a realização (404 `"Realização não encontrada."`) → trava o usuário
**dono** dela → **lê a realização de novo** → não está `PENDENTE` → 409 `"Esta realização já foi avaliada."` → grava
status, avaliador (`UsuarioAtual`) e data com `UPDATE ... WHERE STATUS = 'PENDENTE'` (0 linhas → 409) → na aprovação,
crédito no extrato (o `UNIQUE` do `ID_REALIZACAO` é a última garantia). O limite diário **não** é conferido na
aprovação (já foi no envio). Headers que o frontend precisa ler (`Location`, `X-Total-Count`) ficam no
`Access-Control-Expose-Headers` do `CorsFilter`.

**Exclusão de conta** (`ContaBO.excluir`, `@Transactional`): trava o usuário → confere a senha → realizações
pendentes viram `CANCELADA` → todos os comprovantes são apagados → anonimização. O extrato continua existindo.

## Resgates de pontos

Tabela `ZYRA2_RESGATE` (status `CONCLUIDO`/`CANCELADO`, enum `StatusResgate`). O script
também cria a FK de `ZYRA2_MOVIMENTO_PONTOS.ID_RESGATE` para ela. A integração com a RecargaPay é **simulada**: o
resgate é concluído na hora, com um código fictício.

| Endpoint                              | Quem    | Observação |
|---------------------------------------|---------|------------|
| `GET /conta/resgates/simulacao?pontos=` | usuário | 200 `ResgateSimulacaoSaidaDTO` (`pontosConvertidos`, `pontosTaxa`, `pontosTotal`, `valorCentavos`, `saldo`, `saldoSuficiente`). Não grava nada |
| `POST /conta/resgates`                | usuário | Corpo `ResgateEntradaDTO` (**só `pontosConvertidos`**). 201 com `ResgateSaidaDTO` (inclui `codigoRecarga`), sem `Location` |
| `GET /conta/resgates`                 | usuário | `?pagina=&tamanho=`; histórico do usuário do token, mais recentes primeiro |

As rotas ficam no `ResgateResource` (`/conta/resgates`), cobertas pela regra `/conta/**` do `SegurancaConfig`
(admin recebe 403).

**Dinheiro sempre em centavos inteiros** (`int valorCentavos`; nunca `double`, `float` ou `BigDecimal` com
casas). Valor, taxa e total **nunca vêm do front**: se o corpo mandar `valorCentavos`, ele é ignorado.

Fórmulas do `ResgateBO` (constantes no topo da classe), com `P` = pontos convertidos:

| Grandeza        | Fórmula                                  | Exemplo (P = 600) |
|-----------------|------------------------------------------|-------------------|
| Regras de `P`   | `P >= 600`, `P % 50 == 0`, `P <= 1.000.000` → senão 400 | — |
| `valorCentavos` | `(P / 50) * 46` (divisão exata)          | 552 (R$ 5,52) |
| `pontosTaxa`    | `Math.ceilDiv(P * 15L, 100)` (15%, para cima) | 90 |
| `pontosTotal`   | `P + pontosTaxa` (é o débito no extrato)  | 690 |

Mensagens: fora das regras → 400 `"O resgate deve ser de no mínimo 600 pontos, em múltiplos de 50."`;
acima do teto → 400 `"O resgate deve ser de no máximo 1.000.000 pontos."` (o teto evita estourar o `int`).

**Ordem no `ResgateBO.resgatar`** (`@Transactional`):

1. Trava a linha do usuário (`UsuarioDAO.travarPorId`).
2. Regras de `P` → senão 400.
3. Saldo (lido já com a trava) < `pontosTotal` → 409 `"Saldo de pontos insuficiente para este resgate."`.
4. Código `ZYRA-XXXX-XXXX` com `SecureRandom` (alfabeto sem 0/O/1/I/L), conferido no banco; até 5 tentativas.
5. Grava o resgate `CONCLUIDO` e o `DEBITO` de `pontosTotal` no extrato, com `ID_RESGATE` e a descrição
   `"Resgate: R$ 5,52 (600 pts + 90 pts de taxa)"` (reais formatados só com contas de inteiros).

A simulação repete as regras de `P` (400), mas não trava: o saldo dela é só informativo, e o resgate confere de novo.

## Administração: usuários, resgates e painel

Só `ADMIN` (`/usuarios/**`, `/resgates/**` e `GET /painel` no `SegurancaConfig`; o `POST /usuarios` continua
público pela regra que vem antes).

| Endpoint                          | Observação |
|-----------------------------------|------------|
| `GET /usuarios`                   | `?busca=&pagina=&tamanho=`; só contas `USUARIO` (admins não aparecem), cadastros mais novos primeiro. `UsuarioAdminSaidaDTO`: **só** `idUsuario`, `nome`, `email`, `status`, `dataCadastro`. Total no `X-Total-Count` |
| `GET /usuarios/{id}`              | `UsuarioDetalheSaidaDTO`: os mesmos campos + `saldo`, `totalRealizacoes` (aprovadas), `totalResgates` (concluídos). Admin ou inexistente → 404 `"Usuário não encontrado."` |
| `PUT /usuarios/{id}/status`       | Corpo `{"status": "ATIVO" \| "BLOQUEADO"}`; 200 com o detalhe. `EXCLUIDO`, a própria conta ou conta de admin → 400; conta excluída → 409. Mesmo estado → 200 sem mudar nada |
| `GET /resgates`                   | `?status=` (opcional; sem ele, todos), `pagina`, `tamanho`; mais recentes primeiro. `ResgateAdminSaidaDTO` traz o **nome** do usuário, nunca o e-mail. Total no `X-Total-Count` |
| `PUT /resgates/{id}/cancelamento` | Sem corpo; 200 com o resgate `CANCELADO`. Inexistente → 404 `"Resgate não encontrado."`; já cancelado → 409 `"Este resgate já foi cancelado."` |
| `GET /painel`                     | `PainelSaidaDTO`: `realizacoesPendentes`, `usuariosAtivos` (`USUARIO` + `ATIVO`), `resgatesMes` (concluídos no mês), `contatosSemana` (segunda a domingo). Mês e semana em `America/Sao_Paulo` |

- **Busca de usuários:** o `UsuarioBO` passa o texto para minúsculas e escapa `\`, `%` e `_`; o `UsuarioDAO`
  usa `LOWER(NOME) LIKE ? ESCAPE '\' OR EMAIL LIKE ? ESCAPE '\'`. O valor vai sempre como parâmetro. Até 100 caracteres.
- **Bloqueio:** o `UPDATE` só muda contas `USUARIO` que não estão `EXCLUIDO` (o `WHERE` repete a regra do BO).
  O efeito é imediato: o `UsuarioAtivoFilter` confere o estado em toda requisição com token (403).

**Ordem no `ResgateBO.cancelar`** (`@Transactional`, mesma ideia da aprovação de realizações):

1. Busca o resgate → senão 404.
2. Trava o usuário **dono** do resgate (`UsuarioDAO.travarPorId`).
3. **Lê o resgate de novo**; se não estiver `CONCLUIDO` → 409.
4. `UPDATE ... SET STATUS = 'CANCELADO', DATA_CANCELAMENTO, ID_CANCELADOR WHERE STATUS = 'CONCLUIDO'` (0 linhas → 409).
5. `ESTORNO` de `pontosTotal` (convertidos + taxa) no extrato, com `ID_RESGATE` e a descrição
   `"Estorno: resgate de R$ 5,52 cancelado"`. O débito original continua (livro-razão); o índice único
   `(ID_RESGATE, TIPO)` impede um segundo estorno.

## Convenções de nomes

Identificadores em português sem acento (ver seção "Idiomas" no `CLAUDE.md` da raiz).

- **Sufixos obrigatórios**: `MissaoDAO`, `MissaoBO`, `MissaoResource`, `MissaoEntradaDTO` (o que chega
  na requisição), `MissaoSaidaDTO` (o que volta na resposta). Models sem sufixo: `Missao`.
- **Exceções**: terminam em `Exception`: `RecursoNaoEncontradoException`.
- **Métodos**: camelCase com verbo: `buscarPorId`, `listarTodos`, `inserir`, `atualizar`, `excluir`,
  `travarPorId`.
- **Variáveis, atributos e campos JSON**: camelCase: `idUsuario`, `nomeMissao`, `saldo`.
  - **Exceção proposital:** o id da Missão no JSON é `id`, e não `idMissao`, porque o frontend usa
    `missao.id`. Não "corrigir": o Contrato JSON (seção abaixo) vale mais que esta convenção.
- **Tabelas e colunas**: UPPER_SNAKE_CASE; tabelas com prefixo `ZYRA2_` (ver seção abaixo):
  `ZYRA2_MISSAO`, `ID_MISSAO`, `NOME_MISSAO`.
- **Endpoints**: minúsculos, no plural: `/missoes`, `/missoes/{id}/realizacoes`. Ações sobre um recurso viram
  um substantivo: `PUT /missoes/{id}/ativacao`, `PUT /resgates/{id}/cancelamento`.
- **Mensagens das exceções** (o usuário lê): com acento: `"Missão não encontrada."`,
  `"Saldo de pontos insuficiente para este resgate."`.

## Status HTTP

| Situação                                         | Status | Observação                                                    |
|--------------------------------------------------|--------|---------------------------------------------------------------|
| GET / PUT com sucesso                            | 200    | Corpo com o `SaidaDTO`.                                       |
| POST que cria recurso                            | 201    | Header `Location` com a URL do novo recurso (ex.: `/missoes/15`) e corpo com o `SaidaDTO`. |
| DELETE com sucesso                               | 204    | Sem corpo.                                                    |
| Regra de negócio violada                         | 400    | `RegraNegocioException`, com mensagem em português com acento. |
| Id inexistente                                   | 404    | `RecursoNaoEncontradoException`, com mensagem em português com acento. |
| Requisição válida, mas em conflito com o estado atual (ex.: já realizada, saldo insuficiente) | 409 | `ConflitoException`, com mensagem em português com acento. |
| Sem token, token inválido ou vencido             | 401    | `"Faça login para continuar."` (`SegurancaConfig`). Login errado: `"E-mail ou senha inválidos."`. |
| Perfil sem permissão (ex.: usuário em rota de admin) | 403 | `"Você não tem permissão para realizar esta ação."` (`SegurancaConfig`). |
| Conta bloqueada (no login ou com token)          | 403    | `ContaBloqueadaException` no login; `UsuarioAtivoFilter` com token. |
| Passou do limite de requisições                  | 429    | `LimiteRequisicoesFilter`, com header `Retry-After` (ver "Limite de requisições"). |
| Falha no banco                                   | 500    | `AcessoDadosException`; mensagem genérica, a causa vai só para o log. |
| Serviço externo fora do ar (ex.: Google)         | 503    | `ServicoIndisponivelException`; a causa vai só para o log. |

Quem traduz exceção em status é o `@RestControllerAdvice` do pacote `exception`, não o resource.

## Limite de requisições (`LimiteRequisicoesFilter`)

Contagem por IP, em memória (zera quando o dyno reinicia). Passou do limite → 429
`"Muitas tentativas. Aguarde alguns minutos e tente novamente."`, com `Retry-After` (segundos até a janela zerar).

| Regra            | Requisições                                                        | Limite por IP     |
|------------------|--------------------------------------------------------------------|-------------------|
| `CONTATO_ENVIO`  | `POST /contatos`                                                   | 3 a cada 10 min   |
| `CADASTRO`       | `POST /usuarios`                                                   | 3 por hora        |
| `LOGIN`          | `POST /autenticacao/login`                                         | 5 a cada 15 min   |
| `LOGIN_GOOGLE`   | `POST /autenticacao/google`                                        | 10 a cada 15 min  |
| `TROCA_SENHA`    | `PUT /conta/senha`                                                 | 5 a cada 15 min   |
| `EXCLUSAO_CONTA` | `POST /conta/exclusao`                                             | 5 a cada 15 min   |
| `REALIZACAO`     | `POST /missoes/{id}/realizacoes`                                   | 30 por hora       |
| `RESGATE`        | `POST /conta/resgates`                                             | 5 por hora        |
| `ESCRITA`        | `POST /missoes`, `PUT /conta` e todo `PUT`/`DELETE` em `/missoes/`, `/contatos/`, `/realizacoes/`, `/usuarios/`, `/resgates/` | 60 por minuto |
| `LEITURA`        | todo `GET` e `HEAD`                                                | 120 por minuto    |

- `OPTIONS` (preflight do CORS) não conta.
- O caminho vem do `getServletPath()`, já normalizado pelo Tomcat (`/%63ontatos` conta como `/contatos`).
- Ao criar um endpoint de escrita novo, encaixá-lo numa regra em `encontrarRegra`; senão ele fica sem limite.
- IP do cliente: no Heroku (variável `DYNO`), o último item do `X-Forwarded-For`; fora dele, o IP da conexão.
  Há uma correção pendente nessa parte (o Tomcat já põe o IP real em `getRemoteAddr()` no Heroku).

## Contrato JSON (idêntico ao frontend original)

Os nomes dos campos do JSON não podem mudar, porque o frontend depende deles.

- Missão: `id`, `nomeMissao`, `requisito`, `conquista`, `ativa`, `validacao`, `frequencia`
  (os três últimos foram acrescentados no fim; campos novos sempre entram assim, sem renomear os antigos)
- Conquista: `idConquista`, `pontosRecompensa`, `idMissao`
- Erro: **todo** erro da API (400, 404, 500...) tem o formato `{"message": "..."}` (`ErroSaidaDTO`),
  com a mensagem em português com acento. Nenhuma resposta de erro sai em outro formato.

## Banco e prefixo `ZYRA2_`

O prefixo nasceu no Oracle da FIAP, que era compartilhado com outros projetos. No Heroku Postgres o banco é só do
Zyra, mas o prefixo foi mantido para não mudar o SQL.

- **Todo** objeto deste projeto usa o prefixo `ZYRA2_`: tabelas (`ZYRA2_MISSAO`), sequences
  (`ZYRA2_SEQ_MISSAO`) e constraints (`ZYRA2_PK_MISSAO`, `ZYRA2_FK_CONQUISTA_MISSAO`).
- O PostgreSQL guarda nomes sem aspas em **minúsculas** no catálogo (`zyra2_uk_usuario_google_sub`). O SQL do Java
  continua em maiúsculas; ao comparar o nome de uma constraint numa mensagem de erro, ignorar maiúsculas.
- Ids são gerados por sequence (`SELECT nextval('ZYRA2_SEQ_<TABELA>')`), nunca por `MAX(id) + 1`.
- Valor repetido em restrição única: conferir `SQLException.getSQLState()` igual a `"23505"`.
- **Schema atual:** `backend/db/postgres/schema.sql` (rodar uma vez num banco vazio:
  `heroku pg:psql -a zyra-api < db/postgres/schema.sql`). Mudança de schema: alterar esse arquivo **e** criar um
  script de migração para o banco que já existe. Os scripts `db/01` a `09` são do Oracle e ficam só como histórico.
- Banco de produção: nunca rodar `DROP`, `TRUNCATE`, `DELETE` ou `UPDATE` sem a desenvolvedora pedir, e só depois de
  um backup (`heroku pg:backups:capture -a zyra-api`).

## Configuração do banco

`application.properties` referencia as variáveis **só pelo nome**. O fallback é outro nome de variável, nunca um
valor (exceção prevista na regra de credenciais do `CLAUDE.md` da raiz):

```properties
spring.datasource.url=${DB_URL:${JDBC_DATABASE_URL}}
spring.datasource.username=${DB_USER:${JDBC_DATABASE_USERNAME}}
spring.datasource.password=${DB_PASSWORD:${JDBC_DATABASE_PASSWORD}}
spring.datasource.hikari.maximum-pool-size=${DB_POOL_MAX:5}
```

- **Local:** `DB_URL` (ex.: `jdbc:postgresql://localhost:5432/zyra`), `DB_USER`, `DB_PASSWORD`.
- **Heroku:** o buildpack de Java cria `JDBC_DATABASE_*` a partir do `DATABASE_URL` do add-on, já com `sslmode=require`.
- `DB_POOL_MAX` (padrão 5): o plano `essential-0` aceita até 20 conexões; a folga fica para o `psql` e outro dyno.

Nunca imprimir ou logar esses valores.

## Deploy e variáveis de ambiente

O backend roda no **Heroku**, no app `zyra-api` (buildpack `heroku/java`, stack `heroku-24`, 1 dyno `web` Eco):

- O `system.properties` fixa o Java 21; o `Procfile` sobe o jar com `-XX:MaxRAMPercentage=60`.
- Deploy do código, config vars pelo Terraform e histórico (Render): ver "Infra e deploy" no `CLAUDE.md` da raiz.
- O Heroku roda em UTC e define `DYNO` em todo dyno (usado pelo `LimiteRequisicoesFilter`).

Variáveis **com valor padrão** (nenhuma guarda segredo):

| Variável                | Padrão                  | Uso |
|-------------------------|-------------------------|-----|
| `PORT`                  | `8080`                  | Porta do servidor (`server.port=${PORT:8080}`). O Heroku define sozinho. |
| `CORS_ORIGENS`          | `http://localhost:5173` | Origens liberadas no `CorsFilter`, separadas por vírgula. Comparação exata, nunca `*`. |
| `JWT_EXPIRACAO_MINUTOS` | `60`                    | Validade do token do Zyra. |
| `DB_POOL_MAX`           | `5`                     | Máximo de conexões do pool (ver "Configuração do banco"). |

Regras do `CORS_ORIGENS`:

- Em produção, usar `https` e **sem barra no final**: `https://zyra-web-3d46d17d68ce.herokuapp.com` (o
  `CorsFilter` também remove a barra final de cada item, por segurança).
- No Terraform ele é um valor fixo, não uma referência ao app `zyra-web`: o front já depende da URL da API, e a
  referência nos dois sentidos criaria um ciclo.
- Deve bater com o domínio do frontend que usa o `VITE_API_URL` (ver `frontend/CLAUDE.md`).

Variáveis **sem valor padrão** (sem elas, a aplicação não inicia), além das do banco:

| Variável           | Segredo? | Uso |
|--------------------|----------|-----|
| `JWT_SECRET`       | **Sim**  | Chave HS256 que assina e confere os tokens do Zyra. Mínimo de 32 caracteres (o `SegurancaConfig` recusa subir com menos). Trocar o valor desloga todo mundo |
| `GOOGLE_CLIENT_ID` | Não (o frontend usa o mesmo valor), mas fica fora do código | Client id do "Entrar com Google"; o `aud` do token do Google precisa ser igual a ele |
| `RECAPTCHA_SECRET` | **Sim**: nunca em código, log, exemplo ou commit | Chave secreta (legacy secret key) do reCAPTCHA, usada só no `siteverify` |

Variáveis **só da primeira subida** (lidas pelo `CriarAdminInicialRunner`):

| Variável              | Segredo? | Uso |
|-----------------------|----------|-----|
| `ADMIN_EMAIL`         | Não      | E-mail do primeiro admin |
| `ADMIN_SENHA_INICIAL` | **Sim**  | Senha inicial do primeiro admin |

Se o admin ainda não existe, ele é criado ao iniciar; se já existe, o log avisa que as duas podem ser removidas.
Por isso elas **não** estão no Terraform.

## Testes

Não criar testes automatizados até a desenvolvedora pedir.
