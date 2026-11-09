package br.edu.ucsal.livraria.model;

import javax.persistence.Column;
import javax.persistence.Embeddable;

@Embeddable
public class Endereco {
    
    @Column(length = 150)
    private String logradouro;
    
    @Column(length = 80, nullable = false)
    private String cidade;
    
    @Column(length = 2, nullable = false)
    private String estado;
    
    @Column(length = 10)
    private String cep;

    public Endereco() {}

    public Endereco(String logradouro, String cidade, String estado, String cep) {
        this.logradouro = logradouro;
        this.cidade = cidade;
        this.estado = estado;
        this.cep = cep;
    }

    public String getLogradouro() { return logradouro; }
    public void setLogradouro(String logradouro) { this.logradouro = logradouro; }
    public String getCidade() { return cidade; }
    public void setCidade(String cidade) { this.cidade = cidade; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getCep() { return cep; }
    public void setCep(String cep) { this.cep = cep; }

    @Override
    public String toString() {
        return logradouro + " - " + cidade + "/" + estado + " (CEP: " + cep + ")";
    }
}
