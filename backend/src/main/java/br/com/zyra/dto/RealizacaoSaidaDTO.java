package br.com.zyra.dto;

import br.com.zyra.model.StatusRealizacao;

import java.time.Instant;

// o que a API devolve sobre uma realização
// datas em UTC com o fuso no texto (ex.: "2026-11-30T20:42:00Z"); o navegador converte para o horário local
// dataAvaliacao e motivoRecusa vêm null enquanto a realização estiver pendente
public record RealizacaoSaidaDTO(
        Long idRealizacao,
        Long idMissao,
        String nomeMissao,
        int pontos,
        StatusRealizacao status,
        String comprovante,
        String motivoRecusa,
        Instant dataEnvio,
        Instant dataAvaliacao
) {
}
