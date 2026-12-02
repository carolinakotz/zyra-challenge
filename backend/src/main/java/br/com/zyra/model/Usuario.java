package br.com.zyra.model;

import java.time.LocalDateTime;

// representa uma linha da tabela ZYRA2_USUARIO
// senhaHash guarda o hash BCrypt, nunca a senha; este model nunca vai para a resposta da API
// senhaHash é nulo nas contas criadas pelo Google; googleSub é nulo em quem nunca entrou pelo Google
public class Usuario {

    private Long idUsuario;
    private String nome;
    private String email;
    private String senhaHash;
    // id da conta Google ligada a esta conta ("sub" do token do Google)
    private String googleSub;
    private Perfil perfil;
    private StatusConta status;
    private LocalDateTime dataCriacao;
    // quando aceitou os termos e a política de privacidade; nulo para o admin
    private LocalDateTime dataAceiteTermos;
    private LocalDateTime dataAtualizacao;

    public Usuario() {
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Long idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public String getGoogleSub() {
        return googleSub;
    }

    public void setGoogleSub(String googleSub) {
        this.googleSub = googleSub;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public void setPerfil(Perfil perfil) {
        this.perfil = perfil;
    }

    public StatusConta getStatus() {
        return status;
    }

    public void setStatus(StatusConta status) {
        this.status = status;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public void setDataCriacao(LocalDateTime dataCriacao) {
        this.dataCriacao = dataCriacao;
    }

    public LocalDateTime getDataAceiteTermos() {
        return dataAceiteTermos;
    }

    public void setDataAceiteTermos(LocalDateTime dataAceiteTermos) {
        this.dataAceiteTermos = dataAceiteTermos;
    }

    public LocalDateTime getDataAtualizacao() {
        return dataAtualizacao;
    }

    public void setDataAtualizacao(LocalDateTime dataAtualizacao) {
        this.dataAtualizacao = dataAtualizacao;
    }
}
