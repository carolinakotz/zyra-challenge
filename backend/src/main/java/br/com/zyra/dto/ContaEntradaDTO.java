package br.com.zyra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// o que chega no PUT /conta: só o nome pode ser alterado
// sem id, e-mail ou perfil: a conta alterada é sempre a do token
public record ContaEntradaDTO(

        @NotBlank(message = "Informe o nome.")
        @Size(min = 2, max = 80, message = "O nome deve ter entre 2 e 80 caracteres.")
        String nome
) {
}
