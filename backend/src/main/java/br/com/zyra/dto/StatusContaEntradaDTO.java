package br.com.zyra.dto;

import br.com.zyra.model.StatusConta;
import jakarta.validation.constraints.NotNull;

// corpo do PUT /usuarios/{id}/status: {"status": "BLOQUEADO"} ou {"status": "ATIVO"}
// EXCLUIDO é recusado no UsuarioBO (só a própria pessoa exclui a conta); valor desconhecido -> 400
public record StatusContaEntradaDTO(
        @NotNull(message = "Informe o novo estado da conta.")
        StatusConta status
) {
}
