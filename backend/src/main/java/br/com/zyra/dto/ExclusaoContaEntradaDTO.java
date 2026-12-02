package br.com.zyra.dto;

import jakarta.validation.constraints.Size;

// o que chega no POST /conta/exclusao: a confirmação de que é a própria pessoa
// senha: para contas com senha (obrigatória nelas; quem confere é o ContaBO)
// credencialGoogle: para contas criadas pelo Google, que não têm senha: um token novo do botão
//   do Google, da mesma conta Google ligada ao Zyra
public record ExclusaoContaEntradaDTO(

        @Size(max = 72, message = "A senha atual está incorreta.")
        String senha,

        @Size(max = 4096, message = "Não foi possível confirmar sua conta Google. Tente novamente.")
        String credencialGoogle
) {
}
