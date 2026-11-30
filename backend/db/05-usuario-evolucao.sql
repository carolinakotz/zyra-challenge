-- =====================================================================
-- Zyra - evolucao da tabela de usuarios (cadastro publico)
--
-- REGRA: o schema da FIAP ja tem tabelas de outros projetos.
-- Todo objeto deste projeto usa o prefixo ZYRA2_.
-- Nunca rodar DROP, ALTER ou DELETE em objetos sem esse prefixo.
--
-- Acrescenta nome, estado da conta e datas na ZYRA2_USUARIO.
-- So acrescenta colunas: o backend antigo continua funcionando com elas.
--
-- Rode este script ANTES de subir o backend que tem o cadastro de usuarios.
-- Rode uma vez so: rodar de novo da erro de "coluna ja existe".
-- =====================================================================


-- ---------------------------------------------------------------------
-- Desfazer (opcional). Fica comentado para o script nunca apagar nada
-- sem querer. Descomente so se precisar voltar a tabela ao estado anterior.
-- ---------------------------------------------------------------------
-- ALTER TABLE ZYRA2_USUARIO DROP CONSTRAINT ZYRA2_CK_USUARIO_STATUS;
-- ALTER TABLE ZYRA2_USUARIO DROP (NOME, STATUS, DATA_ACEITE_TERMOS, DATA_ATUALIZACAO);


-- ---------------------------------------------------------------------
-- NOME: obrigatorio.
-- O DEFAULT preenche o nome do(s) admin(s) que ja existem; logo depois
-- o padrao e retirado, para que todo cadastro novo informe o nome.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_USUARIO ADD (
    NOME  VARCHAR2(80 CHAR)  DEFAULT 'Equipe Zyra' NOT NULL   -- nome exibido na conta
);

ALTER TABLE ZYRA2_USUARIO MODIFY (
    NOME  DEFAULT NULL                                       -- tira o padrao: daqui pra frente o backend sempre informa o nome
);


-- ---------------------------------------------------------------------
-- STATUS: estado da conta.
-- ATIVO = normal; BLOQUEADO = suspensa pelo admin; EXCLUIDO = excluida pela propria pessoa.
-- Contas que ja existem ficam ATIVO (pelo DEFAULT).
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_USUARIO ADD (
    STATUS  VARCHAR2(10)  DEFAULT 'ATIVO' NOT NULL,           -- estado da conta
    CONSTRAINT ZYRA2_CK_USUARIO_STATUS                        -- nome da restricao de verificacao
        CHECK (STATUS IN ('ATIVO', 'BLOQUEADO', 'EXCLUIDO'))  -- so aceita os tres estados conhecidos
);


-- ---------------------------------------------------------------------
-- Datas.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_USUARIO ADD (
    DATA_ACEITE_TERMOS  TIMESTAMP,   -- quando aceitou os termos e a politica de privacidade (nulo para o admin)
    DATA_ATUALIZACAO    TIMESTAMP    -- ultima alteracao dos dados da conta
);

-- ALTER grava sozinho no Oracle (nao precisa de COMMIT)
