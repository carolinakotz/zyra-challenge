package br.com.zyra.dto;

import java.time.LocalDate;

// o que o GET /conta e o PUT /conta devolvem: os dados da conta de quem está logado
// dataCadastro só com a data (ex.: "2026-11-30"), sem horário, para não depender de fuso
// saldo: soma do extrato (créditos e estornos menos débitos), calculada no backend
// pontosEmAnalise: soma das realizações pendentes; não conta no saldo
public record ContaSaidaDTO(
        String nome,
        String email,
        LocalDate dataCadastro,
        int saldo,
        int pontosEmAnalise
) {
}
