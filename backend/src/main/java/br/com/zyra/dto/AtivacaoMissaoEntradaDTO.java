package br.com.zyra.dto;

import jakarta.validation.constraints.NotNull;

// o que chega no PUT /missoes/{id}/ativacao: {"ativa": true} ou {"ativa": false}
public record AtivacaoMissaoEntradaDTO(

        @NotNull(message = "Informe se a missão fica ativa (true) ou desativada (false).")
        Boolean ativa
) {
}
