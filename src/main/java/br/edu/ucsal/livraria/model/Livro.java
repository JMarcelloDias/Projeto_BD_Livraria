package br.edu.ucsal.livraria.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javax.persistence.*;

@Entity
@Table(name = "livro")
public class Livro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // isbn é único para cada livro
    @Column(nullable = false, unique = true, length = 20)
    private String isbn;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(length = 80)
    private String editora;

    @Column(name = "preco_capa", nullable = false, precision = 10, scale = 2)
    private BigDecimal precoCapa;

    @Column(name = "estoque_atual", nullable = false)
    private Integer estoqueAtual;

    // uma categoria pode ter vários livros mas um livro só pode ter uma categoria (categoria é obrigatória)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    // um livro pode ter um detalhe e um detalhe só pode ter um livro
    @OneToOne(mappedBy = "livro", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private DetalheLivro detalhe;

    // junto com a classe Autor onde um livro pode ter vários autores e um autor pode ter vários livros
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "livro_autor",
        joinColumns = @JoinColumn(name = "livro_id"),
        inverseJoinColumns = @JoinColumn(name = "autor_id")
    )

    // lista de autores caso o livro tenha mais de um
    private List<Autor> autores = new ArrayList<>();

    public Livro() {}

    public Livro(String isbn, String titulo, String editora, BigDecimal precoCapa, Integer estoqueAtual, Categoria categoria) {
        this.isbn = isbn;
        this.titulo = titulo;
        this.editora = editora;
        this.precoCapa = precoCapa;
        this.estoqueAtual = estoqueAtual;
        this.categoria = categoria;
    }

    // define o detalhe do livro e garante que o detalhe tenha o livro associado
    public void definirDetalhe(DetalheLivro detalhe) {
        if (detalhe != null) {
            detalhe.setLivro(this);
        }
        this.detalhe = detalhe;
    }

    // adiciona um autor à lista de autores do livro
    public void adicionarAutor(Autor autor) {
        if (autor != null && !this.autores.contains(autor)) {
            this.autores.add(autor);
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIsbn() { return isbn; }
    public void setIsbn(String isbn) { this.isbn = isbn; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getEditora() { return editora; }
    public void setEditora(String editora) { this.editora = editora; }
    public BigDecimal getPrecoCapa() { return precoCapa; }
    public void setPrecoCapa(BigDecimal precoCapa) { this.precoCapa = precoCapa; }
    public Integer getEstoqueAtual() { return estoqueAtual; }
    public void setEstoqueAtual(Integer estoqueAtual) { this.estoqueAtual = estoqueAtual; }
    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }
    public DetalheLivro getDetalhe() { return detalhe; }
    public void setDetalhe(DetalheLivro detalhe) { this.detalhe = detalhe; }
    public List<Autor> getAutores() { return autores; }
    public void setAutores(List<Autor> autores) { this.autores = autores; }

    @Override
    public String toString() {
        return String.format("ID: %d | ISBN: %s | Título: %s | Editora: %s | Preço: R$ %.2f | Estoque: %d",
                id, isbn, titulo, editora, precoCapa, estoqueAtual);
    }
}
