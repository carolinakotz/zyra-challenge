package br.com.zyra.model;

// como a realização de uma missão é confirmada; os nomes são os valores da coluna VALIDACAO
// AUTOMATICA: os pontos entram na hora, respeitando a frequência
// MANUAL: a pessoa envia um comprovante em texto e a equipe aprova ou recusa
public enum ValidacaoMissao {
    AUTOMATICA,
    MANUAL
}
