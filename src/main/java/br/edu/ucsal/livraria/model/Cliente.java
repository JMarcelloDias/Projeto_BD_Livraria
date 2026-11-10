package br.edu.ucsal.livraria.model;

import java.util.Date;
// import java.util.ArrayList;
// import java.util.List;
import javax.persistence.*;

@Entity
@Table(name = "cliente")
@PrimaryKeyJoinColumn(name = "pessoa_id")
public class Cliente extends Pessoa {

    @Temporal(TemporalType.DATE)
    @Column(name = "data_cadastro", nullable = false)
    private Date dataCadastro;

    // TODO: descomentar quando Venda existir (e os imports e o getter)
    // @OneToMany(mappedBy = "cliente", fetch = FetchType.LAZY)
    // private List<Venda> vendas = new ArrayList<>();

    public Cliente() {
        this.dataCadastro = new Date();
    }

    public Cliente(String nome, String cpf, String email, Endereco endereco) {
        super(nome, cpf, email, endereco);
        this.dataCadastro = new Date();
    }

    public Date getDataCadastro() { return dataCadastro; }
    public void setDataCadastro(Date dataCadastro) { this.dataCadastro = dataCadastro; }
    // public List<Venda> getVendas() { return vendas; }

    @Override
    public String toString() {
        return String.format("ID: %d | Nome: %s | CPF: %s | Endereço: %s", 
                getId(), getNome(), getCpf(), getEndereco() != null ? getEndereco().toString() : "N/A");
    }
}
