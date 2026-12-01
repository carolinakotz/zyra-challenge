package br.com.zyra.model;

// estados de um resgate; os nomes são os valores da coluna STATUS da ZYRA2_RESGATE
// CONCLUIDO: pontos debitados e código de recarga gerado (o resgate é concluído na hora)
// CANCELADO: o admin cancelou e os pontos voltaram ao saldo por um estorno
public enum StatusResgate {
    CONCLUIDO,
    CANCELADO
}
