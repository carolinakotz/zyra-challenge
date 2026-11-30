-- =====================================================================
-- Zyra - realizacoes de missoes e extrato de pontos
--
-- REGRA: o schema da FIAP ja tem tabelas de outros projetos.
-- Todo objeto deste projeto usa o prefixo ZYRA2_.
-- Nunca rodar DROP, ALTER ou DELETE em objetos sem esse prefixo.
--
-- Cria duas tabelas novas (nao mexe nas existentes):
--   ZYRA2_REALIZACAO       cada vez que um usuario conclui uma missao
--   ZYRA2_MOVIMENTO_PONTOS o extrato: cada entrada ou saida de pontos
--
-- O extrato e um livro-razao: as linhas nunca sao alteradas nem apagadas
-- pelo sistema. O saldo nao e guardado: e a soma dos movimentos.
--
-- Rode este script ANTES de subir o backend com realizacoes de missoes.
-- =====================================================================


-- ---------------------------------------------------------------------
-- Limpeza (opcional). Fica comentada para o script nunca apagar nada
-- sem querer. A ordem importa: o extrato aponta para as realizacoes.
-- ---------------------------------------------------------------------
-- DROP TABLE ZYRA2_MOVIMENTO_PONTOS;
-- DROP TABLE ZYRA2_REALIZACAO;
-- DROP SEQUENCE ZYRA2_SEQ_MOVIMENTO;
-- DROP SEQUENCE ZYRA2_SEQ_REALIZACAO;


-- ---------------------------------------------------------------------
-- Sequences: geram os ids.
-- ---------------------------------------------------------------------
CREATE SEQUENCE ZYRA2_SEQ_REALIZACAO  -- gerador de ids das realizacoes
    START WITH 1
    INCREMENT BY 1
    NOCACHE;

CREATE SEQUENCE ZYRA2_SEQ_MOVIMENTO   -- gerador de ids dos movimentos do extrato
    START WITH 1
    INCREMENT BY 1
    NOCACHE;


-- ---------------------------------------------------------------------
-- Tabela ZYRA2_REALIZACAO: cada vez que um usuario conclui uma missao.
-- As datas sao gravadas pelo backend em UTC.
-- ---------------------------------------------------------------------
CREATE TABLE ZYRA2_REALIZACAO (
    ID_REALIZACAO   NUMBER(10)          NOT NULL,   -- id da realizacao (vem da ZYRA2_SEQ_REALIZACAO)
    ID_USUARIO      NUMBER(10)          NOT NULL,   -- quem realizou
    ID_MISSAO       NUMBER(10)          NOT NULL,   -- qual missao
    PONTOS          NUMBER(10)          NOT NULL,   -- COPIA dos pontos da missao no momento do envio
    STATUS          VARCHAR2(10)        NOT NULL,   -- PENDENTE, APROVADA, RECUSADA ou CANCELADA
    COMPROVANTE     VARCHAR2(300 CHAR),             -- texto do usuario (obrigatorio em missao manual, regra no backend)
    MOTIVO_RECUSA   VARCHAR2(300 CHAR),             -- preenchido pelo admin ao recusar
    DATA_ENVIO      TIMESTAMP           DEFAULT SYSTIMESTAMP NOT NULL,  -- quando foi enviada
    DATA_AVALIACAO  TIMESTAMP,                      -- quando foi aprovada ou recusada (nas automaticas, igual ao envio)
    ID_AVALIADOR    NUMBER(10),                     -- admin que avaliou; nulo nas automaticas
    CONSTRAINT ZYRA2_PK_REALIZACAO
        PRIMARY KEY (ID_REALIZACAO),
    CONSTRAINT ZYRA2_FK_REALIZACAO_USUARIO          -- so aceita usuarios que existem
        FOREIGN KEY (ID_USUARIO) REFERENCES ZYRA2_USUARIO (ID_USUARIO),
    CONSTRAINT ZYRA2_FK_REALIZACAO_MISSAO           -- so aceita missoes que existem; e impede apagar missao com historico
        FOREIGN KEY (ID_MISSAO) REFERENCES ZYRA2_MISSAO (ID_MISSAO),
    CONSTRAINT ZYRA2_FK_REALIZACAO_AVALIADOR        -- o avaliador tambem e um usuario (admin)
        FOREIGN KEY (ID_AVALIADOR) REFERENCES ZYRA2_USUARIO (ID_USUARIO),
    CONSTRAINT ZYRA2_CK_REALIZACAO_PONTOS           -- mesma faixa dos pontos das conquistas
        CHECK (PONTOS BETWEEN 1 AND 500),
    CONSTRAINT ZYRA2_CK_REALIZACAO_STATUS           -- so aceita os quatro estados conhecidos
        CHECK (STATUS IN ('PENDENTE', 'APROVADA', 'RECUSADA', 'CANCELADA'))
);

