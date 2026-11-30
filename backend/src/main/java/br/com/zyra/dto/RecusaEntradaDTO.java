package br.com.zyra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// o que chega no PUT /realizacoes/{id}/recusa: o motivo, que o usuário vê em "Minhas missões"
public record RecusaEntradaDTO(

        @NotBlank(message = "Informe o motivo da recusa.")
        @Size(min = 5, max = 300, message = "O motivo da recusa deve ter entre 5 e 300 caracteres.")
        String motivo
) {
}
