-- =====================================================================
-- Zyra - login com Google
--
-- REGRA: o schema da FIAP ja tem tabelas de outros projetos.
-- Todo objeto deste projeto usa o prefixo ZYRA2_.
-- Nunca rodar DROP, ALTER ou DELETE em objetos sem esse prefixo.
--
-- Liga uma conta do Zyra a uma conta Google e deixa a senha opcional
-- (quem cria a conta pelo Google nao tem senha).
--
-- Rode este script ANTES de subir o backend que tem o login com Google.
-- Rode uma vez so: rodar de novo da erro de "coluna ja existe".
-- =====================================================================


-- ---------------------------------------------------------------------
-- Desfazer (opcional). Fica comentado para o script nunca apagar nada
-- sem querer. Descomente so se precisar voltar a tabela ao estado anterior.
-- Antes de voltar SENHA_HASH para NOT NULL, nenhuma conta pode estar sem senha.
-- ---------------------------------------------------------------------
-- ALTER TABLE ZYRA2_USUARIO DROP CONSTRAINT ZYRA2_CK_USUARIO_LOGIN;
-- ALTER TABLE ZYRA2_USUARIO DROP CONSTRAINT ZYRA2_UK_USUARIO_GOOGLE_SUB;
-- ALTER TABLE ZYRA2_USUARIO DROP (GOOGLE_SUB);
-- ALTER TABLE ZYRA2_USUARIO MODIFY (SENHA_HASH NOT NULL);


-- ---------------------------------------------------------------------
-- GOOGLE_SUB: identificador da conta Google (campo "sub" do token do Google).
-- Nao muda nunca, mesmo se a pessoa trocar o e-mail no Google; por isso
-- a conta e encontrada por ele, e nao pelo e-mail.
-- UNIQUE: uma conta Google fica ligada a uma conta do Zyra so.
-- (o Oracle aceita varias linhas com NULL numa coluna UNIQUE)
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_USUARIO ADD (
    GOOGLE_SUB  VARCHAR2(255),                     -- id da conta Google; nulo para quem nao usa o Google
    CONSTRAINT ZYRA2_UK_USUARIO_GOOGLE_SUB         -- nome da restricao de unicidade
        UNIQUE (GOOGLE_SUB)                        -- nao deixa duas contas do Zyra com a mesma conta Google
);


-- ---------------------------------------------------------------------
-- SENHA_HASH passa a aceitar nulo: contas criadas pelo Google nao tem senha.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_USUARIO MODIFY (
    SENHA_HASH  NULL                               -- tira o NOT NULL
);


-- ---------------------------------------------------------------------
-- Toda conta que nao foi excluida precisa de pelo menos uma forma de login:
-- senha, conta Google ou as duas.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_USUARIO ADD CONSTRAINT ZYRA2_CK_USUARIO_LOGIN    -- nome da restricao de verificacao
    CHECK (STATUS = 'EXCLUIDO' OR SENHA_HASH IS NOT NULL OR GOOGLE_SUB IS NOT NULL);

-- ALTER grava sozinho no Oracle (nao precisa de COMMIT)
