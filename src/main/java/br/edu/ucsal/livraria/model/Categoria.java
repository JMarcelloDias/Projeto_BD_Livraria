package br.edu.ucsal.livraria.model;

import java.util.ArrayList;
import java.util.List;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.*;

@Entity 
@Table(name = "categoria")
public class Categoria {

    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column (nullable = false, unique = true, length = 60)
    private String nome;

    @Column (nullable = false, length = 60)
    private String departamento;

    // o fetch é LAZY para não carregar todos os livros de uma categoria quando a categoria for carregada
    // o mappedBy indica que o lado dono da relação é categoria da classe Livro
    @OneToMany (mappedBy = "categoria", fetch = FetchType.LAZY)
    private List<Livro> livros = new ArrayList<>();

    public Categoria() {}

    public Categoria(String nome, String departamento) {
        this.nome = nome;
        this.departamento = departamento;
    }

    public Long getId() { 
        return id; 
    }
    public void setId(Long id) { 
        this.id = id; 
    }
    public String getNome() { 
        return nome; 
    }
    public void setNome(String nome) { 
        this.nome = nome; 
    }
    public String getDepartamento() { 
        return departamento; 
    }
    public void setDepartamento(String departamento) { 
        this.departamento = departamento; 
    }
    public List<Livro> getLivros() { 
        return livros; 
    }
    public void setLivros(List<Livro> livros) { 
        this.livros = livros; 
    }

    @Override 
    public String toString() {
        return String.format("ID: %d | Categoria: %s | Departamento: %s", id, nome, departamento);
    }
}
