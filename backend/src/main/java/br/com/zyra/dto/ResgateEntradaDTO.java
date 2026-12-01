package br.com.zyra.dto;

import jakarta.validation.constraints.NotNull;

// o que chega no POST /conta/resgates
// SÓ os pontos que a pessoa quer converter: sem valor, taxa, total, código ou id de usuário.
// Tudo isso é calculado no ResgateBO; se a requisição mandar "valorCentavos" (ou qualquer outro campo),
// ele é ignorado, porque não existe neste record
public record ResgateEntradaDTO(

        @NotNull(message = "Informe quantos pontos você quer converter.")
        Integer pontosConvertidos
) {
}
