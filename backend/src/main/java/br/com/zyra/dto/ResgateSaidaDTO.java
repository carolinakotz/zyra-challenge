package br.com.zyra.dto;

import br.com.zyra.model.StatusResgate;

import java.time.Instant;

// o que a API devolve sobre um resgate (no POST /conta/resgates e no histórico)
// valorCentavos em centavos inteiros (552 = R$ 5,52); codigoRecarga é simulado (ex.: "ZYRA-7K2P-9QXM")
// dataResgate em UTC com o fuso no texto (ex.: "2026-11-30T20:42:00Z")
public record ResgateSaidaDTO(
        Long idResgate,
        int pontosConvertidos,
        int pontosTaxa,
        int pontosTotal,
        int valorCentavos,
        String codigoRecarga,
        StatusResgate status,
        Instant dataResgate
) {
}
