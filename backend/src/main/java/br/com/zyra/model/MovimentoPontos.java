package br.com.zyra.model;

import java.time.LocalDateTime;

// representa uma linha da tabela ZYRA2_MOVIMENTO_PONTOS (o extrato)
// livro-razão: as linhas nunca são alteradas nem apagadas; correções viram novos movimentos (estorno)
// pontos é sempre positivo: o sinal vem do tipo (CREDITO e ESTORNO somam, DEBITO subtrai)
// a data está em UTC
public class MovimentoPontos {

    private Long idMovimento;
    private Long idUsuario;
    private TipoMovimento tipo;
    private int pontos;
    // crédito: a realização que gerou os pontos
    private Long idRealizacao;
    // débito e estorno: o resgate (usado quando houver resgates)
    private Long idResgate;
    private String descricao;
    private LocalDateTime dataMovimento;

    public MovimentoPontos() {
    }

    public Long getIdMovimento() {
        return idMovimento;
    }

    public void setIdMovimento(Long idMovimento) {
        this.idMovimento = idMovimento;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Long idUsuario) {
        this.idUsuario = idUsuario;
    }

    public TipoMovimento getTipo() {
        return tipo;
    }

    public void setTipo(TipoMovimento tipo) {
        this.tipo = tipo;
    }

    public int getPontos() {
        return pontos;
    }

    public void setPontos(int pontos) {
        this.pontos = pontos;
    }

    public Long getIdRealizacao() {
        return idRealizacao;
    }

    public void setIdRealizacao(Long idRealizacao) {
        this.idRealizacao = idRealizacao;
    }

    public Long getIdResgate() {
        return idResgate;
    }

    public void setIdResgate(Long idResgate) {
        this.idResgate = idResgate;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public LocalDateTime getDataMovimento() {
        return dataMovimento;
    }

    public void setDataMovimento(LocalDateTime dataMovimento) {
        this.dataMovimento = dataMovimento;
    }
}
