-- =====================================================================
-- Zyra - evolucao da tabela de missoes
--
-- REGRA: o schema da FIAP ja tem tabelas de outros projetos.
-- Todo objeto deste projeto usa o prefixo ZYRA2_.
-- Nunca rodar DROP, ALTER ou DELETE em objetos sem esse prefixo.
--
-- Acrescenta na ZYRA2_MISSAO: ativacao, tipo de validacao e frequencia.
-- So acrescenta colunas com valor padrao: o backend antigo continua funcionando.
-- As missoes que ja existem ficam ativas, com validacao MANUAL e frequencia UNICA.
--
-- Rode este script ANTES de subir o backend com missoes evoluidas.
-- Rode uma vez so: rodar de novo da erro de "coluna ja existe".
-- =====================================================================


-- ---------------------------------------------------------------------
-- Desfazer (opcional). Fica comentado para o script nunca apagar nada
-- sem querer. Descomente so se precisar voltar a tabela ao estado anterior.
-- ---------------------------------------------------------------------
-- ALTER TABLE ZYRA2_MISSAO DROP CONSTRAINT ZYRA2_CK_MISSAO_ATIVA;
-- ALTER TABLE ZYRA2_MISSAO DROP CONSTRAINT ZYRA2_CK_MISSAO_VALIDACAO;
-- ALTER TABLE ZYRA2_MISSAO DROP CONSTRAINT ZYRA2_CK_MISSAO_FREQUENCIA;
-- ALTER TABLE ZYRA2_MISSAO DROP (ATIVA, VALIDACAO, FREQUENCIA);


-- ---------------------------------------------------------------------
-- ATIVA: missao desativada some do catalogo, mas continua no banco.
-- CHAR(1) com 'S'/'N' porque nao ha garantia de que o Oracle da FIAP tenha BOOLEAN.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_MISSAO ADD (
    ATIVA  CHAR(1)  DEFAULT 'S' NOT NULL,               -- S = ativa, N = desativada
    CONSTRAINT ZYRA2_CK_MISSAO_ATIVA                    -- nome da restricao de verificacao
        CHECK (ATIVA IN ('S', 'N'))                     -- so aceita S ou N
);


-- ---------------------------------------------------------------------
-- VALIDACAO: como a realizacao da missao e confirmada.
-- AUTOMATICA = pontos na hora; MANUAL = comprovante analisado pela equipe.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_MISSAO ADD (
    VALIDACAO  VARCHAR2(10)  DEFAULT 'MANUAL' NOT NULL,    -- tipo de validacao
    CONSTRAINT ZYRA2_CK_MISSAO_VALIDACAO                    -- nome da restricao de verificacao
        CHECK (VALIDACAO IN ('AUTOMATICA', 'MANUAL'))       -- so aceita os dois tipos conhecidos
);


-- ---------------------------------------------------------------------
-- FREQUENCIA: quantas vezes a pessoa pode realizar a missao.
-- UNICA = uma vez na vida; DIARIA = uma vez por dia; SEMANAL = uma vez por semana.
-- ---------------------------------------------------------------------
ALTER TABLE ZYRA2_MISSAO ADD (
    FREQUENCIA  VARCHAR2(10)  DEFAULT 'UNICA' NOT NULL,          -- frequencia permitida
    CONSTRAINT ZYRA2_CK_MISSAO_FREQUENCIA                         -- nome da restricao de verificacao
        CHECK (FREQUENCIA IN ('UNICA', 'DIARIA', 'SEMANAL'))      -- so aceita as tres frequencias conhecidas
);

-- ALTER grava sozinho no Oracle (nao precisa de COMMIT)
