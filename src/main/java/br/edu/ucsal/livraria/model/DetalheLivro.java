package br.edu.ucsal.livraria.model;

import javax.persistence.*;
import br.edu.ucsal.livraria.model.enums.TipoCapa;

@Entity
@Table(name = "detalhe_livro")
public class DetalheLivro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 1000)
    private String sinopse;

    @Column(name = "numero_paginas")
    private Integer numeroPaginas;

    @Column(name = "peso_gramas")
    private Integer pesoGramas;

    @Column(name = "ano_publicacao")
    private Integer anoPublicacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_capa", nullable = false, length = 10)
    private TipoCapa tipoCapa;

    // o fetch e o optional são LAZY e false para não carregar o livro quando o detalhe for carregado e para que o detalhe sempre tenha um livro associado
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "livro_id", nullable = false, unique = true)
    private Livro livro;

    public DetalheLivro() {}

    public DetalheLivro(String sinopse, Integer numeroPaginas, Integer pesoGramas, Integer anoPublicacao, TipoCapa tipoCapa, Livro livro) {
        this.sinopse = sinopse;
        this.numeroPaginas = numeroPaginas;
        this.pesoGramas = pesoGramas;
        this.anoPublicacao = anoPublicacao;
        this.tipoCapa = tipoCapa;
        this.livro = livro;
    }

    public Long getId() { 
        return id; 
    }
    public void setId(Long id) { this.id = id; }
    public String getSinopse() { return sinopse; }
    public void setSinopse(String sinopse) { this.sinopse = sinopse; }
    public Integer getNumeroPaginas() { return numeroPaginas; }
    public void setNumeroPaginas(Integer numeroPaginas) { this.numeroPaginas = numeroPaginas; }
    public Integer getPesoGramas() { return pesoGramas; }
    public void setPesoGramas(Integer pesoGramas) { this.pesoGramas = pesoGramas; }
    public Integer getAnoPublicacao() { return anoPublicacao; }
    public void setAnoPublicacao(Integer anoPublicacao) { this.anoPublicacao = anoPublicacao; }
    public TipoCapa getTipoCapa() { return tipoCapa; }
    public void setTipoCapa(TipoCapa tipoCapa) { this.tipoCapa = tipoCapa; }
    public Livro getLivro() { return livro; }
    public void setLivro(Livro livro) { this.livro = livro; }

    @Override
    public String toString() {
        return String.format("ID: %d | Páginas: %d | Peso: %dg | Ano: %d | Capa: %s",
                id, numeroPaginas, pesoGramas, anoPublicacao, tipoCapa);
    }
}
