package br.com.zyra.model;

// representa uma linha da tabela ZYRA2_MISSAO
// a conquista não é coluna da tabela: vem da ZYRA2_CONQUISTA, ligada pelo ID_MISSAO
public class Missao {

    private Long id;
    private String nomeMissao;
    private String requisito;
    private Conquista conquista;
    // false = desativada: some do catálogo, mas continua no banco
    private boolean ativa;
    private ValidacaoMissao validacao;
    private FrequenciaMissao frequencia;

    public Missao() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNomeMissao() {
        return nomeMissao;
    }

    public void setNomeMissao(String nomeMissao) {
        this.nomeMissao = nomeMissao;
    }

    public String getRequisito() {
        return requisito;
    }

    public void setRequisito(String requisito) {
        this.requisito = requisito;
    }

    public Conquista getConquista() {
        return conquista;
    }

    public void setConquista(Conquista conquista) {
        this.conquista = conquista;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public void setAtiva(boolean ativa) {
        this.ativa = ativa;
    }

    public ValidacaoMissao getValidacao() {
        return validacao;
    }

    public void setValidacao(ValidacaoMissao validacao) {
        this.validacao = validacao;
    }

    public FrequenciaMissao getFrequencia() {
        return frequencia;
    }

    public void setFrequencia(FrequenciaMissao frequencia) {
        this.frequencia = frequencia;
    }
}
