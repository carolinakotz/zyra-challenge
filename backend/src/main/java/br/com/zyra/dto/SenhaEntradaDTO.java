package br.com.zyra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// o que chega no PUT /conta/senha
// a senha atual é exigida para que ninguém troque a senha só por encontrar a sessão aberta
public record SenhaEntradaDTO(

        @NotBlank(message = "Informe a senha atual.")
        @Size(max = 72, message = "A senha atual está incorreta.")
        String senhaAtual,

        @NotBlank(message = "Informe a nova senha.")
        @Size(min = 8, max = 72, message = "A nova senha deve ter entre 8 e 72 caracteres.")
        String novaSenha
) {
}
