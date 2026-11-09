package br.edu.ucsal.livraria.model;

import java.math.BigDecimal;
import javax.persistence.*;

@Entity
@Table(name = "livro")
public class Livro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    public Livro() {}

    public Livro(String isbn, String titulo, String editora, BigDecimal precoCapa, Integer estoqueAtual) {
        this.isbn = isbn;
        this.titulo = titulo;
        this.editora = editora;
        this.precoCapa = precoCapa;
        this.estoqueAtual = estoqueAtual;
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

    @Override
    public String toString() {
        return String.format("ID: %d | ISBN: %s | Título: %s | Editora: %s | Preço: R$ %.2f | Estoque: %d",
                id, isbn, titulo, editora, precoCapa, estoqueAtual);
    }
}
