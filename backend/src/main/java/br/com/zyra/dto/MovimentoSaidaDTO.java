package br.com.zyra.dto;

import br.com.zyra.model.TipoMovimento;

import java.time.Instant;

// uma linha do extrato
// pontos sempre positivo: o sinal vem do tipo (CREDITO e ESTORNO somam, DEBITO subtrai)
// dataMovimento em UTC com o fuso no texto
public record MovimentoSaidaDTO(
        Long idMovimento,
        TipoMovimento tipo,
        int pontos,
        String descricao,
        Instant dataMovimento
) {
}
