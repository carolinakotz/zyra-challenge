package br.com.zyra.dto;

import br.com.zyra.model.FrequenciaMissao;
import br.com.zyra.model.ValidacaoMissao;

// o que a API devolve sobre uma missão
// os nomes dos campos são o Contrato JSON: não renomear
// (o id é "id", e não "idMissao", porque o frontend usa missao.id)
// conquista pode vir null se a missão ainda não tiver conquista cadastrada
// ativa, validacao e frequencia foram acrescentados no fim, sem mexer nos campos anteriores
public record MissaoSaidaDTO(
        Long id,
        String nomeMissao,
        String requisito,
        ConquistaSaidaDTO conquista,
        boolean ativa,
        ValidacaoMissao validacao,
        FrequenciaMissao frequencia
) {
}
