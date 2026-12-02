package br.com.zyra.dto;

import br.com.zyra.model.StatusConta;

import java.time.LocalDate;

// um usuário na lista do admin (GET /usuarios): só o necessário para encontrar a conta
// nada de senha, perfil, datas de aceite ou de atualização (dados pessoais mínimos)
// dataCadastro só com a data (ex.: "2026-11-30"), como no GET /conta
public record UsuarioAdminSaidaDTO(
        Long idUsuario,
        String nome,
        String email,
        StatusConta status,
        LocalDate dataCadastro
) {
}
