package br.com.zyra.model;

import java.time.LocalDateTime;

// representa uma linha da tabela ZYRA2_RESGATE: uma conversão de pontos em saldo de transporte
// dinheiro sempre em centavos inteiros (valorCentavos), nunca double
// pontosTotal = pontosConvertidos + pontosTaxa (é o que sai do saldo)
// nomeUsuario não é coluna da tabela: vem da ZYRA2_USUARIO (JOIN) só na lista do admin
// as datas estão em UTC
public class Resgate {

    private Long idResgate;
    private Long idUsuario;
    private int pontosConvertidos;
    private int pontosTaxa;
    private int pontosTotal;
    private int valorCentavos;
    private String codigoRecarga;
    private StatusResgate status;
    private LocalDateTime dataResgate;
    // preenchidos quando o admin cancela (estorno)
    private LocalDateTime dataCancelamento;
    private Long idCancelador;
    private String nomeUsuario;

    public Resgate() {
    }

    public Long getIdResgate() {
        return idResgate;
    }

    public void setIdResgate(Long idResgate) {
        this.idResgate = idResgate;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Long idUsuario) {
        this.idUsuario = idUsuario;
    }

    public int getPontosConvertidos() {
        return pontosConvertidos;
    }

    public void setPontosConvertidos(int pontosConvertidos) {
        this.pontosConvertidos = pontosConvertidos;
    }

    public int getPontosTaxa() {
        return pontosTaxa;
    }

    public void setPontosTaxa(int pontosTaxa) {
        this.pontosTaxa = pontosTaxa;
    }

    public int getPontosTotal() {
        return pontosTotal;
    }

    public void setPontosTotal(int pontosTotal) {
        this.pontosTotal = pontosTotal;
    }

    public int getValorCentavos() {
        return valorCentavos;
    }

    public void setValorCentavos(int valorCentavos) {
        this.valorCentavos = valorCentavos;
    }

    public String getCodigoRecarga() {
        return codigoRecarga;
    }

    public void setCodigoRecarga(String codigoRecarga) {
        this.codigoRecarga = codigoRecarga;
    }

    public StatusResgate getStatus() {
        return status;
    }

    public void setStatus(StatusResgate status) {
        this.status = status;
    }

    public LocalDateTime getDataResgate() {
        return dataResgate;
    }

    public void setDataResgate(LocalDateTime dataResgate) {
        this.dataResgate = dataResgate;
    }

    public LocalDateTime getDataCancelamento() {
        return dataCancelamento;
    }

    public void setDataCancelamento(LocalDateTime dataCancelamento) {
        this.dataCancelamento = dataCancelamento;
    }

    public Long getIdCancelador() {
        return idCancelador;
    }

    public void setIdCancelador(Long idCancelador) {
        this.idCancelador = idCancelador;
    }

    public String getNomeUsuario() {
        return nomeUsuario;
    }

    public void setNomeUsuario(String nomeUsuario) {
        this.nomeUsuario = nomeUsuario;
    }
}
