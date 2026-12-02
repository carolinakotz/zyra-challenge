package br.com.zyra.dto;

import br.com.zyra.model.StatusConta;

import java.time.LocalDate;

// detalhe de um usuário para o admin (GET /usuarios/{id}): os dados da lista mais um resumo
// saldo: soma do extrato (créditos e estornos menos débitos)
// totalRealizacoes: realizações APROVADAS; totalResgates: resgates CONCLUIDOS (sem os cancelados)
public record UsuarioDetalheSaidaDTO(
        Long idUsuario,
        String nome,
        String email,
        StatusConta status,
        LocalDate dataCadastro,
        int saldo,
        long totalRealizacoes,
        long totalResgates
) {
}
