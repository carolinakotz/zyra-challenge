package br.com.zyra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// o que chega no POST /conta/exclusao: a senha atual, para confirmar que é a própria pessoa
public record ExclusaoContaEntradaDTO(

        @NotBlank(message = "Informe a sua senha para confirmar.")
        @Size(max = 72, message = "A senha atual está incorreta.")
        String senha
) {
}
