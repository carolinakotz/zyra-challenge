package br.com.zyra.model;

// estados de uma realização; os nomes são os valores da coluna STATUS da ZYRA2_REALIZACAO
// PENDENTE: missão manual esperando a avaliação da equipe (pontos ainda não creditados)
// APROVADA: pontos creditados no extrato (automática na hora; manual depois da aprovação)
// RECUSADA: a equipe recusou, com um motivo; nenhum ponto creditado
// CANCELADA: a pessoa excluiu a conta enquanto a realização estava pendente
public enum StatusRealizacao {
    PENDENTE,
    APROVADA,
    RECUSADA,
    CANCELADA
}
