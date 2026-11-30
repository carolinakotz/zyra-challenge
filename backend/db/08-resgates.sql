-- =====================================================================
-- Zyra - resgates de pontos (saldo de transporte simulado)
--
-- REGRA: o schema da FIAP ja tem tabelas de outros projetos.
-- Todo objeto deste projeto usa o prefixo ZYRA2_.
-- Nunca rodar DROP, ALTER ou DELETE em objetos sem esse prefixo.
--
-- Cria a tabela ZYRA2_RESGATE (cada conversao de pontos em saldo) e
-- acrescenta a FK do extrato (ZYRA2_MOVIMENTO_PONTOS.ID_RESGATE) para ela.
--
-- Dinheiro SEMPRE em centavos inteiros (VALOR_CENTAVOS), nunca com casas
-- decimais: evita erros de arredondamento como R$ 5,519999...
--
-- As regras de conversao ficam no backend (ResgateBO):
--   valor = pontos convertidos / 50 * 46 centavos
--   taxa  = 15% dos pontos convertidos, arredondada para cima
--   total = convertidos + taxa (e o que sai do saldo)
-- Os CHECKs abaixo repetem o minimo e o multiplo como ultima garantia.
--
-- Rode este script DEPOIS do 07-realizacoes-e-extrato.sql e ANTES de subir
-- o backend com resgates. Rode uma vez so.
-- =====================================================================


-- ---------------------------------------------------------------------
-- Desfazer (opcional). Fica comentado para o script nunca apagar nada
-- sem querer. A ordem importa: o extrato aponta para os resgates.
-- (so funciona se nenhum movimento do extrato apontar para um resgate)
-- ---------------------------------------------------------------------
-- ALTER TABLE ZYRA2_MOVIMENTO_PONTOS DROP CONSTRAINT ZYRA2_FK_MOVIMENTO_RESGATE;
-- DROP TABLE ZYRA2_RESGATE;
-- DROP SEQUENCE ZYRA2_SEQ_RESGATE;


-- ---------------------------------------------------------------------
-- Sequence: gera os ids.
-- ---------------------------------------------------------------------
CREATE SEQUENCE ZYRA2_SEQ_RESGATE   -- gerador de ids dos resgates
    START WITH 1
    INCREMENT BY 1
    NOCACHE;


-- ---------------------------------------------------------------------
-- Tabela ZYRA2_RESGATE: cada vez que um usuario converte pontos em saldo.
-- As datas sao gravadas pelo backend em UTC.
-- ---------------------------------------------------------------------
CREATE TABLE ZYRA2_RESGATE (
    ID_RESGATE          NUMBER(10)      NOT NULL,   -- id do resgate (vem da ZYRA2_SEQ_RESGATE)
    ID_USUARIO          NUMBER(10)      NOT NULL,   -- quem resgatou
    PONTOS_CONVERTIDOS  NUMBER(10)      NOT NULL,   -- pontos que viram dinheiro
    PONTOS_TAXA         NUMBER(10)      NOT NULL,   -- taxa de 15%, em pontos
    PONTOS_TOTAL        NUMBER(10)      NOT NULL,   -- convertidos + taxa (o debito no extrato)
    VALOR_CENTAVOS      NUMBER(10)      NOT NULL,   -- valor em centavos inteiros (ex.: 552 = R$ 5,52)
    CODIGO_RECARGA      VARCHAR2(20)    NOT NULL,   -- codigo simulado, ex.: ZYRA-7K2P-9QXM
    STATUS              VARCHAR2(10)    NOT NULL,   -- CONCLUIDO ou CANCELADO
    DATA_RESGATE        TIMESTAMP       DEFAULT SYSTIMESTAMP NOT NULL,  -- quando foi feito
    DATA_CANCELAMENTO   TIMESTAMP,                  -- preenchida no estorno (cancelamento pelo admin)
    ID_CANCELADOR       NUMBER(10),                 -- admin que cancelou
    CONSTRAINT ZYRA2_PK_RESGATE
        PRIMARY KEY (ID_RESGATE),
    CONSTRAINT ZYRA2_FK_RESGATE_USUARIO             -- so aceita usuarios que existem
        FOREIGN KEY (ID_USUARIO) REFERENCES ZYRA2_USUARIO (ID_USUARIO),
    CONSTRAINT ZYRA2_FK_RESGATE_CANCELADOR          -- o cancelador tambem e um usuario (admin)
        FOREIGN KEY (ID_CANCELADOR) REFERENCES ZYRA2_USUARIO (ID_USUARIO),
    CONSTRAINT ZYRA2_UK_RESGATE_CODIGO              -- dois resgates nunca tem o mesmo codigo
        UNIQUE (CODIGO_RECARGA),
    CONSTRAINT ZYRA2_CK_RESGATE_CONVERTIDOS         -- minimo de 600, sempre em multiplos de 50
        CHECK (PONTOS_CONVERTIDOS >= 600 AND MOD(PONTOS_CONVERTIDOS, 50) = 0),
    CONSTRAINT ZYRA2_CK_RESGATE_TAXA
        CHECK (PONTOS_TAXA >= 0),
    CONSTRAINT ZYRA2_CK_RESGATE_TOTAL               -- o total e sempre a soma das duas partes
        CHECK (PONTOS_TOTAL = PONTOS_CONVERTIDOS + PONTOS_TAXA),
    CONSTRAINT ZYRA2_CK_RESGATE_VALOR
        CHECK (VALOR_CENTAVOS > 0),
    CONSTRAINT ZYRA2_CK_RESGATE_STATUS              -- so aceita os dois estados conhecidos
        CHECK (STATUS IN ('CONCLUIDO', 'CANCELADO'))
);

-- historico do usuario (mais recentes primeiro)
CREATE INDEX ZYRA2_IX_RESGATE_USUARIO ON ZYRA2_RESGATE (ID_USUARIO, DATA_RESGATE);


-- ---------------------------------------------------------------------
-- FK do extrato para os resgates: debitos e estornos so podem apontar
-- para um resgate que existe (no script 07 a coluna ficou sem FK, porque
-- a tabela de resgates ainda nao existia).
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_MOVIMENTO_PONTOS
    ADD CONSTRAINT ZYRA2_FK_MOVIMENTO_RESGATE
        FOREIGN KEY (ID_RESGATE) REFERENCES ZYRA2_RESGATE (ID_RESGATE);

-- CREATE e ALTER gravam sozinhos no Oracle (nao precisa de COMMIT)
