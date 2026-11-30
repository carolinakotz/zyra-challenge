package br.com.zyra.dto;

// o que o GET /conta/resgates/simulacao?pontos= devolve: as contas de um resgate, sem gravar nada
// valorCentavos em centavos inteiros (552 = R$ 5,52); quem formata em reais é o frontend
// pontosTotal = pontosConvertidos + pontosTaxa (o que sairia do saldo)
// saldoSuficiente: saldo >= pontosTotal no momento da simulação (no resgate, o backend confere de novo)
public record ResgateSimulacaoSaidaDTO(
        int pontosConvertidos,
        int pontosTaxa,
        int pontosTotal,
        int valorCentavos,
        int saldo,
        boolean saldoSuficiente
) {
}
