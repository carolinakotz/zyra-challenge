package br.com.zyra.model;

import java.time.LocalDateTime;

// representa uma linha da tabela ZYRA2_REALIZACAO (cada vez que um usuário conclui uma missão)
// pontos é uma CÓPIA dos pontos da missão no momento do envio: se o admin mudar a pontuação
// depois, a realização mantém o valor antigo
// nomeMissao e nomeUsuario não são colunas da tabela: vêm da ZYRA2_MISSAO e da ZYRA2_USUARIO nas listagens (JOIN)
// (nomeUsuario só é preenchido na fila de avaliação do admin)
// as datas estão em UTC
public class Realizacao {

    private Long idRealizacao;
    private Long idUsuario;
    private Long idMissao;
    private String nomeMissao;
    private String nomeUsuario;
    private int pontos;
    private StatusRealizacao status;
    private String comprovante;
    private String motivoRecusa;
    private LocalDateTime dataEnvio;
    private LocalDateTime dataAvaliacao;
    // admin que avaliou; nulo nas automáticas
    private Long idAvaliador;

    public Realizacao() {
    }

    public Long getIdRealizacao() {
        return idRealizacao;
    }

    public void setIdRealizacao(Long idRealizacao) {
        this.idRealizacao = idRealizacao;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Long idUsuario) {
        this.idUsuario = idUsuario;
    }

    public Long getIdMissao() {
        return idMissao;
    }

    public void setIdMissao(Long idMissao) {
        this.idMissao = idMissao;
    }

    public String getNomeMissao() {
        return nomeMissao;
    }

    public void setNomeMissao(String nomeMissao) {
        this.nomeMissao = nomeMissao;
    }

    public String getNomeUsuario() {
        return nomeUsuario;
    }

    public void setNomeUsuario(String nomeUsuario) {
        this.nomeUsuario = nomeUsuario;
    }

    public int getPontos() {
        return pontos;
    }

    public void setPontos(int pontos) {
        this.pontos = pontos;
    }

    public StatusRealizacao getStatus() {
        return status;
    }

    public void setStatus(StatusRealizacao status) {
        this.status = status;
    }

    public String getComprovante() {
        return comprovante;
    }

    public void setComprovante(String comprovante) {
        this.comprovante = comprovante;
    }

    public String getMotivoRecusa() {
        return motivoRecusa;
    }

    public void setMotivoRecusa(String motivoRecusa) {
        this.motivoRecusa = motivoRecusa;
    }

    public LocalDateTime getDataEnvio() {
        return dataEnvio;
    }

    public void setDataEnvio(LocalDateTime dataEnvio) {
        this.dataEnvio = dataEnvio;
    }

    public LocalDateTime getDataAvaliacao() {
        return dataAvaliacao;
    }

    public void setDataAvaliacao(LocalDateTime dataAvaliacao) {
        this.dataAvaliacao = dataAvaliacao;
    }

    public Long getIdAvaliador() {
        return idAvaliador;
    }

    public void setIdAvaliador(Long idAvaliador) {
        this.idAvaliador = idAvaliador;
    }
}