-- conferir a frequencia (usuario + missao + periodo)
CREATE INDEX ZYRA2_IX_REALIZACAO_FREQUENCIA ON ZYRA2_REALIZACAO (ID_USUARIO, ID_MISSAO, DATA_ENVIO);

-- fila de avaliacao do admin (status + mais antigas primeiro)
CREATE INDEX ZYRA2_IX_REALIZACAO_FILA ON ZYRA2_REALIZACAO (STATUS, DATA_ENVIO);


-- ---------------------------------------------------------------------
-- Tabela ZYRA2_MOVIMENTO_PONTOS: o extrato (livro-razao).
-- O sinal vem do tipo: CREDITO e ESTORNO somam, DEBITO subtrai.
-- ---------------------------------------------------------------------
CREATE TABLE ZYRA2_MOVIMENTO_PONTOS (
    ID_MOVIMENTO    NUMBER(10)          NOT NULL,   -- id do movimento (vem da ZYRA2_SEQ_MOVIMENTO)
    ID_USUARIO      NUMBER(10)          NOT NULL,   -- de quem e o extrato
    TIPO            VARCHAR2(10)        NOT NULL,   -- CREDITO, DEBITO ou ESTORNO
    PONTOS          NUMBER(10)          NOT NULL,   -- sempre positivo
    ID_REALIZACAO   NUMBER(10),                     -- realizacao que gerou o credito
    ID_RESGATE      NUMBER(10),                     -- resgate do debito/estorno (a FK vem no script dos resgates)
    DESCRICAO       VARCHAR2(120 CHAR)  NOT NULL,   -- texto do extrato, ex.: "Missao: Ir de bicicleta"
    DATA_MOVIMENTO  TIMESTAMP           DEFAULT SYSTIMESTAMP NOT NULL,  -- quando aconteceu
    CONSTRAINT ZYRA2_PK_MOVIMENTO
        PRIMARY KEY (ID_MOVIMENTO),
    CONSTRAINT ZYRA2_FK_MOVIMENTO_USUARIO
        FOREIGN KEY (ID_USUARIO) REFERENCES ZYRA2_USUARIO (ID_USUARIO),
    CONSTRAINT ZYRA2_FK_MOVIMENTO_REALIZACAO
        FOREIGN KEY (ID_REALIZACAO) REFERENCES ZYRA2_REALIZACAO (ID_REALIZACAO),
    CONSTRAINT ZYRA2_UK_MOVIMENTO_REALIZACAO        -- uma realizacao credita no maximo uma vez
        UNIQUE (ID_REALIZACAO),                     -- (linhas sem realizacao ficam de fora: coluna unica nula nao conta)
    CONSTRAINT ZYRA2_CK_MOVIMENTO_TIPO
        CHECK (TIPO IN ('CREDITO', 'DEBITO', 'ESTORNO')),
    CONSTRAINT ZYRA2_CK_MOVIMENTO_PONTOS            -- o sinal vem do tipo, os pontos sao sempre positivos
        CHECK (PONTOS > 0),
    CONSTRAINT ZYRA2_CK_MOVIMENTO_ORIGEM            -- credito vem de uma realizacao; debito e estorno, de um resgate
        CHECK (
            (TIPO = 'CREDITO' AND ID_REALIZACAO IS NOT NULL AND ID_RESGATE IS NULL)
            OR (TIPO IN ('DEBITO', 'ESTORNO') AND ID_RESGATE IS NOT NULL AND ID_REALIZACAO IS NULL)
        )
);

-- extrato e saldo do usuario (mais recentes primeiro)
CREATE INDEX ZYRA2_IX_MOVIMENTO_USUARIO ON ZYRA2_MOVIMENTO_PONTOS (ID_USUARIO, DATA_MOVIMENTO);

-- cada resgate tem no maximo um debito e um estorno.
-- NAO usar UNIQUE (ID_RESGATE, TIPO): no Oracle, linhas com ID_RESGATE nulo e o mesmo TIPO
-- contam como repetidas (so linhas com TODAS as colunas nulas ficam de fora), entao o segundo
-- CREDITO de missao do banco seria recusado. Com o CASE, linhas sem resgate viram (NULL, NULL)
-- e nao entram no indice: a regra vale so para debitos e estornos.
CREATE UNIQUE INDEX ZYRA2_UX_MOVIMENTO_RESGATE_TIPO ON ZYRA2_MOVIMENTO_PONTOS (
    CASE WHEN ID_RESGATE IS NOT NULL THEN ID_RESGATE END,
    CASE WHEN ID_RESGATE IS NOT NULL THEN TIPO END
);

-- CREATE grava sozinho no Oracle (nao precisa de COMMIT)
