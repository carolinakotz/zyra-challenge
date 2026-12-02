package br.com.zyra.dto;

import br.com.zyra.model.StatusResgate;

import java.time.Instant;

// um resgate na lista do admin (GET /resgates e PUT /resgates/{id}/cancelamento)
// mostra o NOME de quem resgatou, nunca o e-mail (dados pessoais mínimos)
// valorCentavos em centavos inteiros; datas em UTC com o fuso no texto
// dataCancelamento só vem preenchida em resgate CANCELADO
public record ResgateAdminSaidaDTO(
        Long idResgate,
        Long idUsuario,
        String nomeUsuario,
        int pontosConvertidos,
        int pontosTaxa,
        int pontosTotal,
        int valorCentavos,
        String codigoRecarga,
        StatusResgate status,
        Instant dataResgate,
        Instant dataCancelamento
) {
}
