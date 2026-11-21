package br.edu.ucsal.livraria.dao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Fetch;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import br.edu.ucsal.livraria.model.Categoria;
import br.edu.ucsal.livraria.model.DetalheLivro;
import br.edu.ucsal.livraria.model.Livro;
import br.edu.ucsal.livraria.model.enums.TipoCapa;
import br.edu.ucsal.livraria.util.JPAUtil;

public class LivroDAO extends GenericDAO<Livro, Long> {

    public LivroDAO() {
        super(Livro.class);
    }

    // [JPQL 4] - faz um ranking dos livros mais vendidos em quantidade e receita 
    public List<Object[]> buscarRankingLivrosMaisVendidos(int limite) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT l.id, l.titulo, c.nome, SUM(iv.quantidade) AS qtdTotal, " +
                          "SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) AS receitaLiquida " +
                          "FROM ItemVenda iv " +
                          "JOIN iv.livro l " +
                          "JOIN l.categoria c " +
                          "GROUP BY l.id, l.titulo, c.nome " +
                          "ORDER BY qtdTotal DESC, receitaLiquida DESC";
            return em.createQuery(jpql, Object[].class)
                     .setMaxResults(limite)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 5] - retorna um faturamento por Categoria e por Departamento
    public List<Object[]> buscarFaturamentoPorCategoriaEDepartamento() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT c.departamento, c.nome, COUNT(DISTINCT l.id), SUM(iv.quantidade), " +
                          "AVG(iv.precoUnitario), SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) AS receitaLiquida " +
                          "FROM ItemVenda iv " +
                          "JOIN iv.livro l " +
                          "JOIN l.categoria c " +
                          "GROUP BY c.departamento, c.nome " +
                          "ORDER BY receitaLiquida DESC";
            return em.createQuery(jpql, Object[].class).getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 6] - busca de livros por título, editora ou nome de autor
    public List<Object[]> buscarPorTermoTituloEditoraOuAutor(String termo) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String filtro = "%" + (termo != null ? termo.trim().toLowerCase() : "") + "%";
            String jpql = "SELECT DISTINCT l.id, l.isbn, l.titulo, l.editora, l.precoCapa, c.nome, d.tipoCapa " +
                          "FROM Livro l " +
                          "JOIN l.categoria c " +
                          "LEFT JOIN l.detalhe d " +
                          "LEFT JOIN l.autores a " +
                          "WHERE LOWER(l.titulo) LIKE :filtro " +
                          "   OR LOWER(l.editora) LIKE :filtro " +
                          "   OR LOWER(a.nome) LIKE :filtro " +
                          "ORDER BY l.titulo ASC";
            return em.createQuery(jpql, Object[].class)
                     .setParameter("filtro", filtro)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 8] - retorna o livro que o preço de capa está acima da média de todos os livros
    public List<Livro> buscarLivrosComPrecoAcimaDaMedia() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT l FROM Livro l " +
                          "JOIN FETCH l.categoria " +
                          "LEFT JOIN FETCH l.detalhe " +
                          "WHERE l.precoCapa > (SELECT AVG(l2.precoCapa) FROM Livro l2) " +
                          "ORDER BY l.precoCapa DESC";
            return em.createQuery(jpql, Livro.class).getResultList();
        } finally {
            em.close();
        }
    }

    //Criteria API 1 
    // essa criteria permite buscar livros com base em múltiplos critérios opcionais, incluindo título parcial, nome da categoria, faixa de preço, tipo de capa e se o livro está disponível em estoque
    public List<Livro> buscarComFiltroDinamicoCriteria(
            String tituloParcial,
            String nomeCategoria,
            BigDecimal precoMin,
            BigDecimal precoMax,
            TipoCapa tipoCapa,
            boolean apenasComEstoque) {

        EntityManager em = JPAUtil.getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Livro> cq = cb.createQuery(Livro.class);
            Root<Livro> livro = cq.from(Livro.class);

            Fetch<Livro, Categoria> fetchCategoria = livro.fetch("categoria", JoinType.INNER);
            Fetch<Livro, DetalheLivro> fetchDetalhe = livro.fetch("detalhe", JoinType.LEFT);
            @SuppressWarnings("unchecked")
            Join<Livro, Categoria> joinCategoria = (Join<Livro, Categoria>) fetchCategoria;
            @SuppressWarnings("unchecked")
            Join<Livro, DetalheLivro> joinDetalhe = (Join<Livro, DetalheLivro>) fetchDetalhe;

            List<Predicate> predicates = new ArrayList<>();

            if (tituloParcial != null && !tituloParcial.trim().isEmpty()) {
                predicates.add(cb.like(cb.lower(livro.get("titulo")), "%" + tituloParcial.trim().toLowerCase() + "%"));
            }
            if (nomeCategoria != null && !nomeCategoria.trim().isEmpty()) {
                predicates.add(cb.like(cb.lower(joinCategoria.get("nome")), "%" + nomeCategoria.trim().toLowerCase() + "%"));
            }
            if (precoMin != null) {
                predicates.add(cb.greaterThanOrEqualTo(livro.get("precoCapa"), precoMin));
            }
            if (precoMax != null) {
                predicates.add(cb.lessThanOrEqualTo(livro.get("precoCapa"), precoMax));
            }
            if (tipoCapa != null) {
                predicates.add(cb.equal(joinDetalhe.get("tipoCapa"), tipoCapa));
            }
            if (apenasComEstoque) {
                predicates.add(cb.greaterThan(livro.get("estoqueAtual"), 0));
            }

            cq.select(livro)
              .distinct(true)
              .where(predicates.toArray(new Predicate[0]))
              .orderBy(cb.asc(livro.get("titulo")));

            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }
}
