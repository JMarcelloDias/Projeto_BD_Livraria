package br.edu.ucsal.livraria.model;

import javax.persistence.*;
import br.edu.ucsal.livraria.model.enums.TipoCanal;

@Entity
@Table(name = "loja")
public class Loja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_canal", nullable = false, length = 10)
    private TipoCanal tipoCanal;

    // o embedded indica que a classe Endereco é um componente da classe loja e não uma entidade separada
    @Embedded
    private Endereco endereco;

    public Loja() {}

    public Loja(String nome, TipoCanal tipoCanal, Endereco endereco) {
        this.nome = nome;
        this.tipoCanal = tipoCanal;
        this.endereco = endereco;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public TipoCanal getTipoCanal() { return tipoCanal; }
    public void setTipoCanal(TipoCanal tipoCanal) { this.tipoCanal = tipoCanal; }
    public Endereco getEndereco() { return endereco; }
    public void setEndereco(Endereco endereco) { this.endereco = endereco; }

    @Override
    public String toString() {
        return String.format("ID: %d | Loja: %s | Canal: %s | Endereço: %s",
                id, nome, tipoCanal, endereco != null ? endereco.toString() : "N/A");
    }
}