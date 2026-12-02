package br.com.zyra.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// o que chega no POST /usuarios (criar conta)
// SEM campo "perfil": toda conta criada aqui é USUARIO. Se a requisição mandar "perfil",
// o campo é ignorado (não existe neste record)
// nome até 80 e e-mail até 100 (tamanho das colunas); senha de 8 a 72 (72 é o limite do BCrypt)
// tokenCaptcha: código da caixa "Não sou um robô" (reCAPTCHA), conferido com o Google no UsuarioBO
public record UsuarioEntradaDTO(

        @NotBlank(message = "Informe o nome.")
        @Size(min = 2, max = 80, message = "O nome deve ter entre 2 e 80 caracteres.")
        String nome,

        @NotBlank(message = "Informe o e-mail.")
        @Size(max = 100, message = "O e-mail deve ter no máximo 100 caracteres.")
        @Email(message = "Informe um e-mail válido.")
        String email,

        @NotBlank(message = "Informe a senha.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        String senha,

        @NotNull(message = "É preciso aceitar os termos de uso e a política de privacidade.")
        @AssertTrue(message = "É preciso aceitar os termos de uso e a política de privacidade.")
        Boolean aceiteTermos,

        @NotBlank(message = "Confirme que você não é um robô.")
        @Size(max = 4096, message = "Confirme que você não é um robô.")
        String tokenCaptcha
) {
}
