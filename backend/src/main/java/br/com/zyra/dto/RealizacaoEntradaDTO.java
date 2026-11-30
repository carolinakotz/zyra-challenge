package br.com.zyra.dto;

import jakarta.validation.constraints.Size;

// o que chega no POST /missoes/{id}/realizacoes (concluir uma missão)
// SÓ o comprovante: sem pontos, sem status, sem id de usuário. Os pontos vêm da missão e o usuário
// vem do token; se a requisição mandar "pontos", o campo é ignorado (não existe neste record)
// comprovante: opcional aqui; o RealizacaoBO exige de 10 a 300 caracteres quando a missão é manual
public record RealizacaoEntradaDTO(

        @Size(max = 300, message = "O comprovante deve ter entre 10 e 300 caracteres.")
        String comprovante
) {
}
