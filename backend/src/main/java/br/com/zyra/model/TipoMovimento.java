package br.com.zyra.model;

// tipos de movimento do extrato; os nomes são os valores da coluna TIPO da ZYRA2_MOVIMENTO_PONTOS
// CREDITO: realização aprovada (soma). DEBITO: resgate feito (subtrai).
// ESTORNO: resgate cancelado pelo admin, pontos devolvidos (soma)
public enum TipoMovimento {
    CREDITO,
    DEBITO,
    ESTORNO
}
