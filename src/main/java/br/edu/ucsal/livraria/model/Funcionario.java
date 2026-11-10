package br.edu.ucsal.livraria.model;

import javax.persistence.*;

@Entity
@Table(name = "funcionario")
@PrimaryKeyJoinColumn(name = "pessoa_id")
public class Funcionario extends Pessoa {

    @Column(nullable = false, unique = true, length = 20)
    private String matricula;

    @Column(nullable = false, length = 50)
    private String cargo;

    // TODO: descomentar quando Loja existir (e o getter/setter)
    // @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // @JoinColumn(name = "loja_id", nullable = false)
    // private Loja loja;

    public Funcionario() {}

    public Funcionario(String nome, String cpf, String email, Endereco endereco, String matricula, String cargo) {
        super(nome, cpf, email, endereco);
        this.matricula = matricula;
        this.cargo = cargo;
    }

    public String getMatricula() { return matricula; }
    public void setMatricula(String matricula) { this.matricula = matricula; }
    public String getCargo() { return cargo; }
    public void setCargo(String cargo) { this.cargo = cargo; }
    // public Loja getLoja() { return loja; }
    // public void setLoja(Loja loja) { this.loja = loja; }

    @Override
    public String toString() {
        return String.format("ID: %d | Nome: %s | Matrícula: %s | Cargo: %s",
                getId(), getNome(), matricula, cargo);
    }
}
