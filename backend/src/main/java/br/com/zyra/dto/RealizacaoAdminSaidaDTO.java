package br.com.zyra.dto;

import br.com.zyra.model.StatusRealizacao;

import java.time.Instant;

// uma realização na fila de avaliação do admin
// mostra o NOME de quem enviou, mas nunca o e-mail (dados pessoais mínimos)
// datas em UTC com o fuso no texto
public record RealizacaoAdminSaidaDTO(
        Long idRealizacao,
        Long idMissao,
        String nomeMissao,
        String nomeUsuario,
        int pontos,
        StatusRealizacao status,
        String comprovante,
        String motivoRecusa,
        Instant dataEnvio,
        Instant dataAvaliacao
) {
}
