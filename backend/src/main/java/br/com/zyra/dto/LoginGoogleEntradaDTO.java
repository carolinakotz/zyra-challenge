package br.com.zyra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// o que chega no POST /autenticacao/google
// credencial: o "ID token" que o botão oficial do Google entrega ao frontend (um JWT assinado pelo Google)
// aceiteTermos: só é exigido quando a conta ainda não existe e vai ser criada agora;
//   para quem já tem conta, pode vir nulo
public record LoginGoogleEntradaDTO(

        @NotBlank(message = "Não foi possível entrar com o Google. Tente novamente.")
        @Size(max = 4096, message = "Não foi possível entrar com o Google. Tente novamente.")
        String credencial,

        Boolean aceiteTermos
) {
}
