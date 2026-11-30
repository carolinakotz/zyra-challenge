package br.com.zyra.model;

// estados da conta; os nomes são exatamente os valores aceitos na coluna STATUS da ZYRA2_USUARIO
// ATIVO: conta normal
// BLOQUEADO: suspensa pelo admin; login e qualquer requisição com token são recusados (403)
// EXCLUIDO: a própria pessoa excluiu a conta; os dados pessoais foram anonimizados
public enum StatusConta {
    ATIVO,
    BLOQUEADO,
    EXCLUIDO
}
