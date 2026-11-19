package br.edu.ucsal.livraria.model;

import java.util.ArrayList;
import java.util.List;

import javax.persistence.*;

@Entity
@Table(name = "funcionario")
@PrimaryKeyJoinColumn(name = "pessoa_id")
public class Funcionario extends Pessoa {

    @Column(nullable = false, unique = true, length = 20)
    private String matricula;

    @Column(nullable = false, length = 50)
    private String cargo;

    // um funcionário trabalha em uma loja mas uma loja pode ter vários funcionários
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loja_id", nullable = false)
    private Loja loja;

    // para manter as vendas feitas por um funcionário
    @OneToMany(mappedBy = "funcionario", fetch = FetchType.LAZY)
    private List<Venda> vendas = new ArrayList<>();

    public Funcionario() {}

    public Funcionario(String nome, String cpf, String email, Endereco endereco, String matricula, String cargo) {
        super(nome, cpf, email, endereco);
        this.matricula = matricula;
        this.cargo = cargo;
    }

    // tem dois construtores pois um funcionário pode ser criado sem uma loja mas depois a loja pode ser atribuída
    public Funcionario(String nome, String cpf, String email, Endereco endereco, String matricula, String cargo, Loja loja) {
        this(nome, cpf, email, endereco, matricula, cargo);
        this.loja = loja;
    }

    public String getMatricula() { return matricula; }
    public void setMatricula(String matricula) { this.matricula = matricula; }
    public String getCargo() { return cargo; }
    public void setCargo(String cargo) { this.cargo = cargo; }
    public Loja getLoja() { return loja; }
    public void setLoja(Loja loja) { this.loja = loja; }
    public List<Venda> getVendas() { return vendas; }
    public void setVendas(List<Venda> vendas) { this.vendas = vendas; }

    @Override
    public String toString() {
        return String.format("ID: %d | Nome: %s | Matrícula: %s | Cargo: %s",
                getId(), getNome(), matricula, cargo);
    }
}
